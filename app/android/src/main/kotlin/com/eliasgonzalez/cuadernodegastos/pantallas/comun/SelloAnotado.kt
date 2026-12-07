// El sello «ANOTADO» que aparece un instante después de guardar un gasto: menos de medio segundo, sin tapar ni frenar nada.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

private const val DURACION_MS = 450

/** El momento del sello en [progreso] (0 a 1): cuánto se ve y cuán grande, para que entre de golpe, se quede y se vaya. */
internal fun opacidadDelSello(progreso: Float): Float = when {
    progreso <= 0f || progreso >= 1f -> 0f
    progreso < 0.25f -> progreso / 0.25f
    progreso > 0.7f -> (1f - progreso) / 0.3f
    else -> 1f
}

internal fun escalaDelSello(progreso: Float): Float = if (progreso >= 0.25f) 1f else 1.8f - 0.8f * (progreso / 0.25f)

/**
 * Se dispara al guardar un gasto ([aviso] es [AvisoDeGastos.Guardado]); con el modo serio o con las animaciones apagadas en el
 * sistema no aparece. No recibe toques y no lo lee el lector de pantalla (el aviso de abajo ya lo dice).
 */
@Composable
fun SelloAnotado(aviso: AvisoDeGastos?) {
    val serio = LocalModoSerio.current
    val contexto = LocalContext.current
    val sinAnimaciones = remember { Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val id = (aviso as? AvisoDeGastos.Guardado)?.gastoId
    val progreso = remember { Animatable(0f) }
    LaunchedEffect(id) {
        if (id != null && !serio && !sinAnimaciones) {
            progreso.snapTo(0f)
            progreso.animateTo(1f, tween(DURACION_MS, easing = LinearEasing))
        }
    }
    val p = progreso.value
    if (opacidadDelSello(p) > 0f) {
        Box(Modifier.fillMaxSize().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            Surface(
                Modifier.rotate(-10f).graphicsLayer { alpha = opacidadDelSello(p); scaleX = escalaDelSello(p); scaleY = escalaDelSello(p) },
                shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.85f), border = BorderStroke(4.dp, Tema.colores.principal),
            ) {
                Text(stringResource(R.string.sello_anotado), Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = Tema.colores.principal, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            }
        }
    }
}
