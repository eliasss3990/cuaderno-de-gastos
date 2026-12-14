// Lee el viaje del almacén local y lo devuelve con tipos. Una consulta por tipo de entidad (nunca una por gasto).
// Los campos que faltan o vienen con otra forma no rompen la lectura: se toman como ausentes (la validación ya los
// filtró al entrar; esto solo protege a las pantallas).
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.IntervaloCierre
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.OpEnCola
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Validacion
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Cola
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoOp
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Sincronizador
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

class LectorDelViaje(private val cola: Cola, private val sacados: Set<String> = emptySet()) {
    // por nombre como lo lee una persona (sin distinguir mayúsculas ni acentos) y, a igual nombre, por id. Un Collator
    // por llamada: no se puede compartir entre hilos
    private fun <T> porNombre(nombre: (T) -> String, id: (T) -> String): Comparator<T> {
        val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("es")).apply { strength = java.text.Collator.PRIMARY }
        return Comparator<T> { a, b -> collator.compare(nombre(a), nombre(b)) }.thenBy(id)
    }

    private fun texto(c: Map<String, JsonElement>, campo: String) = (c[campo] as? JsonPrimitive)?.takeIf { it.isString }?.content

    // con el mismo criterio que la validación: 1500.0 es el entero 1500 (así llega a veces y así se guarda)
    private fun numero(c: Map<String, JsonElement>, campo: String) = c[campo]?.let { Validacion.enteroSeguro(it) }

    private fun decimal(c: Map<String, JsonElement>, campo: String, hasta: Double) =
        (c[campo] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toDoubleOrNull()?.takeIf { kotlin.math.abs(it) <= hasta }

    private fun si(c: Map<String, JsonElement>, campo: String) = numero(c, campo) == 1L

    /** Los movimientos de efectivo vivos (los borrados no vuelven), del más reciente al más viejo. */
    fun movimientosDeEfectivo(): List<MovimientoDeEfectivo> = cola.transaccion {
        val quitandose = quitandose("cash_movement")
        cola.entidadesDe("cash_movement").filterKeys { it !in quitandose }.mapNotNull { (id, c) ->
            if (cola.entidadTerminada("cash_movement", id)) return@mapNotNull null
            val tipo = when (texto(c, "tipo")) {
                "CAMBIO" -> TipoDeMovimiento.CAMBIO
                "RETIRO" -> TipoDeMovimiento.RETIRO
                "AJUSTE" -> TipoDeMovimiento.AJUSTE
                else -> return@mapNotNull null
            }
            MovimientoDeEfectivo(
                id = id, tipo = tipo, cuando = numero(c, "cuando") ?: return@mapNotNull null, nota = texto(c, "nota"),
                monedaSale = texto(c, "moneda_sale"), montoSaleMinor = numero(c, "monto_sale_minor"),
                monedaEntra = texto(c, "moneda_entra"), montoEntraMinor = numero(c, "monto_entra_minor"),
                monedaAjuste = texto(c, "moneda_ajuste"), saldoAjusteMinor = numero(c, "saldo_ajuste_minor"),
            )
        }.sortedWith(compareByDescending<MovimientoDeEfectivo> { it.cuando }.thenBy { it.id })
    }

    /** Los atajos del viaje, en el orden elegido (a igual orden, por id). */
    fun atajos(): List<Atajo> = cola.transaccion {
        // los que se están borrando (la baja espera la confirmación del servidor) ya no se ven
        val quitandose = quitandose("shortcut")
        cola.entidadesDe("shortcut").filterKeys { it !in quitandose }.mapNotNull { (id, c) ->
        if (cola.entidadTerminada("shortcut", id)) return@mapNotNull null
        Atajo(
            id, texto(c, "nombre") ?: return@mapNotNull null, numero(c, "monto_minor") ?: return@mapNotNull null, texto(c, "moneda") ?: return@mapNotNull null,
            texto(c, "categoria_id") ?: CargaDeGastos.OTRO, texto(c, "metodo_pago"), texto(c, "alias_tarjeta"), texto(c, "lugar"), numero(c, "orden") ?: 0,
        )
        }.sortedWith(compareBy<Atajo> { it.orden }.thenBy { it.id })
    }

    /** Los comprobantes vivos de un gasto o gasto fijo, en el orden en que se agregaron (los quitados y purgados no salen). */
    fun adjuntosDe(duenoId: String): List<AdjuntoDelGasto> = cola.adjuntosDe(duenoId).mapNotNull { id ->
        if (cola.entidadTerminada("attachment", id)) return@mapNotNull null
        fun campo(n: String) = cola.leerCampo("attachment", id, n)?.let { it as? JsonPrimitive }
        if (campo("quitado")?.let { !it.isString && it.content.toDoubleOrNull() == 1.0 } == true) return@mapNotNull null
        val mime = campo("mime")?.takeIf { it.isString }?.content ?: return@mapNotNull null
        val bytes = campo("bytes")?.let { Validacion.enteroSeguro(it) } ?: return@mapNotNull null
        val sha = campo("sha256")?.takeIf { it.isString }?.content ?: return@mapNotNull null
        AdjuntoDelGasto(id, mime, bytes, sha, campo("tiene_miniatura")?.let { !it.isString && it.content.toDoubleOrNull() == 1.0 } == true)
    }

    /** Todas las operaciones de un gasto y de sus comprobantes (también los quitados), en el orden en que se guardaron. */
    fun opsDelGasto(gastoId: String): List<OpEnCola> =
        cola.opsDeEntidad("expense", gastoId) + cola.adjuntosDe(gastoId).flatMap { cola.opsDeEntidad("attachment", it) }

    /** Desde cuándo está cerrado a mano el viaje (ms epoch UTC); null si no lo está. */
    fun cerradoAManoDesde(): Long? = cola.intervalosDeCierre().lastOrNull { it.hastaMs == null && it.causa == IntervaloCierre.Causa.MANUAL }?.desdeMs

    /** El viaje, o null si todavía no bajó su alta. */
    fun viaje(): Viaje? {
        val id = cola.idDelViaje() ?: return null
        val c = cola.entidadesDe("trip")[id] ?: return null
        return Viaje(
            id = id,
            nombre = texto(c, "nombre") ?: return null,
            zonaHoraria = texto(c, "zona_horaria") ?: return null,
            fechaInicio = texto(c, "fecha_inicio"),
            fechaFin = texto(c, "fecha_fin"),
            objetivos = texto(c, "objetivos"),
            estadoManual = texto(c, "estado_manual")?.let { e -> EstadoViaje.entries.firstOrNull { it.name == e && it != EstadoViaje.PLANIFICADO } },
        )
    }

    /** Las monedas del viaje (también las deshabilitadas: los gastos viejos en esa moneda siguen contando), por código. */
    fun monedas(): List<MonedaDelPlan> = cola.entidadesDe("trip_currency").mapNotNull { (codigo, c) ->
        MonedaDelPlan(
            moneda = Moneda(codigo, (numero(c, "decimales") ?: return@mapNotNull null).toInt(), texto(c, "simbolo") ?: return@mapNotNull null),
            habilitada = si(c, "habilitada"),
            topeMinor = numero(c, "tope_minor"),
            efectivoInicialMinor = numero(c, "efectivo_inicial_minor"),
            efectivoInicialEn = numero(c, "efectivo_inicial_en"),
        )
    }.sortedBy { it.moneda.codigo }

    fun integrantes(): List<Integrante> = cola.entidadesDe("member").mapNotNull { (id, c) ->
        val organiza = si(c, "es_organizador")
        Integrante(id, texto(c, "apodo") ?: return@mapNotNull null, texto(c, "color") ?: "", texto(c, "emoji") ?: "", organiza, yaNoEsta = !organiza && id in sacados)
    }.sortedWith(porNombre({ it.apodo }, { it.id }))

    /** A quiénes se muestra como parte del viaje: los sacados solo si cargaron algún gasto (cuenta la papelera). */
    fun integrantesALaVista(): List<Integrante> {
        val autores = cola.autoresDe("expense").values.toSet()
        return integrantes().filter { !it.yaNoEsta || it.id in autores }
    }

    /**
     * En el orden elegido. Las que nadie ordenó van después, por nombre; si "Otro" quedó último, antes que él (y sin ningún
     * orden, "Otro" al final).
     */
    fun categorias(): List<Categoria> {
        val todas = cola.entidadesDe("category").mapNotNull { (id, c) ->
            Categoria(id, texto(c, "nombre") ?: return@mapNotNull null, texto(c, "color") ?: "", texto(c, "emoji") ?: "", si(c, "archivada"), numero(c, "orden"))
        }.sortedWith(porNombre({ it.nombre }, { it.id }))
        // en un empate (una recuperada conserva su número) "Otro" va después
        val ordenadas = todas.filter { it.orden != null }.sortedWith(compareBy<Categoria> { it.orden }.thenBy { it.id == CargaDeGastos.OTRO })
        val sueltas = todas.filter { it.orden == null && it.id != CargaDeGastos.OTRO }
        val otroSuelto = todas.filter { it.orden == null && it.id == CargaDeGastos.OTRO }
        // las archivadas conservan su número: no cuentan para saber si "Otro" quedó último
        val ultima = ordenadas.lastOrNull { !it.archivada }
        if (ultima?.id != CargaDeGastos.OTRO) return ordenadas + sueltas + otroSuelto
        val lugar = ordenadas.indexOf(ultima)
        return ordenadas.take(lugar) + sueltas + ordenadas.drop(lugar)
    }

    /**
     * Las entidades con una terminal propia (purga, borrado definitivo) todavía sin confirmar: no se muestran, aunque no
     * haya conexión. Si el servidor la rechaza, la operación pasa a cuarentena y la entidad vuelve a verse.
     */
    private fun quitandose(tipo: String): Set<String> =
        (cola.enEstado(EstadoOp.PENDIENTE) + cola.enEstado(EstadoOp.ENVIANDO))
            .filter { it.op.tipo in Sincronizador.TERMINALES && it.op.entidadTipo == tipo }
            .map { it.op.entidadId }.toSet()

    /**
     * Quién mandó cada entidad a la papelera y con qué marca: la del borrado que ganó (no el que llegó último), así se
     * ve igual en todos los celulares.
     */
    fun borrados(tipo: String, ids: Collection<String>): Map<String, Borrado> = cola.transaccion {
        ids.mapNotNull { id ->
            val marca = cola.leerReloj(tipo, id, "eliminado") ?: return@mapNotNull null
            val op = cola.opsDeEntidad(tipo, id).lastOrNull { it.op.hlc == marca }
            id to Borrado(op?.autor, marca)
        }.toMap()
    }

    /** Todos los gastos, también los de la papelera (`eliminado`): cada pantalla elige. */
    fun gastos(): List<Gasto> = cola.transaccion {
        // todo en una lectura coherente: una sincronización en el medio no deja marcas desfasadas
        val autores = cola.autoresDe("expense")
        val sinConfirmar = cola.sinConfirmar()
        val enCuarentena = cola.enEstado(EstadoOp.CUARENTENA).map { it.op.entidadTipo to it.op.entidadId }.toSet()
        val quitandose = quitandose("expense")
        cola.entidadesDe("expense").filterKeys { it !in quitandose }.mapNotNull { (id, c) ->
            Gasto(
                id = id,
                montoMinor = numero(c, "monto_minor") ?: return@mapNotNull null,
                moneda = texto(c, "moneda") ?: return@mapNotNull null,
                categoriaId = texto(c, "categoria_id") ?: return@mapNotNull null,
                cuandoOcurrio = numero(c, "cuando_ocurrio") ?: return@mapNotNull null,
                diaImputado = texto(c, "dia_imputado") ?: return@mapNotNull null,
                concepto = texto(c, "concepto"),
                lugar = texto(c, "lugar"),
                metodoPago = texto(c, "metodo_pago"),
                aliasTarjeta = texto(c, "alias_tarjeta"),
                nota = texto(c, "nota"),
                eliminado = si(c, "eliminado"),
                autor = autores[id],
                sinConfirmar = ("expense" to id) in sinConfirmar,
                enCuarentena = ("expense" to id) in enCuarentena,
                coordenadas = decimal(c, "lat", 90.0)?.let { lat -> decimal(c, "lon", 180.0)?.let { lon -> Coordenadas(lat, lon, decimal(c, "precision_m", 100_000.0)) } },
            )
        }.sortedWith(compareByDescending<Gasto> { it.cuandoOcurrio }.thenBy { it.id })
    }

    fun gastosFijos(): List<GastoFijo> = cola.transaccion {
        // una sola lectura coherente, y la lista de los que se están borrando una sola vez
        val quitandose = quitandose("fixed_cost")
        val sinConfirmar = cola.sinConfirmar()
        val enCuarentena = cola.enEstado(EstadoOp.CUARENTENA).map { it.op.entidadTipo to it.op.entidadId }.toSet()
        cola.entidadesDe("fixed_cost").filterKeys { it !in quitandose }.mapNotNull { (id, c) ->
        GastoFijo(
            id = id,
            nombre = texto(c, "nombre") ?: return@mapNotNull null,
            moneda = texto(c, "moneda") ?: return@mapNotNull null,
            montoUnitarioMinor = numero(c, "monto_unitario_minor") ?: return@mapNotNull null,
            cantidad = numero(c, "cantidad") ?: return@mapNotNull null,
            metodoPago = texto(c, "metodo_pago"),
            pagadoEn = numero(c, "pagado_en"),
            unidad = texto(c, "unidad"),
            aliasTarjeta = texto(c, "alias_tarjeta"),
            lugar = texto(c, "lugar"),
            nota = texto(c, "nota"),
            categoriaId = texto(c, "categoria_id"),
            coordenadas = decimal(c, "lat", 90.0)?.let { lat -> decimal(c, "lon", 180.0)?.let { lon -> Coordenadas(lat, lon, null) } },
            sinConfirmar = ("fixed_cost" to id) in sinConfirmar,
            enCuarentena = ("fixed_cost" to id) in enCuarentena,
        )
        }.sortedWith(porNombre({ it.nombre }, { it.id }))
    }
}
