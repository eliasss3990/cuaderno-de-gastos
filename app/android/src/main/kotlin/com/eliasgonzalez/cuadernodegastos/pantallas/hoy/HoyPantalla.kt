// Hoy: lo gastado en el día contra lo previsto y los últimos gastos de toda la familia (o, sin gastos, el aviso de
// cómo empezar). Las partes viven en `partes/`.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.foundation.lazy.LazyListScope
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.filasEnTarjeta
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.BarraDeLista
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ZonaDeAbajo
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.BotonesDeLista
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonFlotante
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes.Fichas
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes.TarjetasDeHoy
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
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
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
    /** Null en la copia: la ficha de lo que falta pagar no se toca. */
    val alVerFijos: (() -> Unit)? = null,
)

private val margenDelVacio = 32.dp
private const val ANCHO_PARA_DOS_COLUMNAS = 840


@Composable
fun HoyPantalla(estado: HoyEstado, acciones: AccionesDeHoy, aviso: AvisoDeGastos? = null, soloLectura: Boolean = false, versionNueva: String? = null, hayQueActualizar: Boolean = false, alVerCerrado: (() -> Unit)? = null, alVerResumenFinal: (() -> Unit)? = null, alVerResumenDelDia: (() -> Unit)? = null, atajoEnCurso: Boolean = false) = CompositionLocalProvider(LocalSoloLectura provides soloLectura) {
    ConPestanasDelViaje(0, acciones.alIrA, Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
            BarraDeLista(
                if (estado.descargando || estado.noSePudoLeer) stringResource(R.string.tu_viaje) else estado.titulo,
                // en la copia ya lo dice la franja, y el indicador largo le quitaría lugar al nombre
                if (soloLectura) "" else estado.sincronizacion, estado.tono, acciones.alElegirViaje, stringResource(R.string.hoy_cambiar_de_viaje),
            ) {
                if (!estado.cargando && !estado.descargando && !estado.noSePudoLeer) BotonesDeLista(estado.enPapelera, acciones.alAbrirPapelera, acciones.alAbrirAsistente.takeUnless { soloLectura })
            }
            if (soloLectura) FranjaDeCopia(acciones.alSalirDeLaCopia)
            if (!soloLectura && alVerCerrado != null) FranjaDeCerrado(alVerCerrado)
            if (!soloLectura && alVerCerrado != null && alVerResumenFinal != null) TarjetaDeResumenFinal(alVerResumenFinal)
            val listo = rememberCuerpoListo()
            // el scroll se guarda aparte: mientras la lista no se compone (un cuadro) no se pierde la posición
            val desplazamiento = rememberLazyListState()
            Box(Modifier.weight(1f).fillMaxWidth()) {
            val ventana = LocalConfiguration.current
            val compacto = ventana.screenHeightDp < 640 || LocalDensity.current.fontScale >= 1.3f
            // tableta apaisada: lo de hoy a la izquierda y los gastos a la derecha (en una columna no se veía ninguno)
            val dosColumnas = ventana.screenWidthDp >= ANCHO_PARA_DOS_COLUMNAS && ventana.screenWidthDp > ventana.screenHeightDp &&
                !estado.descargando && !estado.noSePudoLeer
            val atajosEnLaLista = compacto || dosColumnas
            val resumen: LazyListScope.() -> Unit = resumen@{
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
                    return@resumen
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
                    antesDeSalir(antes, estado, acciones.alVerFijos)
                    return@resumen
                }
                item { TarjetasDeHoy(estado, alVerResumenDelDia) }
                items(estado.alertas) { a -> TarjetaDeAlerta(a) { acciones.alIrA(2) } }
                item { Fichas(estado.efectivo, estado.porPagar, paraSalir = false, acciones.alVerFijos) }
                // con poco alto o letra grande los atajos van en la lista, para no comerse la pantalla
                if (atajosEnLaLista && !soloLectura && estado.atajos.isNotEmpty()) item { Box(Modifier.padding(top = Tema.espacios.m)) { FilaDeAtajos(estado.atajos, !atajoEnCurso, acciones.alTocarAtajo) } }
            }
            val gastos: LazyListScope.() -> Unit = {
                val antes = estado.antes
                if (antes != null) {
                    gastosDeAntesDeSalir(antes, soloLectura, acciones.alAbrirGasto)
                    item { Spacer(Modifier.height(Tema.espacios.l)) }
                } else if (estado.gastos.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(top = margenDelVacio, start = 20.dp, end = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📒", fontSize = 48.sp, modifier = Modifier.clearAndSetSemantics {})
                            if (!soloLectura) Text(stringResource(R.string.hoy_vacio_titulo), style = Tema.texto.grande.copy(fontSize = 22.sp), color = Tema.colores.tinta, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
                            Text(stringResource(if (soloLectura) R.string.copia_hoy_vacio else R.string.hoy_vacio_texto), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.padding(top = if (soloLectura) Tema.espacios.m else 0.dp))
                        }
                    }
                    item { Spacer(Modifier.height(Tema.espacios.l)) }
                } else {
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = Tema.espacios.m), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.hoy_ultimos), style = Tema.texto.tituloDeTarjeta, color = Tema.colores.tinta, modifier = Modifier.weight(1f).semantics { heading() })
                            TextButton({ acciones.alIrA(1) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.hoy_ver_todos), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                        }
                    }
                    filasEnTarjeta(estado.gastos, acciones.alAbrirGasto)
                    // que el último gasto no quede tapado por el botón de cargar
                    item { Spacer(Modifier.height(Tema.espacios.l)) }
                }
            }
            val columna = Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l)
            if (estado.cargando || !listo) {
                Cargando()
            } else if (dosColumnas) {
                Row(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.weight(1f).then(columna), state = desplazamiento, content = resumen)
                    LazyColumn(Modifier.weight(1f).then(columna), content = gastos)
                }
            } else {
                LazyColumn(columna, state = desplazamiento) {
                    resumen()
                    // sin el viaje leído, arriba ya se dijo por qué
                    if (!estado.descargando && !estado.noSePudoLeer) gastos()
                }
            }
            }
            // sin el viaje leído no hay con qué cargar un gasto
            if (!estado.cargando && listo && !estado.descargando && !estado.noSePudoLeer) {
                val conAtajos = estado.antes == null && estado.atajos.isNotEmpty()
                val alto = LocalConfiguration.current.screenHeightDp
                val apaisada = LocalConfiguration.current.screenWidthDp.let { it >= ANCHO_PARA_DOS_COLUMNAS && it > alto }
                val conLugar = alto >= 640 && LocalDensity.current.fontScale < 1.3f && !apaisada
                ZonaDeAbajo(
                    aviso, acciones.alDeshacerGasto,
                    if (soloLectura) null else ({
                        if (conAtajos && conLugar) FilaDeAtajos(estado.atajos, !atajoEnCurso, acciones.alTocarAtajo)
                        BotonFlotante(stringResource(R.string.hoy_cargar), acciones.alCargarGasto, Modifier.fillMaxWidth())
                    }),
                )
            }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, titulo = "Brasil 2027 🌴", sincronizacion = "Al día"), AccionesDeHoy()) }
