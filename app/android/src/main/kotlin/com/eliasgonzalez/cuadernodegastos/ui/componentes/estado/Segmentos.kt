// El selector de partes de una pantalla (Del viaje · Previos · Fijos): una pista con la elegida en blanco.
package com.eliasgonzalez.cuadernodegastos.ui.componentes.estado

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

private val pista = RoundedCornerShape(24.dp)
private val ficha = RoundedCornerShape(20.dp)

@Composable
fun SelectorDeSegmentos(opciones: List<String>, elegida: Int, alElegir: (Int) -> Unit, modifier: Modifier = Modifier) {
    val una: @Composable (Int, Modifier) -> Unit = { i, m ->
        val activa = i == elegida
        Box(
            m.heightIn(min = 48.dp).let { if (activa) it.shadow(1.dp, ficha) else it }.clip(ficha)
                .background(if (activa) Tema.colores.superficie else Tema.colores.pista)
                .selectable(selected = activa, role = Role.Tab, onClick = { alElegir(i) }).padding(horizontal = Tema.espacios.s),
            contentAlignment = Alignment.Center,
        ) {
            Text(opciones[i], style = Tema.texto.fuerte, color = if (activa) Tema.colores.tinta else Tema.colores.apagado, textAlign = TextAlign.Center)
        }
    }
    val base = modifier.fillMaxWidth().background(Tema.colores.pista, pista).padding(4.dp).selectableGroup()
    // con letra grande van una debajo de la otra (lado a lado se cortan las palabras)
    if (LocalDensity.current.fontScale >= 1.3f) {
        Column(base) { opciones.indices.forEach { una(it, Modifier.fillMaxWidth()) } }
    } else {
        Row(base) { opciones.indices.forEach { una(it, Modifier.weight(1f)) } }
    }
}
