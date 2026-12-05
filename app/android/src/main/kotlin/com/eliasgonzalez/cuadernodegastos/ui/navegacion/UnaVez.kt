// Un aviso que abre otra pantalla se atiende una sola vez: al volver, se queda donde estaba.
package com.eliasgonzalez.cuadernodegastos.ui.navegacion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Llama a [atender] cuando [pasa] se vuelve verdadero; recién vuelve a hacerlo si antes dejó de pasar. */
@Composable
fun UnaVez(pasa: Boolean, atender: () -> Unit) {
    var atendido by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pasa) {
        if (pasa && !atendido) {
            atendido = true
            atender()
        } else if (!pasa) {
            atendido = false
        }
    }
}
