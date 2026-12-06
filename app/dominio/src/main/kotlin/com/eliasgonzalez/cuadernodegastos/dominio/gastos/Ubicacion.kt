// Qué lectura de ubicación se guarda en un gasto: la más precisa de las que sirven. Una lectura sirve si no es peor que
// 100 m y se tomó entre un minuto antes de confirmar y el fin de la espera (fuera de eso la persona puede estar en otro lado).
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

/** Una posición tomada por el celular. */
data class LecturaDeUbicacion(val lat: Double, val lon: Double, val precisionM: Double, val tomadaEn: Long)

object ReglasDeUbicacion {
    const val PEOR_PRECISION_M = 100.0

    /** Con esta precisión se registra en el acto: ya no vale la pena esperar otra. */
    const val SUFICIENTE_M = 10.0
    const val VIGENCIA_MS = 60_000L

    /** Lo máximo que se espera una lectura mejor, contado desde que se confirma el gasto. */
    const val ESPERA_MS = 30_000L

    fun suficiente(l: LecturaDeUbicacion?) = l != null && l.precisionM <= SUFICIENTE_M

    fun sirve(l: LecturaDeUbicacion, confirmadoEn: Long): Boolean =
        l.precisionM >= 0 && l.precisionM <= PEOR_PRECISION_M && l.tomadaEn >= confirmadoEn - VIGENCIA_MS && l.tomadaEn <= confirmadoEn + ESPERA_MS && kotlin.math.abs(l.lat) <= 90 && kotlin.math.abs(l.lon) <= 180

    /** La más precisa de las que sirven (a igual precisión, la más nueva); null si ninguna. */
    fun mejor(lecturas: List<LecturaDeUbicacion>, confirmadoEn: Long): LecturaDeUbicacion? =
        lecturas.filter { sirve(it, confirmadoEn) }.minWithOrNull(compareBy<LecturaDeUbicacion> { it.precisionM }.thenByDescending { it.tomadaEn })
}
