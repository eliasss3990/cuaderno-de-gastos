// Actualizar la app: cuando el servidor ya no acepta esta versión (obligatoria) o cuando hay una nueva.
package com.eliasgonzalez.cuadernodegastos.pantallas.actualizar

import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Insignia
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.actualizacion.EstadoDeActualizacion
import com.eliasgonzalez.cuadernodegastos.actualizacion.Fase
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.FalloDeActualizacion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDeActualizar(
    val alActualizar: () -> Unit = {},
    val alInstalar: () -> Unit = {},
    val alDarPermiso: () -> Unit = {},
    /** Volver (cuando es opcional) o seguir sin actualizar (cuando es obligatoria). */
    val alSalir: () -> Unit = {},
)

@Composable
fun ActualizarPantalla(
    estado: EstadoDeActualizacion,
    instalada: String,
    acciones: AccionesDeActualizar,
    obligatoria: Boolean,
    faltaPermiso: Boolean = false,
    noSeAbrioElInstalador: Boolean = false,
) {
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        if (!obligatoria) BarraSuperior(stringResource(R.string.actualizar_titulo_opcional), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alSalir)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(Tema.espacios.l),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            Insignia("📲", Modifier.padding(top = if (obligatoria) 48.dp else 0.dp))
            if (obligatoria) {
                Text(stringResource(R.string.actualizar_titulo), style = Tema.texto.grande.copy(fontSize = 24.sp), color = Tema.colores.tinta, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.actualizar_obligatoria), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
            }
            Tarjeta {
                Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s)) {
                    Dato(stringResource(R.string.actualizar_instalada), instalada)
                    estado.version?.let { Dato(stringResource(R.string.actualizar_nueva), it) }
                }
            }
            val aviso = when {
                estado.fase == Fase.AL_DIA -> R.string.actualizar_no_hay
                estado.fase == Fase.FALLO -> when (estado.fallo) {
                    FalloDeActualizacion.SIN_CONEXION -> R.string.actualizar_sin_conexion
                    FalloDeActualizacion.ARCHIVO_DANADO -> R.string.actualizar_danado
                    FalloDeActualizacion.NO_ES_ESTA_APP -> R.string.actualizar_otra_app
                    FalloDeActualizacion.NO_SE_PUDO_GUARDAR -> R.string.actualizar_sin_lugar
                    else -> R.string.actualizar_sin_publicacion
                }
                noSeAbrioElInstalador -> R.string.actualizar_sin_instalador
                else -> null
            }
            aviso?.let { Text(stringResource(it), style = Tema.texto.aviso, color = Tema.colores.error, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (estado.fase == Fase.LISTA && faltaPermiso) Text(stringResource(R.string.actualizar_permiso), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta, textAlign = TextAlign.Center)
        }
        Column(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth().padding(Tema.espacios.l),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
        ) {
            val (texto, accion) = when {
                estado.fase == Fase.BUSCANDO -> stringResource(R.string.actualizar_buscando) to {}
                estado.fase == Fase.BAJANDO -> (estado.porcentaje?.let { stringResource(R.string.actualizar_bajando_pct, it) } ?: stringResource(R.string.actualizar_bajando)) to {}
                estado.fase == Fase.LISTA && faltaPermiso -> stringResource(R.string.actualizar_dar_permiso) to acciones.alDarPermiso
                estado.fase == Fase.LISTA -> stringResource(R.string.actualizar_instalar) to acciones.alInstalar
                estado.fase == Fase.AL_DIA || estado.fase == Fase.FALLO -> stringResource(R.string.probar_de_nuevo) to acciones.alActualizar
                else -> stringResource(R.string.actualizar_ahora) to acciones.alActualizar
            }
            BotonPrincipal(texto, accion, Modifier.fillMaxWidth(), habilitado = !estado.ocupado)
            Text(stringResource(R.string.actualizar_a_salvo), style = Tema.texto.chico, color = Tema.colores.apagado, textAlign = TextAlign.Center)
            // con mala señal en pleno viaje no se puede quedar sin anotar
            if (obligatoria) BotonSecundario(stringResource(R.string.actualizar_seguir), acciones.alSalir, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Dato(nombre: String, valor: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text(nombre, style = Tema.texto.cuerpo, color = Tema.colores.apagado, modifier = Modifier.weight(1f))
        Text(valor, style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.Bold), color = Tema.colores.tinta)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno { ActualizarPantalla(EstadoDeActualizacion(Fase.HAY, "1.1.0"), "1.0.0", AccionesDeActualizar(), obligatoria = true) }
