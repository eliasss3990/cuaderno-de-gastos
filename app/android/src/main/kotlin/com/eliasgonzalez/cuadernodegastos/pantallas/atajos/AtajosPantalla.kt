// La lista de atajos del viaje y la hoja para editar uno.
package com.eliasgonzalez.cuadernodegastos.pantallas.atajos

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.FormaDeCategoria
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.EstadoVacio
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeBorrar
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.SelectorDePago
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.SelectorDeMoneda
import androidx.compose.runtime.getValue
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.HojaDeApp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.colorDe
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeOpcion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.AvisoBreve
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeAtajos(
    val alVolver: () -> Unit = {},
    val alAbrir: (String) -> Unit = {},
    val alCambiarNombre: (String) -> Unit = {},
    val alElegirMoneda: (String) -> Unit = {},
    val alCambiarMonto: (String) -> Unit = {},
    val alElegirCategoria: (String) -> Unit = {},
    val alElegirMetodo: (String) -> Unit = {},
    val alCambiarLugar: (String) -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alBorrar: () -> Unit = {},
    val alCerrarHoja: () -> Unit = {},
    val alSeguirEditando: () -> Unit = {},
    val alDescartar: () -> Unit = {},
    val alMover: (String, Int) -> Unit = { _, _ -> },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtajosPantalla(estado: AtajosEstado, acciones: AccionesDeAtajos, soloLectura: Boolean = false) {
    val listo = rememberCuerpoListo()
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.atajos_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            if (estado.noSePudoLeer) Text(stringResource(R.string.fijo_no_se_pudo_abrir), style = Tema.texto.cuerpo, color = Tema.colores.apagado)
            if (estado.cargando || !listo) Cargando()
            if (!estado.cargando && listo && !estado.noSePudoLeer) {
                if (estado.atajos.isEmpty()) {
                    EstadoVacio("⚡", stringResource(R.string.atajos_vacio))
                } else {
                    Tarjeta {
                        estado.atajos.forEachIndexed { i, a ->
                            if (i > 0) HorizontalDivider(color = Tema.colores.linea)
                            FilaDeAtajo(a, if (soloLectura) null else ({ acciones.alAbrir(a.id) }))
                        }
                    }
                    Text(stringResource(R.string.atajos_explica), style = Tema.texto.aviso, color = Tema.colores.apagado)
                }
            }
        }
        estado.mensaje?.takeIf { estado.hoja == null }?.let { m ->
            Box(Modifier.fillMaxWidth().padding(horizontal = Tema.espacios.l)) {
                AvisoBreve(stringResource(m), salioMal = m != R.string.atajo_borrado, accion = null, alTocarAccion = {})
            }
        }
    }
    estado.hoja?.let { h ->
        var borrando by rememberSaveable { mutableStateOf(false) }
        // mientras guarda o con cambios sin guardar no se deja ocultar: con cambios se pregunta
        HojaDeApp(alCerrar = acciones.alCerrarHoja, protegida = h.enviando || h.hayCambios) {
            ContenidoDeLaHoja(h, acciones, estado.atajos.indexOfFirst { it.id == h.id }, estado.atajos.size, alPedirBorrar = { borrando = true })
        }
        // los diálogos van afuera de la hoja: adentro se dibujan de borde a borde, distintos a los de las demás pantallas
        if (h.preguntar) {
            DialogoDeConfirmar(
                stringResource(R.string.plan_salir_titulo), stringResource(R.string.atajo_salir_texto), stringResource(R.string.plan_seguir), stringResource(R.string.plan_salir),
                alSeguir = acciones.alSeguirEditando, alSalir = acciones.alDescartar,
            )
        }
        if (borrando) {
            DialogoDeBorrar(
                stringResource(R.string.atajo_borrar_titulo, h.nombre), stringResource(R.string.atajo_borrar_texto),
                alConservar = { borrando = false }, alBorrar = { borrando = false; acciones.alBorrar() },
            )
        }
    }
}

@Composable
private fun FilaDeAtajo(a: AtajoEnLista, alTocar: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).let { if (alTocar == null) it else it.clickable(role = Role.Button, onClick = alTocar) }
            .semantics(mergeDescendants = alTocar != null) {}.padding(Tema.espacios.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoRedondo(a.emoji, colorDe(a.color), forma = FormaDeCategoria)
        Column(Modifier.weight(1f).padding(start = Tema.espacios.m)) {
            Text(a.nombre, style = Tema.texto.fuerte, color = Tema.colores.tinta)
            if (a.detalle.isNotEmpty()) Text(a.detalle, style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
        Text(a.monto, style = Tema.texto.fuerte, color = Tema.colores.tinta)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContenidoDeLaHoja(h: HojaDeAtajo, acciones: AccionesDeAtajos, lugar: Int = -1, cuantos: Int = 0, alPedirBorrar: () -> Unit = {}) {
    val delNombre = h.error == R.string.atajo_falta_nombre
    val delMonto = h.error == R.string.atajo_falta_monto
    Column(
        Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(Tema.espacios.l),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
    ) {
        Text(stringResource(R.string.atajo_editar), style = Tema.texto.tituloDeBarra, color = Tema.colores.tinta)
        CampoDeTexto(stringResource(R.string.fijo_nombre), h.nombre, acciones.alCambiarNombre, mayusculas = true, accion = ImeAction.Next, largoMaximo = 100, error = h.error?.takeIf { delNombre }?.let { stringResource(it) })
        SelectorDeMoneda(h.monedas, h.moneda, acciones.alElegirMoneda)
        CampoDeTexto(
            stringResource(R.string.atajo_monto), h.monto, acciones.alCambiarMonto, accion = ImeAction.Next, teclado = KeyboardType.Decimal,
            error = h.error?.takeIf { delMonto }?.let { stringResource(it) },
        )
        if (h.categorias.isNotEmpty()) {
            Text(stringResource(R.string.atajo_categoria), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                for (c in h.categorias) ChipDeOpcion(c.nombre, c.id == h.categoria, { acciones.alElegirCategoria(c.id) }, emoji = c.emoji)
            }
        }
        Text(stringResource(R.string.atajo_como_pago), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
        SelectorDePago(h.metodo, acciones.alElegirMetodo)
        CampoDeTexto(stringResource(R.string.atajo_lugar), h.lugar, acciones.alCambiarLugar, mayusculas = true, accion = ImeAction.Done, largoMaximo = 100)
        if (h.id.isNotEmpty() && lugar >= 0 && cuantos > 1) {
            Text(stringResource(R.string.categoria_lugar_actual, lugar + 1, cuantos), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                BotonDeLugar(stringResource(R.string.categoria_subir), lugar > 0, Modifier.weight(1f)) { acciones.alMover(h.id, -1) }
                BotonDeLugar(stringResource(R.string.categoria_bajar), lugar < cuantos - 1, Modifier.weight(1f)) { acciones.alMover(h.id, 1) }
            }
        }
        h.error?.takeIf { !delNombre && !delMonto }?.let { Text(stringResource(it), style = Tema.texto.error, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        BotonPrincipal(stringResource(R.string.atajo_guardar), acciones.alGuardar, Modifier.fillMaxWidth(), accion = if (h.enviando) EstadoDeAccion.EN_CURSO else EstadoDeAccion.LISTA, textoEnCurso = stringResource(R.string.plan_guardando))
        BotonDePeligro(stringResource(R.string.atajo_borrar), { if (!h.enviando) alPedirBorrar() }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun BotonDeLugar(texto: String, habilitado: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val color = if (habilitado) Tema.colores.principal else Tema.colores.apagado
    OutlinedButton(alTocar, modifier.heightIn(min = Tema.medidas.altoDeBoton), enabled = habilitado, shape = Tema.formas.boton, border = BorderStroke(Tema.medidas.bordeDeBoton, color)) {
        Text(texto, style = Tema.texto.boton, color = color)
    }
}
