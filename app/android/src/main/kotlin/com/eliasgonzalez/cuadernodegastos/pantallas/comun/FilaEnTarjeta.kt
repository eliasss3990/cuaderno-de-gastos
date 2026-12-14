// Las filas de una lista larga forman una tarjeta: cada una pinta su parte (así la lista sigue siendo perezosa).
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun Modifier.parteDeTarjeta(primera: Boolean, ultima: Boolean): Modifier {
    val arriba = if (primera) 24.dp else 0.dp
    val abajo = if (ultima) 24.dp else 0.dp
    return clip(RoundedCornerShape(arriba, arriba, abajo, abajo)).background(Tema.colores.superficie).padding(horizontal = Tema.espacios.l)
}
