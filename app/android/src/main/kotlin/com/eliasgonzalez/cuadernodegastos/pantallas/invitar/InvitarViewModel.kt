// Pide al servidor un código de invitación (para alguien nuevo o para el celular nuevo de alguien).
package com.eliasgonzalez.cuadernodegastos.pantallas.invitar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.red.Invitacion
import com.eliasgonzalez.cuadernodegastos.red.Rechazo
import com.eliasgonzalez.cuadernodegastos.red.Resultado
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class FalloAlInvitar { SIN_CONEXION, DEMASIADAS, SOLO_ORGANIZADOR, APP_VIEJA, OTRO }

data class InvitarEstado(
    val pidiendo: Boolean = true,
    val viaje: String = "",
    /** El integrante cuyo celular se reemplaza; null para alguien nuevo. */
    val reemplazaA: String? = null,
    val codigo: String? = null,
    /** "vence en 23 h 59 min". */
    val vence: String = "",
    val vencido: Boolean = false,
    /** "el domingo 6 a las 14:06", para compartir. */
    val hasta: String = "",
    val esReemplazo: Boolean = false,
    /** Alguien entró con el código que se está mostrando: su apodo. */
    val usadoPor: String? = null,
    val fallo: FalloAlInvitar? = null,
)

/** Para el mensaje que se comparte (se lee horas después): "el domingo 6 a las 14:06". */
fun hastaCuando(venceMs: Long, zona: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
    val d = java.time.Instant.ofEpochMilli(venceMs).atZone(zona)
    val dias = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
    return "el ${dias[d.dayOfWeek.value - 1]} ${d.dayOfMonth} a las %02d:%02d".format(d.hour, d.minute)
}

fun venceEn(venceMs: Long, ahoraMs: Long): String {
    val minutos = (venceMs - ahoraMs) / 60_000
    return when {
        minutos <= 0 -> "vencido"
        minutos < 60 -> "vence en $minutos min"
        minutos % 60 == 0L -> "vence en ${minutos / 60} h"
        else -> "vence en ${minutos / 60} h ${minutos % 60} min"
    }
}

class InvitarViewModel(
    /** El nombre del viaje y el apodo del integrante que se reemplaza, si es el caso (bloquea). */
    private val nombres: () -> Pair<String, String?>,
    /** El código (bloquea); con `true`, uno nuevo aunque haya otro vigente. null: este celular ya no puede. */
    private val invitar: (Boolean) -> Resultado<Invitacion>?,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    /** Se sabe desde el principio: el título y la advertencia no esperan a la red. */
    esReemplazo: Boolean = false,
    /** Los códigos ya usados de este viaje: vencimiento y apodo. */
    usados: Flow<Map<Long, String>> = emptyFlow(),
) : ViewModel() {
    private val _estado = MutableStateFlow(InvitarEstado(esReemplazo = esReemplazo))
    val estado: StateFlow<InvitarEstado> = _estado

    private var vence = 0L
    private var pidiendo = false

    init {
        pedir(false)
        viewModelScope.launch {
            combine(_estado, usados) { e, u -> if (e.codigo == null) null else u[vence] }
                .filterNotNull()
                .collect { apodo -> _estado.update { it.copy(usadoPor = apodo) } }
        }
    }

    /** [nuevo]: otro código aunque haya uno vigente (los anteriores siguen sirviendo hasta que vencen). */
    fun pedir(nuevo: Boolean) {
        if (pidiendo) return
        pidiendo = true
        _estado.value = _estado.value.copy(pidiendo = true, fallo = null)
        viewModelScope.launch {
            val (n, r) = withContext(hilo) {
                runCatching { nombres() }.getOrNull() to runCatching { invitar(nuevo) }.getOrNull()
            }
            pidiendo = false
            val base = _estado.value.copy(pidiendo = false, viaje = n?.first.orEmpty(), reemplazaA = n?.second)
            _estado.value = if (r is Resultado.Ok) {
                vence = r.valor.venceEn
                base.copy(codigo = r.valor.codigo, vence = venceEn(vence, ahoraMs()), vencido = vence <= ahoraMs(), hasta = hastaCuando(vence))
            } else {
                base.copy(fallo = falloDe(r))
            }
        }
    }

    /** El tiempo que le queda se vuelve a calcular (la pantalla lo pide cada minuto). */
    fun alPasarElTiempo() {
        if (_estado.value.codigo != null) _estado.value = _estado.value.copy(vence = venceEn(vence, ahoraMs()), vencido = vence <= ahoraMs())
    }

    private fun falloDe(r: Resultado<Invitacion>?) = when (r) {
        Resultado.SinConexion, Resultado.Incierto -> FalloAlInvitar.SIN_CONEXION
        Resultado.AppDesactualizada -> FalloAlInvitar.APP_VIEJA
        is Resultado.Rechazado -> when (r.motivo) {
            Rechazo.DEMASIADAS_INVITACIONES -> FalloAlInvitar.DEMASIADAS
            Rechazo.SOLO_ORGANIZADOR -> FalloAlInvitar.SOLO_ORGANIZADOR
            else -> FalloAlInvitar.OTRO
        }
        else -> FalloAlInvitar.OTRO
    }
}
