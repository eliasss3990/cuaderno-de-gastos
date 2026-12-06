// Une la hoja con su ViewModel, para las pantallas desde las que se abre.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje.estado

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** [alGuardar]: el cambio quedó registrado (la hoja ya se puede cerrar). */
@Composable
fun EstadoEnRuta(vm: EstadoDelViajeViewModel, alCambiarFechas: () -> Unit, alSalir: () -> Unit, alGuardar: () -> Unit) {
    val estado by vm.estado.collectAsState()
    // sobrevive a girar el celular mientras se guarda
    var vistos by rememberSaveable { mutableIntStateOf(vm.estado.value.guardados) }
    LaunchedEffect(Unit) { vm.alAbrir() }
    LaunchedEffect(estado.guardados) {
        if (estado.guardados > vistos) {
            vistos = estado.guardados
            alGuardar()
        }
    }
    HojaDeEstado(
        estado,
        AccionesDeEstado(vm::alEmpezar, vm::alCerrar, vm::alVolverAlAutomatico, vm::alReabrir, vm::alElegirFin, alCambiarFechas, alSalir),
    )
}
