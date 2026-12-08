// La marca de una fila que todavía no llegó a los demás («Sin enviar») o que el servidor no aceptó: dicha en palabras, no solo con el reloj. La usan las filas de gasto y de gasto fijo.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Nada si no hay nada que marcar; [rechazado] manda sobre [pendiente] (es lo que hay que mirar). */
@Composable
fun MarcaDeEnvio(pendiente: Boolean, rechazado: Boolean) {
    if (!pendiente && !rechazado) return
    val fondo = if (rechazado) Tema.colores.errorSuave else Tema.colores.avisoSuave
    val letra = if (rechazado) Tema.colores.error else Tema.colores.aviso
    Row(Modifier.background(fondo, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (rechazado) "⚠" else "⏳", style = Tema.texto.etiqueta, modifier = Modifier.padding(end = 4.dp).clearAndSetSemantics {})
        Text(
            stringResource(
                when {
                    rechazado -> R.string.marca_no_aceptado
                    LocalSoloLectura.current -> R.string.copia_no_subido
                    else -> R.string.hoy_sin_enviar
                },
            ),
            style = Tema.texto.etiqueta, color = letra, softWrap = false,
        )
    }
}
