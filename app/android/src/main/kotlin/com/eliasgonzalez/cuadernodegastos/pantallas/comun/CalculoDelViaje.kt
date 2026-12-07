// Pantallas que muestran algo calculado en el celular con los datos del viaje (el resumen final, el resumen del día): se rehace si algo cambia.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Lo calculado, o que todavía se está calculando, o que no se pudo leer. [valor] es null si no hay nada que mostrar (por ejemplo, sin viaje). */
data class DatoCalculado<T>(val cargando: Boolean = true, val noSePudoLeer: Boolean = false, val valor: T? = null)

class CalculoDelViajeViewModel<T>(
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    /** Cada tanto se rehace aunque no cambie nada: pasada la medianoche «hoy» es otro día (como Hoy). */
    reloj: Flow<Unit> = cadaMinuto(),
    private val calcular: (LectorDelViaje, Long) -> T?,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val dato: StateFlow<DatoCalculado<T>> = combine(cambios, reloj) { _, _ -> }
        .map { runCatching { DatoCalculado(cargando = false, valor = calcular(lector(), ahoraMs())) }.getOrElse { DatoCalculado(cargando = false, noSePudoLeer = true) } }
        .flowOn(hilo)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DatoCalculado())
}

/** Una señal al empezar y otra cada minuto. */
fun cadaMinuto(): Flow<Unit> = flow { while (true) { delay(60_000); emit(Unit) } }.onStart { emit(Unit) }
