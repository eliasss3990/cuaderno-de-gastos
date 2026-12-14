// Quiénes están sacados de cada viaje según el servidor: se guarda para que valga sin conexión.
package com.eliasgonzalez.cuadernodegastos.sincronizacion

import android.content.SharedPreferences

interface RegistroDeSacados {
    fun leer(viaje: String): Set<String>

    fun guardar(viaje: String, sacados: Set<String>)
}

class SacadosEnMemoria : RegistroDeSacados {
    private val porViaje = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

    override fun leer(viaje: String): Set<String> = porViaje[viaje].orEmpty()

    override fun guardar(viaje: String, sacados: Set<String>) {
        porViaje[viaje] = sacados
    }
}

class SacadosEnPreferencias(private val preferencias: SharedPreferences) : RegistroDeSacados {
    override fun leer(viaje: String): Set<String> = preferencias.getStringSet(viaje, null).orEmpty().toSet()

    override fun guardar(viaje: String, sacados: Set<String>) {
        preferencias.edit().putStringSet(viaje, sacados).apply()
    }

    companion object {
        const val ARCHIVO = "integrantes-sacados"
    }
}
