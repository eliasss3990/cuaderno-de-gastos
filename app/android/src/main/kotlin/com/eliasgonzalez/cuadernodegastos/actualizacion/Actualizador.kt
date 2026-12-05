// En qué está la actualización de la app. Vive con la app: salir de la pantalla no corta la descarga.
package com.eliasgonzalez.cuadernodegastos.actualizacion

import com.eliasgonzalez.cuadernodegastos.red.actualizacion.Busqueda
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.Descarga
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.FalloDeActualizacion
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.VersionPublicada
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.esMasNueva
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class Fase { SIN_BUSCAR, BUSCANDO, AL_DIA, HAY, BAJANDO, LISTA, FALLO }

data class EstadoDeActualizacion(
    val fase: Fase = Fase.SIN_BUSCAR,
    /** La versión nueva, si se sabe de una. */
    val version: String? = null,
    val porcentaje: Int? = null,
    val instalador: File? = null,
    val fallo: FalloDeActualizacion? = null,
) {
    val ocupado get() = fase == Fase.BUSCANDO || fase == Fase.BAJANDO
}

class Actualizador(
    val instalada: String,
    private val ultima: () -> Busqueda,
    private val bajar: (VersionPublicada, (Int) -> Unit) -> Descarga,
    private val alcance: CoroutineScope,
    /** Si el archivo bajado es de verdad una versión de esta app, firmada igual (bloquea). */
    private val esDeEstaApp: (File) -> Boolean = { true },
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
) {
    companion object {
        /** Buscar sola, como mucho cada tanto (la app se abre muchas veces por día). */
        const val ENTRE_BUSQUEDAS_MS = 6 * 60 * 60 * 1000L
    }

    private val _estado = MutableStateFlow(EstadoDeActualizacion())
    val estado: StateFlow<EstadoDeActualizacion> = _estado
    private var buscada: Long? = null

    /** Al abrir la app: pregunta si hay una versión nueva, sin bajar nada. [ya]: sin esperar (el servidor la rechazó). */
    fun buscar(ya: Boolean = false) {
        val antes = _estado.value
        val hace = buscada?.let { ahoraMs() - it }
        if (antes.ocupado || (!ya && antes.fase != Fase.FALLO && hace != null && hace < ENTRE_BUSQUEDAS_MS)) return
        _estado.value = antes.copy(fase = Fase.BUSCANDO)
        alcance.launch {
            _estado.value = trasBuscar(antes, withContext(hilo) { preguntar() }).first
        }
    }

    /** La persona pidió actualizar: busca la última y la baja. */
    fun actualizar() {
        val antes = _estado.value
        if (antes.ocupado || (antes.fase == Fase.LISTA && antes.instalador?.isFile == true)) return
        _estado.value = antes.copy(fase = Fase.BUSCANDO, fallo = null)
        alcance.launch {
            val (tras, nueva) = trasBuscar(antes.copy(fase = Fase.HAY, instalador = null), withContext(hilo) { preguntar() })
            if (nueva == null) {
                // pidió actualizar: una falla se dice aunque antes se supiera de una versión
                _estado.value = tras.fallo?.let { EstadoDeActualizacion(Fase.FALLO, antes.version, fallo = it) } ?: tras
                return@launch
            }
            _estado.value = EstadoDeActualizacion(Fase.BAJANDO, nueva.version)
            val r = withContext(hilo) {
                val bajada = runCatching { bajar(nueva) { p -> _estado.value = EstadoDeActualizacion(Fase.BAJANDO, nueva.version, p) } }
                    .getOrElse { Descarga.Fallo(FalloDeActualizacion.NO_SE_PUDO_GUARDAR) }
                // la huella solo dice que llegó entero: que además sea esta app
                if (bajada is Descarga.Lista && !runCatching { esDeEstaApp(bajada.instalador) }.getOrDefault(false)) {
                    bajada.instalador.delete()
                    Descarga.Fallo(FalloDeActualizacion.NO_ES_ESTA_APP)
                } else {
                    bajada
                }
            }
            _estado.value = when (r) {
                is Descarga.Lista -> EstadoDeActualizacion(Fase.LISTA, nueva.version, instalador = r.instalador)
                is Descarga.Fallo -> EstadoDeActualizacion(Fase.FALLO, nueva.version, fallo = r.motivo)
            }
        }
    }

    /** El archivo para instalar; si desapareció (el sistema limpió la caché) lo vuelve a bajar y devuelve null. */
    fun paraInstalar(): File? {
        val archivo = _estado.value.instalador ?: return null
        if (archivo.isFile) return archivo
        actualizar()
        return null
    }

    private fun preguntar() = runCatching(ultima).getOrElse { Busqueda.Fallo(FalloDeActualizacion.SIN_CONEXION) }

    private fun trasBuscar(antes: EstadoDeActualizacion, r: Busqueda): Pair<EstadoDeActualizacion, VersionPublicada?> = when (r) {
        is Busqueda.Ultima -> {
            buscada = ahoraMs()
            val v = r.version
            when {
                !esMasNueva(v.version, instalada) -> EstadoDeActualizacion(Fase.AL_DIA) to null
                antes.fase == Fase.LISTA && antes.version == v.version -> antes to v
                else -> EstadoDeActualizacion(Fase.HAY, v.version) to v
            }
        }
        // buscar sola y fallar no borra lo que ya se sabía
        is Busqueda.Fallo -> (
            if (antes.version != null && antes.fase != Fase.FALLO) antes.copy(fallo = r.motivo) else EstadoDeActualizacion(Fase.FALLO, antes.version, fallo = r.motivo)
            ) to null
    }
}
