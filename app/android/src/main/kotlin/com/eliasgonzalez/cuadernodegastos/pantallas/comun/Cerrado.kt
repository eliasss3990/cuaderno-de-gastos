// La franja de Hoy y Gastos cuando el viaje está cerrado: se ve antes de querer cargar.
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Bajo la franja de cerrado, en Hoy: el aviso de que el resumen final ya se puede ver. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaDeResumenFinal(alVer: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.s),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.final_tarjeta_titulo), style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.SemiBold), color = Tema.colores.tinta, modifier = Modifier.padding(vertical = 12.dp))
        TextButton(alVer, Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.final_tarjeta_ver), style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.SemiBold), color = Tema.colores.principal)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FranjaDeCerrado(alVer: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().background(Tema.colores.linea).padding(horizontal = Tema.espacios.l),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.cerrado_franja), style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = Modifier.padding(vertical = 12.dp))
        TextButton(alVer, Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.cerrado_ver), style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.SemiBold), color = Tema.colores.principal)
        }
    }
}
