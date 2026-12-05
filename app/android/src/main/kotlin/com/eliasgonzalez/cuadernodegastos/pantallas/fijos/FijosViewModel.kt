// La lista de gastos fijos se vuelve a armar con cada cambio.
package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class FijosViewModel(private val lector: () -> LectorDelViaje, cambios: Flow<Long>, hilo: CoroutineDispatcher = Dispatchers.IO) : ViewModel() {
    val estado: StateFlow<FijosEstado> = cambios
        .map { runCatching { lector().let { ArmadoDeFijos.armar(it.gastosFijos(), it.monedas()) } }.getOrElse { FijosEstado(cargando = false, noSePudoLeer = true) } }
        .flowOn(hilo)
        .stateIn(viewModelScope, SharingStarted.Eagerly, FijosEstado())
}
