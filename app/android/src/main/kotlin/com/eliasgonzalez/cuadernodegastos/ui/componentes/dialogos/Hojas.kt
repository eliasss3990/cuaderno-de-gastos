// La hoja de abajo de la app: los mismos colores y comportamiento en todas (y, con cambios sin guardar, no se cierra sola).
package com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/**
 * Una hoja que sube desde abajo, ya abierta del todo. [protegida]: guardando o con algo escrito sin guardar no se deja ocultar
 * (ni arrastrando, ni tocando afuera, ni con «atrás»): se llama a [alCerrar], que decide si pregunta o cierra.
 * Las confirmaciones que abra una hoja van AFUERA de su contenido (si no, se dibujan de borde a borde).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaDeApp(alCerrar: () -> Unit, protegida: Boolean = false, contenido: @Composable ColumnScope.() -> Unit) {
    val protegidaAhora by rememberUpdatedState(protegida)
    val alCerrarAhora by rememberUpdatedState(alCerrar)
    // la misma función siempre (si cambiara, el estado de la hoja se volvería a crear)
    val puedeOcultarse = remember {
        { v: SheetValue -> if (v != SheetValue.Hidden || !protegidaAhora) true else { alCerrarAhora(); false } }
    }
    ModalBottomSheet(
        onDismissRequest = alCerrar, containerColor = Tema.colores.superficie,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = puedeOcultarse),
        content = contenido,
    )
}
