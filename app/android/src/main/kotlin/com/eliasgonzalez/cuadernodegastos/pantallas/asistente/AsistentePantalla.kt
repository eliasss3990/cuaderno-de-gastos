// El chat a pantalla completa: la conversación, lo que está pasando y el campo para preguntar.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Actividad
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Burbuja
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Conversacion
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Rol
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.componentes.BurbujaDelChat
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.componentes.TarjetaDeCambio
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDelAsistente(
    val alVolver: () -> Unit = {},
    /** Devuelve si se mandó: entonces el campo se vacía. */
    val alEnviar: (String) -> Boolean = { false },
    val alReintentar: () -> Unit = {},
    val alCargarAnteriores: () -> Unit = {},
    val alBorrar: () -> Unit = {},
    /** Lo escrito sin mandar, para que no se pierda al salir. */
    val alEscribir: (String) -> Unit = {},
    val alConfirmar: (String) -> Unit = {},
    val alCancelar: (String) -> Unit = {},
)

@Composable
fun AsistentePantalla(estado: AsistenteEstado, acciones: AccionesDelAsistente, borradorInicial: String = "") {
    var borrador by rememberSaveable { mutableStateOf(borradorInicial) }
    var confirmando by rememberSaveable { mutableStateOf(false) }
    val c = estado.conversacion
    fun escribir(texto: String) {
        borrador = texto
        acciones.alEscribir(texto)
    }
    fun enviar(texto: String) {
        if (acciones.alEnviar(texto)) escribir("")
    }
    // en horizontal con el teclado queda muy poco alto: el botón va al lado del campo y sobra el nombre del viaje
    val bajo = LocalConfiguration.current.screenHeightDp < 480
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding().imePadding()) {
        BarraSuperior(stringResource(R.string.asistente_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver) {
            // un ícono y no un texto: con letra grande el texto le sacaba el lugar al título
            if (c.burbujas.isNotEmpty() && !c.respondiendo) {
                IconButton(onClick = { confirmando = true }, enabled = !estado.borrando, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.asistente_empezar_de_nuevo), tint = Tema.colores.tinta)
                }
            }
        }
        if (estado.viaje.nombre.isNotEmpty() && !bajo) {
            Text(estado.viaje.nombre, style = Tema.texto.chico, color = Tema.colores.apagado, modifier = Modifier.padding(horizontal = Tema.espacios.l))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                estado.cargando -> Cargando()
                // sin haber podido traerlo no se muestra la bienvenida: parecería que se borró
                !estado.abierto && c.burbujas.isEmpty() && c.falla != null -> Text(
                    stringResource(R.string.asistente_sin_conversacion), style = Tema.texto.cuerpo, color = Tema.colores.apagado,
                    textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = Tema.espacios.l),
                )
                else -> Conversado(estado, acciones, ::enviar)
            }
        }
        Column(
            Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l).padding(bottom = Tema.espacios.m),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
        ) {
            c.falla?.let { falla ->
                Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(stringResource(textoDe(falla)), style = Tema.texto.cuerpo, color = Tema.colores.error)
                    if (falla.reintentable) ChipDeAccion(stringResource(R.string.asistente_reintentar), acciones.alReintentar)
                }
            }
            if (estado.noSeBorro) Text(stringResource(R.string.asistente_no_se_borro), style = Tema.texto.cuerpo, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (estado.hayPendientes) Text(stringResource(R.string.asistente_sin_sincronizar), style = Tema.texto.chico, color = Tema.colores.apagado)
            val campo: @Composable (Modifier) -> Unit = { m ->
                CampoDeTexto(
                    stringResource(R.string.asistente_campo), borrador, ::escribir, m,
                    unaLinea = false, ayuda = stringResource(R.string.asistente_ayuda_del_campo), largoMaximo = Conversacion.MAX_TEXTO,
                )
            }
            val boton: @Composable (Modifier) -> Unit = { m ->
                BotonPrincipal(stringResource(R.string.asistente_enviar), { enviar(borrador) }, m, habilitado = borrador.isNotBlank() && estado.puedeEnviar)
            }
            if (bajo || LocalDensity.current.fontScale < 1.3f) {
                Row(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalAlignment = Alignment.CenterVertically) {
                    campo(Modifier.weight(1f))
                    // el botón común ocupa todo el ancho que le den
                    boton(Modifier.width(150.dp))
                }
            } else {
                campo(Modifier.fillMaxWidth())
                boton(Modifier.fillMaxWidth())
            }
        }
    }
    if (confirmando) {
        DialogoDeConfirmar(
            stringResource(R.string.asistente_borrar_titulo), stringResource(R.string.asistente_borrar_texto),
            seguir = stringResource(R.string.confirmar_conservar), salir = stringResource(R.string.confirmar_borrar),
            alSeguir = { confirmando = false }, alSalir = { confirmando = false; acciones.alBorrar() },
        )
    }
}

/**
 * La lista queda anclada a lo que se está leyendo: la respuesta crece por abajo sin mover la pantalla. Solo la sigue si ya
 * se estaba al final; al subir a leer se queda ahí, y al volver abajo (o al mandar algo) vuelve a seguirla.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Conversado(estado: AsistenteEstado, acciones: AccionesDelAsistente, enviar: (String) -> Unit) {
    val c = estado.conversacion
    val lista = rememberLazyListState()
    var alFinal by rememberSaveable { mutableStateOf(true) }
    // lo decide el dedo: mientras se desplaza, y al llegar abajo por cualquier medio
    LaunchedEffect(lista) {
        snapshotFlow { lista.isScrollInProgress to lista.canScrollForward }.collect { (moviendose, quedaAbajo) ->
            if (moviendose) alFinal = !quedaAbajo else if (!quedaAbajo) alFinal = true
        }
    }
    LaunchedEffect(c.pendiente?.idCliente) { if (c.respondiendo) alFinal = true }
    val haciendo = c.respondiendo && (c.actividad != null || c.burbujas.lastOrNull()?.rol == Rol.PERSONA)
    val cuantos = c.burbujas.size + (if (c.anterioresDesde != null) 1 else 0) + (if (haciendo) 1 else 0)
    // un desplazamiento de más se recorta solo: queda justo al final
    LaunchedEffect(c.burbujas, haciendo, c.actividad, alFinal, estado.tarjetas) { if (alFinal && c.burbujas.isNotEmpty()) lista.scrollToItem(cuantos - 1, Int.MAX_VALUE / 2) }
    // al abrirse el teclado se achica lo visible: si se estaba al final, se sigue viendo lo último
    LaunchedEffect(lista) {
        snapshotFlow { lista.layoutInfo.viewportSize.height }.collect {
            val total = lista.layoutInfo.totalItemsCount
            if (alFinal && total > 1) lista.scrollToItem(total - 1, Int.MAX_VALUE / 2)
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
        state = lista,
        // la última burbuja no queda pegada al campo
        contentPadding = PaddingValues(vertical = Tema.espacios.m),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.s, if (c.burbujas.isNotEmpty()) Alignment.Bottom else Alignment.Top),
    ) {
        if (c.burbujas.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = Tema.espacios.l), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                    Text(stringResource(R.string.asistente_vacio_titulo), style = Tema.texto.tituloDeBarra, color = Tema.colores.tinta, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.asistente_vacio_ayuda), style = Tema.texto.cuerpo, color = Tema.colores.apagado)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
                        for (s in sugerencias(estado.viaje.momento)) {
                            val texto = stringResource(s)
                            ChipDeAccion(texto, { enviar(texto) }, habilitado = estado.puedeEnviar)
                        }
                    }
                }
            }
        } else {
            if (c.anterioresDesde != null) {
                item(key = "anteriores") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ChipDeAccion(stringResource(R.string.asistente_anteriores), acciones.alCargarAnteriores, habilitado = !estado.cargandoAnteriores)
                    }
                }
            }
            // la tarjeta va bajo la última burbuja de su mensaje
            val ultimaDe = c.burbujas.associateBy { it.idCliente }
            items(c.burbujas, key = { b: Burbuja -> "${b.idCliente}-${b.rol}" }) { burbuja ->
                Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                    BurbujaDelChat(burbuja)
                    if (ultimaDe[burbuja.idCliente] === burbuja) {
                        for (p in c.propuestas.filter { it.idCliente == burbuja.idCliente }) {
                            val tarjeta = estado.tarjetas[p.id] ?: continue
                            TarjetaDeCambio(tarjeta, p.estado, p.tipo, p.id in estado.guardando, estado.problemas[p.id], { acciones.alConfirmar(p.id) }, { acciones.alCancelar(p.id) })
                        }
                    }
                }
            }
            if (haciendo) {
                item(key = "haciendo") {
                    Text(stringResource(textoDe(c.actividad)), style = Tema.texto.chico, color = Tema.colores.apagado, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        }
    }
}

private fun sugerencias(momento: MomentoDelViaje): List<Int> = when (momento) {
    MomentoDelViaje.EN_CURSO -> listOf(R.string.asistente_curso_1, R.string.asistente_curso_2, R.string.asistente_curso_3, R.string.asistente_curso_4)
    MomentoDelViaje.CERRADO -> listOf(R.string.asistente_cerrado_1, R.string.asistente_cerrado_2, R.string.asistente_cerrado_3, R.string.asistente_cerrado_4)
    MomentoDelViaje.PLANIFICADO -> listOf(R.string.asistente_planificado_1, R.string.asistente_planificado_2, R.string.asistente_planificado_3)
}

private fun textoDe(actividad: Actividad?): Int = when (actividad) {
    null -> R.string.asistente_pensando
    Actividad.REVISANDO_EL_VIAJE -> R.string.asistente_haciendo_viaje
    Actividad.BUSCANDO_GASTOS -> R.string.asistente_haciendo_buscar
    Actividad.SUMANDO -> R.string.asistente_haciendo_sumar
    Actividad.MIRANDO_EL_PRESUPUESTO -> R.string.asistente_haciendo_presupuesto
    Actividad.CALCULANDO_EL_EFECTIVO -> R.string.asistente_haciendo_efectivo
    Actividad.MIRANDO_EL_MAPA -> R.string.asistente_haciendo_mapa
    Actividad.PREPARANDO_EL_CAMBIO -> R.string.asistente_haciendo_cambio
}

private fun textoDe(falla: FallaDelChat): Int = when (falla) {
    FallaDelChat.SIN_RED -> R.string.asistente_falla_red
    FallaDelChat.NO_DISPONIBLE, FallaDelChat.SATURADO -> R.string.asistente_falla_ocupado_servidor
    FallaDelChat.OCUPADO -> R.string.asistente_falla_ocupado
    FallaDelChat.MUY_LARGO -> R.string.asistente_falla_largo
    FallaDelChat.CORTADA -> R.string.asistente_falla_cortada
    FallaDelChat.INESPERADA -> R.string.asistente_falla_otra
    FallaDelChat.NO_REINTENTABLE -> R.string.asistente_falla_no_reintentable
    FallaDelChat.OTRA_PERSONA -> R.string.asistente_falla_persona
    FallaDelChat.DESHABILITADO -> R.string.asistente_falla_apagado
    FallaDelChat.REVOCADO -> R.string.asistente_falla_revocado
    FallaDelChat.APP_DESACTUALIZADA -> R.string.asistente_falla_version
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno { AsistentePantalla(AsistenteEstado(cargando = false, viaje = ViajeDelChat("Brasil 2027 🌴")), AccionesDelAsistente()) }
