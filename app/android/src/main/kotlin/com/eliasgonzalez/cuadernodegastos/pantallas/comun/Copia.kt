// Lo común de la copia de un viaje revocado: los textos cambian y siempre hay cómo volver a unirse.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

val LocalSoloLectura = compositionLocalOf { false }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FranjaDeCopia(alUnirse: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().background(Tema.colores.linea).padding(horizontal = Tema.espacios.l),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.copia_franja), style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = Modifier.padding(vertical = 12.dp))
        TextButton(alUnirse, Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.copia_volver_a_unirme), style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.SemiBold), color = Tema.colores.principal)
        }
    }
}
