// Mi perfil: apodo, emoji y color propios; se guarda solo lo que cambió.
package com.eliasgonzalez.cuadernodegastos.pantallas.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.BorradorDePerfil
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDePerfil
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Perfiles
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

/** Cómo se ve la persona hoy: para la fila de Ajustes. */
data class PerfilEnPantalla(val emoji: String, val fondo: String, val apodo: String)

data class HojaDePerfil(
    val apodo: String,
    val emoji: String,
    val color: String,
    /** Los emojis que ya eligió otro integrante: se ven apagados. */
    val ocupados: Set<String>,
    val opciones: List<String>,
    val enviando: Boolean = false,
    val hayCambios: Boolean = false,
    val preguntar: Boolean = false,
    val error: Int? = null,
)

data class MiPerfilEstado(val perfil: PerfilEnPantalla? = null, val hoja: HojaDePerfil? = null)

class MiPerfilViewModel(
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    /** Mi id de integrante, o null si no se sabe. */
    private val yo: () -> String?,
    /** Registra todo o nada (bloquea); false si se rechazó. */
    private val guardar: (List<CambioDePlan>) -> Boolean,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val hoja = MutableStateFlow<HojaDePerfil?>(null)
    private var antes: BorradorDePerfil? = null
    private var miId = ""

    private val actual = cambios.map {
        runCatching {
            val i = lector().integrantes().firstOrNull { it.id == yo() }
            i?.let { PerfilEnPantalla(it.emoji, Perfiles.emojis.firstOrNull { e -> e.emoji == it.emoji }?.fondo ?: "#EEE8D8", it.apodo) }
        }.getOrNull()
    }.flowOn(hilo)

    val estado: StateFlow<MiPerfilEstado> = combine(actual, hoja) { p, h -> MiPerfilEstado(p, h) }.stateIn(viewModelScope, SharingStarted.Eagerly, MiPerfilEstado())

    fun alAbrir() {
        // un segundo toque no pisa lo que ya se está editando
        if (hoja.value != null || abriendo) return
        abriendo = true
        viewModelScope.launch {
            val h = withContext(hilo) {
                runCatching {
                    val l = lector()
                    val todos = l.integrantesALaVista()
                    val yoMismo = todos.firstOrNull { it.id == yo() } ?: return@runCatching null
                    miId = yoMismo.id
                    antes = CargaDePerfil.como(yoMismo)
                    val ocupados = todos.filter { it.id != yoMismo.id }.map { it.emoji }.toSet()
                    // el propio va aunque esta versión no lo ofrezca (si no, no se vería cuál tiene)
                    HojaDePerfil(yoMismo.apodo, yoMismo.emoji, yoMismo.color, ocupados, (Perfiles.emojis.map { it.emoji } + yoMismo.emoji).distinct())
                }.getOrNull()
            }
            hoja.value = h
            abriendo = false
        }
    }

    private var abriendo = false

    private fun cambiar(f: (HojaDePerfil) -> HojaDePerfil) {
        val h = hoja.value ?: return
        if (h.enviando) return
        val nueva = f(h).copy(error = null)
        val previo = antes ?: return
        hoja.value = nueva.copy(hayCambios = nueva.apodo.trim() != previo.apodo || nueva.emoji != previo.emoji || nueva.color != previo.color)
    }

    // sin cortar un emoji a la mitad (un par sustituto partido no es texto válido)
    fun alCambiarApodo(v: String) = cambiar { it.copy(apodo = recortar(v)) }

    private fun recortar(v: String): String {
        val corte = v.take(CargaDePerfil.APODO_MAXIMO)
        return if (corte.isNotEmpty() && corte.length < v.length && Character.isHighSurrogate(corte.last())) corte.dropLast(1) else corte
    }

    fun alElegirEmoji(v: String) = cambiar { if (v in it.ocupados) it else it.copy(emoji = v) }

    fun alElegirColor(v: String) = cambiar { it.copy(color = v) }

    fun alCerrar() {
        val h = hoja.value ?: return
        if (h.enviando) return
        hoja.value = if (h.hayCambios) h.copy(preguntar = true) else null
    }

    fun alSeguirEditando() {
        hoja.value = hoja.value?.copy(preguntar = false)
    }

    fun alDescartar() {
        if (hoja.value?.enviando != true) hoja.value = null
    }

    fun alGuardar() {
        val h = hoja.value ?: return
        if (h.enviando) return
        if (h.apodo.isBlank()) {
            hoja.value = h.copy(error = R.string.perfil_falta_apodo)
            return
        }
        val previo = antes ?: return
        hoja.value = h.copy(enviando = true, error = null)
        viewModelScope.launch {
            var ocupadosAhora: Set<String>? = null
            val problema = withContext(hilo) {
                runCatching {
                    // se vuelve a mirar: otro integrante pudo quedarse con ese apodo o ese emoji
                    val todos = lector().integrantesALaVista()
                    ocupadosAhora = todos.filter { it.id != miId }.map { it.emoji }.toSet()
                    when {
                        CargaDePerfil.apodoRepetido(todos, miId, h.apodo) -> R.string.perfil_apodo_repetido
                        todos.any { it.id != miId && it.emoji == h.emoji && h.emoji != previo.emoji } -> R.string.perfil_emoji_ocupado
                        else -> {
                            val cambios = CargaDePerfil.edicion(miId, previo, BorradorDePerfil(h.apodo, h.color, h.emoji))
                            if (cambios.isEmpty() || guardar(cambios)) null else R.string.perfil_no_se_guardo
                        }
                    }
                }.getOrElse { R.string.perfil_no_se_guardo }
            }
            hoja.value = if (problema == null) {
                null
            } else {
                // con el emoji tomado: se apaga en la hoja y se vuelve al que se tenía (si no, el mismo error se repetiría)
                val ocupados = ocupadosAhora ?: h.ocupados
                val emoji = if (h.emoji in ocupados) previo.emoji else h.emoji
                val nueva = h.copy(enviando = false, error = problema, ocupados = ocupados, emoji = emoji)
                nueva.copy(hayCambios = nueva.apodo.trim() != previo.apodo || nueva.emoji != previo.emoji || nueva.color != previo.color)
            }
        }
    }
}
