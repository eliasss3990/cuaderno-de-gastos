// Hoy: lo gastado en el día contra lo previsto y los últimos gastos de toda la familia (o, sin gastos, el aviso de
// cómo empezar). Las partes viven en `partes/`.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.foundation.lazy.rememberLazyListState
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.itemCargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import androidx.compose.foundation.lazy.items
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FranjaDeCerrado
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.TarjetaDeResumenFinal
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Espera
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.EsperaDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.LocalSoloLectura
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FranjaDeCopia
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ConPestanasDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.espacioBajoLosBotones
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AbajoDeLaLista
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FilaDeGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes.TarjetaDelDia
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IndicadorDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDeHoy(
    val alCargarGasto: () -> Unit = {},
    /** Null: el asistente no está disponible. */
    val alAbrirAsistente: (() -> Unit)? = null,
    /** Cambiar de viaje; null mientras no haya a cuál (el título no se ofrece como tocable). */
    val alElegirViaje: (() -> Unit)? = null,
    val alIrA: (Int) -> Unit = {},
    val alDeshacerGasto: () -> Unit = {},
    val alAbrirGasto: (String) -> Unit = {},
    val alAbrirPapelera: () -> Unit = {},
    /** En la copia de un viaje revocado, volver a la pantalla que ofrece unirse. */
    val alSalirDeLaCopia: () -> Unit = {},
    val alProbarAhora: () -> Unit = {},
    val alDescartarPlan: () -> Unit = {},
    val alActualizar: () -> Unit = {},
    /** Un toque en un atajo: registra el gasto. */
    val alTocarAtajo: (String) -> Unit = {},
)

private val margenDelVacio = 32.dp


@Composable
fun HoyPantalla(estado: HoyEstado, acciones: AccionesDeHoy, aviso: AvisoDeGastos? = null, soloLectura: Boolean = false, versionNueva: String? = null, hayQueActualizar: Boolean = false, alVerCerrado: (() -> Unit)? = null, alVerResumenFinal: (() -> Unit)? = null, alVerResumenDelDia: (() -> Unit)? = null, atajoEnCurso: Boolean = false) = CompositionLocalProvider(LocalSoloLectura provides soloLectura) {
    ConPestanasDelViaje(0, acciones.alIrA, Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
            BarraSuperior(if (estado.descargando || estado.noSePudoLeer) stringResource(R.string.tu_viaje) else estado.titulo, alTocarTitulo = acciones.alElegirViaje, descripcionDelTitulo = stringResource(R.string.hoy_cambiar_de_viaje)) {
                // en la copia ya lo dice la franja, y el indicador largo le quitaría lugar al nombre
                if (!soloLectura && estado.sincronizacion.isNotEmpty()) IndicadorDeSincronizacion(estado.sincronizacion, estado.tono)
            }
            if (soloLectura) FranjaDeCopia(acciones.alSalirDeLaCopia)
            if (!soloLectura && alVerCerrado != null) FranjaDeCerrado(alVerCerrado)
            if (!soloLectura && alVerCerrado != null && alVerResumenFinal != null) TarjetaDeResumenFinal(alVerResumenFinal)
            // el botón de cargar flota sobre la lista, justo encima de las pestañas (crezcan o no con la letra)
            val listo = rememberCuerpoListo()
            // el scroll se guarda aparte: mientras la lista no se compone (un cuadro) no se pierde la posición
            val desplazamiento = rememberLazyListState()
            Box(Modifier.weight(1f).fillMaxWidth()) {
            if (estado.cargando || !listo) Cargando() else LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l), state = desplazamiento) {
                // la tarjeta del día va siempre: a primera hora es cuando más sirve ver cuánto hay para hoy
                item { Spacer(Modifier.height(Tema.espacios.xs)) }
                // con el servidor rechazando esta versión se ofrece aunque no se sepa cuál es la nueva, y con el viaje sin bajar
                if (versionNueva != null || hayQueActualizar) {
                    item {
                        TextButton(acciones.alActualizar, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(
                                versionNueva?.let { stringResource(R.string.actualizar_hay_una, it) } ?: stringResource(R.string.actualizar_hay_que),
                                color = Tema.colores.principal, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                if (estado.descargando || estado.noSePudoLeer) {
                    item {
                        if (estado.descargando) {
                            EsperaDelViaje(estado.espera, acciones.alProbarAhora)
                        } else {
                            Text(stringResource(R.string.no_se_pudo_leer), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))
                        }
                    }
                    return@LazyColumn
                }
                if (!soloLectura && (estado.planPendiente || estado.planRechazado)) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(bottom = Tema.espacios.s)) {
                            Text(stringResource(if (estado.planRechazado) R.string.hoy_plan_rechazado else R.string.hoy_plan_pendiente), style = Tema.texto.aviso, color = Tema.colores.aviso)
                            if (estado.planRechazado) TextButton(acciones.alDescartarPlan, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.entendido), color = Tema.colores.principal) }
                        }
                    }
                }
                val antes = estado.antes
                if (antes != null) {
                    antesDeSalir(antes, soloLectura, acciones.alAbrirGasto)
                    item { Spacer(Modifier.height(espacioBajoLosBotones())) }
                    return@LazyColumn
                }
                item { TarjetaDelDia(estado, alVerResumenDelDia) }
                items(estado.alertas) { a -> TarjetaDeAlerta(a) { acciones.alIrA(2) } }
                // un toque registra el gasto; en una copia solo se mira (no hay con qué registrar)
                if (!soloLectura && estado.atajos.isNotEmpty()) item { FilaDeAtajos(estado.atajos, !atajoEnCurso, acciones.alTocarAtajo) }
                if (estado.gastos.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(top = margenDelVacio, start = 20.dp, end = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📒", fontSize = 48.sp, modifier = Modifier.clearAndSetSemantics {})
                            if (!soloLectura) Text(stringResource(R.string.hoy_vacio_titulo), style = Tema.texto.grande.copy(fontSize = 22.sp), color = Tema.colores.tinta, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
                            Text(stringResource(if (soloLectura) R.string.copia_hoy_vacio else R.string.hoy_vacio_texto), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.padding(top = if (soloLectura) Tema.espacios.m else 0.dp))
                        }
                    }
                    item { Spacer(Modifier.height(espacioBajoLosBotones())) }
                } else {
                    item {
                        Text(
                            stringResource(R.string.hoy_ultimos), style = Tema.texto.rotulo.copy(fontSize = 13.sp), color = Tema.colores.apagado,
                            modifier = Modifier.padding(top = Tema.espacios.m, bottom = Tema.espacios.xs).semantics { heading() },
                        )
                    }
                    itemsIndexed(estado.gastos, key = { _, g -> g.id }) { i, g -> FilaDeGasto(g, ultima = i == estado.gastos.lastIndex) { acciones.alAbrirGasto(g.id) } }
                    // que el último gasto no quede tapado por el botón de cargar
                    item { Spacer(Modifier.height(espacioBajoLosBotones())) }
                }
            }
            // sin el viaje leído no hay con qué cargar un gasto
            if (!estado.cargando && listo && !estado.descargando && !estado.noSePudoLeer) {
                AbajoDeLaLista(aviso, acciones.alDeshacerGasto, estado.enPapelera, acciones.alAbrirPapelera, acciones.alCargarGasto, Modifier.align(Alignment.BottomCenter), soloLectura, acciones.alAbrirAsistente)
            }
            }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, titulo = "Brasil 2027 🌴", sincronizacion = "Al día"), AccionesDeHoy()) }
