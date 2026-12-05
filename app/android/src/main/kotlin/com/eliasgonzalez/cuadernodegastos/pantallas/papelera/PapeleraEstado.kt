// Lo que dibuja la papelera, ya con textos decididos.
package com.eliasgonzalez.cuadernodegastos.pantallas.papelera

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla

/** Un gasto de la papelera: su fila (con el día en vez de la hora) y quién lo borró. */
data class BorradoEnPantalla(val fila: GastoEnPantalla, val borradoPor: String?)

data class PapeleraEstado(
    val cargando: Boolean = true,
    val noSePudoLeer: Boolean = false,
    val gastos: List<BorradoEnPantalla> = emptyList(),
    val sincronizacion: String = "",
    val tono: Tono = Tono.BIEN,
)
