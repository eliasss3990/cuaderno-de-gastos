// El detalle de un gasto se vuelve a armar con cada cambio (otro celular puede editarlo mientras se mira).
package com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.AdjuntoDelGasto
import com.eliasgonzalez.cuadernodegastos.dominio.base.Ids
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.Apertura
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AltaDeAdjunto
import com.eliasgonzalez.cuadernodegastos.adjuntos.ResultadoDePreparar
import com.eliasgonzalez.cuadernodegastos.adjuntos.Preparado
import com.eliasgonzalez.cuadernodegastos.R
import kotlinx.coroutines.flow.update
import android.net.Uri
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesDelDueno
import java.io.File
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import kotlinx.coroutines.flow.combine
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ListaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DetalleViewModel(
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    private val gastoId: String,
    cambios: Flow<Long>,
    /** Manda el gasto a la papelera (bloquea); null si no se pudo (el viaje ya no está vinculado). */
    private val aLaPapelera: (String) -> Resultado?,
    /** Lo saca de la papelera (bloquea); null si no se pudo. */
    private val restaurar: (String) -> Resultado? = { null },
    /** Los comprobantes del gasto (bloquea). */
    private val comprobantes: (String) -> List<AdjuntoDelGasto> = { emptyList() },
    /** La miniatura de un comprobante, bajándola si falta (bloquea); null si no se pudo. */
    private val miniatura: (String) -> File? = { null },
    /** El archivo completo de un comprobante, bajándolo si falta (bloquea). */
    private val abrirComprobante: (String) -> Apertura = { Apertura.NoSePudo },
    /** Saca un comprobante para toda la familia (bloquea); null si no se pudo. */
    private val quitarComprobante: (String) -> Resultado? = { null },
    /** Deja listo un comprobante elegido (bloquea). */
    private val preparar: ((Uri, String) -> ResultadoDePreparar)? = null,
    /** Anota un comprobante ya preparado para este gasto (bloquea): el id del adjunto y el comprobante. */
    private val agregarComprobante: ((String, Preparado) -> Boolean)? = null,
    /** Una copia pasajera del archivo para prestársela al visor del sistema (bloquea): su dirección y la copia, para borrarla después. */
    private val copiaParaVer: (File) -> Pair<Uri, File>? = { null },
    /** Guarda este gasto como atajo con ese nombre (bloquea): null si salió bien, o el recurso de lo que pasó. */
    private val guardarAtajo: (String) -> Int? = { null },
    private val nuevoId: () -> String = { Ids.nuevo() },
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    /** Se mandó a la papelera: la pantalla vuelve y la de abajo avisa con deshacer (id y monto). */
    private val _enviado = MutableStateFlow<Pair<String, String>?>(null)
    val enviado: StateFlow<Pair<String, String>?> = _enviado

    private val _saliendo = MutableStateFlow(false)
    private var ultimoActivo: DetalleEstado? = null

    private val comp = ComprobantesDelDueno(
        viewModelScope, cambios, hilo, { comprobantes(gastoId) }, miniatura, abrirComprobante, quitarComprobante, preparar, agregarComprobante, copiaParaVer, nuevoId,
    )

    val estado: StateFlow<DetalleEstado> = cambios
        .map {
            runCatching {
                val l = lector()
                // el viaje todavía no está: se espera (no es un error de lectura)
                val viaje = l.viaje() ?: return@runCatching DetalleEstado()
                ListaDeGastos.detalle(l, gastoId)?.let { g -> ArmadoDeDetalle.armar(g, l.monedas().associate { m -> m.moneda.codigo to m.moneda }, viaje.zonaHoraria) }
                    ?: DetalleEstado(cargando = false, noExiste = true)
            }.getOrNull() ?: DetalleEstado(cargando = false, noSePudoLeer = true)
        }
        .flowOn(hilo)
        // saliendo tras mandarlo a la papelera, se ve el último estado anterior (no "en la papelera" mientras se va);
        // si al final no salió, vuelve a verse lo real (combinar, no filtrar: nada se pierde)
        .combine(_saliendo) { e, saliendo -> if (!e.enPapelera) e.also { ultimoActivo = it } else if (saliendo) ultimoActivo ?: e else e }
        // los comprobantes (con sus miniaturas) se suman al estado
        .combine(comp.lista) { e, c -> if (c.isEmpty()) e else e.copy(comprobantes = c) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalleEstado())

    fun alVerComprobantes(ids: List<String>) = comp.alVer(ids)

    /** Un comprobante para abrir con el visor del sistema: su dirección y su tipo; la pantalla lo consume. */
    val paraVer: StateFlow<Pair<Uri, String>?> = comp.paraVer

    /** Recurso de lo que salió mal con un comprobante, o null. */
    val errorDeComprobante: StateFlow<Int?> = comp.error

    /** Se está bajando, quitando o agregando un comprobante. */
    val trabajandoConComprobante: StateFlow<Boolean> = comp.trabajando

    fun alRomperseLaMiniatura(id: String) = comp.alRomperseLaMiniatura(id)

    fun alAbrirComprobante(id: String) = comp.alAbrir(id)

    fun alAbrirlo() = comp.alAbrirlo()

    fun alQuitarComprobante(id: String) = comp.alQuitar(id)

    fun alAgregarComprobante(uri: Uri, temporal: File? = null) = comp.alAgregar(uri, temporal)

    fun alDescartarErrorDeComprobante() = comp.alDescartarElError()

    override fun onCleared() = comp.alSalir()

    /** Recurso del resultado de «Guardar como atajo» (guardado, lleno o falló), o null. */
    private val _mensajeDeAtajo = MutableStateFlow<Int?>(null)
    val mensajeDeAtajo: StateFlow<Int?> = _mensajeDeAtajo

    private var guardandoAtajo = false

    fun alGuardarComoAtajo(nombre: String) {
        // un solo guardado a la vez (dos seguidos crearían dos atajos iguales)
        if (guardandoAtajo) return
        guardandoAtajo = true
        _mensajeDeAtajo.value = null
        viewModelScope.launch {
            val r = withContext(hilo) { runCatching { guardarAtajo(nombre) }.getOrDefault(R.string.atajo_no_se_guardo) }
            _mensajeDeAtajo.value = r ?: R.string.atajo_guardado
            guardandoAtajo = false
        }
    }

    private val _accion = MutableStateFlow(EstadoDeAccion.LISTA)

    /** Papelera o restaurar: mandar a la papelera termina en HECHA (la pantalla se va); restaurar vuelve a LISTA. */
    val accion: StateFlow<EstadoDeAccion> = _accion


    private val _fallo = MutableStateFlow<FalloDeDetalle?>(null)

    /** No se pudo mandar a la papelera: se avisa en la pantalla. */
    val fallo: StateFlow<FalloDeDetalle?> = _fallo

    /** Restaurar un gasto que está en la papelera: vuelve a verse como cualquier otro (la pantalla se actualiza sola). */
    fun alRestaurar() {
        if (_accion.value.ocupada) return
        _accion.value = EstadoDeAccion.EN_CURSO
        _fallo.value = null
        viewModelScope.launch {
            val r = withContext(hilo) {
                try {
                    restaurar(gastoId)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            // restaurado, el gasto queda en esta pantalla: el botón vuelve a estar listo
            _accion.value = EstadoDeAccion.LISTA
            if (!(r is Resultado.Aceptada || r == Resultado.Duplicada)) _fallo.value = FalloDeDetalle.RESTAURAR
        }
    }

    fun alEnviarAPapelera() {
        if (_accion.value.ocupada) return
        // desde ya se sale: el estado "en papelera" que llega al registrar no se dibuja
        _saliendo.value = true
        val monto = estado.value.monto
        _accion.value = EstadoDeAccion.EN_CURSO
        _fallo.value = null
        viewModelScope.launch {
            val r = withContext(hilo) {
                try {
                    aLaPapelera(gastoId)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            if (r is Resultado.Aceptada || r == Resultado.Duplicada) {
                _accion.value = EstadoDeAccion.HECHA
                _enviado.value = gastoId to monto
            } else {
                _accion.value = EstadoDeAccion.LISTA
                _saliendo.value = false
                _fallo.value = FalloDeDetalle.PAPELERA
            }
        }
    }
}

/** Qué acción falló: el aviso se muestra solo si sigue teniendo sentido (otro celular pudo haberlo hecho igual). */
enum class FalloDeDetalle { PAPELERA, RESTAURAR }
