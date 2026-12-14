// Hoy mientras falta para salir: cuánto falta, lo que ya está comprometido y los gastos de preparación.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.parteDeTarjeta
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Carrusel
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.colorSobreOscuro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.pistaSobreOscuro
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes.Fichas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

fun LazyListScope.antesDeSalir(a: AntesEnPantalla, estado: HoyEstado, soloLectura: Boolean, alAbrirGasto: (String) -> Unit, alVerFijos: (() -> Unit)?) {
    item {
        Carrusel(
            listOfNotNull<@Composable ColumnScope.() -> Unit>(
                {
                    Column(Modifier.semantics(mergeDescendants = true) {}) {
                        Text(a.faltan, style = Tema.texto.portada, color = Tema.colores.superficie)
                        Text(a.empieza, style = Tema.texto.cuerpo, color = Tema.colores.superficie)
                    }
                },
                if (a.plan.isEmpty()) null else ({
                    Text(stringResource(R.string.antes_plan), style = Tema.texto.etiqueta, color = Tema.colores.superficie, modifier = Modifier.semantics { heading() })
                    for (p in a.plan) Moneda(p)
                }),
                if (a.porDia.isEmpty()) null else ({
                    Column(Modifier.semantics(mergeDescendants = true) {}) {
                        Text("Lo previsto por día", style = Tema.texto.etiqueta, color = Tema.colores.superficie)
                        for (monto in a.porDia) Text(monto, style = Tema.texto.portada, color = Tema.colores.superficie)
                        Text("El tope menos fijos y preparación, repartido entre los días del viaje", style = Tema.texto.chico, color = Tema.colores.superficie)
                    }
                }),
            ),
        )
    }
    item { Fichas(estado.efectivo, estado.porPagar, paraSalir = true, alVerFijos) }
    item {
        Text(
            stringResource(R.string.antes_preparacion), style = Tema.texto.tituloDeTarjeta, color = Tema.colores.tinta,
            modifier = Modifier.padding(top = Tema.espacios.l, bottom = Tema.espacios.s).semantics { heading() },
        )
    }
    if (a.preparacion.isEmpty()) {
        item { Text(stringResource(if (soloLectura) R.string.antes_sin_preparacion_copia else R.string.antes_sin_preparacion), style = Tema.texto.cuerpo, color = Tema.colores.apagado) }
    } else {
        itemsIndexed(a.preparacion, key = { _, g -> g.id }) { i, g -> Column(Modifier.parteDeTarjeta(i == 0, i == a.preparacion.lastIndex)) { FilaDeGasto(g, ultima = i == a.preparacion.lastIndex) { alAbrirGasto(g.id) } } }
    }
}

@Composable
private fun Moneda(p: PlanEnPantalla) {
    val claro = Tema.colores.superficie
    Column(Modifier.fillMaxWidth().padding(top = Tema.espacios.m).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
        for (r in p.renglones) {
            // con letra grande, uno debajo del otro (lado a lado se parten las palabras)
            if (LocalDensity.current.fontScale >= 1.3f) {
                Column {
                    Text(r.nombre, style = Tema.texto.cuerpo, color = claro)
                    Text(r.monto, style = Tema.texto.fuerte, color = claro)
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                    Text(r.nombre, style = Tema.texto.cuerpo, color = claro, modifier = Modifier.weight(1f))
                    Text(r.monto, style = Tema.texto.fuerte, color = claro)
                }
            }
        }
        val porcentaje = p.porcentaje
        Text(if (porcentaje == null) p.comprometido else "${p.comprometido} · $porcentaje\u00a0%", style = Tema.texto.aviso, color = claro)
        if (porcentaje != null) {
            if (p.nivel == Nivel.SUPERADO) Text(stringResource(R.string.antes_pasado), style = Tema.texto.etiqueta, color = claro)
            BarraDeProgreso(porcentaje.coerceIn(0, 100) / 100f, colorSobreOscuro(p.nivel ?: Nivel.BIEN, porcentaje), pista = pistaSobreOscuro)
        }
    }
}
