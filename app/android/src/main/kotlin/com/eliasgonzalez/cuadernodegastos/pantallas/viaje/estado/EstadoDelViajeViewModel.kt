// La hoja del estado del viaje: en qué está, por qué, y empezarlo, cerrarlo o reabrirlo.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje.estado

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDeEstado
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.NuevoFin
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Formatos
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Por qué está como está. */
enum class Motivo { EMPIEZA_SOLO, SIN_SALIDA, SE_CIERRA_SOLO, SIN_FIN, EMPEZADO_A_MANO, CERRADO_A_MANO, TERMINO }

data class EstadoEnHoja(
    val cargando: Boolean = true,
    val estado: EstadoViaje = EstadoViaje.PLANIFICADO,
    val aMano: Boolean = false,
    val motivo: Motivo = Motivo.SIN_SALIDA,
    /** La fecha que acompaña al motivo, ya escrita. */
    val fecha: String = "",
    /** Cerrado y para reabrir hace falta otra fecha de fin. */
    val pideFin: Boolean = false,
    val fin: NuevoFin = NuevoFin.UNA_SEMANA,
    val nuevaFecha: String = "",
    /** Con algo puesto a mano: en qué quedaría si vuelve a seguir las fechas. */
    val enAutomatico: EstadoViaje? = null,
    val guardando: Boolean = false,
    val fallo: Boolean = false,
    /** Sube con cada cambio guardado. */
    val guardados: Int = 0,
)

private data class Propio(val fin: NuevoFin = NuevoFin.UNA_SEMANA, val guardando: Boolean = false, val fallo: Boolean = false, val guardados: Int = 0)

class EstadoDelViajeViewModel(
    private val viaje: String,
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    /** Registra todo o nada; false si no se pudo (bloquea). */
    private val guardar: (List<CambioDePlan>) -> Boolean,
    /** La hora corregida con la del servidor (bloquea). */
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val propio = MutableStateFlow(Propio())
    private val alMirar = MutableStateFlow(0)

    val estado: StateFlow<EstadoEnHoja> = combine(combine(cambios, alMirar) { _, _ -> }.map { runCatching { lector().viaje()?.let { it to ahoraMs() } }.getOrNull() }.flowOn(hilo), propio) { l, p ->
        if (l == null) EstadoEnHoja() else armar(l.first, l.second, p)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, EstadoEnHoja())

    private fun armar(v: Viaje, ahora: Long, p: Propio): EstadoEnHoja {
        val estado = EstadoDelViaje.estado(CambioDeEstado.plan(v), ahora)
        val aMano = v.estadoManual != null
        val porFechas = estado == EstadoViaje.CERRADO && CambioDeEstado.terminoPorFechas(v, ahora)
        val (motivo, fecha) = when (estado) {
            EstadoViaje.PLANIFICADO -> v.fechaInicio?.let { Motivo.EMPIEZA_SOLO to it } ?: (Motivo.SIN_SALIDA to null)
            EstadoViaje.EN_CURSO -> if (aMano) Motivo.EMPEZADO_A_MANO to null else v.fechaFin?.let { Motivo.SE_CIERRA_SOLO to it } ?: (Motivo.SIN_FIN to null)
            EstadoViaje.CERRADO -> if (porFechas) Motivo.TERMINO to v.fechaFin else Motivo.CERRADO_A_MANO to null
        }
        return EstadoEnHoja(
            cargando = false, estado = estado, aMano = aMano, motivo = motivo, fecha = fecha?.let(Formatos::fechaLarga).orEmpty(),
            pideFin = porFechas, fin = p.fin, nuevaFecha = CambioDeEstado.fin(v, p.fin, ahora)?.let(Formatos::fechaLarga).orEmpty(),
            enAutomatico = if (aMano) CambioDeEstado.sinLoPuestoAMano(v, ahora) else null,
            guardando = p.guardando, fallo = p.fallo, guardados = p.guardados,
        )
    }

    /** Al abrir la hoja: el día puede haber cambiado desde la última lectura. */
    fun alAbrir() {
        propio.value = propio.value.copy(fallo = false)
        alMirar.value++
    }

    fun alElegirFin(fin: NuevoFin) {
        propio.value = propio.value.copy(fin = fin, fallo = false)
    }

    fun alEmpezar() = aplicar { CambioDeEstado.empezar(viaje) }

    fun alCerrar() = aplicar { CambioDeEstado.cerrar(viaje) }

    fun alVolverAlAutomatico() = aplicar { CambioDeEstado.automatico(viaje) }

    fun alReabrir() {
        // si mientras tanto cambió el motivo (pasó la medianoche, otro tocó las fechas), se muestra y no se guarda
        val mostrado = estado.value.pideFin
        val elegido = propio.value.fin
        aplicar {
            val v = checkNotNull(lector().viaje())
            val ahora = ahoraMs()
            val porFechas = CambioDeEstado.terminoPorFechas(v, ahora)
            when {
                porFechas != mostrado -> null
                porFechas -> CambioDeEstado.reabrir(viaje, v, elegido, ahora)
                else -> CambioDeEstado.reabrirCerradoAMano(viaje, v, ahora)
            }
        }
    }

    /** [cambios] null: lo que se veía ya no vale; se vuelve a leer. */
    private fun aplicar(cambios: () -> List<CambioDePlan>?) {
        if (propio.value.guardando) return
        propio.value = propio.value.copy(guardando = true, fallo = false)
        viewModelScope.launch {
            val r = withContext(hilo) { runCatching { cambios()?.let { if (guardar(it)) Salio.BIEN else Salio.MAL } ?: Salio.VIEJO }.getOrDefault(Salio.MAL) }
            val p = propio.value
            propio.value = p.copy(guardando = false, fallo = r == Salio.MAL, guardados = p.guardados + if (r == Salio.BIEN) 1 else 0)
            if (r == Salio.VIEJO) alMirar.value++
        }
    }
}

private enum class Salio { BIEN, MAL, VIEJO }
