// El chat: trae el historial, manda lo que se escribe y va armando la respuesta a medida que llega.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Conversacion
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.eliasgonzalez.cuadernodegastos.red.EnvioDelChat
import com.eliasgonzalez.cuadernodegastos.red.PaginaDelChat
import com.eliasgonzalez.cuadernodegastos.red.Respuesta
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.util.UUID

/** Cómo está el viaje en pantalla: cambia lo que se sugiere preguntar. */
enum class MomentoDelViaje { PLANIFICADO, EN_CURSO, CERRADO }

data class ViajeDelChat(val nombre: String = "", val momento: MomentoDelViaje = MomentoDelViaje.EN_CURSO)

data class AsistenteEstado(
    val conversacion: Conversacion = Conversacion(),
    val viaje: ViajeDelChat = ViajeDelChat(),
    val cargando: Boolean = true,
    val cargandoAnteriores: Boolean = false,
    /** Hay gastos en este celular que el asistente todavía no ve. */
    val hayPendientes: Boolean = false,
    val noSeBorro: Boolean = false,
)

/** Lo que el chat necesita de afuera. Todo bloquea. */
class PuertosDelChat(
    val viaje: () -> ViajeDelChat,
    val pendientes: () -> Int,
    /** Liga los viajes con la persona; devuelve lo que impide usar el chat, o null. */
    val ligar: () -> FallaDelChat?,
    val historial: (antes: Long?) -> Respuesta<PaginaDelChat>,
    val borrar: () -> Respuesta<Unit>,
    val envio: () -> EnvioDelChat?,
    /** Lo que se le cuenta al asistente sobre este momento. */
    val datos: () -> JsonObject,
)

class AsistenteViewModel(
    private val puertos: PuertosDelChat,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val nuevoId: () -> String = { UUID.randomUUID().toString() },
    private val cadaCuantoConsultar: Long = 2_000,
) : ViewModel() {
    private val _estado = MutableStateFlow(AsistenteEstado())
    val estado: StateFlow<AsistenteEstado> = _estado

    private var envio: EnvioDelChat? = null
    private var carga: Job? = null

    init {
        cargar()
    }

    /** La primera vez y al reintentar cuando no se pudo abrir el chat. */
    fun cargar() {
        if (carga?.isActive == true || envio != null) return
        carga = viewModelScope.launch {
            val (viaje, pendientes) = withContext(hilo) { seguro(ViajeDelChat() to 0) { puertos.viaje() to puertos.pendientes() } }
            _estado.update { it.copy(viaje = viaje, hayPendientes = pendientes > 0, cargando = it.conversacion.burbujas.isEmpty()) }
            val impedimento = withContext(hilo) { seguro(FallaDelChat.INESPERADA) { puertos.ligar() } }
            if (impedimento != null) return@launch fallar(impedimento)
            traerLaUltimaPagina()
            // la app se cerró mientras contestaba: se vuelve a preguntar hasta que termine
            while (_estado.value.conversacion.respondiendo && envio == null) {
                delay(cadaCuantoConsultar)
                traerLaUltimaPagina()
            }
        }
    }

    private suspend fun traerLaUltimaPagina() {
        when (val r = withContext(hilo) { seguro<Respuesta<PaginaDelChat>>(Respuesta.Mal(FallaDelChat.INESPERADA)) { puertos.historial(null) } }) {
            is Respuesta.Bien -> _estado.update { it.copy(cargando = false, conversacion = it.conversacion.conHistorial(r.valor.mensajes, r.valor.respondiendo, r.valor.hayMas)) }
            is Respuesta.Mal -> fallar(r.falla)
        }
    }

    private fun fallar(falla: FallaDelChat) = _estado.update { it.copy(cargando = false, conversacion = it.conversacion.alFallar(falla)) }

    fun alCargarAnteriores() {
        val desde = _estado.value.conversacion.anterioresDesde ?: return
        if (_estado.value.cargandoAnteriores) return
        _estado.update { it.copy(cargandoAnteriores = true) }
        viewModelScope.launch {
            val r = withContext(hilo) { seguro<Respuesta<PaginaDelChat>>(Respuesta.Mal(FallaDelChat.INESPERADA)) { puertos.historial(desde) } }
            _estado.update {
                // si no se pudo, queda el botón para probar otra vez
                if (r is Respuesta.Bien) it.copy(cargandoAnteriores = false, conversacion = it.conversacion.conAnteriores(r.valor.mensajes, r.valor.hayMas)) else it.copy(cargandoAnteriores = false)
            }
        }
    }

    /** Devuelve si se mandó (si no, lo escrito se conserva en el campo). */
    fun alEnviar(texto: String): Boolean {
        val antes = _estado.value
        if (antes.cargando) return false
        val despues = antes.conversacion.enviar(texto, nuevoId())
        if (despues === antes.conversacion) return false
        _estado.update { it.copy(conversacion = despues, noSeBorro = false) }
        mandar()
        return true
    }

    fun alReintentar() {
        val c = _estado.value.conversacion
        // sin pregunta pendiente lo que falló fue abrir el chat
        if (c.pendiente == null) return cargar()
        val otra = c.reintentar()
        if (otra === c) return
        _estado.update { it.copy(conversacion = otra) }
        mandar()
    }

    private fun mandar() {
        val p = _estado.value.conversacion.pendiente ?: return
        viewModelScope.launch {
            withContext(hilo) {
                val nuevo = seguro<EnvioDelChat?>(null) { puertos.envio() }
                if (nuevo == null) return@withContext fallar(FallaDelChat.REVOCADO)
                envio = nuevo
                seguro(Unit) {
                    nuevo.mandar(p.idCliente, p.texto, seguro<JsonObject?>(null) { puertos.datos() }) { evento ->
                        _estado.update { it.copy(conversacion = it.conversacion.alRecibir(evento)) }
                    }
                }
            }
            envio = null
            // una falla inesperada no puede dejar el chat esperando para siempre
            if (_estado.value.conversacion.respondiendo) fallar(FallaDelChat.INESPERADA)
        }
    }

    fun alBorrar() {
        if (_estado.value.conversacion.respondiendo) return
        _estado.update { it.copy(noSeBorro = false) }
        viewModelScope.launch {
            when (val r = withContext(hilo) { seguro<Respuesta<Unit>>(Respuesta.Mal(FallaDelChat.INESPERADA)) { puertos.borrar() } }) {
                is Respuesta.Bien -> _estado.update { it.copy(conversacion = it.conversacion.vaciada()) }
                // el chat sigue como estaba: se dice que no se borró, sin confundirlo con una respuesta que falló
                is Respuesta.Mal -> if (r.falla.reintentable) _estado.update { it.copy(noSeBorro = true) } else fallar(r.falla)
            }
        }
    }

    override fun onCleared() {
        envio?.detener()
    }

    private inline fun <T> seguro(siFalla: T, bloque: () -> T): T = try {
        bloque()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        siFalla
    }
}
