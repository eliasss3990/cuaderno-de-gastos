// El «cargando» de toda la app: el círculo girando que se ve mientras llegan los datos de una pantalla, y la forma de que la pantalla aparezca al instante.
package com.eliasgonzalez.cuadernodegastos.ui.componentes.estado

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** El círculo de «cargando» centrado, con el cuerpo de una pantalla que todavía no tiene sus datos. */
@Composable
fun Cargando(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = Tema.espacios.xl * 2), contentAlignment = Alignment.Center) {
        IndicadorDeEspera(40.dp, 4.dp, anunciar = true)
    }
}

/** El círculo chico para un botón o una fila que está esperando algo; el lector de pantalla lo anuncia como «Cargando» o con la [descripcion] que se le dé. */
@Composable
fun IndicadorDeEspera(
    tamano: Dp = 24.dp, grosor: Dp = 3.dp, modifier: Modifier = Modifier, descripcion: String? = null, color: Color = Tema.colores.principal,
    /** Solo el de cuerpo entero anuncia «Cargando»; los chicos (filas, botones) no repiten el aviso. */
    anunciar: Boolean = false,
) {
    val texto = descripcion ?: stringResource(R.string.cargando)
    CircularProgressIndicator(
        modifier.size(tamano).semantics {
            if (anunciar || descripcion != null) contentDescription = texto
            if (anunciar) liveRegion = LiveRegionMode.Polite
        },
        color = color, strokeWidth = grosor,
    )
}

/** Lo mismo como un renglón de una lista. */
fun LazyListScope.itemCargando() {
    item(key = "cargando") { Cargando() }
}

/**
 * `false` en el primer cuadro de la pantalla y `true` desde el siguiente. Así la pantalla aparece al instante con su barra y el círculo,
 * y el cuerpo, que es lo que más tarda en componerse, entra un cuadro después: nunca se queda la pantalla anterior esperando.
 */
@Composable
fun rememberCuerpoListo(): Boolean {
    var listo by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        listo = true
    }
    return listo
}
