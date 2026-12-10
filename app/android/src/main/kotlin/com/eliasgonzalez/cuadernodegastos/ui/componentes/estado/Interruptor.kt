// El interruptor de la app. Apagado, el borde y la bolita son oscuros: tiene que verse que es un interruptor y de qué lado está.
package com.eliasgonzalez.cuadernodegastos.ui.componentes.estado

import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Solo se dibuja: el toque lo recibe la fila que lo contiene. */
@Composable
fun Interruptor(activo: Boolean, modifier: Modifier = Modifier) {
    Switch(
        activo, null, modifier,
        colors = SwitchDefaults.colors(
            checkedTrackColor = Tema.colores.principal, checkedThumbColor = Tema.colores.superficie,
            uncheckedTrackColor = Tema.colores.superficie, uncheckedThumbColor = Tema.colores.bordeDeCampo, uncheckedBorderColor = Tema.colores.bordeDeCampo,
        ),
    )
}
