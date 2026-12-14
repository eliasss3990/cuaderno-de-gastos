// Lo que muestra la pantalla Hoy, ya calculado: el día del viaje, lo gastado hoy por moneda contra lo previsto y los
// últimos gastos de hoy de toda la familia, con su categoría y quién los cargó.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import java.time.LocalDate
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDeEstado
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda

data class TotalDeHoy(
    val moneda: Moneda,
    val gastadoMinor: Long,
    /** Contra el promedio diario sugerido; null si no hay (sin tope o sin fechas): la barra no aparece. */
    val previsto: ContraLimite?,
    val gastadoAyerMinor: Long = 0,
)

/** El efectivo que queda en una moneda. */
data class EfectivoDeHoy(val moneda: Moneda, val saldoMinor: Long)

/** Lo que falta pagar de gastos fijos: cuántos son y cuánto suman por moneda. */
data class PorPagar(val cuantos: Int, val totales: List<Pair<Moneda, Long>>)

/** Un atajo con su moneda y su categoría (para mostrar su monto y su ícono). */
data class AtajoDeHoy(val atajo: Atajo, val moneda: Moneda, val categoria: Categoria?)

data class GastoDeHoy(val gasto: Gasto, val categoria: Categoria?, val autor: Integrante?)

data class ResumenDeHoy(
    val viaje: Viaje,
    /** El día de hoy en la zona del viaje (AAAA-MM-DD). */
    val hoy: String,
    /**
     * El número de día del viaje (1 el día de inicio) y cuántos tiene; null antes del inicio, sin inicio, o pasado el fin
     * (salvo que alguien lo haya abierto a mano: entonces se sigue contando).
     */
    val diaDelViaje: Long?,
    val diasDelViaje: Long?,
    /** Una por cada moneda habilitada, en orden de código. */
    val totales: List<TotalDeHoy>,
    /** Los de hoy, del más reciente al más viejo. */
    val ultimos: List<GastoDeHoy>,
    /** Cuántos gastos hay en la papelera (de cualquier día). */
    val enPapelera: Int = 0,
    /** Solo mientras falta para la fecha de salida (y nadie lo empezó ni lo cerró). */
    val antes: AntesDeSalir? = null,
    /** A lo sumo una por moneda con tope; ninguna antes de salir ni con el viaje cerrado. */
    val alertas: List<AlertaDeTope> = emptyList(),
    /** Los atajos del viaje (los de una moneda que el viaje ya no ofrece —quitada o deshabilitada— no se muestran). */
    val atajos: List<AtajoDeHoy> = emptyList(),
    /** La categoría con más gastos hoy (a igualdad, la del más reciente). */
    val categoriaPrincipal: Categoria? = null,
    /** El tope y lo comprometido de cada moneda habilitada. */
    val presupuestos: List<PlanDeMoneda> = emptyList(),
    /** Solo las monedas de las que se sabe algo: efectivo inicial, un ajuste o movimientos. */
    val efectivo: List<EfectivoDeHoy> = emptyList(),
    /** El viaje está cerrado o ya pasó su fin: no hay «lo que queda» ni proyección. */
    val terminado: Boolean = false,
    /** Null si no hay gastos fijos pendientes. */
    val porPagar: PorPagar? = null,
)

/** Lo que hay que mirar del tope de una moneda, de lo más grave a lo menos. */
enum class Alerta { PASADO, CERCA, RITMO }

data class AlertaDeTope(val moneda: Moneda, val alerta: Alerta, val presupuesto: PresupuestoDeMoneda)

data class PlanDeMoneda(val moneda: Moneda, val presupuesto: PresupuestoDeMoneda)

data class AntesDeSalir(
    val inicio: String,
    val faltanDias: Long,
    /** Las monedas con algo que contar: fijos, preparación o tope. */
    val plan: List<PlanDeMoneda>,
    /** Los gastos de preparación más recientes. */
    val preparacion: List<GastoDeHoy>,
    /** Todas las del viaje: un gasto puede estar en una que ya no se ofrece. */
    val monedas: List<Moneda> = emptyList(),
)

private const val DE_PREPARACION = 10

object Hoy {
    private fun alertaDe(p: PresupuestoDeMoneda): Alerta? {
        val uso = p.usoDelTope?.takeIf { it.limiteMinor > 0 } ?: return null
        return when {
            uso.nivel == Nivel.SUPERADO -> Alerta.PASADO
            uso.nivel == Nivel.CERCA -> Alerta.CERCA
            // un ritmo disparatado (no entra en un monto) no se muestra
            p.ritmoMinor?.let { it > uso.limiteMinor && it <= Dinero.MAX_MONTO_MINOR } == true -> Alerta.RITMO
            else -> null
        }
    }

    /** Null si el viaje todavía no está (el celular no bajó su alta). */
    fun resumen(lector: LectorDelViaje, ahoraMs: Long): ResumenDeHoy? {
        val viaje = lector.viaje() ?: return null
        val hoy = EstadoDelViaje.diaEn(ahoraMs, viaje.zonaHoraria)
        val gastos = lector.gastos()
        val fijos = lector.gastosFijos()
        val deHoy = gastos.filter { !it.eliminado && it.diaImputado == hoy }
        // antes del inicio lo de hoy es preparación: no se compara con el promedio diario
        val antesDelInicio = viaje.fechaInicio != null && hoy < viaje.fechaInicio
        val ayer = LocalDate.parse(hoy).minusDays(1).toString()
        val totales = lector.monedas().filter { it.habilitada }.map { m ->
            val p = Presupuesto.calcular(viaje, m, gastos, fijos, hoy)
            val gastado = deHoy.filter { it.moneda == m.moneda.codigo }.sumOf { it.montoMinor }
            val previsto = if (antesDelInicio) null else p.promedioDiarioMinor?.takeIf { it > 0 }?.let { ContraLimite(gastado, it) }
            val deAyer = gastos.filter { !it.eliminado && it.diaImputado == ayer && it.moneda == m.moneda.codigo }.sumOf { it.montoMinor }
            TotalDeHoy(m.moneda, gastado, previsto, deAyer)
        }
        val dias = Presupuesto.diasDelViaje(viaje)
        val abiertoAMano = viaje.estadoManual == EstadoViaje.EN_CURSO
        val dia = viaje.fechaInicio?.let { EstadoDelViaje.diasContandoAmbos(it, hoy) }?.takeIf { it >= 1 && (dias == null || it <= dias || abiertoAMano) }
        val categorias = lector.categorias().associateBy { it.id }
        val integrantes = lector.integrantes().associateBy { it.id }
        fun conQuien(g: Gasto) = GastoDeHoy(g, categorias[g.categoriaId], g.autor?.let(integrantes::get))
        val salida = viaje.fechaInicio?.takeIf { hoy < it && EstadoDelViaje.estado(CambioDeEstado.plan(viaje), ahoraMs) == EstadoViaje.PLANIFICADO }
        val antes = salida?.let { inicio ->
            AntesDeSalir(
                inicio = inicio,
                faltanDias = EstadoDelViaje.diasContandoAmbos(hoy, inicio) - 1,
                // también la deshabilitada que tenga algo cargado
                plan = lector.monedas()
                    .map { PlanDeMoneda(it.moneda, Presupuesto.calcular(viaje, it, gastos, fijos, hoy)) }
                    .filter { p -> p.presupuesto.comprometidoMinor > 0 || (p.presupuesto.topeMinor != null && lector.monedas().any { it.moneda == p.moneda && it.habilitada }) },
                // por el día que se muestra; dentro del día, el orden del lector (lo más reciente primero)
                preparacion = gastos.filter { !it.eliminado && it.diaImputado < inicio }.sortedByDescending { it.diaImputado }.take(DE_PREPARACION).map(::conQuien),
                monedas = lector.monedas().map { it.moneda },
            )
        }
        val cerrado = EstadoDelViaje.estado(CambioDeEstado.plan(viaje), ahoraMs) == EstadoViaje.CERRADO
        val alertas = if (antes != null || cerrado) emptyList() else lector.monedas().filter { it.habilitada }.mapNotNull { m ->
            val p = Presupuesto.calcular(viaje, m, gastos, fijos, hoy)
            alertaDe(p)?.let { AlertaDeTope(m.moneda, it, p) }
        }
        val delPlan = lector.monedas().filter { it.habilitada }
        val efectivo = Efectivo.saldos(viaje, lector.monedas(), gastos, fijos, lector.movimientosDeEfectivo())
            // sin efectivo cargado un saldo negativo no dice nada: se explica en Plata
            .filter { it.base != BaseDelEfectivo.NINGUNA || it.saldoMinor > 0 }
            .map { s -> EfectivoDeHoy(delPlan.first { it.moneda.codigo == s.moneda }.moneda, s.saldoMinor) }
        val pendientes = fijos.filter { it.pagadoEn == null }
        val porPagar = pendientes.takeIf { it.isNotEmpty() }?.let { lista ->
            PorPagar(lista.size, lector.monedas().mapNotNull { m -> lista.filter { it.moneda == m.moneda.codigo }.takeIf { it.isNotEmpty() }?.let { l -> m.moneda to l.sumOf { it.totalMinor } } })
        }
        val fin = viaje.fechaFin
        return ResumenDeHoy(
            terminado = cerrado || (fin != null && hoy > fin && !abiertoAMano),
            categoriaPrincipal = deHoy.groupBy { it.categoriaId }.maxByOrNull { it.value.size }?.key?.let(categorias::get),
            presupuestos = delPlan.map { PlanDeMoneda(it.moneda, Presupuesto.calcular(viaje, it, gastos, fijos, hoy)) },
            efectivo = efectivo,
            porPagar = porPagar,
            viaje = viaje,
            alertas = alertas,
            atajos = lector.atajos().mapNotNull { a -> lector.monedas().firstOrNull { it.habilitada && it.moneda.codigo == a.moneda }?.let { m -> AtajoDeHoy(a, m.moneda, categorias[a.categoriaId]) } },
            antes = antes,
            hoy = hoy,
            diaDelViaje = dia,
            diasDelViaje = dias,
            totales = totales,
            // el lector ya los da del más reciente al más viejo
            ultimos = deHoy.map(::conQuien),
            enPapelera = gastos.count { it.eliminado },
        )
    }
}
