// Lo que muestran Hoy y Gastos mientras el viaje todavía no está en el celular.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Por qué todavía no está el viaje. */
enum class Espera { BAJANDO, SIN_CONEXION, CON_ERROR, APP_VIEJA }

fun esperaDe(e: EstadoDeSincronizacion?) = when (e) {
    EstadoDeSincronizacion.SinConexion -> Espera.SIN_CONEXION
    EstadoDeSincronizacion.Error -> Espera.CON_ERROR
    EstadoDeSincronizacion.AppDesactualizada -> Espera.APP_VIEJA
    else -> Espera.BAJANDO
}

@Composable
fun EsperaDelViaje(espera: Espera, alProbarAhora: () -> Unit) {
    // en la copia de un viaje revocado no hay nada que esperar
    val copia = LocalSoloLectura.current
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(
                when {
                    copia -> R.string.copia_sin_bajar
                    espera == Espera.SIN_CONEXION -> R.string.hoy_espera_sin_conexion
                    espera == Espera.CON_ERROR -> R.string.hoy_espera_con_error
                    espera == Espera.APP_VIEJA -> R.string.hoy_espera_app_vieja
                    else -> R.string.hoy_descargando
                },
            ),
            style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center,
        )
        // con la app vieja la sincronización está detenida: probar no hace nada
        if (!copia && espera != Espera.APP_VIEJA) TextButton(alProbarAhora, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.probar_ahora), color = Tema.colores.principal) }
    }
}
