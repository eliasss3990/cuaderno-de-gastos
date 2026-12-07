// El resumen final se calcula en el celular, con los mismos datos que el Resumen, y se rehace si algo cambia.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenFinal
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenFinalDelViaje
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class DatoDelResumenFinal(val cargando: Boolean = true, val noSePudoLeer: Boolean = false, val resumen: ResumenFinalDelViaje? = null)

class ResumenFinalViewModel(
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val dato: StateFlow<DatoDelResumenFinal> = cambios
        .map { runCatching { DatoDelResumenFinal(cargando = false, resumen = ResumenFinal.armar(lector(), ahoraMs())) }.getOrElse { DatoDelResumenFinal(cargando = false, noSePudoLeer = true) } }
        .flowOn(hilo)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DatoDelResumenFinal())
}
