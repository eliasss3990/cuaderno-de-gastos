// El historial de un gasto: quién cambió qué y cuándo.
package com.eliasgonzalez.cuadernodegastos.pantallas.historial

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.HistorialDelGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.CalculoDelViajeViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.colorDe
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Calcula el historial y lo muestra; si el gasto ya no está o no se pudo leer, lo dice en vez de dejar la pantalla vacía. */
@Composable
fun HistorialRuta(vm: CalculoDelViajeViewModel<HistorialDelGasto>, alVolver: () -> Unit, ahoraMs: () -> Long = System::currentTimeMillis) {
    val d by vm.dato.collectAsState()
    val estado = remember(d.valor) { d.valor?.let { ArmadoDeHistorial.armar(it, ahoraMs()) } }
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.historial_titulo), IconoDeBarra.VOLVER, alVolver)
        when {
            estado != null -> HistorialPantalla(estado)
            d.cargando -> Cargando()
            !d.cargando -> Box(Modifier.fillMaxSize().padding(Tema.espacios.l), contentAlignment = Alignment.Center) {
                Text(stringResource(if (d.noSePudoLeer) R.string.historial_no_se_pudo else R.string.historial_sin_gasto), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun HistorialPantalla(e: HistorialEstado) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Tema.espacios.l), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
        Text(e.gasto, style = Tema.texto.chico, color = Tema.colores.apagado)
        Tarjeta(Modifier.fillMaxWidth()) {
            e.filas.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(color = Tema.colores.linea)
                // la frase y la hora se leen juntas, como una sola fila
                Row(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m), verticalAlignment = Alignment.Top) {
                    IconoRedondo(f.emoji, colorDe(f.fondo))
                    Column(Modifier.weight(1f)) {
                        Text(
                            buildAnnotatedString { for (t in f.frase) if (t.fuerte) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(t.texto) } else append(t.texto) },
                            style = Tema.texto.cuerpo, color = Tema.colores.tinta,
                        )
                        Text(f.cuando, style = Tema.texto.chico, color = Tema.colores.apagado)
                        if (f.sinEnviar) Text(stringResource(R.string.historial_sin_enviar), style = Tema.texto.chico, color = Tema.colores.error)
                    }
                }
            }
        }
    }
}
