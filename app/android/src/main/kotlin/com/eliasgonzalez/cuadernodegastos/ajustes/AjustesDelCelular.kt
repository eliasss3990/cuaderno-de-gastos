// Lo que cada persona elige en su celular (no se sincroniza con los demás).
package com.eliasgonzalez.cuadernodegastos.ajustes

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AjustesDelCelular(private val preferencias: SharedPreferences) {
    companion object {
        const val ARCHIVO = "ajustes"
        private const val UBICACION = "ubicacion"
        private const val SOLO_WIFI = "solo_wifi"
        private const val MODO_SERIO = "modo_serio"
        private const val VIBRAR = "vibrar_al_guardar"
    }

    private val _ubicacion = MutableStateFlow(preferencias.getBoolean(UBICACION, true))
    private val _soloWifi = MutableStateFlow(preferencias.getBoolean(SOLO_WIFI, false))

    private val _modoSerio = MutableStateFlow(preferencias.getBoolean(MODO_SERIO, false))
    private val _vibrar = MutableStateFlow(preferencias.getBoolean(VIBRAR, true))

    /** Sin frases graciosas ni vibración (apagado por defecto). */
    val modoSerio: StateFlow<Boolean> = _modoSerio

    /** Una vibración suave al guardar un gasto (activo por defecto; el modo serio la apaga). */
    val vibrarAlGuardar: StateFlow<Boolean> = _vibrar

    /** Si hoy corresponde vibrar al guardar. */
    fun vibra(): Boolean = _vibrar.value && !_modoSerio.value

    fun modoSerio(valor: Boolean) {
        preferencias.edit().putBoolean(MODO_SERIO, valor).apply()
        _modoSerio.value = valor
    }

    fun vibrarAlGuardar(valor: Boolean) {
        preferencias.edit().putBoolean(VIBRAR, valor).apply()
        _vibrar.value = valor
    }

    /** Tomar la ubicación en cada gasto (activo por defecto). */
    val ubicacion: StateFlow<Boolean> = _ubicacion

    /** Subir los comprobantes solo con una red sin tarifa por uso (apagado por defecto). */
    val soloWifi: StateFlow<Boolean> = _soloWifi

    fun ubicacionActiva(valor: Boolean) {
        preferencias.edit().putBoolean(UBICACION, valor).apply()
        _ubicacion.value = valor
    }

    fun soloWifi(valor: Boolean) {
        preferencias.edit().putBoolean(SOLO_WIFI, valor).apply()
        _soloWifi.value = valor
    }
}

/** Hay una red sin tarifa por uso (Wi-Fi, cable): no son datos móviles. */
fun hayRedSinTarifa(contexto: Context): Boolean {
    val c = contexto.getSystemService(ConnectivityManager::class.java) ?: return false
    val redes = c.getNetworkCapabilities(c.activeNetwork ?: return false) ?: return false
    return redes.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) && redes.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
