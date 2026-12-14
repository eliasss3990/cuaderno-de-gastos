// Arma los textos del Resumen a partir de sus cuentas.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import com.eliasgonzalez.cuadernodegastos.dominio.base.prefijo
import java.time.ZoneId
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LugarVisitado
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.FijosDeMoneda
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ContraLimite
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.DetalleDeMoneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TopeDeMoneda
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Formatos
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import java.time.LocalDate

object ArmadoDeResumen {
    private val dias = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    private val diasLargos = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

    fun armarLugares(lugares: List<LugarVisitado>, monedas: Map<String, Moneda>, zona: ZoneId): List<LugarEnPantalla> = lugares.map { l ->
        fun monto(codigo: String, v: Long) = monedas[codigo]?.takeIf { v <= Dinero.MAX_MONTO_MINOR }?.let { Dinero.formatear(v, it) } ?: "$codigo $v"
        LugarEnPantalla(
            clave = l.clave,
            nombre = l.nombre,
            cuantos = if (l.visitas == 1) "1 gasto" else "${l.visitas} gastos",
            montos = l.totales.map { (codigo, v) -> monto(codigo, v) },
            enElMapa = l.coordenadas?.let { "${it.lat},${it.lon}" } ?: l.nombre,
            gastos = l.gastos.map { g ->
                val fila = ArmadoDeHoy.filaDe(g, monedas, zona)
                // acá el lugar ya está arriba: la fila dice qué fue, y en qué día
                val titulo = ArmadoDeHoy.titulo(g.copy(gasto = g.gasto.copy(lugar = null)))
                fila.copy(titulo = titulo, detalle = ArmadoDeHoy.metodoDePago(g.gasto.metodoPago), quien = listOf(Formatos.diaYMes(g.gasto.diaImputado), fila.quien).filter { it.isNotEmpty() }.joinToString(" · "))
            },
        )
    }

    fun armar(r: ResumenDelViaje): ResumenEstado {
        val monedas = r.topes.map { it.moneda }
        return ResumenEstado(
            cargando = false,
            topes = r.topes.map { t -> tope(t, r.fijos.firstOrNull { it.moneda.codigo == t.moneda.codigo }, r.terminado) },
            detalles = r.detalles.map { detalle(it, r) },
            pagos = r.porPago.map { p ->
                PagoEnPantalla(
                    p.metodo?.let(ArmadoDeHoy::metodoDePago) ?: "No se anotó cómo",
                    monedas.mapNotNull { m -> p.montos[m.codigo]?.let { m.codigo to Dinero.formatear(it, m) } },
                )
            },
            fijos = r.fijos.map { f ->
                val pendiente = f.totalMinor - f.pagadoMinor
                FijoEnPantalla(
                    ArmadoDeHoy.plural(f.moneda.codigo), Dinero.formatear(f.totalMinor, f.moneda), Dinero.formatear(f.pagadoMinor, f.moneda),
                    pendiente.takeIf { it > 0 }?.let { Dinero.formatear(it, f.moneda) },
                )
            },
            monedaInicial = r.monedaReciente ?: monedas.firstOrNull()?.codigo,
        )
    }

    private fun tope(t: TopeDeMoneda, fijos: FijosDeMoneda?, terminado: Boolean): TopeEnPantalla {
        val c = t.cuentas
        val uso = c.usoDelTope?.takeIf { it.limiteMinor > 0 }
        fun f(v: Long) = Dinero.formatear(v, t.moneda)
        val partes = listOf("Gastos fijos" to c.fijosMinor, "Antes del viaje" to c.preparacionMinor, "Durante el viaje" to c.variableMinor).filter { it.second != 0L }
        return TopeEnPantalla(
            codigo = t.moneda.codigo,
            plural = ArmadoDeHoy.plural(t.moneda.codigo),
            total = f(c.comprometidoMinor),
            vacia = uso == null && c.comprometidoMinor == 0L,
            tope = uso?.let { "de ${f(it.limiteMinor)}" },
            porcentaje = uso?.porcentaje,
            nivel = uso?.nivel,
            resto = uso?.let { if (it.restanteMinor < 0) "⛔ Se pasaron por ${f(-it.restanteMinor)}" else "Quedan ${f(it.restanteMinor)}" },
            partes = if (partes.size == 1 && c.variableMinor != 0L) emptyList() else partes.map { Parte(it.first, f(it.second)) },
            faltaPagar = fijos?.let { it.totalMinor - it.pagadoMinor }?.takeIf { it > 0 }?.let { "Incluye ${f(it)} de gastos fijos que faltan pagar" },
            // un ritmo que no entra en un monto (una carga disparatada) se omite en vez de romper la pantalla
            ritmo = c.ritmoMinor?.takeIf { uso != null && !terminado && it in 0..Dinero.MAX_MONTO_MINOR }
                ?.let { "Si siguen así, terminan en ${f(it)} (${if (it > uso!!.limiteMinor) "más que el tope" else "dentro del tope"})" },
        )
    }

    private fun detalle(d: DetalleDeMoneda, r: ResumenDelViaje): DetalleEnPantalla {
        val m = d.moneda
        fun f(v: Long) = Dinero.formatear(v, m)
        val total = d.porCategoria.sumOf { it.montoMinor }
        fun fila(emoji: String, nombre: String, v: Long): FilaConBarra {
            val parte = if (total <= 0) 0.0 else v.toDouble() / total
            val entero = (parte * 100).toInt()
            return FilaConBarra(emoji, nombre, f(v), parte.toFloat(), if (entero == 0 && v > 0) "menos de 1 %" else "$entero %")
        }
        val maximo = maxOf(d.dias.maxOfOrNull { it.montoMinor } ?: 0, 1)
        val previsto = d.previstoMinor
        val plural = ArmadoDeHoy.plural(m.codigo)
        val inicio = r.viaje.fechaInicio
        return DetalleEnPantalla(
            codigo = m.codigo,
            nombre = "${m.prefijo} $plural",
            plural = plural,
            categorias = d.porCategoria.map { fila(it.categoria?.emoji ?: "📦", it.categoria?.nombre ?: "Sin categoría", it.montoMinor) },
            integrantes = d.porIntegrante.map { fila(it.integrante?.emoji ?: "👤", it.integrante?.apodo ?: "No se sabe", it.montoMinor) },
            dias = d.dias.asReversed().map { dia ->
                val fecha = LocalDate.parse(dia.dia)
                val contra = previsto?.let { ContraLimite(dia.montoMinor, it) }
                FilaDeDia(
                    rotulo = if (dia.dia == r.hoy) "Hoy" else "${dias[fecha.dayOfWeek.value - 1]} ${Formatos.diaYMes(dia.dia)}",
                    monto = f(dia.montoMinor),
                    parte = (dia.montoMinor.toDouble() / maximo).toFloat(),
                    nivel = contra?.nivel ?: Nivel.BIEN,
                    porcentaje = contra?.porcentaje ?: 0,
                    contra = contra?.let {
                        when (it.nivel) {
                            Nivel.SUPERADO -> "⛔ Se pasaron por ${f(-it.restanteMinor)}"
                            Nivel.CERCA -> "${it.porcentaje} % de lo previsto"
                            Nivel.BIEN -> "Dentro de lo previsto"
                        }
                    },
                )
            },
            diaMasCaro = d.diaMasCaro?.let { "Día más caro: ${diasLargos[LocalDate.parse(it.dia).dayOfWeek.value - 1]} ${Formatos.fechaLarga(it.dia)}, ${f(it.montoMinor)}" },
            promedio = d.promedioMinor?.takeIf { d.diaMasCaro != null }?.let { "En promedio, ${f(it)} por día" },
            previsto = previsto?.let(::f),
            dentro = previsto?.let { p -> d.dias.takeIf { it.isNotEmpty() }?.let { s -> "Días dentro de lo previsto: ${s.count { it.montoMinor <= p }} de ${s.size}" } },
            incluyeHoy = d.dias.any { it.dia == r.hoy },
            vacio = when {
                total != 0L -> null
                inicio != null && r.hoy < inicio -> "El viaje empieza el ${Formatos.fechaLarga(inicio)}." +
                    if (r.topes.any { it.cuentas.preparacionMinor > 0 }) " Lo gastado antes está sumado en Presupuesto." else ""
                else -> "Todavía no hay gastos en ${plural.lowercase()} durante el viaje." + previsto?.takeIf { !r.terminado }?.let { " Para gastar por día: ${f(it)}." }.orEmpty()
            },
        )
    }
}
