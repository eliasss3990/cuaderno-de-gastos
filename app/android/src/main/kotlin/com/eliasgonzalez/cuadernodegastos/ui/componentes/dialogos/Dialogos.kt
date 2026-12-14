// Los diálogos de la app, con sus colores (no los de Material por defecto) y el mismo tamaño en todos.
package com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import androidx.compose.ui.window.DialogProperties
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/**
 * La base de todos los diálogos de la app: mismos colores, márgenes y tamaño. Con ancho propio (y no el de la plataforma)
 * mide igual dentro y fuera de una hoja: dentro de una hoja el de la plataforma salía de borde a borde. Tiene un mínimo
 * (si no, con títulos cortos queda angosto), un máximo y márgenes a los costados.
 */
@Composable
fun DialogoDeApp(
    alCerrar: () -> Unit,
    titulo: @Composable () -> Unit,
    texto: @Composable () -> Unit,
    botonDeAccion: @Composable () -> Unit,
    botonDeSalida: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        modifier = Modifier.padding(horizontal = 40.dp).widthIn(min = 280.dp, max = 560.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = titulo,
        text = texto,
        confirmButton = botonDeAccion,
        dismissButton = botonDeSalida,
        containerColor = Tema.colores.superficie,
        titleContentColor = Tema.colores.tinta,
        textContentColor = Tema.colores.dato,
    )
}

/**
 * Confirmar que se BORRA algo. Siempre dice qué se borra (el [titulo] con su nombre, o el [detalle] con sus datos), el alcance
 * («para toda la familia») y que no se puede deshacer, con los mismos botones «Conservar» y «Borrar».
 */
@Composable
fun DialogoDeBorrar(titulo: String, detalle: String?, alConservar: () -> Unit, alBorrar: () -> Unit) {
    DialogoDeConfirmar(
        titulo, listOfNotNull(detalle, stringResource(R.string.confirmar_alcance)).joinToString(" "),
        stringResource(R.string.confirmar_conservar), stringResource(R.string.confirmar_borrar), alConservar, alBorrar,
    )
}

/** Confirmar algo que se pierde (salir sin guardar): seguir a la derecha y la salida en rojo. */
@Composable
fun DialogoDeConfirmar(titulo: String, texto: String, seguir: String, salir: String, alSeguir: () -> Unit, alSalir: () -> Unit, estiloDeSalir: EstiloDeBoton = EstiloDeBoton.PELIGRO) {
    DialogoDeApp(
        alCerrar = alSeguir,
        titulo = { Text(titulo) },
        texto = { Text(texto) },
        botonDeAccion = { BotonDeDialogo(seguir, alSeguir) },
        botonDeSalida = { BotonDeDialogo(salir, alSalir, estiloDeSalir) },
    )
}

enum class EstiloDeBoton { NORMAL, PRINCIPAL, PELIGRO }

/** El botón de todas las ventanas: píldora con borde; [PRINCIPAL] rellena. */
@Composable
fun BotonDeDialogo(texto: String, alTocar: () -> Unit, estilo: EstiloDeBoton = EstiloDeBoton.NORMAL, habilitado: Boolean = true) {
    val color = if (estilo == EstiloDeBoton.PELIGRO) Tema.colores.error else Tema.colores.principal
    val lleno = estilo == EstiloDeBoton.PRINCIPAL
    OutlinedButton(
        onClick = alTocar, enabled = habilitado, modifier = Modifier.heightIn(min = 48.dp),
        border = BorderStroke(1.5.dp, if (!habilitado) Tema.colores.linea else if (lleno) color else color.copy(alpha = 0.45f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (lleno) color else Tema.colores.superficie, contentColor = if (lleno) Tema.colores.superficie else color,
            disabledContainerColor = Tema.colores.pista, disabledContentColor = Tema.colores.apagado,
        ),
    ) {
        Text(texto, style = Tema.texto.fuerte)
    }
}
