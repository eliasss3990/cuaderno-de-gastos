// El resumen del día: se abre a mano desde Hoy (la app no manda notificaciones).
package com.eliasgonzalez.cuadernodegastos.pantallas.resumendeldia

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenDelDia
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.CalculoDelViajeViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.LocalModoSerio
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraDeProgreso
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.colorDeLaEscala

/** Calcula el resumen del día y lo muestra; si no se pudo leer lo dice en vez de dejar la pantalla vacía. */
@Composable
fun ResumenDelDiaRuta(vm: CalculoDelViajeViewModel<ResumenDelDia>, alVolver: () -> Unit) {
    val d by vm.dato.collectAsState()
    val serio = LocalModoSerio.current
    val frases = stringArrayResource(R.array.dia_frases)
    val estado = remember(d.valor, serio) { d.valor?.let { ArmadoDeResumenDelDia.armar(it, serio, frases) } }
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.resumen_dia_barra), IconoDeBarra.VOLVER, alVolver)
        when {
            estado != null -> ResumenDelDiaPantalla(estado)
            d.cargando -> Cargando()
            !d.cargando -> Box(Modifier.fillMaxSize().padding(Tema.espacios.l), contentAlignment = Alignment.Center) {
                Text(stringResource(if (d.noSePudoLeer) R.string.resumen_dia_no_se_pudo else R.string.resumen_dia_sin_viaje), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun ResumenDelDiaPantalla(e: ResumenDelDiaEstado) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Tema.espacios.l),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        e.emoji?.let { Text(it, fontSize = 56.sp) }
        Text(e.titulo, style = Tema.texto.tituloDeBarra, color = Tema.colores.tinta, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        e.frase?.let { Text(it, style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center) }
        if (e.vacio) {
            Text(stringResource(R.string.resumen_dia_vacio), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Tema.espacios.l))
        } else {
            Tarjeta(Modifier.fillMaxWidth(), titulo = stringResource(R.string.resumen_dia_gastaron)) {
                for (t in e.totales) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.nombre, style = Tema.texto.chico, color = Tema.colores.apagado, modifier = Modifier.weight(1f))
                        Text(t.monto, style = Tema.texto.grande, color = Tema.colores.tinta)
                    }
                }
                Text(e.cuenta, style = Tema.texto.chico, color = Tema.colores.apagado)
            }
            if (e.previstos.isNotEmpty()) {
                Tarjeta(Modifier.fillMaxWidth(), titulo = stringResource(R.string.resumen_dia_previsto)) {
                    for (p in e.previstos) {
                        Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(p.texto, style = Tema.texto.chico, color = Tema.colores.apagado, modifier = Modifier.weight(1f))
                                Text("${p.porcentaje} %", style = Tema.texto.chico.copy(fontWeight = FontWeight.Bold), color = if (p.nivel == Nivel.BIEN) Tema.colores.apagado else colorDeLaEscala(p.nivel, p.porcentaje))
                            }
                            BarraDeProgreso(p.porcentaje / 100f, colorDeLaEscala(p.nivel, p.porcentaje))
                        }
                    }
                }
            }
            if (e.masPesaron.isNotEmpty()) {
                Tarjeta(Modifier.fillMaxWidth(), titulo = stringResource(R.string.resumen_dia_mas_peso)) {
                    for (l in e.masPesaron) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                            Text(l.emoji, fontSize = 22.sp)
                            Text(l.titulo, style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
                            Text(l.monto, style = Tema.texto.fuerte, color = Tema.colores.tinta)
                        }
                    }
                }
            }
        }
    }
}
