// El cambio propuesto, debajo de la respuesta que lo comenta: nada se guarda sin tocar Confirmar.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EstadoDePropuesta
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.TarjetaArmada
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun TarjetaDeCambio(
    tarjeta: TarjetaArmada,
    estado: EstadoDePropuesta,
    ocupada: Boolean,
    /** Por qué no se pudo, o null. */
    problema: Int?,
    alConfirmar: () -> Unit,
    alCancelar: () -> Unit,
) {
    Tarjeta(titulo = stringResource(tarjeta.titulo)) {
        for (f in tarjeta.filas) {
            val valor = when (f.rotulo) {
                R.string.asistente_ubicacion -> stringResource(if (f.valor == "no") R.string.asistente_sin_ubicacion else R.string.asistente_con_ubicacion)
                else -> f.valor
            }
            // un solo elemento para el lector de pantalla: el nombre del dato y el dato
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                Text(stringResource(f.rotulo), style = Tema.texto.chico, color = Tema.colores.etiqueta)
                Text(if (f.antes == null) valor else "${f.antes} → $valor", style = Tema.texto.cuerpo, color = Tema.colores.dato)
            }
        }
        for (aviso in tarjeta.avisos) Text(stringResource(aviso), style = Tema.texto.chico, color = Tema.colores.aviso)
        if (problema != null) Text(stringResource(problema), style = Tema.texto.cuerpo, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (estado == EstadoDePropuesta.PENDIENTE) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                BotonPrincipal(stringResource(R.string.asistente_confirmar), alConfirmar, Modifier.fillMaxWidth(), habilitado = !ocupada)
                BotonSecundario(stringResource(R.string.asistente_cancelar), { if (!ocupada) alCancelar() }, Modifier.fillMaxWidth())
            }
        } else {
            Text(
                stringResource(
                    when (estado) {
                        EstadoDePropuesta.CONFIRMADA -> R.string.asistente_guardado
                        EstadoDePropuesta.CANCELADA -> R.string.asistente_cancelado
                        else -> R.string.asistente_descartado
                    },
                ),
                style = Tema.texto.cuerpo, color = if (estado == EstadoDePropuesta.CONFIRMADA) Tema.colores.bien else Tema.colores.apagado,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
