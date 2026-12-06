// La lista de gastos fijos se vuelve a armar con cada cambio.
package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeFijos
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoFijo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class FijosViewModel(
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    /** La hora del viaje (bloquea). */
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    /** Registra todo o nada (bloquea); false si se rechazó. */
    private val guardar: (List<CambioDePlan>) -> Boolean = { false },
) : ViewModel() {
    private val aviso = MutableStateFlow<AvisoDeFijo?>(null)
    private var marcando = false

    private val lista = cambios
        .map { runCatching { lector().let { ArmadoDeFijos.armar(it.gastosFijos(), it.monedas(), it.categorias()) } }.getOrElse { FijosEstado(cargando = false, noSePudoLeer = true) } }
        .flowOn(hilo)

    val estado: StateFlow<FijosEstado> = combine(lista, aviso) { l, a -> l.copy(aviso = a) }.stateIn(viewModelScope, SharingStarted.Eagerly, FijosEstado())

    fun alPagar(id: String) = marcar(id) { f -> if (f.pagadoEn != null) null else true }

    /** Vuelve atrás el pago de este aviso; si después otro lo cambió, no se toca. */
    fun alDeshacer() {
        val a = aviso.value ?: return
        val pagado = a.pagadoEn ?: return
        marcar(a.id) { f -> if (f.pagadoEn == pagado) false else null }
    }

    fun alVencerElAviso() {
        aviso.value = null
    }

    private var numero = 0

    private class Hecho(val nombre: String, val texto: Int, val pagadoEn: Long? = null)

    // [quiere] mira lo guardado ahora: a qué estado pasar, o null si ya no corresponde cambiar nada
    private fun marcar(id: String, quiere: (GastoFijo) -> Boolean?) {
        if (marcando) return
        marcando = true
        aviso.value = null
        viewModelScope.launch {
            val h = withContext(hilo) {
                runCatching {
                    val f = lector().gastosFijos().firstOrNull { it.id == id } ?: return@runCatching Hecho("", R.string.fijo_ya_no_esta)
                    val pagado = quiere(f) ?: return@runCatching Hecho(f.nombre, if (f.pagadoEn != null) R.string.fijo_ya_estaba_pagado else R.string.fijo_marcado_pendiente)
                    val cuando = ahoraMs()
                    val antes = CargaDeFijos.como(f)
                    if (!guardar(CargaDeFijos.edicion(id, antes, antes.copy(pagado = pagado), cuando))) return@runCatching Hecho(f.nombre, R.string.fijo_no_se_pudo_marcar)
                    if (pagado) Hecho(f.nombre, R.string.fijo_marcado_pagado, cuando) else Hecho(f.nombre, R.string.fijo_marcado_pendiente)
                }.getOrElse { Hecho("", R.string.fijo_no_se_pudo_marcar) }
            }
            aviso.value = AvisoDeFijo(id, h.texto, h.nombre, h.pagadoEn, ++numero)
            marcando = false
        }
    }
}
