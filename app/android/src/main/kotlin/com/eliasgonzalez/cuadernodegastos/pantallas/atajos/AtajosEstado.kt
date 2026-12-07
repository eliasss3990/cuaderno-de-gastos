// Lo que muestran la lista de atajos y la hoja de uno.
package com.eliasgonzalez.cuadernodegastos.pantallas.atajos

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.OpcionDeMoneda

data class AtajoEnLista(val id: String, val nombre: String, val detalle: String, val monto: String, val emoji: String, val color: String)

data class OpcionDeCategoria(val id: String, val nombre: String, val emoji: String)

data class HojaDeAtajo(
    val id: String,
    val nombre: String,
    val moneda: String,
    val monto: String,
    val categoria: String,
    val metodo: String?,
    val lugar: String,
    /** Las monedas del viaje y las categorías elegibles. */
    val monedas: List<OpcionDeMoneda> = emptyList(),
    val categorias: List<OpcionDeCategoria> = emptyList(),
    val enviando: Boolean = false,
    val hayCambios: Boolean = false,
    val preguntar: Boolean = false,
    val error: Int? = null,
)

data class AtajosEstado(
    val cargando: Boolean = true,
    val noSePudoLeer: Boolean = false,
    val atajos: List<AtajoEnLista> = emptyList(),
    val hoja: HojaDeAtajo? = null,
    val mensaje: Int? = null,
)
