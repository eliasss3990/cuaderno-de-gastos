// Los comprobantes de un gasto o de un gasto fijo ya cargado: la lista con sus miniaturas, abrir, quitar y agregar. Lo usan el
// detalle del gasto y el formulario del gasto fijo.
package com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes

import android.net.Uri
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.adjuntos.Preparado
import com.eliasgonzalez.cuadernodegastos.adjuntos.ResultadoDePreparar
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AltaDeAdjunto
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.Apertura
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.AdjuntoDelGasto
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobanteEnDetalle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface ParaVer {
    data class Listo(val uri: Uri) : ParaVer

    data object SinRed : ParaVer

    data object NoAbre : ParaVer
}

class ComprobantesDelDueno(
    private val alcance: CoroutineScope,
    cambios: Flow<Long>,
    private val hilo: CoroutineDispatcher,
    /** Los comprobantes del dueño (bloquea). */
    private val leer: () -> List<AdjuntoDelGasto>,
    /** La miniatura, bajándola si falta (bloquea); null si no se pudo. */
    private val miniatura: (String) -> File?,
    /** El archivo completo, bajándolo si falta (bloquea). */
    private val abrir: (String) -> Apertura,
    /** Saca un comprobante para toda la familia (bloquea); null si no se pudo. */
    private val quitar: (String) -> Resultado?,
    /** Deja listo un comprobante elegido (bloquea). */
    private val preparar: ((Uri, String) -> ResultadoDePreparar)?,
    /** Anota un comprobante ya preparado (bloquea): el id del adjunto y el comprobante. */
    private val agregar: ((String, Preparado) -> Boolean)?,
    /** Una copia pasajera para prestársela al visor (bloquea): su dirección y la copia, para borrarla después. */
    private val copiaParaVer: (File) -> Pair<Uri, File>?,
    private val nuevoId: () -> String,
) {
    private val _miniaturas = MutableStateFlow<Map<String, String>>(emptyMap())
    private val buscadas = mutableSetOf<String>()
    private val _fallidas = MutableStateFlow<Set<String>>(emptySet())

    /** La lista, con las miniaturas que ya se bajaron y las que fallaron. */
    val lista: StateFlow<List<ComprobanteEnDetalle>> = cambios
        .map { runCatching { leer().map { ComprobanteEnDetalle(it.id, it.mime == "application/pdf", it.mime, it.tieneMiniatura) } }.getOrDefault(emptyList()) }
        .flowOn(hilo)
        .combine(_miniaturas) { l, m -> l.map { c -> c.copy(miniatura = m[c.id]) } }
        .combine(_fallidas) { l, f -> if (f.isEmpty()) l else l.map { c -> c.copy(fallo = c.id in f) } }
        .stateIn(alcance, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Un comprobante para abrir con el visor del sistema: su dirección y su tipo; la pantalla lo consume. */
    private val _paraVer = MutableStateFlow<Pair<Uri, String>?>(null)
    val paraVer: StateFlow<Pair<Uri, String>?> = _paraVer

    /** Recurso de lo que salió mal con un comprobante, o null. */
    private val _error = MutableStateFlow<Int?>(null)
    val error: StateFlow<Int?> = _error

    /** Se está bajando, quitando o agregando un comprobante. */
    private val _trabajando = MutableStateFlow(false)
    val trabajando: StateFlow<Boolean> = _trabajando

    /** Las copias pasajeras que se le prestaron al visor: se borran al salir de la pantalla. */
    private val copias = java.util.concurrent.CopyOnWriteArrayList<File>()

    /** Se baja la miniatura de cada comprobante que todavía no la tiene (una vez por id). */
    fun alVer(ids: List<String>) {
        for (id in ids) {
            if (!buscadas.add(id)) continue
            alcance.launch {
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

    /** La miniatura se vio rota (no se pudo decodificar): se muestra el ícono. */
    fun alRomperseLaMiniatura(id: String) {
        _fallidas.update { it + id }
    }

    fun alAbrir(id: String) {
        if (_trabajando.value) return
        _trabajando.value = true
        _error.value = null
        alcance.launch {
            val mime = lista.value.firstOrNull { it.id == id }?.mime ?: "image/jpeg"
            // bajar y copiar fuera del hilo principal; si el archivo desapareció o falla la copia, se dice (no se cae)
            val r = withContext(hilo) {
                try {
                    when (val a = abrir(id)) {
                        is Apertura.Lista -> copiaParaVer(a.archivo)?.let { (uri, copia) -> copias += copia; ParaVer.Listo(uri) } ?: ParaVer.NoAbre
                        Apertura.SinRed -> ParaVer.SinRed
                        else -> ParaVer.NoAbre
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ParaVer.NoAbre
                }
            }
            _trabajando.value = false
            when (r) {
                is ParaVer.Listo -> _paraVer.value = r.uri to mime
                ParaVer.SinRed -> _error.value = R.string.comprobante_sin_red
                ParaVer.NoAbre -> _error.value = R.string.comprobante_no_abre
            }
        }
    }

    fun alAbrirlo() {
        _paraVer.value = null
    }

    fun alQuitar(id: String) {
        if (_trabajando.value) return
        _trabajando.value = true
        _error.value = null
        alcance.launch {
            val r = withContext(hilo) { runCatching { quitar(id) }.getOrNull() }
            _trabajando.value = false
            if (!(r is Resultado.Aceptada || r == Resultado.Duplicada)) _error.value = R.string.comprobante_no_se_quito
        }
    }

    /** Se eligió un comprobante para el dueño ya cargado: se prepara y se anota enseguida. */
    fun alAgregar(uri: Uri, temporal: File? = null) {
        val prepara = preparar
        val agrega = agregar
        if (prepara == null || agrega == null || _trabajando.value) {
            temporal?.delete()
            return
        }
        // se llenó mientras se elegía (otro celular agregó uno): se dice, no se descarta en silencio
        if (lista.value.size >= AltaDeAdjunto.MAXIMO_POR_DUENO) {
            temporal?.delete()
            _error.value = R.string.comprobante_lleno
            return
        }
        _trabajando.value = true
        _error.value = null
        alcance.launch {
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
            _error.value = error
        }
    }

    fun alDescartarElError() {
        _error.value = null
    }

    /** Al salir de la pantalla: las copias que se le prestaron al visor no quedan en el celular. */
    fun alSalir() {
        for (c in copias) c.delete()
        copias.clear()
    }
}
