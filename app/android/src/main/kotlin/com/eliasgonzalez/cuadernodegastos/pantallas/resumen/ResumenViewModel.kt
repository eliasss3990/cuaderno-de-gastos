// El resumen se vuelve a armar cada vez que la sincronización avisa un cambio.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import java.time.ZoneId
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Efectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Lugares
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Resumen
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.esperaDe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class ResumenViewModel(
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    estado: Flow<EstadoDeSincronizacion?>,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    /** Cada minuto, por si cambió el día. */
    reloj: Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(60_000)
        }
    },
) : ViewModel() {
    val estado: StateFlow<ResumenEstado> = combine(cambios, estado, reloj) { _, e, _ -> e }
        .map { e ->
            runCatching {
                val l = lector()
                Resumen.armar(l, ahoraMs())?.let { r ->
                    val zona = ZoneId.of(r.viaje.zonaHoraria)
                    // una sola lectura de monedas y una sola hora para toda la pasada (el «hoy» y el «ayer» no cambian a la mitad)
                    val delPlan = l.monedas()
                    val monedas = delPlan.associate { it.moneda.codigo to it.moneda }
                    val ahora = ahoraMs()
                    val movimientos = l.movimientosDeEfectivo()
                    val saldos = Efectivo.saldos(r.viaje, delPlan, l.gastos(), l.gastosFijos(), movimientos)
                    ArmadoDeResumen.armar(r).copy(
                        lugares = ArmadoDeResumen.armarLugares(Lugares.armar(l), monedas, zona),
                        efectivo = EfectivoEnPantalla(saldos.map { ArmadoDeEfectivo.tarjeta(it, monedas, ahora, zona) }, movimientos.map { ArmadoDeEfectivo.fila(it, monedas, ahora, zona) }),
                    )
                }
                    // el viaje todavía no está (no bajó su alta): se espera, no es un error de lectura
                    ?: ResumenEstado(cargando = false, descargando = true, espera = esperaDe(e))
            }.getOrNull() ?: ResumenEstado(cargando = false, noSePudoLeer = true)
        }
        .flowOn(hilo)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ResumenEstado())
}
