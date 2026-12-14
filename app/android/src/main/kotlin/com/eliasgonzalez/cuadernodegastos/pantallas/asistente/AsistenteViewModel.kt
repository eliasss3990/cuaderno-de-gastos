// El chat: trae el historial, manda lo que se escribe y va armando la respuesta a medida que llega.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import androidx.lifecycle.ViewModel
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EstadoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Propuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.TipoDePropuesta
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    /** Ya se trajo el chat: antes de eso no se manda, o quedaría sin historial a la vista. */
    val abierto: Boolean = false,
    val borrando: Boolean = false,
    /** La tarjeta de cada propuesta, las que se están guardando y las que no se pudieron. */
    val tarjetas: Map<String, TarjetaArmada> = emptyMap(),
    val guardando: Set<String> = emptySet(),
    val problemas: Map<String, Int> = emptyMap(),
) {
    val puedeEnviar: Boolean get() = abierto && !cargando && !borrando && conversacion.puedeEnviar
}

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
    /** La tarjeta de una propuesta, o null si es de un viaje que este celular no tiene. */
    val armar: (Propuesta) -> TarjetaArmada? = { null },
    /** Hace el cambio en este celular, como lo harían las pantallas. */
    val aplicar: (Propuesta) -> ResultadoDeAplicar = { ResultadoDeAplicar.NO_SE_PUDO },
    /** Anota lo decidido en el celular (no se pierde sin conexión); avisarlo es `informar`. */
    val decidir: (Propuesta, EstadoDePropuesta) -> Unit = { _, _ -> },
    /** Avisa lo que haya quedado sin avisar. */
    val informar: () -> Unit = {},
    /** Lo decidido en este celular que el servidor todavía no sabe. */
    val decididas: () -> Map<String, EstadoDePropuesta> = { emptyMap() },
    /** El gasto de una carga propuesta ya está: se confirmó aunque no se haya llegado a anotar. */
    val yaGuardada: (Propuesta) -> Boolean = { false },
)

enum class ResultadoDeAplicar { HECHO, CAMBIO, CERRADO, NO_SE_PUDO }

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
        // cada propuesta que aparece se arma fuera del hilo principal (lee la base)
        viewModelScope.launch {
            _estado.map { it.conversacion.propuestas }.distinctUntilChanged().collect { propuestas ->
                val armadas = withContext(hilo) { propuestas.mapNotNull { p -> seguro<TarjetaArmada?>(null) { puertos.armar(p) }?.let { p.id to it } }.toMap() }
                _estado.update { e -> e.copy(tarjetas = armadas) }
            }
        }
    }

    fun alConfirmar(id: String) {
        val p = propuestaPendiente(id) ?: return
        _estado.update { it.copy(guardando = it.guardando + id, problemas = it.problemas - id) }
        viewModelScope.launch {
            val r = withContext(hilo) {
                seguro(ResultadoDeAplicar.NO_SE_PUDO) { puertos.aplicar(p) }.also { if (it == ResultadoDeAplicar.HECHO) seguro(Unit) { puertos.decidir(p, EstadoDePropuesta.CONFIRMADA) } }
            }
            _estado.update {
                val libre = it.copy(guardando = it.guardando - id)
                when (r) {
                    ResultadoDeAplicar.HECHO -> libre.copy(conversacion = libre.conversacion.conDecision(id, EstadoDePropuesta.CONFIRMADA))
                    ResultadoDeAplicar.CAMBIO -> libre.copy(problemas = libre.problemas + (id to R.string.asistente_cambio_entretanto))
                    ResultadoDeAplicar.CERRADO -> libre.copy(problemas = libre.problemas + (id to R.string.gasto_viaje_cerrado))
                    ResultadoDeAplicar.NO_SE_PUDO -> libre.copy(problemas = libre.problemas + (id to R.string.gasto_no_se_pudo))
                }
            }
            // con la tarjeta ya resuelta: avisar puede tardar
            if (r == ResultadoDeAplicar.HECHO) avisar()
        }
    }

    fun alCancelar(id: String) {
        val p = propuestaPendiente(id) ?: return
        _estado.update { it.copy(conversacion = it.conversacion.conDecision(id, EstadoDePropuesta.CANCELADA), problemas = it.problemas - id) }
        viewModelScope.launch {
            withContext(hilo) { seguro(Unit) { puertos.decidir(p, EstadoDePropuesta.CANCELADA) } }
            avisar()
        }
    }

    private suspend fun avisar() = withContext(hilo) { seguro(Unit) { puertos.informar() } }

    private fun propuestaPendiente(id: String): Propuesta? =
        _estado.value.conversacion.propuestas.firstOrNull { it.id == id && it.estado == EstadoDePropuesta.PENDIENTE && id !in _estado.value.guardando }

    /** Lo decidido acá manda sobre lo que el servidor todavía no sabe. */
    private fun conLoDecidido(propuestas: List<Propuesta>): List<Propuesta> {
        val decididas = seguro(emptyMap<String, EstadoDePropuesta>()) { puertos.decididas() }
        return propuestas.map { p ->
            val anotada = decididas[p.id]?.let { p.copy(estado = it) } ?: p
            val seGuardo = anotada.tipo == TipoDePropuesta.CARGAR && anotada.estado != EstadoDePropuesta.CONFIRMADA && seguro(false) { puertos.yaGuardada(anotada) }
            if (!seGuardo) return@map anotada
            seguro(Unit) { puertos.decidir(anotada, EstadoDePropuesta.CONFIRMADA) }
            anotada.copy(estado = EstadoDePropuesta.CONFIRMADA)
        }
    }

    /** La primera vez y al reintentar cuando no se pudo abrir el chat. */
    fun cargar() {
        if (carga?.isActive == true || envio != null) return
        // que se note que está probando de nuevo
        _estado.update { it.copy(cargando = it.conversacion.burbujas.isEmpty(), conversacion = it.conversacion.sinFalla()) }
        carga = viewModelScope.launch {
            val (viaje, pendientes) = withContext(hilo) { seguro(ViajeDelChat() to 0) { puertos.viaje() to puertos.pendientes() } }
            _estado.update { it.copy(viaje = viaje, hayPendientes = pendientes > 0, cargando = it.conversacion.burbujas.isEmpty()) }
            val impedimento = withContext(hilo) { seguro(FallaDelChat.INESPERADA) { puertos.ligar() } }
            if (impedimento != null) return@launch fallar(impedimento)
            traerLaUltimaPagina()?.let { return@launch fallar(it) }
            // la app se cerró mientras contestaba: se vuelve a preguntar hasta que termine; un corte suelto no la abandona
            var seguidas = 0
            while (_estado.value.conversacion.respondiendo && envio == null) {
                delay(cadaCuantoConsultar)
                val falla = traerLaUltimaPagina()
                seguidas = if (falla == null) 0 else seguidas + 1
                if (falla != null && (!falla.reintentable || seguidas >= INTENTOS)) return@launch fallar(falla)
            }
            revisarPendientes()
        }
    }

    /** Devuelve lo que falló, o null si se trajo. */
    private suspend fun traerLaUltimaPagina(): FallaDelChat? =
        when (val r = withContext(hilo) { seguro<Respuesta<PaginaDelChat>>(Respuesta.Mal(FallaDelChat.INESPERADA)) { puertos.historial(null) } }) {
            is Respuesta.Bien -> {
                val propuestas = withContext(hilo) { conLoDecidido(r.valor.propuestas) }
                _estado.update { it.copy(cargando = false, abierto = true, conversacion = it.conversacion.conHistorial(r.valor.mensajes, r.valor.respondiendo, r.valor.hayMas, propuestas)) }
                null
            }
            is Respuesta.Mal -> r.falla
        }

    private suspend fun revisarPendientes() {
        val pendientes = withContext(hilo) { seguro(0) { puertos.pendientes() } }
        _estado.update { it.copy(hayPendientes = pendientes > 0) }
    }

    private fun fallar(falla: FallaDelChat) = _estado.update { it.copy(cargando = false, conversacion = it.conversacion.alFallar(falla)) }

    fun alCargarAnteriores() {
        val desde = _estado.value.conversacion.anterioresDesde ?: return
        if (_estado.value.cargandoAnteriores) return
        _estado.update { it.copy(cargandoAnteriores = true) }
        viewModelScope.launch {
            val r = withContext(hilo) { seguro<Respuesta<PaginaDelChat>>(Respuesta.Mal(FallaDelChat.INESPERADA)) { puertos.historial(desde) } }
            _estado.update {
                // si no se pudo, queda el botón para probar otra vez; si entretanto se borró el chat, la página vieja no vuelve
                if (r is Respuesta.Bien && it.conversacion.anterioresDesde == desde) it.copy(cargandoAnteriores = false, conversacion = it.conversacion.conAnteriores(r.valor.mensajes, r.valor.hayMas, conLoDecidido(r.valor.propuestas))) else it.copy(cargandoAnteriores = false)
            }
        }
    }

    /** Devuelve si se mandó (si no, lo escrito se conserva en el campo). */
    fun alEnviar(texto: String): Boolean {
        val antes = _estado.value
        if (!antes.puedeEnviar) return false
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
        if (otra === c || _estado.value.borrando) return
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
                // antes que el mensaje: si no, el servidor daría por descartado lo que ya se guardó
                seguro(Unit) { puertos.informar() }
                seguro(Unit) {
                    nuevo.mandar(p.idCliente, p.texto, seguro<JsonObject?>(null) { puertos.datos() }) { evento ->
                        _estado.update { it.copy(conversacion = it.conversacion.alRecibir(evento)) }
                    }
                }
            }
            envio = null
            // una falla inesperada no puede dejar el chat esperando para siempre
            if (_estado.value.conversacion.respondiendo) fallar(FallaDelChat.INESPERADA)
            revisarPendientes()
        }
    }

    fun alBorrar() {
        if (_estado.value.conversacion.respondiendo || _estado.value.borrando) return
        _estado.update { it.copy(noSeBorro = false, borrando = true) }
        viewModelScope.launch {
            when (val r = withContext(hilo) { seguro<Respuesta<Unit>>(Respuesta.Mal(FallaDelChat.INESPERADA)) { puertos.borrar() } }) {
                is Respuesta.Bien -> _estado.update { it.copy(conversacion = it.conversacion.vaciada()) }
                // el chat sigue como estaba: se dice que no se borró, sin confundirlo con una respuesta que falló
                is Respuesta.Mal -> if (r.falla.reintentable) _estado.update { it.copy(noSeBorro = true) } else fallar(r.falla)
            }
            _estado.update { it.copy(borrando = false) }
        }
    }

    private companion object {
        const val INTENTOS = 5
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
