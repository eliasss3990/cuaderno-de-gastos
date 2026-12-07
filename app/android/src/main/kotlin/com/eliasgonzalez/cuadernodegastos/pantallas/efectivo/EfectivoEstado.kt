// Lo que muestran las hojas para cargar un movimiento de efectivo.
package com.eliasgonzalez.cuadernodegastos.pantallas.efectivo

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.OpcionDeMoneda

enum class TipoDeHoja { AJUSTAR, CAMBIO, RETIRO }

data class HojaDeMovimiento(
    val tipo: TipoDeHoja,
    val monedas: List<OpcionDeMoneda>,
    /** Ajustar y retiro: la moneda. Cambio: la que se entregó. */
    val monedaA: String,
    val montoA: String = "",
    /** Solo en un cambio: la que se recibió. */
    val monedaB: String = "",
    val montoB: String = "",
    val nota: String = "",
    val enviando: Boolean = false,
    val preguntar: Boolean = false,
    val error: Int? = null,
    /** Corrigiendo un movimiento que ya existe: su id (null: uno nuevo). */
    val editando: String? = null,
    /** Corrigiendo: cómo estaba al abrir (monedas, montos y nota), para saber si cambió algo. */
    val inicial: List<String>? = null,
    /** Corrigiendo: qué movimiento es («Cambio · Entregué R$ 100,00 · recibí ₲ 110.000»), para decirlo al confirmar el borrado. */
    val resumen: String = "",
    /** El día del movimiento (AAAA-MM-DD, en la zona del viaje) y el de hoy, que es el último que se puede elegir. */
    val dia: String = "",
    val hoy: String = "",
    /** Corrigiendo: el día con que se abrió (null: uno nuevo), para mandar el cambio de día solo si de verdad cambió. */
    val diaInicial: String? = null,
) {
    private val actual: List<String> get() = listOf(monedaA, montoA, monedaB, montoB, nota.trim(), dia)

    /** Hay algo que se perdería al cerrar (corrigiendo: algo distinto de como estaba). */
    val hayCambios: Boolean get() = if (inicial != null) actual != inicial else montoA.isNotEmpty() || montoB.isNotEmpty() || nota.isNotBlank()
}
