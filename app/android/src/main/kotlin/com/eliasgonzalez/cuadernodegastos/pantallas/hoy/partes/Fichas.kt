// Las dos fichas chicas bajo las tarjetas: el efectivo que queda y lo que falta pagar de gastos fijos.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.PorPagarEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.SaldoEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun Fichas(efectivo: List<SaldoEnPantalla>, porPagar: PorPagarEnPantalla?, paraSalir: Boolean, alPorPagar: (() -> Unit)?) {
    if (efectivo.isEmpty() && porPagar == null) return
    Row(Modifier.fillMaxWidth().padding(top = Tema.espacios.m).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        if (efectivo.isNotEmpty()) {
            Ficha(Modifier.weight(1f), Tema.colores.superficie) {
                Text(if (paraSalir) "Efectivo para salir" else "Efectivo", style = Tema.texto.etiqueta, color = Tema.colores.apagado)
                efectivo.forEach { Text(it.monto, style = Tema.texto.fuerte, color = Tema.colores.tinta) }
            }
        }
        if (porPagar != null) {
            Ficha(Modifier.weight(1f), Tema.colores.avisoSuave, alPorPagar) {
                Text("Por pagar · ${porPagar.cuantos}", style = Tema.texto.etiqueta, color = Tema.colores.aviso)
                porPagar.montos.forEach { Text(it, style = Tema.texto.fuerte, color = Tema.colores.tinta) }
                Text(if (alPorPagar == null) "gastos fijos" else "gastos fijos ›", style = Tema.texto.chico, color = Tema.colores.aviso)
            }
        }
    }
}

@Composable
private fun Ficha(modifier: Modifier, fondo: Color, alTocar: (() -> Unit)? = null, contenido: @Composable ColumnScope.() -> Unit) {
    val base = modifier.fillMaxHeight().background(fondo, Tema.formas.campo).clip(Tema.formas.campo)
    Column((if (alTocar == null) base else base.clickable(role = Role.Button, onClick = alTocar)).padding(Tema.espacios.m).semantics(mergeDescendants = true) {}, content = contenido)
}
