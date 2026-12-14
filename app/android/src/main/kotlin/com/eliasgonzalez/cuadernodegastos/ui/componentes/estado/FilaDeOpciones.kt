// Opciones en una fila que se desliza: la elegida queda fija a la izquierda y las demás pasan a su lado.
package com.eliasgonzalez.cuadernodegastos.ui.componentes.estado

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

private val ANCHO_DE_FICHA = 180.dp

data class Opcion(val codigo: String, val texto: String, val emoji: String? = null)

@Composable
fun FilaDeOpciones(opciones: List<Opcion>, elegida: String?, alElegir: (String) -> Unit, desmarcable: Boolean = false) {
    val fija = opciones.firstOrNull { it.codigo == elegida }
    val estado = rememberLazyListState()
    // al cambiar la elegida, la que vuelve a la fila queda a la vista (si no, la lista se ancla en la primera que se veía)
    LaunchedEffect(elegida) { estado.scrollToItem(0) }
    Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        if (fija != null) {
            ChipDeOpcion(fija.texto, true, { alElegir(fija.codigo) }, Modifier.widthIn(max = ANCHO_DE_FICHA), emoji = fija.emoji, desmarcable = desmarcable)
            Box(Modifier.width(2.dp).height(28.dp).background(Tema.colores.linea))
        }
        // al soltar se asienta en una ficha entera
        LazyRow(Modifier.weight(1f), state = estado, flingBehavior = rememberSnapFlingBehavior(estado, SnapPosition.Start), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            items(opciones.filter { it.codigo != elegida }, key = { it.codigo }) {
                ChipDeOpcion(it.texto, false, { alElegir(it.codigo) }, Modifier.widthIn(max = ANCHO_DE_FICHA), emoji = it.emoji, desmarcable = desmarcable)
            }
        }
    }
}
