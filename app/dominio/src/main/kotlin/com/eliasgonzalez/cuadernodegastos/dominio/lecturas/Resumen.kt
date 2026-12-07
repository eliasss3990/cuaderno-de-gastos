// Las cuentas de la pantalla Resumen. El uso del tope suma fijos, preparación y día a día; todo lo demás (categoría,
// integrante, forma de pago y día) mira solo el día a día: los gastos desde el inicio, sin fijos. Sin la papelera.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import java.time.LocalDate

data class TopeDeMoneda(val moneda: Moneda, val cuentas: PresupuestoDeMoneda)

data class MontoPorCategoria(val categoria: Categoria?, val montoMinor: Long)

data class MontoPorIntegrante(val integrante: Integrante?, val montoMinor: Long)

data class DiaDelResumen(val dia: String, val montoMinor: Long)

data class DetalleDeMoneda(
    val moneda: Moneda,
    /** De mayor a menor. */
    val porCategoria: List<MontoPorCategoria>,
    val porIntegrante: List<MontoPorIntegrante>,
    /** Todos los días del viaje hasta hoy (con los de monto cero), en orden. */
    val dias: List<DiaDelResumen>,
    /** El de mayor gasto (el primero si empatan); null si no se gastó nada. */
    val diaMasCaro: DiaDelResumen?,
    /** Lo gastado en esos días ÷ cuántos son, hacia abajo; null sin días. */
    val promedioMinor: Long?,
    /** El previsto por día, si hay tope y fechas y todavía queda algo para repartir. */
    val previstoMinor: Long?,
)

/** Cuánto se pagó con una forma de pago (null: sin indicar) en cada moneda. */
data class MontosPorPago(val metodo: String?, val montos: Map<String, Long>)

data class FijosDeMoneda(val moneda: Moneda, val totalMinor: Long, val pagadoMinor: Long)

data class ResumenDelViaje(
    val viaje: Viaje,
    val hoy: String,
    /** Las monedas habilitadas y las que tengan algo cargado, por código. */
    val topes: List<TopeDeMoneda>,
    val detalles: List<DetalleDeMoneda>,
    val porPago: List<MontosPorPago>,
    val fijos: List<FijosDeMoneda>,
    /** La moneda del último gasto del día a día: la que conviene mostrar primero. */
    val monedaReciente: String?,
    /** Pasó la fecha de fin, o lo cerraron a mano: ya no hay ritmo que proyectar. */
    val terminado: Boolean = false,
)

object Resumen {
    private val ordenDePago = listOf("EFECTIVO", "CREDITO", "DEBITO", "PIX", "TRANSFERENCIA", "OTRO")

    /** Null si el viaje todavía no está (el celular no bajó su alta). */
    fun armar(lector: LectorDelViaje, ahoraMs: Long): ResumenDelViaje? {
        val viaje = lector.viaje() ?: return null
        val hoy = EstadoDelViaje.diaEn(ahoraMs, viaje.zonaHoraria)
        val gastos = lector.gastos().filter { !it.eliminado }
        val fijos = lector.gastosFijos()
        val inicio = viaje.fechaInicio
        val diario = gastos.filter { inicio == null || it.diaImputado >= inicio }
        val conAlgo = gastos.map { it.moneda }.toSet() + fijos.map { it.moneda }
        val monedas = lector.monedas().filter { it.habilitada || it.moneda.codigo in conAlgo }
        val categorias = lector.categorias().associateBy { it.id }
        val integrantes = lector.integrantes().associateBy { it.id }
        // un viaje cerrado a mano deja de sumar días el día que se cerró (si no, el promedio y «N días» cambiarían solos)
        val cierre = lector.cerradoAManoDesde()?.takeIf { viaje.estadoManual == EstadoViaje.CERRADO }?.let { EstadoDelViaje.diaEn(it, viaje.zonaHoraria) }
        val dias = dias(viaje, hoy, diario.map { it.diaImputado }, cierre)

        val detalles = monedas.map { m ->
            val suyos = diario.filter { it.moneda == m.moneda.codigo }
            val porDia = suyos.groupBy { it.diaImputado }.mapValues { (_, g) -> g.sumOf { it.montoMinor } }
            val serie = dias.map { DiaDelResumen(it, porDia[it] ?: 0) }
            DetalleDeMoneda(
                moneda = m.moneda,
                porCategoria = suyos.groupBy { it.categoriaId }
                    .map { (id, g) -> MontoPorCategoria(categorias[id], g.sumOf { it.montoMinor }) }
                    .sortedWith(compareByDescending<MontoPorCategoria> { it.montoMinor }.thenBy { it.categoria?.nombre.orEmpty() }),
                porIntegrante = suyos.groupBy { it.autor }
                    .map { (id, g) -> MontoPorIntegrante(id?.let(integrantes::get), g.sumOf { it.montoMinor }) }
                    .sortedWith(compareByDescending<MontoPorIntegrante> { it.montoMinor }.thenBy { it.integrante?.apodo.orEmpty() }),
                dias = serie,
                diaMasCaro = serie.filter { it.montoMinor > 0 }.maxByOrNull { it.montoMinor },
                // sobre los días de la serie: un gasto fechado más adelante no entra en el promedio de lo vivido
                promedioMinor = if (serie.isEmpty()) null else serie.sumOf { it.montoMinor } / serie.size,
                previstoMinor = Presupuesto.calcular(viaje, m, gastos, fijos, hoy).promedioDiarioMinor?.takeIf { it > 0 },
            )
        }

        val porPago = diario.groupBy { it.metodoPago }
            .map { (metodo, g) -> MontosPorPago(metodo, g.groupBy { it.moneda }.mapValues { (_, x) -> x.sumOf { it.montoMinor } }) }
            .sortedBy { p -> p.metodo?.let { ordenDePago.indexOf(it).takeIf { i -> i >= 0 } ?: ordenDePago.size } ?: (ordenDePago.size + 1) }

        return ResumenDelViaje(
            viaje = viaje,
            hoy = hoy,
            topes = monedas.map { TopeDeMoneda(it.moneda, Presupuesto.calcular(viaje, it, gastos, fijos, hoy)) },
            detalles = detalles,
            porPago = porPago,
            fijos = monedas.mapNotNull { m ->
                val suyos = fijos.filter { it.moneda == m.moneda.codigo }
                if (suyos.isEmpty()) null else FijosDeMoneda(m.moneda, suyos.sumOf { it.totalMinor }, suyos.filter { it.pagadoEn != null }.sumOf { it.totalMinor })
            },
            // el lector los da del más reciente al más viejo
            monedaReciente = diario.firstOrNull()?.moneda,
            terminado = viaje.estadoManual == EstadoViaje.CERRADO || (viaje.fechaFin != null && hoy > viaje.fechaFin && viaje.estadoManual != EstadoViaje.EN_CURSO),
        )
    }

    // desde el inicio (sin inicio, desde el primer gasto) hasta hoy sin pasar el fin (un gasto fechado después cuenta como
    // gastado pero no suma días); con un tope por si una fecha mal puesta pide años de días
    private fun dias(v: Viaje, hoy: String, conGasto: List<String>, cierre: String?): List<String> {
        val desde = v.fechaInicio ?: conGasto.filter { it <= hoy }.minOrNull() ?: return emptyList()
        val fin = v.fechaFin?.takeIf { v.estadoManual != EstadoViaje.EN_CURSO }
        val hasta = listOfNotNull(if (fin != null && hoy > fin) fin else hoy, cierre).min()
        if (desde > hasta) return emptyList()
        val ultimo = LocalDate.parse(hasta)
        val primero = maxOf(LocalDate.parse(desde), ultimo.minusDays(MAXIMO_DE_DIAS - 1))
        return generateSequence(primero) { it.plusDays(1) }.takeWhile { !it.isAfter(ultimo) }.map { it.toString() }.toList()
    }

    private const val MAXIMO_DE_DIAS = 400L
}
