// Lo que muestra el resumen del día, ya con sus textos.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumendeldia

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel

data class TotalDelDia(val nombre: String, val monto: String)

/** «₲ 250.000 de ₲ 290.000», el porcentaje y cómo va (para el color de la barra). */
data class ContraPrevisto(val texto: String, val porcentaje: Long, val nivel: Nivel)

/** Lo que más pesó en una moneda: el emoji de su categoría, cómo se llama el gasto y su monto. */
data class LoQueMasPeso(val emoji: String, val titulo: String, val monto: String)

data class ResumenDelDiaEstado(
    val titulo: String,
    /** La lámina de arriba (🌙) y la frase de abajo; sin ellas con el modo serio. */
    val emoji: String?,
    val frase: String?,
    /** Sin gastos hoy no hay nada que resumir: se dice y no se muestran las tarjetas. */
    val vacio: Boolean,
    val totales: List<TotalDelDia>,
    /** «4 gastos · 3 personas anotaron». */
    val cuenta: String,
    val previstos: List<ContraPrevisto>,
    val masPesaron: List<LoQueMasPeso>,
)
