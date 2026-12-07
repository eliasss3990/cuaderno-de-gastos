// La fila «Mi perfil» de Ajustes y la hoja para cambiarlo.
package com.eliasgonzalez.cuadernodegastos.pantallas.ajustes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Perfiles
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.colorDe
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeMiPerfil(
    val alAbrir: () -> Unit = {},
    val alCambiarApodo: (String) -> Unit = {},
    val alElegirEmoji: (String) -> Unit = {},
    val alElegirColor: (String) -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alCerrar: () -> Unit = {},
    val alSeguirEditando: () -> Unit = {},
    val alDescartar: () -> Unit = {},
)

/** La tarjeta de Ajustes: cómo se ve la persona y un toque para cambiarlo. */
@Composable
fun TarjetaMiPerfil(p: PerfilEnPantalla, alAbrir: () -> Unit) {
    Tarjeta(titulo = stringResource(R.string.perfil_titulo_mayusculas)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = alAbrir).padding(vertical = Tema.espacios.s),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            IconoRedondo(p.emoji, colorDe(p.fondo))
            Column(Modifier.weight(1f)) {
                Text(p.apodo, style = Tema.texto.fuerte, color = Tema.colores.tinta)
                Text(stringResource(R.string.perfil_cambiar), style = Tema.texto.aviso, color = Tema.colores.apagado)
            }
            Text("›", style = Tema.texto.grande, color = Tema.colores.apagado, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HojaDeMiPerfil(h: HojaDePerfil, acciones: AccionesDeMiPerfil) {
    val actual by rememberUpdatedState(h)
    val toques by rememberUpdatedState(acciones)
    // mientras guarda o con cambios sin guardar no se deja ocultar: con cambios se pregunta
    val puedeOcultarse = remember {
        { v: SheetValue ->
            if (v != SheetValue.Hidden || !(actual.enviando || actual.hayCambios)) true else { toques.alCerrar(); false }
        }
    }
    ModalBottomSheet(
        onDismissRequest = acciones.alCerrar, containerColor = Tema.colores.superficie,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = puedeOcultarse),
    ) {
        val delApodo = h.error == R.string.perfil_falta_apodo || h.error == R.string.perfil_apodo_repetido
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(Tema.espacios.l), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
            Text(stringResource(R.string.perfil_titulo), style = Tema.texto.tituloDeBarra, color = Tema.colores.tinta)
            CampoDeTexto(
                stringResource(R.string.perfil_apodo), h.apodo, acciones.alCambiarApodo, mayusculas = true, accion = ImeAction.Done, largoMaximo = 40,
                error = h.error?.takeIf { delApodo }?.let { stringResource(it) },
            )
            Text(stringResource(R.string.perfil_emoji), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                for (e in h.opciones) {
                    val ocupado = e in h.ocupados
                    val fondo = Perfiles.emojis.firstOrNull { it.emoji == e }?.fondo ?: "#EEE8D8"
                    val descripcion = if (ocupado) stringResource(R.string.perfil_emoji_ocupado_de, e) else stringResource(R.string.nuevo_emoji_descripcion, e)
                    // apagado: se ve y se anuncia como ocupado, y no se puede elegir
                    IconoRedondo(e, colorDe(fondo), tamano = 48.dp, marcado = e == h.emoji, apagado = ocupado, habilitado = !ocupado, descripcion = descripcion) { acciones.alElegirEmoji(e) }
                }
            }
            Text(stringResource(R.string.perfil_color), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                (Perfiles.colores + h.color).distinct().forEachIndexed { i, c ->
                    IconoRedondo("", colorDe(c), tamano = 48.dp, marcado = c == h.color, descripcion = stringResource(R.string.categoria_color_numero, i + 1)) { acciones.alElegirColor(c) }
                }
            }
            Text(stringResource(R.string.perfil_explica), style = Tema.texto.aviso, color = Tema.colores.apagado)
            h.error?.takeIf { !delApodo }?.let { Text(stringResource(it), style = Tema.texto.error, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            BotonPrincipal(stringResource(R.string.perfil_guardar), acciones.alGuardar, Modifier.fillMaxWidth(), accion = if (h.enviando) EstadoDeAccion.EN_CURSO else EstadoDeAccion.LISTA, textoEnCurso = stringResource(R.string.plan_guardando))
        }
    }
    // el diálogo va afuera de la hoja: adentro se dibuja de borde a borde, distinto al de las demás pantallas
    if (h.preguntar) {
        DialogoDeConfirmar(
            stringResource(R.string.plan_salir_titulo), stringResource(R.string.perfil_salir_texto), stringResource(R.string.plan_seguir), stringResource(R.string.plan_salir),
            alSeguir = acciones.alSeguirEditando, alSalir = acciones.alDescartar,
        )
    }
}
