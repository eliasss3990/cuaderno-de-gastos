// Las pestañas de las pantallas de un viaje: las mismas en todas. Abajo en pantallas angostas; a la izquierda en las anchas (horizontal y tableta).
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraInferior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraLateral
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.Pestana

/** Desde este ancho (dp) las pestañas pasan a la izquierda: un celular girado o una tableta. */
const val ANCHO_PARA_PESTANAS_LATERALES = 600

/** Gastos con la lista a la izquierda y el detalle a la derecha: una tableta apaisada (un celular girado no tiene alto para el detalle). */
const val ANCHO_PARA_LISTA_Y_DETALLE = 840
const val ALTO_PARA_LISTA_Y_DETALLE = 480

@Composable
private fun pestanas(activa: Int, alIrA: (Int) -> Unit) = listOf(
    R.drawable.ic_hoy to R.string.pestana_hoy, R.drawable.ic_gastos to R.string.pestana_gastos,
    R.drawable.ic_plata to R.string.pestana_resumen, R.drawable.ic_viaje to R.string.pestana_viaje,
).mapIndexed { i, (icono, texto) -> Pestana(icono, stringResource(texto), i == activa) { alIrA(i) } }

/**
 * La pantalla de una pestaña con sus pestañas: [activa] y lo que recibe [alIrA] son la posición (0 Hoy, 1 Gastos, 2 Resumen, 3 Viaje).
 * El [contenido] va igual en los dos casos; en angosto las pestañas quedan debajo y en ancho a la izquierda.
 */
@Composable
fun ConPestanasDelViaje(activa: Int, alIrA: (Int) -> Unit, modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    val lista = pestanas(activa, alIrA)
    if (LocalConfiguration.current.screenWidthDp >= ANCHO_PARA_PESTANAS_LATERALES) {
        Row(modifier) {
            BarraLateral(lista)
            Column(Modifier.weight(1f).fillMaxHeight(), content = contenido)
        }
    } else {
        Column(modifier) {
            contenido()
            BarraInferior(lista)
        }
    }
}
