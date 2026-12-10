// El resumen final: cuatro láminas que se deslizan, con su barra de progreso arriba.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.launch
import android.widget.Toast
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.Composable
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenFinalDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.CalculoDelViajeViewModel
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.LocalModoSerio
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Los fondos de las cuatro láminas (de arriba hacia abajo). El texto es blanco: todos tienen que dar al menos 4,5:1. */
internal val FONDOS_DE_LAMINA = listOf(
    Color(0xFF245B7F) to Color(0xFF2E7D6B),
    Color(0xFF592B82) to Color(0xFF1F4E79),
    Color(0xFF1E7B3E) to Color(0xFF1F4E79),
    Color(0xFFB4532A) to Color(0xFF5B2A86),
)

/** El velo de las tarjetas: oscurece el fondo, así el texto blanco se lee mejor que sobre el fondo solo. */
internal val VELO_DE_TARJETA = Color.Black.copy(alpha = 0.18f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ResumenFinalPantalla(estado: ResumenFinalEstado, alCompartir: suspend (ImageBitmap, Int) -> Unit = { _, _ -> }, alFallar: () -> Unit = {}) {
    val pager = rememberPagerState { estado.laminas.size }
    val capas = estado.laminas.map { rememberGraphicsLayer() }
    val alcance = rememberCoroutineScope()
    val descripcion = stringResource(R.string.final_lamina_de, pager.currentPage + 1, estado.laminas.size)
    BarrasDelSistemaClaras()
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            Box(Modifier.fillMaxSize()) {
                // se graba solo la lámina: el botón de compartir queda afuera de la imagen
                Box(
                    Modifier.fillMaxSize().drawWithContent {
                        capas[i].record { this@drawWithContent.drawContent() }
                        drawLayer(capas[i])
                    },
                ) { LaminaVista(estado.laminas[i], FONDOS_DE_LAMINA[i % FONDOS_DE_LAMINA.size]) }
                Button(
                    onClick = { alcance.launch {
                        val imagen = runCatching { capas[i].toImageBitmap() }.getOrNull()
                        // el fallo al preparar la imagen y el fallo al compartirla se avisan igual, sin cerrar la app
                        if (imagen == null || runCatching { alCompartir(imagen, i + 1) }.isFailure) alFallar()
                    } },
                    Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(Tema.espacios.l).fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF14213D)),
                ) { Text(stringResource(R.string.final_compartir), style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)) }
            }
        }
        // la barra de progreso queda fija arriba mientras se desliza
        Row(
            Modifier.systemBarsPadding().padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.s).fillMaxWidth().semantics { contentDescription = descripcion },
            horizontalArrangement = Arrangement.spacedBy(Tema.espacios.xs),
        ) {
            for (i in estado.laminas.indices) {
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = if (i <= pager.currentPage) 1f else 0.35f)))
            }
        }
    }
}

/** Cuántos resúmenes finales hay dibujados: en una transición pueden convivir dos, y las barras vuelven recién al irse el último. */
private var resumenesALaVista = 0

/** Sobre las láminas oscuras, la hora y los íconos del sistema van claros; al salir vuelven oscuros, como en toda la app. */
@Composable
private fun BarrasDelSistemaClaras() {
    val vista = LocalView.current
    DisposableEffect(vista) {
        val barras = vista.context.actividad()?.window?.let { WindowCompat.getInsetsController(it, vista) }
        resumenesALaVista++
        barras?.isAppearanceLightStatusBars = false
        barras?.isAppearanceLightNavigationBars = false
        onDispose {
            if (--resumenesALaVista == 0) {
                barras?.isAppearanceLightStatusBars = true
                barras?.isAppearanceLightNavigationBars = true
            }
        }
    }
}

private tailrec fun Context.actividad(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.actividad()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LaminaVista(l: Lamina, fondo: Pair<Color, Color>) {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(fondo.first, fondo.second))).systemBarsPadding().verticalScroll(rememberScrollState())
            // abajo, lo que ocupa el botón de compartir: lo último de la lámina no queda tapado ni con letra grande
            .padding(start = Tema.espacios.l, end = Tema.espacios.l, top = Tema.espacios.xl + Tema.espacios.l, bottom = 56.dp + Tema.espacios.l * 2 + Tema.espacios.xl),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
    ) {
        Text(l.rotulo, style = TextStyle(fontSize = 14.sp, letterSpacing = 2.sp, color = Color.White))
        Text(l.titular, style = TextStyle(fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Black, color = Color.White), modifier = Modifier.semantics { heading() })
        if (l.emojis.isNotEmpty()) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
                for (e in l.emojis.take(8)) Text(e, fontSize = 44.sp, textAlign = TextAlign.Center)
            }
        }
        for (t in l.tarjetas) Tarjeta(t)
        l.pie?.let { Text(it, style = TextStyle(fontSize = 16.sp, fontWeight = if (l.tarjetas.isEmpty()) FontWeight.Bold else FontWeight.Normal, color = Color.White)) }
    }
}

@Composable
private fun Tarjeta(t: TarjetaDeLamina) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(VELO_DE_TARJETA).padding(Tema.espacios.l),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
    ) {
        t.titulo?.let { Text(it, style = TextStyle(fontSize = 16.sp, color = Color.White)) }
        for (linea in t.lineas) {
            if (linea.derecha == null) {
                Text(linea.izquierda, style = TextStyle(fontSize = if (linea.grande) 32.sp else 18.sp, fontWeight = if (linea.grande) FontWeight.Black else FontWeight.Bold, color = Color.White))
            } else {
                Column {
                    Text(linea.izquierda, style = TextStyle(fontSize = 15.sp, color = Color.White))
                    Text(linea.derecha, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White))
                }
            }
        }
        t.nota?.let { Text(it, style = TextStyle(fontSize = 15.sp, color = Color.White)) }
    }
}

/** Calcula el resumen del viaje y lo muestra; sin gastos (o si no se pudo leer) lo dice en vez de dejar la pantalla vacía. */
@Composable
fun ResumenFinalRuta(vm: CalculoDelViajeViewModel<ResumenFinalDelViaje>) {
    val d by vm.dato.collectAsState()
    val serio = LocalModoSerio.current
    val estado = remember(d.valor, serio) { d.valor?.let { ArmadoDeResumenFinal.armar(it, serio) } }
    val contexto = LocalContext.current
    val titulo = stringResource(R.string.final_compartir_titulo)
    val fallo = stringResource(R.string.final_no_se_pudo_compartir)
    if (estado != null) {
        ResumenFinalPantalla(
            estado,
            alCompartir = { imagen, numero ->
                val archivo = withContext(Dispatchers.IO) { CompartirLamina.guardar(contexto, imagen.asAndroidBitmap(), numero) }
                val abierto = archivo != null && runCatching { contexto.startActivity(CompartirLamina.intencion(contexto, archivo, titulo)) }.isSuccess
                if (!abierto) Toast.makeText(contexto, fallo, Toast.LENGTH_SHORT).show()
            },
            alFallar = { Toast.makeText(contexto, fallo, Toast.LENGTH_SHORT).show() },
        )
    } else if (d.cargando) {
        Box(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding(), contentAlignment = Alignment.Center) { Cargando() }
    } else if (!d.cargando) {
        Box(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding().padding(Tema.espacios.l), contentAlignment = Alignment.Center) {
            Text(
                stringResource(if (d.noSePudoLeer) R.string.final_no_se_pudo else R.string.final_sin_gastos),
                style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center,
            )
        }
    }
}
