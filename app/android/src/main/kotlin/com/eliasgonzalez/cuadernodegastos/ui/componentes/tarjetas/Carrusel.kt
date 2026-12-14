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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Una tarjeta suelta con el mismo fondo oscuro. */
@Composable
fun TarjetaDestacada(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(Tema.colores.principal, Tema.formas.tarjeta).padding(horizontal = 20.dp, vertical = 16.dp), content = contenido)
}

/** El color de una barra sobre el fondo oscuro: tonos claros de la escala, para que se distingan. */
fun colorSobreOscuro(nivel: Nivel, porcentaje: Long): Color = when (nivel) {
    Nivel.BIEN -> if (porcentaje < 60) Color(0xFF8FE3B0) else Color(0xFFFFD35C)
    Nivel.CERCA -> Color(0xFFFF9B85)
    Nivel.SUPERADO -> Color(0xFFC79BF2)
}

/** El fondo de esas barras. */
val pistaSobreOscuro = Color.White.copy(alpha = 0.12f)

/**
 * Cada tarjeta es el contenido sobre el fondo oscuro; el carrusel pone el fondo, iguala los altos a la más alta y
 * aplica `modificador` (el toque) ya recortado con la forma.
 */
@Composable
fun Carrusel(tarjetas: List<@Composable ColumnScope.() -> Unit>, modificador: Modifier = Modifier) {
    if (tarjetas.isEmpty()) return
    val estado = rememberPagerState { tarjetas.size }
    val asoma = if (tarjetas.size > 1) 24.dp else 0.dp
    // el alto natural de cada contenido: crece y también achica cuando cambian los datos
    val altos = remember(tarjetas.size) { mutableStateMapOf<Int, Int>() }
    val relleno = 16.dp
    val minimo = with(LocalDensity.current) { (altos.values.maxOrNull() ?: 0).toDp() } + relleno * 2
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            estado,
            // se asoma la vecina: invita a deslizar
            contentPadding = PaddingValues(end = asoma),
            pageSpacing = Tema.espacios.s,
            beyondViewportPageCount = tarjetas.size,
            verticalAlignment = Alignment.Top,
        ) { i ->
            Box(Modifier.fillMaxWidth().heightIn(min = minimo).clip(Tema.formas.tarjeta).background(Tema.colores.principal).then(modificador).padding(horizontal = 20.dp, vertical = relleno)) {
                Column(Modifier.fillMaxWidth().onSizeChanged { altos[i] = it.height }) { tarjetas[i]() }
            }
        }
        if (tarjetas.size > 1) {
            val posicion = "${estado.currentPage + 1} de ${tarjetas.size}"
            Row(Modifier.padding(top = Tema.espacios.s).semantics { contentDescription = posicion }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(tarjetas.size) { i ->
                    val activo = i == estado.currentPage
                    Box(Modifier.size(height = 6.dp, width = if (activo) 18.dp else 6.dp).clip(if (activo) RoundedCornerShape(3.dp) else CircleShape).background(if (activo) Tema.colores.principal else Tema.colores.bordeDeCampo))
                }
            }
        }
    }
}
