// Lo que muestra el historial de un gasto, ya con sus textos.
package com.eliasgonzalez.cuadernodegastos.pantallas.historial

/** Un pedazo de la frase; [fuerte]: va en negrita (quién y qué campo). */
data class Trozo(val texto: String, val fuerte: Boolean = false)

data class FilaDeHistorial(val emoji: String, val fondo: String, val frase: List<Trozo>, val cuando: String, /** El servidor rechazó este cambio: se avisa debajo. */ val sinEnviar: Boolean = false)

data class HistorialEstado(
    /** «Almuerzo en familia · R$ 137,50». */
    val gasto: String,
    val filas: List<FilaDeHistorial>,
)
