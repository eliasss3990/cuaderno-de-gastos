// Tarjetas que se deslizan de a una, todas del mismo alto, con los puntitos debajo.
package com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** El fondo oscuro de las tarjetas del carrusel; `alTocar` recorta el efecto del toque con la misma forma. */
@Composable
fun TarjetaDestacada(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(Tema.colores.principal, Tema.formas.tarjeta).padding(horizontal = 20.dp, vertical = 16.dp), content = contenido)
}

@Composable
fun Carrusel(tarjetas: List<@Composable (Modifier) -> Unit>, modifier: Modifier = Modifier) {
    if (tarjetas.isEmpty()) return
    val estado = rememberPagerState { tarjetas.size }
    // el alto de la más alta: se miden todas y las demás se estiran (cambia con la letra o con los datos)
    var alto by remember(tarjetas.size, LocalDensity.current.fontScale) { mutableIntStateOf(0) }
    val minimo = with(LocalDensity.current) { alto.toDp() }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            estado,
            // se asoma la vecina: invita a deslizar
            contentPadding = PaddingValues(end = if (tarjetas.size > 1) 24.dp else 0.dp),
            pageSpacing = Tema.espacios.s,
            beyondViewportPageCount = tarjetas.size,
            verticalAlignment = Alignment.Top,
        ) { i ->
            tarjetas[i](Modifier.heightIn(min = minimo).onSizeChanged { if (it.height > alto) alto = it.height })
        }
        if (tarjetas.size > 1) {
            Row(Modifier.padding(top = Tema.espacios.s), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(tarjetas.size) { i ->
                    val activo = i == estado.currentPage
                    Box(Modifier.size(height = 6.dp, width = if (activo) 18.dp else 6.dp).clip(if (activo) RoundedCornerShape(3.dp) else CircleShape).background(if (activo) Tema.colores.principal else Tema.colores.bordeDeCampo))
                }
            }
        }
    }
}
