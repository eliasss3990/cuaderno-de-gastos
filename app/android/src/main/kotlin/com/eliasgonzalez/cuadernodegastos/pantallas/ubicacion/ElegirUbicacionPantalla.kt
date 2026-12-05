// Elegir a mano dónde fue un gasto: se mueve el mapa y el pin queda fijo en el centro.
package com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

enum class EstadoDelMapa { CARGANDO, LISTO, SIN_MAPA }

private val tamanoDelPin = 48.dp

data class AccionesDelMapa(
    val alVolver: () -> Unit = {},
    val alUsar: () -> Unit = {},
    val alAcercar: () -> Unit = {},
    val alAlejar: () -> Unit = {},
    val alProbarDeNuevo: () -> Unit = {},
)

/** [mapa] dibuja el mapa a todo el espacio; el punto elegido es su centro. */
@Composable
fun ElegirUbicacionPantalla(estado: EstadoDelMapa, falta: Falta?, acciones: AccionesDelMapa, mapa: @Composable (Modifier) -> Unit) {
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.ubicacion_elegir), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            mapa(Modifier.fillMaxSize())
            if (estado == EstadoDelMapa.LISTO) {
                // la punta del ícono está a 22 de sus 24 de alto: así cae justo en el centro
                Icon(Icons.Filled.Place, contentDescription = null, tint = Tema.colores.error, modifier = Modifier.size(tamanoDelPin).offset(y = -tamanoDelPin * 10 / 24))
                Box(Modifier.size(4.dp).background(Tema.colores.tinta, CircleShape))
                Column(Modifier.align(Alignment.CenterEnd).padding(Tema.espacios.m), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                    BotonDeZoom("+", stringResource(R.string.ubicacion_acercar), acciones.alAcercar)
                    BotonDeZoom("−", stringResource(R.string.ubicacion_alejar), acciones.alAlejar)
                }
                // el crédito de los mapas, siempre a la vista
                Text(
                    stringResource(R.string.ubicacion_credito), style = Tema.texto.chico, color = Tema.colores.tinta,
                    modifier = Modifier.align(Alignment.BottomStart).background(Tema.colores.superficie).padding(horizontal = Tema.espacios.xs),
                )
            }
            if (estado != EstadoDelMapa.LISTO) {
                Column(
                    Modifier.align(Alignment.TopCenter).padding(Tema.espacios.l).background(Tema.colores.superficie, Tema.formas.campo).padding(Tema.espacios.m).semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(if (estado == EstadoDelMapa.CARGANDO) R.string.ubicacion_cargando else R.string.ubicacion_sin_mapa),
                        style = Tema.texto.aviso, color = Tema.colores.tinta, textAlign = TextAlign.Center,
                    )
                    if (estado == EstadoDelMapa.SIN_MAPA) {
                        TextButton(acciones.alProbarDeNuevo, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ubicacion_probar), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(Tema.espacios.l)) {
            val ayuda = when (falta.takeIf { estado == EstadoDelMapa.LISTO }) {
                Falta.ACERCAR -> R.string.ubicacion_acercar_mas
                Falta.MOVER -> R.string.ubicacion_mover_primero
                null -> R.string.ubicacion_mover
            }
            Text(stringResource(ayuda), style = Tema.texto.aviso, color = Tema.colores.dato, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = Tema.espacios.s))
            // sin ver el mapa no se elige nada a ciegas
            BotonPrincipal(stringResource(R.string.ubicacion_usar), acciones.alUsar, Modifier.fillMaxWidth(), habilitado = estado == EstadoDelMapa.LISTO && falta == null)
        }
    }
}

@Composable
private fun BotonDeZoom(signo: String, leido: String, alTocar: () -> Unit) {
    Box(
        Modifier.size(52.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(Tema.colores.superficie)
            .clickable(role = Role.Button, onClick = alTocar).semantics { contentDescription = leido },
        contentAlignment = Alignment.Center,
    ) {
        Text(signo, fontSize = with(LocalDensity.current) { 26.dp.toSp() }, color = Tema.colores.tinta, modifier = Modifier.clearAndSetSemantics {})
    }
}
