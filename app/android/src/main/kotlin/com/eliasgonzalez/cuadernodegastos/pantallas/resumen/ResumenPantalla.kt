// Resumen del viaje: el uso del tope y, de a una moneda, en qué, quién y cuándo se gastó.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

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
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.BarraDelViaje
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
)

@Composable
fun ResumenPantalla(estado: ResumenEstado, moneda: String?, acciones: AccionesDeResumen, soloLectura: Boolean = false) = CompositionLocalProvider(LocalSoloLectura provides soloLectura) {
    val detalle = estado.detalles.firstOrNull { it.codigo == moneda } ?: estado.detalles.firstOrNull { it.codigo == estado.monedaInicial } ?: estado.detalles.firstOrNull()
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.pestana_resumen))
        if (soloLectura) FranjaDeCopia(acciones.alSalirDeLaCopia)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
                verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
            ) {
                if (estado.noSePudoLeer) {
                    item { Text(stringResource(R.string.no_se_pudo_leer), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp)) }
                    return@LazyColumn
                }
                if (estado.descargando) {
                    item { EsperaDelViaje(estado.espera, acciones.alProbarAhora) }
                    return@LazyColumn
                }
                if (estado.cargando) return@LazyColumn
                item(key = "tope") { TarjetaDelTope(estado.topes) }
                if (estado.fijos.isNotEmpty()) item(key = "fijos") { TarjetaDeFijos(estado.fijos) }
                // todas las monedas a la vez: va antes del selector, que solo cambia lo que está debajo
                if (estado.pagos.isNotEmpty()) item(key = "pagos") { TarjetaDePagos(estado.pagos) }
                if (detalle != null) {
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
                    if (detalle.vacio != null) {
                        item(key = "vacio") { Tarjeta { Text(detalle.vacio, style = Tema.texto.cuerpo, color = Tema.colores.apagado) } }
                    } else {
                        item(key = "dias-${detalle.codigo}") { TarjetaPorDia(detalle) }
                        item(key = "categorias") { TarjetaDeFilas(stringResource(R.string.resumen_por_categoria, detalle.plural), detalle.categorias) }
                        item(key = "integrantes") { TarjetaDeFilas(stringResource(R.string.resumen_por_integrante, detalle.plural), detalle.integrantes) }
                    }
                }
                item(key = "final") { Box(Modifier.heightIn(min = Tema.espacios.xs)) }
            }
        }
        BarraDelViaje(activa = 2, alIrA = acciones.alIrA)
    }
}
