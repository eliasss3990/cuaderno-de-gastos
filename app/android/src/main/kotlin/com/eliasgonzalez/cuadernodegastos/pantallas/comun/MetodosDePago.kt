// Las formas de pago que se ofrecen, en un solo lugar.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

/** Una forma de pago: su código y cómo se lee. */
data class OpcionDePago(val codigo: String, val texto: String)

/** Los métodos de pago, en el orden en que se ofrecen. */
val METODOS_DE_PAGO = listOf(
    OpcionDePago("EFECTIVO", "Efectivo"),
    OpcionDePago("CREDITO", "Crédito"),
    OpcionDePago("DEBITO", "Débito"),
    OpcionDePago("PIX", "Pix"),
    OpcionDePago("TRANSFERENCIA", "Transferencia o QR"),
    OpcionDePago("OTRO", "Otro"),
)
