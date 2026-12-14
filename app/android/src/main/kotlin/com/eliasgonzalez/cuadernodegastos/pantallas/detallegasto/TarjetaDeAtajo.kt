// «Guardar como atajo» en el detalle de un gasto.
package com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto

import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.EstiloDeBoton
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.BotonDeDialogo
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeApp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeAtajos
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun TarjetaDeAtajo(sugerido: String, mensaje: Int?, alGuardar: (String) -> Unit) {
    var eligiendo by rememberSaveable { mutableStateOf(false) }
    var nombre by rememberSaveable(sugerido) { mutableStateOf(sugerido) }
    Tarjeta {
        Text(stringResource(R.string.atajo_explica), style = Tema.texto.aviso, color = Tema.colores.apagado)
        TextButton({
            // siempre arranca con el nombre sugerido (no con lo que quedó escrito de otra vez)
            nombre = sugerido
            eligiendo = true
        }, Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.atajo_guardar_como), style = Tema.texto.fuerte, color = Tema.colores.principal)
        }
        if (mensaje != null) {
            Text(
                stringResource(mensaje), style = Tema.texto.aviso, color = if (mensaje == R.string.atajo_guardado) Tema.colores.bien else Tema.colores.error,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    if (eligiendo) {
        DialogoDeApp(
            alCerrar = { eligiendo = false },
            titulo = { Text(stringResource(R.string.atajo_nombre_titulo)) },
            texto = {
                Column {
                    CampoDeTexto(stringResource(R.string.atajo_nombre), nombre, { nombre = it }, largoMaximo = CargaDeAtajos.LARGO_DEL_NOMBRE, accion = ImeAction.Done)
                }
            },
            botonDeAccion = {
                BotonDeDialogo(stringResource(R.string.atajo_guardar), {
                    if (nombre.isNotBlank()) {
                        eligiendo = false
                        alGuardar(nombre.trim())
                    }
                }, EstiloDeBoton.PRINCIPAL, habilitado = nombre.isNotBlank())
            },
            botonDeSalida = { BotonDeDialogo(stringResource(R.string.cancelar), { eligiendo = false }) },
        )
    }
}
