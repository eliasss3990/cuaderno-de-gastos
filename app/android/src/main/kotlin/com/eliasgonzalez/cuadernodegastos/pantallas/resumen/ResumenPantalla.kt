// Resumen del viaje: el uso del tope y, de a una moneda, en qué, quién y cuándo se gastó.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.SelectorDeSegmentos
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.itemCargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeAbajo
import androidx.compose.ui.Alignment
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes.TarjetaDeLugar
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes.pestanaDeEfectivo
import com.eliasgonzalez.cuadernodegastos.pantallas.efectivo.AccionesDeEfectivo
import com.eliasgonzalez.cuadernodegastos.pantallas.efectivo.HojaDeEfectivo
import com.eliasgonzalez.cuadernodegastos.pantallas.efectivo.HojaDeMovimiento
import androidx.compose.runtime.key
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ConPestanasDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.EsperaDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FranjaDeCopia
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.LocalSoloLectura
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes.TarjetaDeFijos
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes.TarjetaDeFilas
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes.TarjetaDePagos
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes.TarjetaDelTope
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes.TarjetaPorDia
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeOpcion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeResumen(
    val alIrA: (Int) -> Unit = {},
    val alElegirMoneda: (String) -> Unit = {},
    val alProbarAhora: () -> Unit = {},
    val alSalirDeLaCopia: () -> Unit = {},
    val alElegirPestana: (Int) -> Unit = {},
    /** En «En qué se va»: 0 categoría, 1 lugar, 2 quién, 3 pago. */
    val alElegirVista: (Int) -> Unit = {},
    /** Recibe las coordenadas o el nombre del lugar. */
    val alAbrirMapa: (String) -> Unit = {},
    val alAbrirGasto: (String) -> Unit = {},
    /** Abre o cierra los gastos de un lugar. */
    val alAbrirLugar: (String) -> Unit = {},
    val alDeshacer: () -> Unit = {},
)

@Composable
fun ResumenPantalla(estado: ResumenEstado, moneda: String?, acciones: AccionesDeResumen, soloLectura: Boolean = false, pestana: Int = 0, lugaresAbiertos: List<String> = emptyList(), aviso: AvisoDeGastos? = null, efectivoHoja: HojaDeMovimiento? = null, accionesDeEfectivo: AccionesDeEfectivo = AccionesDeEfectivo(), viajeCerrado: Boolean = false, vista: Int = 0) = CompositionLocalProvider(LocalSoloLectura provides soloLectura) {
    efectivoHoja?.let { HojaDeEfectivo(it, accionesDeEfectivo) }
    val detalle = estado.detalles.firstOrNull { it.codigo == moneda } ?: estado.detalles.firstOrNull { it.codigo == estado.monedaInicial } ?: estado.detalles.firstOrNull()
    ConPestanasDelViaje(2, acciones.alIrA, Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.pestana_resumen))
        if (soloLectura) FranjaDeCopia(acciones.alSalirDeLaCopia)
        // con el mismo ancho cómodo que las tarjetas de abajo (en horizontal o tablet quedan centrados)
        Box(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l).padding(bottom = Tema.espacios.s)) {
            SelectorDeSegmentos(
                listOf(stringResource(R.string.resumen_totales), stringResource(R.string.resumen_lugares), stringResource(R.string.resumen_efectivo)),
                pestana, acciones.alElegirPestana,
            )
        }
        // cada pestaña recuerda hasta dónde se bajó
        val desplazamientos = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
        val listo = rememberCuerpoListo()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(pestana) {
            // mientras carga no se compone la lista (así el scroll guardado de cada pestaña no se pierde) y se ve el círculo
            if ((estado.cargando || !listo) && !estado.noSePudoLeer && !estado.descargando) Cargando() else LazyColumn(
                Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
                verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
                state = desplazamientos[pestana],
            ) {
                if (estado.noSePudoLeer) {
                    item { Text(stringResource(R.string.no_se_pudo_leer), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp)) }
                    return@LazyColumn
                }
                if (estado.descargando) {
                    item { EsperaDelViaje(estado.espera, acciones.alProbarAhora) }
                    return@LazyColumn
                }
                if (pestana == 2) {
                    // con el viaje cerrado no se cargan movimientos (la ingesta los rechaza)
                    pestanaDeEfectivo(estado.efectivo, accionesDeEfectivo.alAbrir, puedeCargar = !soloLectura && !viajeCerrado, alAbrirMovimiento = accionesDeEfectivo.alAbrirMovimiento)
                    item(key = "final-efectivo") { Box(Modifier.heightIn(min = Tema.espacios.xs)) }
                    return@LazyColumn
                }
                if (pestana == 0) {
                    item(key = "tope") { TarjetaDelTope(estado.topes) }
                    if (estado.fijos.isNotEmpty()) item(key = "fijos") { TarjetaDeFijos(estado.fijos) }
                } else {
                    if (detalle != null && vista != 1) {
                        item(key = "moneda") {
                            Column {
                                Text(stringResource(R.string.resumen_dia_a_dia), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.semantics { heading() })
                                Text(stringResource(R.string.resumen_dia_a_dia_explica), style = Tema.texto.aviso, color = Tema.colores.apagado)
                                if (estado.detalles.size > 1) {
                                    val chips = @Composable { m: Modifier -> estado.detalles.forEach { d -> ChipDeOpcion(d.nombre, d.codigo == detalle.codigo, { acciones.alElegirMoneda(d.codigo) }, m, llenar = true) } }
                                    val abajo = Modifier.fillMaxWidth().padding(top = Tema.espacios.s).selectableGroup()
                                    if (LocalDensity.current.fontScale >= 1.3f || estado.detalles.size > 2) {
                                        Column(abajo, verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) { chips(Modifier.fillMaxWidth()) }
                                    } else {
                                        Row(abajo, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) { chips(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                        if (detalle.vacio == null) item(key = "dias-${detalle.codigo}") { TarjetaPorDia(detalle) }
                    }
                    item(key = "vistas") { ChipsDeVista(vista, acciones.alElegirVista) }
                    when (vista) {
                        1 -> {
                            if (estado.lugares.isEmpty()) {
                                item(key = "sin-lugares") { Text(stringResource(R.string.lugares_vacio), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = Tema.espacios.l)) }
                            }
                            // con prefijo: un lugar llamado como otra clave de la lista no la rompe
                            items(estado.lugares, key = { "lugar:${it.clave}" }) {
                                // "ver todos" se guarda junto con lo abierto: sobrevive al cambio de pestaña
                                val completo = "todos:${it.clave}"
                                TarjetaDeLugar(it, it.clave in lugaresAbiertos, completo in lugaresAbiertos, { acciones.alAbrirLugar(completo) }, { acciones.alAbrirLugar(it.clave) }, acciones.alAbrirMapa, acciones.alAbrirGasto)
                            }
                        }
                        // todas las monedas a la vez: el selector de moneda no las filtra
                        3 -> item(key = "pagos") {
                            if (estado.pagos.isNotEmpty()) TarjetaDePagos(estado.pagos) else SinDatos(stringResource(R.string.resumen_sin_pagos))
                        }
                        else -> item(key = "filas-$vista") {
                            when {
                                detalle == null || detalle.vacio != null -> SinDatos(detalle?.vacio ?: stringResource(R.string.resumen_sin_pagos))
                                vista == 2 -> TarjetaDeFilas(stringResource(R.string.resumen_por_integrante, detalle.plural), detalle.integrantes)
                                else -> TarjetaDeFilas(stringResource(R.string.resumen_por_categoria, detalle.plural), detalle.categorias)
                            }
                        }
                    }
                }
                item(key = "final") { Box(Modifier.heightIn(min = Tema.espacios.xs)) }
            }
            }
            // lo que se mandó a la papelera desde un detalle abierto acá, con su deshacer
            AvisoDeAbajo(aviso, acciones.alDeshacer, Modifier.align(Alignment.BottomCenter).widthIn(max = 600.dp).fillMaxWidth().padding(Tema.espacios.l))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipsDeVista(vista: Int, alElegir: (Int) -> Unit) {
    val nombres = listOf(R.string.resumen_por_que_categoria, R.string.resumen_por_que_lugar, R.string.resumen_por_que_quien, R.string.resumen_por_que_pago)
    FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        nombres.forEachIndexed { i, n -> ChipDeOpcion(stringResource(n), vista == i, { alElegir(i) }) }
    }
}

@Composable
private fun SinDatos(texto: String) = Tarjeta { Text(texto, style = Tema.texto.cuerpo, color = Tema.colores.apagado) }
