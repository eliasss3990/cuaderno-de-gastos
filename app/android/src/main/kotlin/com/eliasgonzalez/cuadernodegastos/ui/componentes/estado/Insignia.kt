// El dibujo grande de las pantallas de un solo mensaje, y el de una lista vacía.
package com.eliasgonzalez.cuadernodegastos.ui.componentes.estado

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Un emoji en un cuadro redondeado; decorativo (el lector lo salta) y no crece con la letra. */
@Composable
fun Insignia(emoji: String, modifier: Modifier = Modifier) {
    Box(modifier.size(112.dp).background(Tema.colores.principal, RoundedCornerShape(32.dp)).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = with(LocalDensity.current) { 56.dp.toSp() })
    }
}

/** Una lista vacía: el dibujo y qué hacer. */
@Composable
fun EstadoVacio(emoji: String, texto: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = with(LocalDensity.current) { 48.dp.toSp() }, modifier = Modifier.padding(bottom = Tema.espacios.s).clearAndSetSemantics {})
        Text(texto, style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
    }
}
