// Aviso de que ya hay un gasto igual cargado hace minutos: informa y deja guardar igual.
package com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto

import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.EstiloDeBoton
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.BotonDeDialogo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeApp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.eliasgonzalez.cuadernodegastos.R

@Composable
fun DialogoDeDuplicado(d: PosibleDuplicado, alGuardarIgual: () -> Unit, alRevisar: () -> Unit) {
    DialogoDeApp(
        alCerrar = alRevisar,
        titulo = { Text(stringResource(R.string.duplicado_titulo)) },
        texto = { Text(pluralStringResource(R.plurals.duplicado_texto, d.minutos, d.minutos, d.monto)) },
        botonDeAccion = { BotonDeDialogo(stringResource(R.string.duplicado_guardar_igual), alGuardarIgual, EstiloDeBoton.PRINCIPAL) },
        botonDeSalida = { BotonDeDialogo(stringResource(R.string.duplicado_revisar), alRevisar) },
    )
}
