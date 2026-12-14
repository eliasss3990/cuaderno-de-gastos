// Arma lo que muestra Hoy a partir del resumen del día (textos, montos con formato, colores): todo probado aparte.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.AlertaDeTope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Alerta
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.AntesDeSalir
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoDeHoy
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenDeHoy
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object ArmadoDeHoy {
    private val dias = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
    private val meses = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")

    /** El nombre de la moneda en plural para el total ("Guaraníes", "Reales"). */
    fun plural(codigo: String): String = when (codigo) {
        "PYG" -> "Guaraníes"
        "BRL" -> "Reales"
        else -> codigo
    }

    fun metodoDePago(codigo: String?): String? = when (codigo) {
        null -> null
        "EFECTIVO" -> "Efectivo"
        "CREDITO" -> "Crédito"
        "DEBITO" -> "Débito"
        "PIX" -> "Pix"
        "TRANSFERENCIA" -> "Transferencia o QR"
        "OTRO" -> "Otro"
        else -> codigo.lowercase().replaceFirstChar { it.uppercase() }
    }

    fun armar(r: ResumenDeHoy, sinc: EstadoDeSincronizacion?, pendientes: Int): HoyEstado {
        val hoy = LocalDate.parse(r.hoy)
        val fecha = "HOY · ${dias[hoy.dayOfWeek.value - 1]} ${hoy.dayOfMonth} de ${meses[hoy.monthValue - 1]}".uppercase()
        val zona = ZoneId.of(r.viaje.zonaHoraria)
        val monedas = r.totales.associateBy { it.moneda.codigo }
        val (texto, tono) = indicador(sinc, pendientes)
        val exceso = r.totales.mapNotNull { t -> t.previsto?.takeIf { it.restanteMinor < 0 }?.let { junto(Dinero.formatear(-it.restanteMinor, t.moneda)) } }
        val ayer = r.totales.filter { it.gastadoAyerMinor > 0 }.joinToString(" · ") { junto(Dinero.formatear(it.gastadoAyerMinor, it.moneda)) }
        val conTope = r.presupuestos.filter { it.presupuesto.topeMinor != null }
        val ritmos = conTope.mapNotNull { p -> p.presupuesto.ritmoMinor?.let { it <= p.presupuesto.topeMinor!! } }
        return HoyEstado(
            cuantosGastos = r.ultimos.size,
            categoriaPrincipal = r.categoriaPrincipal?.let { "${it.emoji} ${it.nombre}" },
            ayer = ayer.ifEmpty { null },
            excesoDeHoy = exceso.takeIf { it.isNotEmpty() }?.let { "${it.joinToString(" y ")} más de lo previsto" },
            delViaje = conTope.map { (m, p) ->
                val uso = p.usoDelTope!!
                QuedaDelViaje(junto(Dinero.formatear(Math.abs(uso.restanteMinor), m)), uso.restanteMinor < 0, "de ${junto(Dinero.formatear(p.topeMinor!!, m))}", uso.porcentaje, uso.nivel)
            },
            alcanza = ritmos.takeIf { it.isNotEmpty() && !r.terminado }?.all { it },
            efectivo = r.efectivo.map { SaldoEnPantalla(it.moneda.codigo, junto(Dinero.formatear(it.saldoMinor, it.moneda))) },
            porPagar = r.porPagar?.let { p -> PorPagarEnPantalla(p.cuantos, p.totales.map { (m, v) -> junto(Dinero.formatear(v, m)) }) },
            cargando = false,
            titulo = r.viaje.nombre,
            fecha = fecha,
            dia = r.diaDelViaje?.let { d -> r.diasDelViaje?.let { "día $d de $it" } ?: "día $d" },
            totales = r.totales.map { t ->
                TotalEnPantalla(
                    nombre = plural(t.moneda.codigo),
                    codigo = t.moneda.codigo,
                    monto = Dinero.formatear(t.gastadoMinor, t.moneda),
                    previsto = t.previsto?.let { "Para hoy: ${Dinero.formatear(it.limiteMinor, t.moneda)}" },
                    porcentaje = t.previsto?.porcentaje,
                    nivel = t.previsto?.nivel,
                    queda = t.previsto?.takeUnless { r.terminado }?.let { junto(Dinero.formatear(Math.abs(it.restanteMinor), t.moneda)) },
                    pasado = (t.previsto?.restanteMinor ?: 0) < 0,
                    deCuanto = t.previsto?.let { "de ${junto(Dinero.formatear(it.limiteMinor, t.moneda))}" },
                )
            },
            gastos = r.ultimos.map { filaDe(it, monedas.mapValues { m -> m.value.moneda }, zona) },
            sincronizacion = texto,
            enPapelera = r.enPapelera,
            tono = tono,
            alertas = r.alertas.map(::alerta),
            atajos = r.atajos.map { AtajoEnPantalla(it.atajo.id, it.atajo.nombre, junto(Dinero.formatear(it.atajo.montoMinor, it.moneda)), it.categoria?.emoji ?: "📦") },
            antes = r.antes?.let { antesDeSalir(it, it.monedas.associateBy { m -> m.codigo }, zona, r.presupuestos.mapNotNull { (m, p) -> p.promedioDiarioMinor?.takeIf { v -> v > 0 }?.let { v -> junto(Dinero.formatear(v, m)) } }) },
        )
    }

    private fun alerta(a: AlertaDeTope): AlertaEnPantalla {
        val p = a.presupuesto
        val tope = p.topeMinor ?: 0
        fun f(v: Long) = junto(Dinero.formatear(v, a.moneda))
        val nombre = plural(a.moneda.codigo).lowercase()
        // si hay fijos (pagados o no) se dice: si no, "van" parece solo lo ya gastado
        val van = if (p.fijosMinor > 0) "Contando los gastos fijos, van" else "Van"
        return when (a.alerta) {
            Alerta.PASADO -> AlertaEnPantalla("⛔ Se pasaron del tope en $nombre", "$van ${f(p.comprometidoMinor)} de ${f(tope)}: ${f(p.comprometidoMinor - tope)} de más.", true)
            Alerta.CERCA -> if (p.comprometidoMinor == tope) {
                AlertaEnPantalla("⚠ Llegaron al tope en $nombre", "$van ${f(tope)}: no queda nada.", false)
            } else {
                AlertaEnPantalla("⚠ Cerca del tope en $nombre", "$van ${f(p.comprometidoMinor)} de ${f(tope)}. Quedan ${f(tope - p.comprometidoMinor)}.", false)
            }
            Alerta.RITMO -> AlertaEnPantalla("📈 A este ritmo se pasan en $nombre", "Terminarían en ${f(p.ritmoMinor ?: 0)} y el tope es ${f(tope)}.", false)
        }
    }

    private fun junto(monto: String) = monto.replace(' ', '\u00a0')

    private fun antesDeSalir(a: AntesDeSalir, monedas: Map<String, Moneda>, zona: ZoneId, porDia: List<String>): AntesEnPantalla {
        val inicio = LocalDate.parse(a.inicio)
        return AntesEnPantalla(
            faltan = if (a.faltanDias == 1L) "Falta 1 día" else "Faltan ${a.faltanDias} días",
            empieza = "Empieza el ${dias[inicio.dayOfWeek.value - 1]} ${inicio.dayOfMonth} de ${meses[inicio.monthValue - 1]}",
            plan = a.plan.map { (m, p) ->
                val tope = p.topeMinor
                PlanEnPantalla(
                    codigo = m.codigo,
                    renglones = listOfNotNull(
                        p.fijosMinor.takeIf { it > 0 }?.let { RenglonDelPlan("Gastos fijos", Dinero.formatear(it, m)) },
                        p.preparacionMinor.takeIf { it > 0 }?.let { RenglonDelPlan("Preparación", Dinero.formatear(it, m)) },
                        // anotado antes de salir con fecha de un día del viaje: suma al tope y se dice
                        p.variableMinor.takeIf { it > 0 }?.let { RenglonDelPlan("Ya anotado para el viaje", Dinero.formatear(it, m)) },
                    ),
                    // el símbolo no se separa de su número al cortar el renglón
                    comprometido = tope?.let { "Comprometido ${junto(Dinero.formatear(p.comprometidoMinor, m))} de ${junto(Dinero.formatear(it, m))}" }
                        ?: "${plural(m.codigo)} sin tope",
                    porcentaje = p.usoDelTope?.porcentaje,
                    nivel = p.usoDelTope?.nivel,
                )
            },
            porDia = porDia,
            preparacion = a.preparacion.map { g ->
                val dia = LocalDate.parse(g.gasto.diaImputado)
                // acá se mezclan días: va la fecha en lugar de la hora
                filaDe(g, monedas, zona).copy(quien = listOfNotNull(g.autor?.let { "${it.emoji} ${it.apodo}" }, "${dia.dayOfMonth} de ${meses[dia.monthValue - 1]}").joinToString(" · "))
            },
        )
    }

    /** El nombre de un gasto (igual en la fila, el detalle y los avisos): concepto, lugar, categoría salvo "Otro". */
    fun titulo(g: GastoDeHoy): String =
        g.gasto.concepto ?: g.gasto.lugar ?: g.categoria?.takeIf { it.id != CargaDeGastos.OTRO }?.nombre
            ?: g.gasto.nota?.let { if (it.length > 40) it.take(39).trimEnd() + "…" else it } ?: "Gasto sin detalle"

    /** Una fila de gasto (Hoy y la lista): qué fue, dónde y cómo, quién y a qué hora, y el monto. */
    fun filaDe(g: GastoDeHoy, monedas: Map<String, Moneda>, zona: ZoneId): GastoEnPantalla {
        val cuando = Instant.ofEpochMilli(g.gasto.cuandoOcurrio).atZone(zona)
        // la hora solo si es del mismo día al que cuenta (si no, parecería que pasó ese día a esa hora)
        val hora = cuando.takeIf { it.toLocalDate().toString() == g.gasto.diaImputado }?.let { "%02d:%02d".format(it.hour, it.minute) }
        val moneda = monedas[g.gasto.moneda]
        val pago = metodoDePago(g.gasto.metodoPago)
        val titulo = titulo(g)
        return GastoEnPantalla(
            id = g.gasto.id,
            emoji = g.categoria?.emoji ?: "📦",
            fondo = g.categoria?.color ?: "#EEE8D8",
            titulo = titulo,
            // el lugar (lo que identifica) y después cómo se pagó; la fila le da dos renglones para que no se pierda el pago
            detalle = listOfNotNull(g.gasto.lugar, pago).filter { it != titulo }.joinToString(" · ").ifEmpty { null },
            quien = listOfNotNull(g.autor?.let { "${it.emoji} ${it.apodo}" }, hora).joinToString(" · "),
            monto = moneda?.let { Dinero.formatear(g.gasto.montoMinor, it) } ?: "${g.gasto.moneda} ${g.gasto.montoMinor}",
            codigo = g.gasto.moneda,
            pendiente = g.gasto.sinConfirmar,
            rechazado = g.gasto.enCuarentena,
        )
    }

    /** El indicador de arriba: al día, pendientes por subir o sin conexión. */
    fun indicador(sinc: EstadoDeSincronizacion?, pendientes: Int): Pair<String, Tono> = when {
        sinc == EstadoDeSincronizacion.SinConexion -> "Sin conexión" to Tono.MAL
        sinc == EstadoDeSincronizacion.Revocado -> "Ya no estás en el viaje" to Tono.MAL
        sinc == EstadoDeSincronizacion.AppDesactualizada -> "Actualizá la app" to Tono.MAL
        sinc == EstadoDeSincronizacion.Error -> "No se pudo enviar" to Tono.MAL
        pendientes == 1 -> "1 sin enviar" to Tono.PENDIENTE
        pendientes > 1 -> "$pendientes sin enviar" to Tono.PENDIENTE
        else -> "Al día" to Tono.BIEN
    }
}
