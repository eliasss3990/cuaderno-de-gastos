// El poco formato que traen las respuestas: párrafos, listas, líneas y **negrita**. Todo lo demás se muestra como está.
package com.eliasgonzalez.cuadernodegastos.dominio.asistente

/** Un trozo de texto, en negrita o no. */
data class Tramo(val texto: String, val negrita: Boolean = false)

sealed interface Bloque {
    data class Parrafo(val tramos: List<Tramo>) : Bloque

    /** `marca`: «•» o el número como vino («1.»). */
    data class Item(val marca: String, val tramos: List<Tramo>) : Bloque

    data object Linea : Bloque
}

object Formato {
    private val VINETA = Regex("^\\s*[-*•]\\s+(.*)$")
    private val NUMERO = Regex("^\\s*(\\d{1,3}[.)])\\s+(.*)$")
    private val LINEA = Regex("^\\s*(-{3,}|\\*{3,}|_{3,})\\s*$")
    private val TITULO = Regex("^\\s*#{1,6}\\s+(.*)$")

    fun bloques(texto: String): List<Bloque> {
        val salida = mutableListOf<Bloque>()
        val parrafo = mutableListOf<String>()
        fun cerrar() {
            if (parrafo.isNotEmpty()) salida += Bloque.Parrafo(tramos(parrafo.joinToString("\n")))
            parrafo.clear()
        }
        for (linea in texto.lines()) {
            val vineta = VINETA.matchEntire(linea)
            val numero = NUMERO.matchEntire(linea)
            val titulo = TITULO.matchEntire(linea)
            when {
                linea.isBlank() -> cerrar()
                LINEA.matches(linea) -> { cerrar(); salida += Bloque.Linea }
                vineta != null -> { cerrar(); salida += Bloque.Item("•", tramos(vineta.groupValues[1])) }
                numero != null -> { cerrar(); salida += Bloque.Item(numero.groupValues[1], tramos(numero.groupValues[2])) }
                // un título se muestra como una línea en negrita
                titulo != null -> { cerrar(); salida += Bloque.Parrafo(listOf(Tramo(titulo.groupValues[1].replace("**", ""), true))) }
                else -> parrafo += linea
            }
        }
        cerrar()
        return salida
    }

    /** Parte por `**`; un par sin cerrar queda como texto (la respuesta puede estar llegando). */
    fun tramos(texto: String): List<Tramo> {
        val partes = texto.split("**")
        val pares = if (partes.size % 2 == 1) partes else partes.dropLast(2) + (partes[partes.size - 2] + "**" + partes.last())
        return pares.mapIndexed { i, t -> Tramo(t, negrita = i % 2 == 1) }.filter { it.texto.isNotEmpty() }
    }
}
