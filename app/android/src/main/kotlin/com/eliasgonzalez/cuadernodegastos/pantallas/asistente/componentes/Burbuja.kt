// Un mensaje: lo propio a la derecha en tinta, lo del asistente a la izquierda en papel.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Bloque
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Burbuja
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Formato
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Rol
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Tramo
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

private fun anotado(tramos: List<Tramo>): AnnotatedString = buildAnnotatedString {
    for (t in tramos) if (t.negrita) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(t.texto) } else append(t.texto)
}

@Composable
fun BurbujaDelChat(burbuja: Burbuja) {
    val propia = burbuja.rol == Rol.PERSONA
    val fondo = if (propia) Tema.colores.principal else Tema.colores.superficie
    val color = if (propia) Tema.colores.superficie else Tema.colores.tinta
    val forma = RoundedCornerShape(16.dp)
    // un solo elemento para el lector de pantalla, diciendo quién habla
    val quien = stringResource(if (propia) R.string.asistente_vos else R.string.asistente_el)
    val bloques = if (propia) listOf(Bloque.Parrafo(listOf(Tramo(burbuja.texto)))) else Formato.bloques(burbuja.texto)
    val leido = "$quien: " + bloques.joinToString(" ") { b ->
        when (b) {
            is Bloque.Parrafo -> b.tramos.joinToString("") { it.texto }
            is Bloque.Item -> b.tramos.joinToString("") { it.texto }
            Bloque.Linea -> ""
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (propia) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.padding(start = if (propia) 40.dp else 0.dp, end = if (propia) 0.dp else 24.dp).widthIn(max = 480.dp)
                .background(fondo, forma).border(1.dp, if (propia) fondo else Tema.colores.linea, forma)
                .padding(horizontal = 14.dp, vertical = 10.dp).clearAndSetSemantics { contentDescription = leido },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (b in bloques) when (b) {
                is Bloque.Parrafo -> Text(anotado(b.tramos), style = Tema.texto.cuerpo, color = color)
                is Bloque.Item -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(b.marca, style = Tema.texto.cuerpo, color = color)
                    Box(Modifier.weight(1f, fill = false), contentAlignment = Alignment.TopStart) { Text(anotado(b.tramos), style = Tema.texto.cuerpo, color = color) }
                }
                Bloque.Linea -> HorizontalDivider(color = Tema.colores.linea)
            }
        }
    }
}
