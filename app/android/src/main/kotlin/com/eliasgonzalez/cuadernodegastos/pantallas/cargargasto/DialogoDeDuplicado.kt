// Aviso de que ya hay un gasto igual cargado hace minutos: informa y deja guardar igual.
package com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto

import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeApp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun DialogoDeDuplicado(d: PosibleDuplicado, alGuardarIgual: () -> Unit, alRevisar: () -> Unit) {
    DialogoDeApp(
        alCerrar = alRevisar,
        titulo = { Text(stringResource(R.string.duplicado_titulo)) },
        texto = { Text(pluralStringResource(R.plurals.duplicado_texto, d.minutos, d.minutos, d.monto)) },
        botonDeAccion = { TextButton(onClick = alGuardarIgual) { Text(stringResource(R.string.duplicado_guardar_igual), color = Tema.colores.principal) } },
        botonDeSalida = { TextButton(onClick = alRevisar) { Text(stringResource(R.string.duplicado_revisar), color = Tema.colores.principal) } },
    )
}
