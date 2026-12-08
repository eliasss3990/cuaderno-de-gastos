// La ubicación de un gasto o de un gasto fijo: dónde está, abrirla en el mapa, cambiarla y quitarla. La usan el detalle del gasto y el formulario del fijo.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Lo que se dice de una ubicación: cómo se tomó ([detalle], p. ej. «Tomada por el celular (± 12 m)»; null si se eligió a mano) y qué abrir en el mapa ([enElMapa]: «lat,lon»). */
data class UbicacionEnPantalla(val detalle: String?, val enElMapa: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaDeUbicacion(u: UbicacionEnPantalla?, editable: Boolean, alVerEnElMapa: (String) -> Unit, alCambiar: () -> Unit, alQuitar: () -> Unit) {
    var quitando by rememberSaveable { mutableStateOf(false) }
    Tarjeta {
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
            Text(stringResource(R.string.detalle_ubicacion), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta)
            val detalle = if (u == null) stringResource(R.string.ubicacion_sin) else u.detalle ?: stringResource(R.string.ubicacion_a_mano)
            Text(detalle, style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.l)) {
            if (u != null) BotonDeTexto(stringResource(R.string.lugares_mapa)) { alVerEnElMapa(u.enElMapa) }
            if (editable) BotonDeTexto(stringResource(if (u == null) R.string.ubicacion_agregar else R.string.ubicacion_cambiar), alCambiar)
            if (editable && u != null) BotonDeTexto(stringResource(R.string.ubicacion_quitar)) { quitando = true }
        }
    }
    if (quitando) {
        DialogoDeConfirmar(
            stringResource(R.string.ubicacion_quitar_titulo), stringResource(R.string.ubicacion_quitar_texto),
            seguir = stringResource(R.string.confirmar_conservar), salir = stringResource(R.string.ubicacion_quitar),
            alSeguir = { quitando = false },
            alSalir = {
                quitando = false
                alQuitar()
            },
        )
    }
}

@Composable
private fun BotonDeTexto(texto: String, alTocar: () -> Unit) {
    TextButton(alTocar, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(end = Tema.espacios.s)) {
        Text(texto, style = Tema.texto.fuerte, color = Tema.colores.principal)
    }
}
