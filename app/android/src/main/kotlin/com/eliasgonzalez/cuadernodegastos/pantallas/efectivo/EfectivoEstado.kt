// Lo que muestran las hojas para cargar un movimiento de efectivo.
package com.eliasgonzalez.cuadernodegastos.pantallas.efectivo

enum class TipoDeHoja { AJUSTAR, CAMBIO, RETIRO }

/** Una moneda que se puede elegir: «PYG» con su nombre y símbolo ("₲ Guaraní"). */
data class OpcionDeMoneda(val codigo: String, val texto: String)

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
) {
    /** Hay algo escrito que se perdería al cerrar. */
    val hayCambios: Boolean get() = montoA.isNotEmpty() || montoB.isNotEmpty() || nota.isNotBlank()
}
