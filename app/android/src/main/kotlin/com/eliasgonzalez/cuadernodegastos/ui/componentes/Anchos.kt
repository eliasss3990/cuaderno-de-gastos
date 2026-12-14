// El ancho cómodo de lectura: en pantallas anchas (tableta, apaisado) el contenido queda centrado y no se estira.
package com.eliasgonzalez.cuadernodegastos.ui.componentes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

fun Modifier.anchoDeLectura(): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp)
