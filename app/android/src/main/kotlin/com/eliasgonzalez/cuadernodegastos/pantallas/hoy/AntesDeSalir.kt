// Hoy mientras falta para salir: cuánto falta, lo que ya está comprometido y los gastos de preparación.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.ui.platform.LocalDensity
import com.eliasgonzalez.cuadernodegastos.ui.tema.colorDeLaEscala
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FilaDeGasto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraDeProgreso
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

fun LazyListScope.antesDeSalir(a: AntesEnPantalla, soloLectura: Boolean, alAbrirGasto: (String) -> Unit) {
    item {
        Tarjeta {
            Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {}) {
                Text(a.faltan, style = Tema.texto.grande, color = Tema.colores.tinta)
                Text(a.empieza, style = Tema.texto.cuerpo, color = Tema.colores.apagado)
            }
        }
    }
    if (a.plan.isNotEmpty()) {
        item {
            Column(Modifier.padding(top = Tema.espacios.m)) {
                Tarjeta(titulo = stringResource(R.string.antes_plan)) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
                        for (p in a.plan) Moneda(p)
                    }
                }
            }
        }
    }
    item {
        Text(
            stringResource(R.string.antes_preparacion), style = Tema.texto.rotulo, color = Tema.colores.apagado,
            modifier = Modifier.padding(top = Tema.espacios.m, bottom = Tema.espacios.xs).semantics { heading() },
        )
    }
    if (a.preparacion.isEmpty()) {
        item { Text(stringResource(if (soloLectura) R.string.antes_sin_preparacion_copia else R.string.antes_sin_preparacion), style = Tema.texto.cuerpo, color = Tema.colores.apagado) }
    } else {
        itemsIndexed(a.preparacion, key = { _, g -> g.id }) { i, g -> FilaDeGasto(g, ultima = i == a.preparacion.lastIndex) { alAbrirGasto(g.id) } }
    }
}

@Composable
private fun Moneda(p: PlanEnPantalla) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
        for (r in p.renglones) {
            // con letra grande, uno debajo del otro (lado a lado se parten las palabras)
            if (LocalDensity.current.fontScale >= 1.3f) {
                Column {
                    Text(r.nombre, style = Tema.texto.cuerpo, color = Tema.colores.tinta)
                    Text(r.monto, style = Tema.texto.fuerte, color = Tema.colores.tinta)
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                    Text(r.nombre, style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
                    Text(r.monto, style = Tema.texto.fuerte, color = Tema.colores.tinta)
                }
            }
        }
        val porcentaje = p.porcentaje
        Text(if (porcentaje == null) p.comprometido else "${p.comprometido} · $porcentaje\u00a0%", style = Tema.texto.aviso, color = Tema.colores.apagado)
        if (porcentaje != null) {
            if (p.nivel == Nivel.SUPERADO) Text(stringResource(R.string.antes_pasado), style = Tema.texto.etiqueta, color = Tema.colores.error)
            BarraDeProgreso(porcentaje.coerceIn(0, 100) / 100f, colorDeLaEscala(p.nivel ?: Nivel.BIEN, porcentaje))
        }
    }
}
