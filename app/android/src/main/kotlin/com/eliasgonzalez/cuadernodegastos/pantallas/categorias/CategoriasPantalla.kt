// Las categorías del viaje: la lista (con las archivadas abajo) y la hoja para crear o editar una.
package com.eliasgonzalez.cuadernodegastos.pantallas.categorias

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.AvisoBreve
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.SheetValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeCategorias
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.colorDe
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonFlotante
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeCategorias(
    val alVolver: () -> Unit = {},
    val alNueva: () -> Unit = {},
    val alAbrir: (String) -> Unit = {},
    val alRecuperar: (String) -> Unit = {},
    val alCambiarNombre: (String) -> Unit = {},
    val alElegirEmoji: (String) -> Unit = {},
    val alElegirColor: (String) -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alArchivar: () -> Unit = {},
    val alCerrarHoja: () -> Unit = {},
    val alSeguirEditando: () -> Unit = {},
    val alDescartar: () -> Unit = {},
    val alReordenar: (List<String>) -> Unit = {},
    val alMover: (String, Int) -> Unit = { _, _ -> },
    val alDeshacerOrden: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriasPantalla(estado: CategoriasEstado, acciones: AccionesDeCategorias, soloLectura: Boolean = false) {
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.categorias_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        val desplazamiento = rememberScrollState()
        var zona by remember { mutableStateOf(0f to 0f) }
        Column(
            Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { zona = it.positionInWindow().y to it.positionInWindow().y + it.size.height }
                .verticalScroll(desplazamiento).wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            if (estado.noSePudoLeer) Text(stringResource(R.string.fijo_no_se_pudo_abrir), style = Tema.texto.cuerpo, color = Tema.colores.apagado)
            if (!estado.cargando && !estado.noSePudoLeer) {
                // arriba de la lista: se lee antes de tocar
                if (!soloLectura && estado.activas.size > 1) Text(stringResource(R.string.categorias_explica), style = Tema.texto.aviso, color = Tema.colores.apagado)
                Tarjeta {
                    // si algo no se pudo guardar, vuelve a verse el orden real
                    ListaOrdenable(estado.activas, soloLectura, estado.fallosDeOrden, acciones.alReordenar, desplazamiento, { zona }) { c, agarre ->
                        Fila(c, if (soloLectura) null else ({ acciones.alAbrir(c.id) }), agarre) { if (!soloLectura) Text("›", style = Tema.texto.grande, color = Tema.colores.apagado, modifier = Modifier.clearAndSetSemantics {}) }
                    }
                }
                if (estado.archivadas.isNotEmpty()) {
                    Tarjeta(titulo = stringResource(R.string.categorias_archivadas)) {
                        for (c in estado.archivadas) {
                            Fila(c, null) {
                                if (!soloLectura) {
                                    val descripcion = stringResource(R.string.categoria_recuperar_de, c.nombre)
                                    TextButton({ acciones.alRecuperar(c.id) }, Modifier.heightIn(min = 48.dp).semantics { contentDescription = descripcion }) {
                                        Text(stringResource(R.string.categoria_recuperar), style = Tema.texto.fuerte, color = Tema.colores.principal)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // abajo, junto a lo que se toca: arriba de una lista larga no se vería
        // con la hoja abierta no se vería (y se le iría el tiempo): aparece al cerrarla
        estado.mensaje?.takeIf { estado.hoja == null }?.let { m ->
            val bien = m == R.string.categoria_archivada || m == R.string.categoria_recuperada || m == R.string.categoria_orden_cambiado || m == R.string.categoria_orden_deshecho
            val seDeshace = m == R.string.categoria_orden_cambiado
            Box(Modifier.fillMaxWidth().padding(horizontal = Tema.espacios.l)) {
                AvisoBreve(stringResource(m), salioMal = !bien, accion = if (seDeshace) stringResource(R.string.hoy_deshacer) else null, alTocarAccion = acciones.alDeshacerOrden)
            }
        }
        if (!soloLectura && !estado.cargando && !estado.noSePudoLeer) {
            Column(Modifier.fillMaxWidth().padding(Tema.espacios.l), horizontalAlignment = Alignment.CenterHorizontally) {
                BotonFlotante(stringResource(R.string.categorias_nueva), acciones.alNueva)
            }
        }
    }
    estado.hoja?.let { h ->
        val actual by rememberUpdatedState(h)
        val toques by rememberUpdatedState(acciones)
        // mientras guarda o con cambios sin guardar no se deja ocultar: con cambios se pregunta. La misma función siempre
        // (si cambiara, el estado de la hoja se volvería a crear)
        val puedeOcultarse = remember {
            { v: SheetValue ->
                if (v != SheetValue.Hidden || !(actual.enviando || actual.hayCambios)) {
                    true
                } else {
                    toques.alCerrarHoja()
                    false
                }
            }
        }
        val hojaDeAbajo = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = puedeOcultarse)
        ModalBottomSheet(onDismissRequest = acciones.alCerrarHoja, containerColor = Tema.colores.superficie, sheetState = hojaDeAbajo) {
            val lugar = estado.activas.indexOfFirst { it.id == h.id }
            ContenidoDeLaHoja(h, acciones, lugar, estado.activas.size, noSeOrdeno = estado.mensaje == R.string.categoria_no_se_guardo)
        }
    }
}

private const val NOMBRE_COMODO = 30

private val nombresDeColor = listOf(R.string.color_durazno, R.string.color_celeste, R.string.color_lila, R.string.color_verde, R.string.color_amarillo, R.string.color_rosa, R.string.color_arena)

@Composable
private fun Fila(c: CategoriaEnLista, alTocar: (() -> Unit)?, agarre: @Composable () -> Unit = {}, alFinal: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      // el agarre queda fuera de lo que se toca para editar
      agarre()
      Spacer(Modifier.width(Tema.espacios.xs))
      Row(
        Modifier.weight(1f).heightIn(min = 56.dp).let { if (alTocar == null) it else it.clickable(role = Role.Button, onClick = alTocar) }
            .semantics(mergeDescendants = alTocar != null) {}.padding(Tema.espacios.s),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconoRedondo(c.emoji, colorDe(c.color))
        Column(Modifier.weight(1f).padding(start = Tema.espacios.m)) {
            Text(c.nombre, style = Tema.texto.fuerte, color = Tema.colores.tinta)
            Text(pluralStringResource(R.plurals.categoria_gastos, c.gastos, c.gastos), style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
        alFinal()
      }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContenidoDeLaHoja(h: HojaDeCategoria, acciones: AccionesDeCategorias, lugar: Int = -1, cuantas: Int = 0, noSeOrdeno: Boolean = false) {
    var archivando by rememberSaveable { mutableStateOf(false) }
    // los problemas del nombre van en su campo; los demás, junto a los botones
    val delNombre = h.error == R.string.categoria_falta_nombre || h.error == R.string.categoria_repetida
    val desplazamiento = rememberScrollState()
    LaunchedEffect(h.error) { if (h.error != null) desplazamiento.animateScrollTo(if (delNombre) 0 else desplazamiento.maxValue) }
    Column(
        Modifier.fillMaxWidth().imePadding().verticalScroll(desplazamiento).padding(Tema.espacios.l),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
    ) {
        Text(stringResource(if (h.id == null) R.string.categorias_nueva else R.string.categoria_editar), style = Tema.texto.tituloDeBarra, color = Tema.colores.tinta)
        // corto para que entre en un botón; uno más largo que ya exista no se recorta
        CampoDeTexto(
            stringResource(R.string.fijo_nombre), h.nombre, acciones.alCambiarNombre, mayusculas = true, accion = ImeAction.Done,
            largoMaximo = maxOf(NOMBRE_COMODO, h.nombreGuardado.length).coerceAtMost(CargaDeCategorias.NOMBRE_MAXIMO),
            ayuda = stringResource(R.string.categoria_ejemplo), error = h.error?.takeIf { delNombre }?.let { stringResource(it) },
        )
        if (delNombre) {
            // el campo no se anuncia solo
            val dicho = stringResource(h.error!!)
            Box(Modifier.size(1.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = dicho })
        }
        Text(stringResource(R.string.categoria_emoji), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            // uno que venga de otro celular y no esté en la lista se ofrece igual
            for (e in (EMOJIS_DE_CATEGORIA + h.emoji).distinct()) IconoRedondo(e, colorDe(h.color), tamano = 48.dp, marcado = e == h.emoji, descripcion = stringResource(R.string.nuevo_emoji_descripcion, e)) { acciones.alElegirEmoji(e) }
        }
        Text(stringResource(R.string.categoria_color), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            (COLORES_DE_CATEGORIA + h.color).distinct().forEachIndexed { i, color ->
                IconoRedondo("", colorDe(color), tamano = 48.dp, marcado = color == h.color, descripcion = nombresDeColor.getOrNull(COLORES_DE_CATEGORIA.indexOf(color))?.let { stringResource(it) } ?: stringResource(R.string.categoria_color_numero, i + 1)) { acciones.alElegirColor(color) }
            }
        }
        // el orden también se puede cambiar sin arrastrar; va aparte porque no espera a "Guardar"
        if (h.id != null && lugar >= 0 && cuantas > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                Text(stringResource(R.string.categoria_lugar), style = Tema.texto.etiqueta, color = Tema.colores.apagado)
                Text(stringResource(R.string.categoria_lugar_actual, lugar + 1, cuantas), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                    BotonDeLugar(stringResource(R.string.categoria_subir), lugar > 0, Modifier.weight(1f)) { acciones.alMover(h.id, -1) }
                    BotonDeLugar(stringResource(R.string.categoria_bajar), lugar < cuantas - 1, Modifier.weight(1f)) { acciones.alMover(h.id, 1) }
                }
                if (noSeOrdeno) Text(stringResource(R.string.categoria_no_se_guardo), style = Tema.texto.aviso, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
            }
        }
        h.error?.takeIf { !delNombre }?.let { Text(stringResource(it), style = Tema.texto.error, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        BotonPrincipal(stringResource(R.string.categoria_guardar), acciones.alGuardar, Modifier.fillMaxWidth(), accion = if (h.enviando) EstadoDeAccion.EN_CURSO else EstadoDeAccion.LISTA, textoEnCurso = stringResource(R.string.plan_guardando))
        if (h.id != null && !h.esOtro) BotonDePeligro(stringResource(R.string.categoria_archivar), { if (!h.enviando) archivando = true }, Modifier.fillMaxWidth())
        if (h.esOtro) Text(stringResource(R.string.categoria_otro_fija), style = Tema.texto.aviso, color = Tema.colores.apagado)
    }
    if (h.preguntar) {
        DialogoDeConfirmar(
            stringResource(R.string.plan_salir_titulo), stringResource(R.string.categoria_salir_texto), stringResource(R.string.plan_seguir), stringResource(R.string.plan_salir),
            alSeguir = acciones.alSeguirEditando, alSalir = acciones.alDescartar,
        )
    }
    if (archivando) {
        DialogoDeConfirmar(
            stringResource(R.string.categoria_archivar_titulo, h.nombreGuardado), stringResource(if (h.hayCambios) R.string.categoria_archivar_texto_con_cambios else R.string.categoria_archivar_texto), stringResource(R.string.fijo_conservar), stringResource(R.string.categoria_archivar_si),
            alSeguir = { archivando = false }, alSalir = { archivando = false; acciones.alArchivar() },
        )
    }
}

/** El botón secundario de la app, pero que puede quedar apagado. */
@Composable
private fun BotonDeLugar(texto: String, habilitado: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val color = if (habilitado) Tema.colores.principal else Tema.colores.apagado
    OutlinedButton(
        alTocar, modifier.heightIn(min = Tema.medidas.altoDeBoton), enabled = habilitado, shape = Tema.formas.boton,
        border = BorderStroke(Tema.medidas.bordeDeBoton, color),
    ) {
        Text(texto, style = Tema.texto.boton, color = color)
    }
}
