// Hoy: lo gastado en el día contra lo previsto y los últimos gastos de toda la familia (o, sin gastos, el aviso de
// cómo empezar). Las partes viven en `partes/`.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonFlotante
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BotonDeBarra
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes.Fichas
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes.TarjetasDeHoy
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeAbajo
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
    /** Null en la copia: la ficha de lo que falta pagar no se toca. */
    val alVerFijos: (() -> Unit)? = null,
)

private val margenDelVacio = 32.dp


@Composable
fun HoyPantalla(estado: HoyEstado, acciones: AccionesDeHoy, aviso: AvisoDeGastos? = null, soloLectura: Boolean = false, versionNueva: String? = null, hayQueActualizar: Boolean = false, alVerCerrado: (() -> Unit)? = null, alVerResumenFinal: (() -> Unit)? = null, alVerResumenDelDia: (() -> Unit)? = null, atajoEnCurso: Boolean = false) = CompositionLocalProvider(LocalSoloLectura provides soloLectura) {
    ConPestanasDelViaje(0, acciones.alIrA, Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
            // con letra grande no entran en la misma línea el título, el indicador y los botones
            val letraGrande = LocalDensity.current.fontScale >= 1.3f
            BarraSuperior(if (estado.descargando || estado.noSePudoLeer) stringResource(R.string.tu_viaje) else estado.titulo, alTocarTitulo = acciones.alElegirViaje, descripcionDelTitulo = stringResource(R.string.hoy_cambiar_de_viaje)) {
                // en la copia ya lo dice la franja, y el indicador largo le quitaría lugar al nombre
                if (!soloLectura && !letraGrande && estado.sincronizacion.isNotEmpty()) IndicadorDeSincronizacion(estado.sincronizacion, estado.tono)
                if (!estado.cargando && !estado.descargando && !estado.noSePudoLeer) {
                    val enPapelera = estado.enPapelera
                    BotonDeBarra(R.drawable.ic_papelera, if (enPapelera > 0) pluralStringResource(R.plurals.papelera_con_gastos, enPapelera, enPapelera) else stringResource(R.string.papelera_titulo), acciones.alAbrirPapelera, enPapelera)
                    val asistente = acciones.alAbrirAsistente
                    if (!soloLectura && asistente != null) BotonDeBarra(R.drawable.ic_asistente, stringResource(R.string.asistente_titulo), asistente)
                }
            }
            if (letraGrande && !soloLectura && estado.sincronizacion.isNotEmpty()) Box(Modifier.padding(horizontal = Tema.espacios.l)) { IndicadorDeSincronizacion(estado.sincronizacion, estado.tono) }
            if (soloLectura) FranjaDeCopia(acciones.alSalirDeLaCopia)
            if (!soloLectura && alVerCerrado != null) FranjaDeCerrado(alVerCerrado)
            if (!soloLectura && alVerCerrado != null && alVerResumenFinal != null) TarjetaDeResumenFinal(alVerResumenFinal)
            val listo = rememberCuerpoListo()
            // el scroll se guarda aparte: mientras la lista no se compone (un cuadro) no se pierde la posición
            val desplazamiento = rememberLazyListState()
            Box(Modifier.weight(1f).fillMaxWidth()) {
            val compacto = LocalConfiguration.current.screenHeightDp < 640 || LocalDensity.current.fontScale >= 1.3f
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
                    antesDeSalir(antes, estado, soloLectura, acciones.alAbrirGasto, acciones.alVerFijos)
                    item { Spacer(Modifier.height(Tema.espacios.l)) }
                    return@LazyColumn
                }
                item { TarjetasDeHoy(estado, alVerResumenDelDia) }
                items(estado.alertas) { a -> TarjetaDeAlerta(a) { acciones.alIrA(2) } }
                item { Fichas(estado.efectivo, estado.porPagar, paraSalir = false, acciones.alVerFijos) }
                // con poco alto o letra grande los atajos van en la lista, para no comerse la pantalla
                if (compacto && !soloLectura && estado.atajos.isNotEmpty()) item { Box(Modifier.padding(top = Tema.espacios.m)) { FilaDeAtajos(estado.atajos, !atajoEnCurso, acciones.alTocarAtajo) } }
                if (estado.gastos.isEmpty()) {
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
                    itemsIndexed(estado.gastos, key = { _, g -> g.id }) { i, g -> FilaDeGasto(g, ultima = i == estado.gastos.lastIndex) { acciones.alAbrirGasto(g.id) } }
                    // que el último gasto no quede tapado por el botón de cargar
                    item { Spacer(Modifier.height(Tema.espacios.l)) }
                }
            }
            }
            // sin el viaje leído no hay con qué cargar un gasto
            if (!estado.cargando && listo && !estado.descargando && !estado.noSePudoLeer) {
                val conAtajos = estado.antes == null && estado.atajos.isNotEmpty()
                ZonaDeAbajo(aviso, acciones, soloLectura) { if (conAtajos) FilaDeAtajos(estado.atajos, !atajoEnCurso, acciones.alTocarAtajo) }
            }
    }
}

/** El aviso y, sobre las pestañas, los atajos y el botón de cargar (en una copia solo se mira). */
@Composable
private fun ZonaDeAbajo(aviso: AvisoDeGastos?, acciones: AccionesDeHoy, soloLectura: Boolean, atajos: @Composable () -> Unit) {
    val ancho = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp)
    AvisoDeAbajo(aviso, acciones.alDeshacerGasto, ancho.padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.xs))
    if (soloLectura) return
    val alto = LocalConfiguration.current.screenHeightDp
    Column(
        Modifier.fillMaxWidth().background(Tema.colores.superficie, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).then(ancho).padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.m),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
    ) {
        if (alto >= 640 && LocalDensity.current.fontScale < 1.3f) atajos()
        BotonFlotante(stringResource(R.string.hoy_cargar), acciones.alCargarGasto, Modifier.fillMaxWidth())
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, titulo = "Brasil 2027 🌴", sincronizacion = "Al día"), AccionesDeHoy()) }
