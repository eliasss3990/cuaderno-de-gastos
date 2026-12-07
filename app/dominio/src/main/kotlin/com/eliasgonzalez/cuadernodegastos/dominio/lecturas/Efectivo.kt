// El efectivo disponible por moneda: la base (último ajuste a mano o efectivo inicial del plan) y lo que pasó desde entonces.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje

enum class TipoDeMovimiento { CAMBIO, RETIRO, AJUSTE }

/** Un movimiento de efectivo: lo que lleva depende del tipo (cambio: sale y entra; retiro: entra; ajuste: «ahora tengo»). */
data class MovimientoDeEfectivo(
    val id: String,
    val tipo: TipoDeMovimiento,
    /** Cuándo pasó (ms epoch UTC). */
    val cuando: Long,
    val nota: String?,
    val monedaSale: String?,
    val montoSaleMinor: Long?,
    val monedaEntra: String?,
    val montoEntraMinor: Long?,
    val monedaAjuste: String?,
    val saldoAjusteMinor: Long?,
)

/** De dónde sale la base del saldo. */
enum class BaseDelEfectivo { AJUSTE_A_MANO, EFECTIVO_INICIAL, NINGUNA }

data class SaldoDeEfectivo(
    val moneda: String,
    val saldoMinor: Long,
    val base: BaseDelEfectivo,
    val baseMinor: Long,
    /** El momento de la base (ms), o null sin base. */
    val baseEn: Long?,
    /** Cambios y retiros que entraron desde la base. */
    val recibidoMinor: Long,
    /** Lo que se entregó en cambios desde la base. */
    val entregadoMinor: Long,
    /** Gastos y gastos fijos pagados con Efectivo desde la base. */
    val gastadoMinor: Long,
)

object Efectivo {
    /** Una tarjeta por moneda habilitada del viaje, en el orden del plan. */
    fun saldos(
        viaje: Viaje,
        monedas: List<MonedaDelPlan>,
        gastos: List<Gasto>,
        fijos: List<GastoFijo>,
        movimientos: List<MovimientoDeEfectivo>,
    ): List<SaldoDeEfectivo> = monedas.filter { it.habilitada }.map { saldoDe(viaje, it, gastos, fijos, movimientos) }

    private fun saldoDe(viaje: Viaje, m: MonedaDelPlan, gastos: List<Gasto>, fijos: List<GastoFijo>, movimientos: List<MovimientoDeEfectivo>): SaldoDeEfectivo {
        val codigo = m.moneda.codigo
        // la base: el último ajuste a mano de esta moneda o, si no hay, el efectivo inicial fechado al inicio del viaje
        val ajuste = movimientos.filter { it.tipo == TipoDeMovimiento.AJUSTE && it.monedaAjuste == codigo && it.saldoAjusteMinor != null }.maxWithOrNull(compareBy({ it.cuando }, { it.id }))
        val inicial = m.efectivoInicialMinor?.let { minor ->
            val en = viaje.fechaInicio?.let { EstadoDelViaje.inicioDelDia(it, viaje.zonaHoraria) } ?: m.efectivoInicialEn
            en?.let { minor to it }
        }
        val (base, baseMinor, baseEn) = when {
            ajuste != null -> Triple(BaseDelEfectivo.AJUSTE_A_MANO, ajuste.saldoAjusteMinor!!, ajuste.cuando)
            inicial != null -> Triple(BaseDelEfectivo.EFECTIVO_INICIAL, inicial.first, inicial.second)
            else -> Triple(BaseDelEfectivo.NINGUNA, 0L, null)
        }
        // solo cuenta lo ocurrido DESPUÉS de la base (estricto: un gasto del mismo instante del ajuste ya está en el «ahora tengo»); sin base, todo
        fun despues(ms: Long) = baseEn == null || ms > baseEn
        val recibido = movimientos.filter { it.tipo != TipoDeMovimiento.AJUSTE && it.monedaEntra == codigo && despues(it.cuando) }.sumOf { it.montoEntraMinor ?: 0L }
        val entregado = movimientos.filter { it.tipo == TipoDeMovimiento.CAMBIO && it.monedaSale == codigo && despues(it.cuando) }.sumOf { it.montoSaleMinor ?: 0L }
        val gastado = gastos.filter { !it.eliminado && it.metodoPago == "EFECTIVO" && it.moneda == codigo && despues(it.cuandoOcurrio) }.sumOf { it.montoMinor } +
            fijos.filter { it.metodoPago == "EFECTIVO" && it.moneda == codigo && it.pagadoEn != null && despues(it.pagadoEn) }.sumOf { it.totalMinor }
        return SaldoDeEfectivo(codigo, baseMinor + recibido - entregado - gastado, base, baseMinor, baseEn, recibido, entregado, gastado)
    }
}
