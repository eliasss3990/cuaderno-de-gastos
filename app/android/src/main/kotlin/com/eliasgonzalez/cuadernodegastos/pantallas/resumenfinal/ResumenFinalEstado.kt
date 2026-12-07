// Lo que muestran las cuatro láminas del resumen final, ya con sus textos.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal

/** Una línea de una tarjeta: [izquierda] y, a la derecha, [derecha] (un monto, por ejemplo). [grande]: se destaca. */
data class LineaDeLamina(val izquierda: String, val derecha: String? = null, val grande: Boolean = false)

/** Una tarjeta de una lámina: un título chico, sus líneas y, si hace falta, una nota al pie de la tarjeta. */
data class TarjetaDeLamina(val titulo: String?, val lineas: List<LineaDeLamina>, val nota: String? = null)

data class Lamina(
    /** Arriba, en mayúsculas chicas («BRASIL 2027 · 14 DÍAS»). */
    val rotulo: String,
    val titular: String,
    val tarjetas: List<TarjetaDeLamina>,
    /** Los emojis de la familia (solo la última lámina). */
    val emojis: List<String> = emptyList(),
    /** Una frase al pie, sin tarjeta. */
    val pie: String? = null,
)

data class ResumenFinalEstado(val laminas: List<Lamina>)
