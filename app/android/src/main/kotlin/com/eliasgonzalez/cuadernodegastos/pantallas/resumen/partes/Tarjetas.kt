// Las tarjetas del Resumen.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes

import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.ExperimentalFoundationApi
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.DetalleEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.FijoEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.FilaConBarra
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.PagoEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.TopeEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraDeProgreso
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.colorDeLaEscala

/** La línea entre filas (y arriba y abajo de la lista): sin ella, con montos en dos renglones no se sabe de cuál es cada uno. */
@Composable
private fun SeparadorDeFila() = HorizontalDivider(color = Tema.colores.linea)

private fun String.junto() = replace(' ', '\u00A0')

@Composable
private fun grande() = LocalDensity.current.fontScale >= 1.3f

/** Etiqueta a la izquierda y dato a la derecha; con letra grande, uno debajo del otro. */
@Composable
private fun Renglon(izquierda: @Composable (Modifier) -> Unit, derecha: @Composable () -> Unit) {
    if (grande()) {
        Column {
            izquierda(Modifier)
            derecha()
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            izquierda(Modifier.weight(1f).padding(end = Tema.espacios.s))
            derecha()
        }
    }
}

@Composable
fun TarjetaDelTope(topes: List<TopeEnPantalla>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
        Text(stringResource(if (topes.any { it.tope != null }) R.string.resumen_uso_del_tope else R.string.resumen_gastado), style = Tema.texto.tituloDeTarjeta, color = Tema.colores.tinta, modifier = Modifier.semantics { heading() })
        for (t in topes) Tarjeta {
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                if (t.vacia && topes.any { !it.vacia }) {
                    Text(stringResource(R.string.resumen_nada_todavia, t.plural), style = Tema.texto.aviso, color = Tema.colores.apagado)
                    return@Column
                }
                Text(t.plural, style = Tema.texto.etiqueta, color = Tema.colores.apagado)
                Text(t.total.junto(), style = Tema.texto.grande, color = Tema.colores.tinta)
                if (t.tope != null && t.porcentaje != null && t.nivel != null) {
                    Renglon({ Text(t.tope.junto(), style = Tema.texto.aviso, color = Tema.colores.apagado, modifier = it) }) {
                        Text("${t.porcentaje} %", style = Tema.texto.fuerte, color = if (t.nivel == Nivel.BIEN) Tema.colores.apagado else colorDeLaEscala(t.nivel, t.porcentaje))
                    }
                    BarraDeProgreso(t.porcentaje / 100f, colorDeLaEscala(t.nivel, t.porcentaje), Modifier.padding(vertical = Tema.espacios.xs))
                    t.resto?.let { Text(it, style = Tema.texto.fuerte, color = Tema.colores.tinta) }
                }
                if (t.partes.isNotEmpty()) Spacer(Modifier.height(Tema.espacios.s))
                t.partes.forEachIndexed { n, p ->
                    HorizontalDivider(Modifier.padding(vertical = Tema.espacios.xs), color = Tema.colores.linea)
                    Renglon({ Text(p.nombre, style = Tema.texto.aviso, color = Tema.colores.apagado, modifier = it) }) {
                        Text(p.monto.junto(), style = Tema.texto.aviso, color = Tema.colores.tinta)
                    }
                }
                if (t.partes.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = Tema.espacios.xs), color = Tema.colores.linea)
                t.faltaPagar?.let { Text(it, style = Tema.texto.aviso, color = Tema.colores.apagado, modifier = Modifier.padding(top = Tema.espacios.s)) }
                t.ritmo?.let { Text(it, style = Tema.texto.aviso, color = Tema.colores.tinta, modifier = Modifier.padding(top = Tema.espacios.xs)) }
            }
        }
    }
}

@Composable
fun TarjetaDeFilas(titulo: String, filas: List<FilaConBarra>) {
    Tarjeta(titulo = titulo) {
        filas.forEachIndexed { i, f ->
            SeparadorDeFila()
            Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {}) {
                Renglon({ m ->
                    Row(m) {
                        Text(f.emoji, style = Tema.texto.cuerpo, modifier = Modifier.padding(end = Tema.espacios.s).clearAndSetSemantics {})
                        Text(f.nombre, style = Tema.texto.cuerpo, color = Tema.colores.tinta)
                    }
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                        Text(f.monto.junto(), style = Tema.texto.monto, color = Tema.colores.tinta)
                        Text(f.porciento.junto(), style = Tema.texto.aviso, color = Tema.colores.apagado)
                    }
                }
                BarraDeProgreso(f.parte, Tema.colores.principal, Modifier.padding(top = Tema.espacios.xs))
            }
        }
        SeparadorDeFila()
    }
}

private const val DIAS_A_LA_VISTA = 7

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TarjetaPorDia(d: DetalleEnPantalla) {
    var todos by rememberSaveable { mutableStateOf(false) }
    // al plegar la lista la tarjeta se achica: se vuelve a mostrar desde arriba
    val arriba = remember { BringIntoViewRequester() }
    val alcance = rememberCoroutineScope()
    val hayMas = d.dias.size > DIAS_A_LA_VISTA
    Tarjeta(titulo = stringResource(if (hayMas && !todos) R.string.resumen_por_dia_ultimos else R.string.resumen_por_dia, d.plural)) {
        if (d.dias.isEmpty()) {
            Text(stringResource(R.string.resumen_sin_dias), style = Tema.texto.cuerpo, color = Tema.colores.apagado)
            return@Tarjeta
        }
        Box(Modifier.bringIntoViewRequester(arriba))
        d.previsto?.let { Text(stringResource(R.string.resumen_previsto, it.junto()), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.padding(bottom = Tema.espacios.s)) }
        (if (todos) d.dias else d.dias.take(DIAS_A_LA_VISTA)).forEachIndexed { i, dia ->
            SeparadorDeFila()
            Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.xs).semantics(mergeDescendants = true) {}) {
                Renglon({ Text(dia.rotulo, style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = it) }) {
                    Text(dia.monto.junto(), style = Tema.texto.monto, color = Tema.colores.tinta)
                }
                BarraDeProgreso(dia.parte, if (dia.contra == null) Tema.colores.principal else colorDeLaEscala(dia.nivel, dia.porcentaje), Modifier.padding(top = Tema.espacios.xs))
                dia.contra?.let {
                    Text(it, style = Tema.texto.aviso, color = if (dia.nivel == Nivel.BIEN) Tema.colores.apagado else Tema.colores.tinta, modifier = Modifier.padding(top = Tema.espacios.xs))
                }
            }
        }
        SeparadorDeFila()
        if (hayMas) {
            TextButton({
                todos = !todos
                if (!todos) alcance.launch { arriba.bringIntoView() }
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(if (todos) R.string.resumen_ver_menos else R.string.resumen_ver_todos), style = Tema.texto.fuerte, color = Tema.colores.principal)
            }
        }
        if (d.diaMasCaro != null) {
            Text(stringResource(if (d.incluyeHoy) R.string.resumen_en_todo_el_viaje_con_hoy else R.string.resumen_en_todo_el_viaje), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.padding(top = Tema.espacios.s))
            for (linea in listOfNotNull(d.diaMasCaro, d.promedio, d.dentro)) Text(linea, style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
    }
}

@Composable
fun TarjetaDePagos(pagos: List<PagoEnPantalla>) {
    Tarjeta(titulo = stringResource(R.string.resumen_por_pago)) {
        pagos.forEachIndexed { i, p ->
            SeparadorDeFila()
            Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {}) {
                // los montos de cada moneda van uno debajo del otro: entra cualquier nombre y cualquier monto
                Renglon({ Text(p.nombre, style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = it) }) {
                    Column(horizontalAlignment = if (grande()) Alignment.Start else Alignment.End) {
                        for ((_, monto) in p.montos) Text(monto.junto(), style = Tema.texto.monto, color = Tema.colores.tinta)
                    }
                }
            }
        }
        SeparadorDeFila()
    }
}

@Composable
fun TarjetaDeFijos(fijos: List<FijoEnPantalla>) {
    Tarjeta(titulo = stringResource(R.string.resumen_fijos)) {
        fijos.forEachIndexed { i, f ->
            SeparadorDeFila()
            Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {}) {
                Text(f.plural, style = Tema.texto.fuerte, color = Tema.colores.tinta)
                val filas = listOfNotNull(
                    R.string.resumen_fijos_total to f.total,
                    f.falta?.let { R.string.resumen_fijos_pagado to f.pagado },
                    f.falta?.let { R.string.resumen_fijos_falta to it },
                )
                filas.forEach { (nombre, monto) ->
                    HorizontalDivider(Modifier.padding(vertical = Tema.espacios.xs), color = Tema.colores.linea)
                    Renglon({ Text(stringResource(nombre), style = Tema.texto.aviso, color = Tema.colores.apagado, modifier = it) }) {
                        Text(monto.junto(), style = Tema.texto.monto, color = Tema.colores.tinta)
                    }
                }
                SeparadorDeFila()
                if (f.falta == null) Text(stringResource(R.string.resumen_fijos_pagados), style = Tema.texto.aviso, color = Tema.colores.apagado)
            }
        }
        SeparadorDeFila()
    }
}
