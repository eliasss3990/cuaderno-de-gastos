// Los atajos en Hoy: un toque registra el gasto.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilaDeAtajos(atajos: List<AtajoEnPantalla>, habilitado: Boolean, alTocar: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = Tema.espacios.m), verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
        Text(stringResource(R.string.atajos_titulo), style = Tema.texto.rotulo, color = Tema.colores.apagado, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            for (a in atajos) {
                val forma = Tema.formas.chip
                val descripcion = stringResource(R.string.atajo_registrar, a.nombre, a.monto)
                Text(
                    "${a.emoji} ${a.nombre} · ${a.monto}", style = Tema.texto.fuerte, color = if (habilitado) Tema.colores.principal else Tema.colores.apagado, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.heightIn(min = 48.dp).clip(forma).background(Tema.colores.superficie).border(BorderStroke(1.dp, Tema.colores.bordeDeCampo), forma)
                        .clickable(enabled = habilitado, role = Role.Button, onClick = { alTocar(a.id) }).semantics { contentDescription = descripcion }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }
    }
}
