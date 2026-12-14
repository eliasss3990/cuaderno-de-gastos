// El cambio propuesto, debajo de la respuesta que lo comenta: nada se guarda sin tocar Confirmar.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente.componentes

import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.EstiloDeBoton
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.BotonDeDialogo
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.TipoDePropuesta
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.TarjetaArmada
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaDeCambio(
    tarjeta: TarjetaArmada,
    estado: EstadoDePropuesta,
    tipo: TipoDePropuesta,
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
            Renglon(stringResource(f.rotulo), if (f.antes == null) valor else "${f.antes} → $valor")
        }
        for (aviso in tarjeta.avisos) Text(stringResource(aviso), style = Tema.texto.cuerpo, color = Tema.colores.aviso)
        if (problema != null) Text(stringResource(problema), style = Tema.texto.cuerpo, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (ocupada) Text(stringResource(R.string.asistente_guardando), style = Tema.texto.cuerpo, color = Tema.colores.apagado, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (estado == EstadoDePropuesta.PENDIENTE) {
            // con el gasto cambiado o el viaje cerrado, repetir da lo mismo: solo queda cancelar
            val sinArreglo = problema == R.string.asistente_cambio_entretanto || problema == R.string.gasto_viaje_cerrado
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                BotonDeDialogo(stringResource(R.string.asistente_confirmar), alConfirmar, EstiloDeBoton.PRINCIPAL, habilitado = !ocupada && !sinArreglo)
                BotonDeDialogo(stringResource(R.string.asistente_cancelar), alCancelar, habilitado = !ocupada)
            }
        } else {
            Text(
                stringResource(
                    when (estado) {
                        EstadoDePropuesta.CONFIRMADA -> when (tipo) {
                            TipoDePropuesta.CARGAR -> R.string.asistente_guardado
                            TipoDePropuesta.EDITAR -> R.string.asistente_cambios_guardados
                            TipoDePropuesta.PAPELERA -> R.string.asistente_en_la_papelera
                            TipoDePropuesta.RESTAURAR -> R.string.asistente_restaurado
                        }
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

/** El nombre en negrita a la izquierda y el dato al lado; con letra muy grande, seguidos para no partir palabras. */
@Composable
private fun Renglon(nombre: String, valor: String) {
    // un solo elemento para el lector de pantalla: el nombre del dato y el dato
    val junto = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    if (LocalDensity.current.fontScale >= 1.5f) {
        val seguido = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Tema.colores.etiqueta)) { append("$nombre: ") }
            append(valor)
        }
        Text(seguido, style = Tema.texto.cuerpo, color = Tema.colores.dato, modifier = junto)
    } else {
        Row(junto, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            Text(nombre, style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.Bold), color = Tema.colores.etiqueta, modifier = Modifier.weight(0.42f))
            Text(valor, style = Tema.texto.cuerpo, color = Tema.colores.dato, modifier = Modifier.weight(0.58f))
        }
    }
}
