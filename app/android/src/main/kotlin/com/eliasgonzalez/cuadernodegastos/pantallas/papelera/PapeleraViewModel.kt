// La papelera: se vuelve a armar con cada cambio; restaurar, eliminar para siempre y vaciar.
package com.eliasgonzalez.cuadernodegastos.pantallas.papelera

import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.CoroutineScope
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.ResultadoDePapelera
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ListaDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PapeleraViewModel(
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    private val pendientes: () -> Int,
    cambios: Flow<Long>,
    sinc: Flow<EstadoDeSincronizacion?>,
    /** Saca un gasto de la papelera (bloquea); lanza si el viaje ya no está. */
    private val restaurar: (String) -> ResultadoDePapelera,
    /** Lo elimina para siempre (bloquea). */
    private val eliminar: (String) -> ResultadoDePapelera,
    private val avisar: (AvisoDeGastos) -> Unit,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    /** Donde corren las acciones: uno que sobreviva a la pantalla, para terminar y avisar aunque se salga. */
    private val alcance: CoroutineScope? = null,
) : ViewModel() {
    val estado: StateFlow<PapeleraEstado> = combine(cambios, sinc) { _, e -> e }
        .map { e ->
            runCatching {
                val l = lector()
                val viaje = l.viaje() ?: return@runCatching PapeleraEstado()
                val (texto, tono) = ArmadoDeHoy.indicador(e, pendientes())
                ArmadoDePapelera.armar(ListaDeGastos.papelera(l).orEmpty(), l.monedas().associate { m -> m.moneda.codigo to m.moneda }, viaje.zonaHoraria)
                    .copy(sincronizacion = texto, tono = tono)
            }.getOrNull() ?: PapeleraEstado(cargando = false, noSePudoLeer = true)
        }
        .flowOn(hilo)
        .stateIn(viewModelScope, SharingStarted.Eagerly, PapeleraEstado())

    private val _enCurso = MutableStateFlow<Set<String>>(emptySet())

    /** Los gastos con una acción en camino: sus botones no se vuelven a tocar. */
    val enCurso: StateFlow<Set<String>> = _enCurso

    private val _vaciando = MutableStateFlow(EstadoDeAccion.LISTA)
    val vaciando: StateFlow<EstadoDeAccion> = _vaciando

    private val dondeActuar get() = alcance ?: viewModelScope

    fun alRestaurar(id: String) = actuar(id, restaurar) { r, gasto ->
        when (r) {
            ResultadoDePapelera.HECHO -> AvisoDeGastos.Restaurado(gasto.monto, gasto.titulo)
            ResultadoDePapelera.YA_ELIMINADO -> AvisoDeGastos.YaEliminado
            ResultadoDePapelera.VIAJE_CERRADO -> AvisoDeGastos.ViajeCerrado
            else -> AvisoDeGastos.NoSePudoRestaurar
        }
    }

    fun alEliminar(id: String) = actuar(id, eliminar) { r, gasto ->
        when (r) {
            ResultadoDePapelera.HECHO, ResultadoDePapelera.YA_ELIMINADO -> AvisoDeGastos.Eliminado(gasto.monto, gasto.titulo)
            ResultadoDePapelera.RESTAURADO -> AvisoDeGastos.LoRestauraron(gasto.titulo)
            ResultadoDePapelera.VIAJE_CERRADO -> AvisoDeGastos.ViajeCerrado
            else -> AvisoDeGastos.NoSePudoEliminar
        }
    }

    /** Elimina para siempre los que se confirmaron; lo que alguien restauró mientras tanto se saltea. */
    fun alVaciar(confirmados: List<String>) {
        if (_vaciando.value.ocupada) return
        val ids = confirmados.filter { it !in _enCurso.value }
        if (ids.isEmpty()) return
        _vaciando.value = EstadoDeAccion.EN_CURSO
        dondeActuar.launch {
            val r = withContext(hilo) { ids.map { intentar(it, eliminar) } }
            _vaciando.value = EstadoDeAccion.LISTA
            val eliminados = r.count { it == ResultadoDePapelera.HECHO || it == ResultadoDePapelera.YA_ELIMINADO }
            val quedaron = r.count { it == ResultadoDePapelera.NO_SE_PUDO }
            val restaurados = r.count { it == ResultadoDePapelera.RESTAURADO }
            avisar(
                when {
                    ResultadoDePapelera.VIAJE_CERRADO in r -> AvisoDeGastos.ViajeCerrado
                    quedaron > 0 -> AvisoDeGastos.NoSeVacio(quedaron)
                    restaurados > 0 -> AvisoDeGastos.VaciadaSalvoRestaurados(eliminados, restaurados)
                    else -> AvisoDeGastos.PapeleraVaciada(eliminados)
                },
            )
        }
    }

    private fun actuar(id: String, accion: (String) -> ResultadoDePapelera, aviso: (ResultadoDePapelera, GastoEnPantalla) -> AvisoDeGastos) {
        if (id in _enCurso.value || _vaciando.value.ocupada) return
        val gasto = estado.value.gastos.firstOrNull { it.fila.id == id }?.fila ?: return
        _enCurso.update { it + id }
        dondeActuar.launch {
            val r = withContext(hilo) { intentar(id, accion) }
            _enCurso.update { it - id }
            avisar(aviso(r, gasto))
        }
    }

    private fun intentar(id: String, accion: (String) -> ResultadoDePapelera): ResultadoDePapelera =
        try {
            accion(id)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            ResultadoDePapelera.NO_SE_PUDO
        }
}
