// Aviso de que ya hay un gasto igual cargado hace minutos: informa y deja guardar igual.
package com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun DialogoDeDuplicado(d: PosibleDuplicado, alGuardarIgual: () -> Unit, alRevisar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alRevisar,
        modifier = Modifier.widthIn(min = 280.dp),
        title = { Text(stringResource(R.string.duplicado_titulo)) },
        text = { Text(pluralStringResource(R.plurals.duplicado_texto, d.minutos, d.minutos, d.monto)) },
        confirmButton = { TextButton(onClick = alGuardarIgual) { Text(stringResource(R.string.duplicado_guardar_igual), color = Tema.colores.principal) } },
        dismissButton = { TextButton(onClick = alRevisar) { Text(stringResource(R.string.duplicado_revisar), color = Tema.colores.principal) } },
        containerColor = Tema.colores.superficie,
        titleContentColor = Tema.colores.tinta,
        textContentColor = Tema.colores.dato,
    )
}
