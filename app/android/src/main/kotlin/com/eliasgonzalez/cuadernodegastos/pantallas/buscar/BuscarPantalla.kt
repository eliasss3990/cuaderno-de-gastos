// Buscar gastos: el texto, los filtros y, abajo, lo encontrado con su total.
package com.eliasgonzalez.cuadernodegastos.pantallas.buscar

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.itemCargando
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.CriteriosDeBusqueda
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FilaDeGasto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.ElegirFecha
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeOpcion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeBuscar(
    val alVolver: () -> Unit = {},
    val alCambiarTexto: (String) -> Unit = {},
    val alTocarCategoria: (String) -> Unit = {},
    val alTocarIntegrante: (String) -> Unit = {},
    val alTocarMoneda: (String) -> Unit = {},
    val alTocarPago: (String) -> Unit = {},
    val alElegirDia: (String?) -> Unit = {},
    val alLimpiar: () -> Unit = {},
    val alAbrirGasto: (String) -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuscarPantalla(estado: BuscarEstado, acciones: AccionesDeBuscar, criterios: CriteriosDeBusqueda = estado.criterios) {
    var eligiendoDia by rememberSaveable { mutableStateOf(false) }
    // cerrados al entrar y al escribir: abiertos, junto con el teclado, no dejan ver lo encontrado
    var verFiltros by rememberSaveable { mutableStateOf(false) }
    val c = criterios
    val administradorDeFoco = LocalFocusManager.current
    // quien toca «Buscar» quiere escribir: el campo toma el foco una sola vez (no al volver de un gasto, ni si ya llega con texto)
    val foco = remember { FocusRequester() }
    var yaEnfoco by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding().imePadding()) {
        BarraSuperior(stringResource(R.string.buscar_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l)) {
            item {
                Column(Modifier.padding(top = Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
                    CampoDeTexto(
                        stringResource(R.string.buscar_campo), c.texto,
                        { if (it != c.texto) verFiltros = false; acciones.alCambiarTexto(it) },
                        ayuda = stringResource(R.string.buscar_ayuda), accion = ImeAction.Search, pedidoDeFoco = foco,
                    )
                    // acá, junto al campo: antes de que la lista lo dibuje no hay a qué darle el foco
                    LaunchedEffect(Unit) {
                        if (!yaEnfoco && c.texto.isEmpty()) foco.requestFocus()
                        yaEnfoco = true
                    }
                    if (!verFiltros) {
                        val activos = c.categorias.size + c.autores.size + listOfNotNull(c.moneda, c.pago, c.dia).size
                        // al abrirlos se cierra el teclado, que si no los tapa
                        TextButton({ administradorDeFoco.clearFocus(); verFiltros = true }, Modifier.heightIn(min = 48.dp)) {
                            Text(if (activos == 0) stringResource(R.string.buscar_mostrar) else pluralStringResource(R.plurals.buscar_mostrar_con, activos, activos), style = Tema.texto.fuerte, color = Tema.colores.principal)
                        }
                    } else Tarjeta(titulo = stringResource(R.string.buscar_filtros)) {
                        Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                            if (estado.categorias.isNotEmpty()) Grupo(R.string.buscar_categoria) {
                                for (o in estado.categorias) ChipDeOpcion(o.texto, o.id in c.categorias, { acciones.alTocarCategoria(o.id) }, emoji = o.emoji, desmarcable = true)
                            }
                            if (estado.integrantes.isNotEmpty()) Grupo(R.string.buscar_quien) {
                                for (o in estado.integrantes) ChipDeOpcion(o.texto, o.id in c.autores, { acciones.alTocarIntegrante(o.id) }, emoji = o.emoji, desmarcable = true)
                            }
                            if (estado.monedas.size > 1) Grupo(R.string.buscar_moneda) {
                                for (o in estado.monedas) ChipDeOpcion(o.texto, o.id == c.moneda, { acciones.alTocarMoneda(o.id) }, desmarcable = true)
                            }
                            Grupo(R.string.buscar_pago) {
                                for (o in estado.pagos) ChipDeOpcion(o.texto, o.id == c.pago, { acciones.alTocarPago(o.id) }, desmarcable = true)
                            }
                            Grupo(R.string.buscar_dia) {
                                ChipDeOpcion(estado.diaLeido ?: stringResource(R.string.buscar_cualquier_dia), c.dia != null, { eligiendoDia = true }, emoji = "📅")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
                                if (!c.vacio) TextButton(acciones.alLimpiar, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.buscar_limpiar), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                                TextButton({ verFiltros = false }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.buscar_ocultar), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                            }
                        }
                    }
                }
            }
            when {
                estado.noSePudoLeer -> item { Texto(R.string.no_se_pudo_leer) }
                estado.cargando -> itemCargando()
                c.vacio -> if (!estado.cargando) item { Texto(R.string.buscar_pide) }
                // el resultado llega un instante después de lo escrito: hasta entonces no se dice «nada»
                estado.criterios != c -> Unit
                estado.encontrados.isEmpty() -> item { Texto(R.string.buscar_nada) }
                else -> {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = Tema.espacios.m).background(Tema.colores.principalSuave, Tema.formas.tarjeta).padding(Tema.espacios.m)
                                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(pluralStringResource(R.plurals.buscar_resumen, estado.encontrados.size, estado.encontrados.size), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
                            estado.total?.let { Text(it, style = Tema.texto.monto, color = Tema.colores.tinta) }
                        }
                    }
                    itemsIndexed(estado.encontrados, key = { _, g -> g.id }) { i, g -> FilaDeGasto(g, ultima = i == estado.encontrados.lastIndex) { acciones.alAbrirGasto(g.id) } }
                    item { Spacer(Modifier.height(Tema.espacios.l)) }
                }
            }
        }
    }
    if (eligiendoDia) {
        ElegirFecha(c.dia, stringResource(R.string.listo), if (c.dia != null) stringResource(R.string.borrar) else null, { acciones.alElegirDia(it) }, titulo = stringResource(R.string.buscar_dia_pregunta)) { eligiendoDia = false }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Grupo(titulo: Int, chips: @Composable () -> Unit) {
    Text(stringResource(titulo), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) { chips() }
}

@Composable
private fun Texto(recurso: Int) {
    Text(stringResource(recurso), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp, start = 20.dp, end = 20.dp))
}
