// Lo que la app necesita para hablar con el asistente: con qué credencial, quién es la persona y si está encendido.
package com.eliasgonzalez.cuadernodegastos.asistente

import android.content.SharedPreferences
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EstadoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.SecretoDePersona
import com.eliasgonzalez.cuadernodegastos.red.AccesoAlAsistente
import com.eliasgonzalez.cuadernodegastos.red.ClienteDelAsistente
import com.eliasgonzalez.cuadernodegastos.red.Respuesta
import com.eliasgonzalez.cuadernodegastos.sesion.Tokens
import com.eliasgonzalez.cuadernodegastos.sincronizacion.Sincronizacion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Todo lo de acá bloquea: fuera del hilo principal. */
class AsistenteDeLaApp(
    private val prefs: SharedPreferences,
    private val tokens: Tokens,
    private val sincronizacion: () -> Sincronizacion,
    private val base: String,
    private val versionDeLaApp: String,
) {
    companion object {
        const val ARCHIVO = "asistente"
        private const val HABILITADO = "habilitado"
        private const val DECISIONES = "decisiones"
    }

    // lo último que dijo el servidor, para que el botón no aparezca y desaparezca al abrir sin conexión
    private val _disponible = MutableStateFlow(prefs.getBoolean(HABILITADO, false))
    val disponible: StateFlow<Boolean> = _disponible

    // lo confirmado o cancelado que el servidor todavía no sabe: «viaje|propuesta|estado»
    private fun sinAvisar(): Set<String> = prefs.getStringSet(DECISIONES, emptySet()).orEmpty()

    @Synchronized
    fun anotarDecision(viaje: String, propuesta: String, estado: EstadoDePropuesta) {
        prefs.edit().putStringSet(DECISIONES, sinAvisar() + "$viaje|$propuesta|${estado.name}").commit()
    }

    /** Se quita lo que se pudo avisar, o lo que ya no tiene sentido repetir. */
    fun informarDecisiones() {
        for (d in sinAvisar()) {
            val (viaje, propuesta, estado) = d.split('|').takeIf { it.size == 3 } ?: continue
            val r = cliente(viaje)?.decidir(propuesta, EstadoDePropuesta.valueOf(estado)) ?: continue
            if (r is Respuesta.Mal && r.falla.reintentable) continue
            // el candado solo para la lista: con mala señal, avisar tarda y no puede frenar a quien anota
            quitar(d)
        }
    }

    @Synchronized
    private fun quitar(decision: String) {
        prefs.edit().putStringSet(DECISIONES, sinAvisar() - decision).commit()
    }

    fun decididasSinAvisar(): Map<String, EstadoDePropuesta> =
        sinAvisar().mapNotNull { d -> d.split('|').takeIf { it.size == 3 }?.let { it[1] to EstadoDePropuesta.valueOf(it[2]) } }.toMap()

    /** Lo escrito sin mandar en cada viaje, mientras la app siga abierta. */
    val borradores = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** El cliente con la credencial de ese viaje, o null si este celular no está vinculado a él. */
    fun cliente(viaje: String): ClienteDelAsistente? {
        val token = sincronizacion().credenciales(viaje)?.token ?: return null
        return ClienteDelAsistente(AccesoAlAsistente(base, { token }, { tokens.persona { SecretoDePersona.nuevo() } }, versionDeLaApp))
    }

    /** Pregunta si está encendido; sin respuesta queda lo que se sabía. */
    fun revisar(viaje: String) {
        val r = cliente(viaje)?.estado() as? Respuesta.Bien ?: return
        prefs.edit().putBoolean(HABILITADO, r.valor.habilitado).apply()
        _disponible.value = r.valor.habilitado
    }

    /**
     * Liga con la persona todos los viajes del celular, para que el asistente pueda consultarlos. Devuelve lo que falló con
     * el viaje que se está mirando; lo de los otros no impide usar el chat.
     */
    fun ligar(viajeActual: String): FallaDelChat? {
        var falla: FallaDelChat? = null
        for (viaje in sincronizacion().viajes()) {
            val r = cliente(viaje)?.ligar() ?: continue
            if (viaje == viajeActual && r is Respuesta.Mal) falla = r.falla
        }
        return falla
    }
}
