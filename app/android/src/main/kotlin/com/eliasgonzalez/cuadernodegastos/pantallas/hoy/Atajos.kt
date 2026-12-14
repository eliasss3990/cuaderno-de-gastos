// La zona de abajo de Hoy: los atajos (un toque registra el gasto) y el botón de cargar, fijos sobre las pestañas.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeAtajos
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Hasta tres en una fila, del mismo alto; con letra grande, uno debajo del otro. */
@Composable
fun FilaDeAtajos(atajos: List<AtajoEnPantalla>, habilitado: Boolean, alTocar: (String) -> Unit) {
    val visibles = atajos.take(CargaDeAtajos.MAXIMO)
    if (LocalDensity.current.fontScale >= 1.3f) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            for (a in visibles) Atajo(a, habilitado, alTocar, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            for (a in visibles) Atajo(a, habilitado, alTocar, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Atajo(a: AtajoEnPantalla, habilitado: Boolean, alTocar: (String) -> Unit, modifier: Modifier) {
    val descripcion = stringResource(R.string.atajo_registrar, a.nombre, a.monto)
    Column(
        modifier.heightIn(min = 54.dp).clip(Tema.formas.campo).background(Tema.colores.superficie).border(1.dp, Tema.colores.bordeDeCampo, Tema.formas.campo)
            .clickable(enabled = habilitado, role = Role.Button, onClick = { alTocar(a.id) }).semantics(mergeDescendants = true) { contentDescription = descripcion }
            .padding(Tema.espacios.s),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("${a.emoji} ${a.nombre}", style = Tema.texto.fuerte, color = if (habilitado) Tema.colores.tinta else Tema.colores.apagado, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(a.monto, style = Tema.texto.chico, color = Tema.colores.apagado)
    }
}
