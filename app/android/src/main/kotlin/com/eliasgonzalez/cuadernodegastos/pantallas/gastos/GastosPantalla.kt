// Gastos: los del viaje (o los de la preparación) día por día, con lo gastado cada día; tocar uno abre su detalle.
package com.eliasgonzalez.cuadernodegastos.pantallas.gastos

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijosEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.AvisoDeFijos
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijosContenido
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonFlotante
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.SelectorDeSegmentos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.parteDeTarjeta
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ZonaDeAbajo
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.BotonesDeLista
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.itemCargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FranjaDeCerrado
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.EsperaDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.LocalSoloLectura
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FranjaDeCopia
import androidx.compose.runtime.CompositionLocalProvider
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ConPestanasDelViaje
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FilaDeGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IndicadorDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDeGastos(
    val alElegirPestana: (Int) -> Unit = {},
    val alAbrirGasto: (String) -> Unit = {},
    val alCargarGasto: () -> Unit = {},
    /** Null: el asistente no está disponible. */
    val alAbrirAsistente: (() -> Unit)? = null,
    val alIrA: (Int) -> Unit = {},
    val alDeshacer: () -> Unit = {},
    val alAbrirPapelera: () -> Unit = {},
    val alBuscar: () -> Unit = {},
    val alSalirDeLaCopia: () -> Unit = {},
    val alProbarAhora: () -> Unit = {},
    val alNuevoFijo: () -> Unit = {},
    val alAbrirFijo: (String) -> Unit = {},
    val alPagarFijo: (String) -> Unit = {},
    val alDeshacerFijo: () -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun GastosPantalla(estado: GastosEstado, pestana: Int, acciones: AccionesDeGastos, aviso: AvisoDeGastos? = null, soloLectura: Boolean = false, alVerCerrado: (() -> Unit)? = null, elegido: String? = null, panel: (@Composable () -> Unit)? = null, fijos: FijosEstado = FijosEstado(), fijosCerrado: Boolean = false) = CompositionLocalProvider(LocalSoloLectura provides soloLectura) {
    val dias = if (pestana == 0) estado.delViaje else estado.preparacion
    val cuerpo: @Composable ColumnScope.() -> Unit = {
        BarraSuperior(stringResource(R.string.pestana_gastos)) {
            if (!soloLectura && estado.sincronizacion.isNotEmpty()) IndicadorDeSincronizacion(estado.sincronizacion, estado.tono)
            if (!estado.cargando && !estado.descargando && !estado.noSePudoLeer) BotonesDeLista(estado.enPapelera, acciones.alAbrirPapelera, acciones.alAbrirAsistente.takeUnless { soloLectura })
        }
        if (soloLectura) FranjaDeCopia(acciones.alSalirDeLaCopia)
        if (!soloLectura && alVerCerrado != null) FranjaDeCerrado(alVerCerrado)
        // el selector y el buscador con el mismo ancho cómodo que la lista (en horizontal o tablet quedan centrados)
        Column(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp)) {
            SelectorDeSegmentos(
                listOf(stringResource(R.string.gastos_del_viaje), stringResource(R.string.gastos_preparacion), stringResource(R.string.gastos_fijos)),
                pestana, acciones.alElegirPestana, Modifier.padding(horizontal = Tema.espacios.l),
            )
            // la búsqueda: un campo que lleva a su propia pantalla
            if (pestana != 2 && !estado.descargando && !estado.noSePudoLeer) CampoParaBuscar(acciones.alBuscar)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // una lista por pestaña: cambiar de pestaña no anima filas que se van y vienen (no quedan encimadas)
            // cada pestaña recuerda hasta dónde se bajó
            val desplazamientos = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
            val listo = rememberCuerpoListo()
            key(pestana) {
            val desplazamiento = desplazamientos[pestana]
            // en horizontal o tablet, un ancho cómodo de lectura y centrado
            if (estado.cargando || !listo) Cargando() else if (pestana == 2 && !estado.descargando) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(Tema.espacios.l), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
                    FijosContenido(fijos, true, acciones.alAbrirFijo, acciones.alPagarFijo, soloLectura, fijosCerrado)
                }
            } else LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l), state = desplazamiento) {
                // la preparación se explica y se suma (quien entra por primera vez no sabe qué es)
                if (pestana == 1 && estado.antesDe != null) {
                    item(key = "explicacion") {
                        Column(
                            Modifier.fillMaxWidth().padding(top = Tema.espacios.m, bottom = Tema.espacios.s).background(Tema.colores.principalSuave, Tema.formas.tarjeta)
                                .padding(Tema.espacios.m),
                            verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs),
                        ) {
                            Text(stringResource(R.string.gastos_preparacion_explica, estado.antesDe), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta)
                            estado.totalPreparacion?.let {
                                Text(stringResource(R.string.gastos_preparacion_total, it), style = Tema.texto.fuerte, color = Tema.colores.tinta)
                            }
                        }
                    }
                }
                if (estado.noSePudoLeer) {
                    item { Text(stringResource(R.string.no_se_pudo_leer), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp)) }
                } else if (estado.descargando) {
                    item { EsperaDelViaje(estado.espera, acciones.alProbarAhora) }
                } else if (pestana == 1 && estado.antesDe == null && !estado.cargando) {
                    item { Text(stringResource(R.string.gastos_sin_inicio), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp)) }
                } else if (pestana != 2 && !estado.cargando && dias.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(top = 32.dp, start = 20.dp, end = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📒", fontSize = 48.sp, modifier = Modifier.clearAndSetSemantics {})
                            Text(
                                stringResource(
                                    when {
                                        soloLectura -> R.string.copia_lista_vacia
                                        pestana == 0 -> R.string.gastos_vacio_viaje
                                        else -> R.string.gastos_vacio_preparacion
                                    },
                                ),
                                style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
                for (d in dias) {
                    // el día queda fijo arriba mientras se recorren sus gastos (se sabe de qué día es cada fila)
                    stickyHeader(key = "dia-${d.dia}") {
                        // el día y su total, leídos juntos como encabezado
                        // con letra grande el total baja a otro renglón en vez de partir el día
                        FlowRow(
                            Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null).fillMaxWidth().background(Tema.colores.fondo).padding(top = Tema.espacios.m, bottom = Tema.espacios.xs).semantics(mergeDescendants = true) { heading() },
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(d.titulo, style = Tema.texto.rotulo.copy(fontSize = 13.sp), color = Tema.colores.apagado)
                            Text(d.totales, style = Tema.texto.rotulo.copy(fontSize = 13.sp), color = Tema.colores.tinta)
                        }
                    }
                    itemsIndexed(d.gastos, key = { _, g -> g.id }) { i, g ->
                        // al irse o volver de la papelera, la fila se anima (se ve qué cambió)
                        // sin fundidos: la que se va desaparece y las de abajo suben (nunca encimadas); la primera carga aparece entera
                        Column(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null).parteDeTarjeta(i == 0, i == d.gastos.lastIndex)) { FilaDeGasto(g, ultima = i == d.gastos.lastIndex, alTocar = { acciones.alAbrirGasto(g.id) }, elegida = g.id == elegido) }
                    }
                }
                item { Spacer(Modifier.height(Tema.espacios.l)) }
            }
            // al desplazar, una línea (encima de todo, también del día fijo) marca dónde la lista pasa por debajo de las pestañas
            if (desplazamiento.canScrollBackward) HorizontalDivider(color = Tema.colores.linea)
            }
        }
        if (!estado.cargando && !estado.descargando && !estado.noSePudoLeer) {
            if (pestana == 2) AvisoDeFijos(fijos, acciones.alDeshacerFijo)
            val enFijos = pestana == 2
            ZonaDeAbajo(
                aviso, acciones.alDeshacer,
                if (soloLectura || (enFijos && (fijosCerrado || fijos.cargando || fijos.noSePudoLeer))) null else ({
                    if (enFijos) BotonPrincipal("＋  " + stringResource(R.string.fijos_nuevo), acciones.alNuevoFijo)
                    else BotonFlotante(stringResource(R.string.hoy_cargar), acciones.alCargarGasto, Modifier.fillMaxWidth())
                }),
            )
        }
    }
    ConPestanasDelViaje(1, acciones.alIrA, Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        if (panel == null) {
            cuerpo()
        } else {
            // pantalla ancha: la lista a la izquierda y el gasto elegido a la derecha
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(0.4f).fillMaxHeight(), content = cuerpo)
                VerticalDivider(color = Tema.colores.linea)
                Box(Modifier.weight(0.6f).fillMaxHeight()) { panel() }
            }
        }
    }
}

/** El panel derecho de Gastos sin ningún gasto elegido. */
@Composable
fun SinGastoElegido() {
    Box(Modifier.fillMaxSize().padding(Tema.espacios.xl), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.gastos_elegir_uno), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
    }
}

/** Parece un campo de texto, pero al tocarlo se abre Buscar (ahí se escribe). */
@Composable
private fun CampoParaBuscar(alTocar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.s).heightIn(min = 48.dp)
            .background(Tema.colores.superficie, Tema.formas.chip).border(1.dp, Tema.colores.linea, Tema.formas.chip)
            .clickable(role = Role.Button, onClick = alTocar).padding(horizontal = Tema.espacios.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s),
    ) {
        Text("🔍", style = Tema.texto.cuerpo, modifier = Modifier.clearAndSetSemantics {})
        Text(stringResource(R.string.buscar_entrar), style = Tema.texto.cuerpo, color = Tema.colores.apagado)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno {
    GastosPantalla(
        GastosEstado(
            cargando = false, sincronizacion = "Al día",
            delViaje = listOf(
                DiaEnPantalla(
                    "2027-02-18", "JUEVES 18 FEB", "₲ 250.000 · R$ 150,40",
                    listOf(GastoEnPantalla("1", "🍽️", "#FDE3D3", "Almuerzo en familia", "Restaurante Do Porto · Crédito", "🦁 Papá · 13:48", "R$ 137,50", "BRL", false)),
                ),
            ),
        ),
        0, AccionesDeGastos(),
    )
}
