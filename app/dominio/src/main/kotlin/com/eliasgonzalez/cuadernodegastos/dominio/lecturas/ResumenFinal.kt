// El resumen final de un viaje: lo que se cuenta en las cuatro láminas, ya calculado por moneda.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda

/** Lo de una moneda. Los totales cuentan fijos y preparación; lo de los días y el promedio no (las estadísticas por día nunca los incluyen). */
data class MonedaFinal(
    val moneda: Moneda,
    /** Todo lo gastado en esta moneda: lo del viaje, los fijos y la preparación. */
    val totalMinor: Long,
    val topeMinor: Long?,
    /** Lo gastado contra el tope, si lo hay. */
    val usoDelTope: ContraLimite?,
    /** El gasto individual más grande (el más reciente si empatan). */
    val gastoMasGrande: GastoDeHoy?,
    /** La categoría que más pesó. */
    val categoriaTop: MontoPorCategoria?,
    /** Día más caro y más barato entre los días con gastos (null sin ninguno; el más barato, null si hubo un solo día con gastos). */
    val diaMasCaro: DiaDelResumen?,
    val diaMasBarato: DiaDelResumen?,
    /** Promedio por día del viaje, hacia abajo. */
    val promedioMinor: Long?,
    /** Lo que se había previsto gastar por día (con tope y fechas), si se puede. */
    val previstoMinor: Long?,
)

data class ResumenFinalDelViaje(
    val viaje: Viaje,
    /** Cuántos gastos se anotaron (sin la papelera). */
    val gastos: Int,
    /** Los días del viaje. */
    val dias: Int,
    val integrantes: List<Integrante>,
    /** Solo las monedas en las que se gastó algo. */
    val monedas: List<MonedaFinal>,
)

object ResumenFinal {
    /** Null si el viaje todavía no está o no se anotó ningún gasto (no hay nada que resumir). */
    fun armar(lector: LectorDelViaje, ahoraMs: Long): ResumenFinalDelViaje? {
        val r = Resumen.armar(lector, ahoraMs) ?: return null
        val vivos = ListaDeGastos.vivos(lector).orEmpty()
        if (vivos.isEmpty()) return null
        val monedas = r.topes.mapNotNull { t ->
            val codigo = t.moneda.codigo
            val d = r.detalles.firstOrNull { it.moneda.codigo == codigo }
            val suyos = vivos.filter { it.gasto.moneda == codigo }
            if (suyos.isEmpty() && t.cuentas.comprometidoMinor == 0L) return@mapNotNull null
            val conGasto = d?.dias.orEmpty().filter { it.montoMinor > 0 }
            MonedaFinal(
                moneda = t.moneda,
                totalMinor = t.cuentas.comprometidoMinor,
                topeMinor = t.cuentas.topeMinor,
                usoDelTope = t.cuentas.usoDelTope,
                gastoMasGrande = suyos.maxWithOrNull(compareBy<GastoDeHoy> { it.gasto.montoMinor }.thenBy { it.gasto.cuandoOcurrio }),
                categoriaTop = d?.porCategoria?.firstOrNull(),
                diaMasCaro = d?.diaMasCaro,
                // el más barato entre los días con gasto (un día en cero no cuenta como «barato»: no se gastó nada); el más reciente si empatan
                diaMasBarato = conGasto.minWithOrNull(compareBy<DiaDelResumen> { it.montoMinor }.thenByDescending { it.dia }).takeIf { conGasto.size > 1 },
                // una moneda con solo fijos o preparación no tiene gasto por día que promediar
                promedioMinor = d?.promedioMinor.takeIf { conGasto.isNotEmpty() },
                previstoMinor = d?.previstoMinor,
            )
        }
        if (monedas.isEmpty()) return null
        return ResumenFinalDelViaje(
            viaje = r.viaje, gastos = vivos.size, dias = r.detalles.firstOrNull()?.dias?.size ?: 0,
            integrantes = lector.integrantesALaVista(), monedas = monedas,
        )
    }
}
