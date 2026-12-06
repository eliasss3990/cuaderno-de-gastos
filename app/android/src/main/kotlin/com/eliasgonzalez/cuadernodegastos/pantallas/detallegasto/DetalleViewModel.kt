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
    private val nuevoId: () -> String = { Ids.nuevo() },
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    /** Se mandó a la papelera: la pantalla vuelve y la de abajo avisa con deshacer (id y monto). */
    private val _enviado = MutableStateFlow<Pair<String, String>?>(null)
    val enviado: StateFlow<Pair<String, String>?> = _enviado

    private val _saliendo = MutableStateFlow(false)
    private var ultimoActivo: DetalleEstado? = null

    private val _miniaturas = MutableStateFlow<Map<String, String>>(emptyMap())
    private val buscadas = mutableSetOf<String>()
    private val _fallidas = MutableStateFlow<Set<String>>(emptySet())

    val estado: StateFlow<DetalleEstado> = cambios
        .map {
            runCatching {
                val l = lector()
                // el viaje todavía no está: se espera (no es un error de lectura)
                val viaje = l.viaje() ?: return@runCatching DetalleEstado()
                ListaDeGastos.detalle(l, gastoId)?.let { g ->
                    ArmadoDeDetalle.armar(g, l.monedas().associate { m -> m.moneda.codigo to m.moneda }, viaje.zonaHoraria)
                        .copy(comprobantes = comprobantes(gastoId).map { ComprobanteEnDetalle(it.id, it.mime == "application/pdf", it.mime, it.tieneMiniatura) })
                }
                    ?: DetalleEstado(cargando = false, noExiste = true)
            }.getOrNull() ?: DetalleEstado(cargando = false, noSePudoLeer = true)
        }
        .flowOn(hilo)
        // saliendo tras mandarlo a la papelera, se ve el último estado anterior (no "en la papelera" mientras se va);
        // si al final no salió, vuelve a verse lo real (combinar, no filtrar: nada se pierde)
        .combine(_saliendo) { e, saliendo -> if (!e.enPapelera) e.also { ultimoActivo = it } else if (saliendo) ultimoActivo ?: e else e }
        // las miniaturas que ya se bajaron se suman al estado
        .combine(_miniaturas) { e, m -> if (e.comprobantes.isEmpty()) e else e.copy(comprobantes = e.comprobantes.map { c -> c.copy(miniatura = m[c.id]) }) }
        .combine(_fallidas) { e, f -> if (f.isEmpty() || e.comprobantes.isEmpty()) e else e.copy(comprobantes = e.comprobantes.map { c -> c.copy(fallo = c.id in f) }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalleEstado())

    /** Se baja la miniatura de cada comprobante que todavía no la tiene (una vez por id). */
    fun alVerComprobantes(ids: List<String>) {
        for (id in ids) {
            if (!buscadas.add(id)) continue
            viewModelScope.launch {
                val f = withContext(hilo) { runCatching { miniatura(id) }.getOrNull() }
                if (f != null) _miniaturas.update { it + (id to f.path) }
                // sin red o rota: se muestra un ícono (el comprobante igual se abre) y se vuelve a intentar al volver a mirar
                else {
                    _fallidas.update { it + id }
                    buscadas.remove(id)
                }
            }
        }
    }

    /** Un comprobante para abrir con el visor del sistema: su dirección y su tipo; la pantalla lo consume. */
    private val _paraVer = MutableStateFlow<Pair<Uri, String>?>(null)
    val paraVer: StateFlow<Pair<Uri, String>?> = _paraVer

    /** Las copias pasajeras que se le prestaron al visor: se borran al salir de esta pantalla. */
    private val copias = java.util.concurrent.CopyOnWriteArrayList<File>()

    /** La miniatura se vio rota (no se pudo decodificar): se muestra el ícono. */
    fun alRomperseLaMiniatura(id: String) {
        _fallidas.update { it + id }
    }

    /** Recurso de lo que salió mal con un comprobante, o null. */
    private val _errorDeComprobante = MutableStateFlow<Int?>(null)
    val errorDeComprobante: StateFlow<Int?> = _errorDeComprobante

    /** Se está bajando, quitando o agregando un comprobante. */
    private val _trabajando = MutableStateFlow(false)
    val trabajandoConComprobante: StateFlow<Boolean> = _trabajando

    fun alAbrirComprobante(id: String) {
        if (_trabajando.value) return
        _trabajando.value = true
        _errorDeComprobante.value = null
        viewModelScope.launch {
            val mime = estado.value.comprobantes.firstOrNull { it.id == id }?.mime ?: "image/jpeg"
            // bajar y copiar fuera del hilo principal; si el archivo desapareció o falla la copia, se dice (no se cae)
            val r = withContext(hilo) {
                try {
                    when (val a = abrirComprobante(id)) {
                        is Apertura.Lista -> copiaParaVer(a.archivo)?.let { (uri, copia) -> copias += copia; Resultado1.Listo(uri) } ?: Resultado1.NoAbre
                        Apertura.SinRed -> Resultado1.SinRed
                        else -> Resultado1.NoAbre
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Resultado1.NoAbre
                }
            }
            _trabajando.value = false
            when (r) {
                is Resultado1.Listo -> _paraVer.value = r.uri to mime
                Resultado1.SinRed -> _errorDeComprobante.value = R.string.comprobante_sin_red
                Resultado1.NoAbre -> _errorDeComprobante.value = R.string.comprobante_no_abre
            }
        }
    }

    override fun onCleared() {
        // las copias que se le prestaron al visor no quedan en el celular
        for (c in copias) c.delete()
        copias.clear()
    }

    fun alAbrirlo() {
        _paraVer.value = null
    }

    fun alQuitarComprobante(id: String) {
        if (_trabajando.value) return
        _trabajando.value = true
        _errorDeComprobante.value = null
        viewModelScope.launch {
            val r = withContext(hilo) { runCatching { quitarComprobante(id) }.getOrNull() }
            _trabajando.value = false
            if (!(r is Resultado.Aceptada || r == Resultado.Duplicada)) _errorDeComprobante.value = R.string.comprobante_no_se_quito
        }
    }

    /** Se eligió un comprobante para este gasto ya cargado: se prepara y se anota enseguida. */
    fun alAgregarComprobante(uri: Uri, temporal: File? = null) {
        val prepara = preparar
        val agrega = agregarComprobante
        if (prepara == null || agrega == null || _trabajando.value) {
            temporal?.delete()
            return
        }
        // se llenó mientras se elegía (otro celular agregó uno): se dice, no se descarta en silencio
        if (estado.value.comprobantes.size >= AltaDeAdjunto.MAXIMO_POR_DUENO) {
            temporal?.delete()
            _errorDeComprobante.value = R.string.comprobante_lleno
            return
        }
        _trabajando.value = true
        _errorDeComprobante.value = null
        viewModelScope.launch {
            val id = nuevoId()
            val error = withContext(hilo) {
                try {
                    when (val r = prepara(uri, id).also { temporal?.delete() }) {
                        is ResultadoDePreparar.Listo -> try {
                            if (agrega(id, r.preparado)) null else R.string.comprobante_no_se_anoto_aca
                        } finally {
                            r.preparado.archivo.delete()
                            r.preparado.miniatura?.delete()
                        }
                        ResultadoDePreparar.DemasiadoGrande -> R.string.comprobante_grande
                        ResultadoDePreparar.TipoNoPermitido -> R.string.comprobante_tipo
                        ResultadoDePreparar.NoSePudoLeer -> R.string.comprobante_no_se_pudo
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    R.string.comprobante_no_se_pudo
                }
            }
            _trabajando.value = false
            _errorDeComprobante.value = error
        }
    }

    fun alDescartarErrorDeComprobante() {
        _errorDeComprobante.value = null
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

private sealed interface Resultado1 {
    data class Listo(val uri: Uri) : Resultado1

    data object SinRed : Resultado1

    data object NoAbre : Resultado1
}

/** Qué acción falló: el aviso se muestra solo si sigue teniendo sentido (otro celular pudo haberlo hecho igual). */
enum class FalloDeDetalle { PAPELERA, RESTAURAR }
