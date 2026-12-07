// El tono de la app: frases cálidas al guardar, salvo con el modo serio (que se elige en Ajustes).
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.runtime.compositionLocalOf

/** Con el modo serio (o sin saberlo, como en las vistas previas y las pruebas) los textos son los neutros de siempre. */
val LocalModoSerio = compositionLocalOf { true }

object Frases {
    /** La frase de un gasto: siempre la misma para el mismo gasto, aunque el aviso se vuelva a dibujar. Cada una lleva el monto en «%s». */
    fun deGuardado(frases: Array<String>, gastoId: String, monto: String): String {
        if (frases.isEmpty()) return monto
        val i = Math.floorMod(gastoId.hashCode(), frases.size)
        return frases[i].replace("%s", monto)
    }
}
