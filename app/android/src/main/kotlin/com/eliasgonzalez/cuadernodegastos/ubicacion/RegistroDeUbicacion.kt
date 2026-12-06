// La ubicación de los gastos nuevos. Con la app en pantalla se escucha siempre; al confirmar un gasto se le pone la
// lectura apenas hay una muy buena, o la mejor a los 30 segundos. Fuera de pantalla solo se sigue mientras quede un
// gasto esperando. Si no llega ninguna que sirva, el gasto queda sin ubicación.
package com.eliasgonzalez.cuadernodegastos.ubicacion

import com.eliasgonzalez.cuadernodegastos.dominio.gastos.LecturaDeUbicacion
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.ReglasDeUbicacion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** De dónde salen las posiciones. */
fun interface FuenteDeUbicacion {
    /** Empieza a entregar lecturas (en el hilo principal) y devuelve cómo cortar; null si no se puede (sin permiso). */
    fun escuchar(alLeer: (LecturaDeUbicacion) -> Unit): (() -> Unit)?
}

/**
 * Todo se llama desde el hilo principal, salvo [guardar] que corre en `hilo`. Las lecturas llegan fechadas con el mismo
 * reloj que [ahoraMs], que no salta (no el de pared): al guardar se pasan a la hora del celular.
 */
class RegistroDeUbicacion(
    private val fuente: FuenteDeUbicacion,
    private val alcance: CoroutineScope,
    private val ahoraMs: () -> Long,
    /** Agrega la ubicación a un gasto de un viaje, si corresponde (bloquea). */
    private val guardar: (String, String, LecturaDeUbicacion) -> Unit,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val horaMs: () -> Long = System::currentTimeMillis,
    /** Hay gastos esperando: hace falta seguir aunque se salga de la app (se llama estando a la vista). */
    private val alQuedarEsperando: () -> Unit = {},
    /** La persona puede apagar la ubicación desde Ajustes: apagada no se lee ni se anota nada. */
    private val habilitada: () -> Boolean = { true },
) {
    private class Espera(val viaje: String, val gasto: String, val confirmado: Long) {
        var vencimiento: Job? = null
    }

    private val recientes = mutableListOf<LecturaDeUbicacion>()
    private val esperas = mutableListOf<Espera>()
    private var cortar: (() -> Unit)? = null
    private var aLaVista = false
    private var escribiendo = 0

    private val _esperando = MutableStateFlow(0)

    /** Cuántos gastos confirmados todavía no terminaron: esperando una lectura o escribiéndola. */
    val esperando: StateFlow<Int> = _esperando

    fun alVerse() {
        aLaVista = true
        escuchar()
    }

    fun alOcultarse() {
        aLaVista = false
        soltarSiSobra()
    }

    /** Se acaba de dar el permiso. */
    fun alDarPermiso() {
        if (aLaVista || esperas.isNotEmpty()) escuchar()
    }

    /** Se confirmó un gasto nuevo. */
    fun alConfirmar(viaje: String, gasto: String) {
        if (!habilitada()) return
        val espera = Espera(viaje, gasto, ahoraMs())
        if (ReglasDeUbicacion.suficiente(mejor(espera))) return registrar(espera)
        escuchar()
        // sin permiso no va a llegar nada: queda lo que se haya leído
        if (cortar == null) return registrar(espera)
        esperas += espera
        contar()
        espera.vencimiento = alcance.launch {
            delay(ReglasDeUbicacion.ESPERA_MS)
            terminar(espera)
        }
        alQuedarEsperando()
    }

    /**
     * Se encendió o apagó desde Ajustes. Apagada: se corta la lectura y se descartan los gastos que esperaban (nadie escribe
     * una ubicación después de pedir que no se tome); encendida y a la vista: se vuelve a escuchar.
     */
    fun alCambiarHabilitada(valor: Boolean) {
        if (valor) {
            if (aLaVista) escuchar()
            return
        }
        esperas.forEach { it.vencimiento?.cancel() }
        esperas.clear()
        recientes.clear()
        contar()
        cortar?.invoke()
        cortar = null
    }

    private fun escuchar() {
        if (cortar == null && habilitada()) cortar = fuente.escuchar(::alLeer)
    }

    private fun alLeer(l: LecturaDeUbicacion) {
        recientes += l
        // se guarda solo lo que todavía puede servirle a alguien
        val desde = (esperas.minOfOrNull { it.confirmado } ?: ahoraMs()) - ReglasDeUbicacion.VIGENCIA_MS
        recientes.removeAll { it.tomadaEn < desde }
        // con el celular dormido el reloj de la espera se atrasa: acá se cierran también las ya vencidas
        esperas.filter { ReglasDeUbicacion.suficiente(mejor(it)) || ahoraMs() - it.confirmado >= ReglasDeUbicacion.ESPERA_MS }.forEach(::terminar)
    }

    private fun mejor(e: Espera) = ReglasDeUbicacion.mejor(recientes, e.confirmado)

    private fun terminar(e: Espera) {
        if (!esperas.remove(e)) return
        e.vencimiento?.cancel()
        registrar(e)
        contar()
        soltarSiSobra()
    }

    private fun registrar(e: Espera) {
        if (!habilitada()) return
        val l = mejor(e)?.let { it.copy(tomadaEn = horaMs() - (ahoraMs() - it.tomadaEn)) } ?: return
        // si no se pudo (el viaje ya no está), el gasto queda sin ubicación
        // cuenta hasta que queda escrita: el servicio no se suelta antes
        escribiendo++
        contar()
        alcance.launch {
            try {
                withContext(hilo) { runCatching { guardar(e.viaje, e.gasto, l) } }
            } finally {
                escribiendo--
                contar()
            }
        }
    }

    private fun contar() {
        _esperando.value = esperas.size + escribiendo
    }

    private fun soltarSiSobra() {
        if (aLaVista || esperas.isNotEmpty()) return
        cortar?.invoke()
        cortar = null
    }
}
