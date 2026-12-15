// La última respuesta del servidor sobre los celulares de cada viaje, para mostrarla cuando no se le puede volver a preguntar.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import android.content.SharedPreferences
import com.eliasgonzalez.cuadernodegastos.red.CelularDelViaje
import com.eliasgonzalez.cuadernodegastos.red.Familia
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

interface FamiliaGuardada {
    fun leer(): Familia?

    fun guardar(familia: Familia)
}

class FamiliaEnMemoria : FamiliaGuardada {
    @Volatile
    private var ultima: Familia? = null

    override fun leer() = ultima

    override fun guardar(familia: Familia) {
        ultima = familia
    }
}

class FamiliaEnPreferencias(private val preferencias: SharedPreferences, private val viaje: String) : FamiliaGuardada {
    // algo ilegible es como no tener nada
    override fun leer(): Familia? = preferencias.getString(viaje, null)?.let { runCatching { deTexto(it) }.getOrNull() }

    override fun guardar(familia: Familia) {
        preferencias.edit().putString(viaje, aTexto(familia)).apply()
    }

    private fun aTexto(f: Familia) = buildJsonObject {
        put("cabeza", f.cabeza)
        put("ahora", f.ahora)
        putJsonArray("celulares") {
            for (c in f.celulares) addJsonObject {
                put("dispositivo", c.dispositivo)
                put("integrante", c.integrante)
                put("nombre", c.nombre)
                put("visto", c.ultimoVistoEn)
                put("seq", c.ultimoSeqVisto)
                put("pendientes", c.pendientes)
                put("revocado", c.revocado)
            }
        }
    }.toString()

    private fun deTexto(texto: String): Familia {
        val o = Json.parseToJsonElement(texto).jsonObject
        fun JsonObject.valor(campo: String) = getValue(campo).jsonPrimitive
        val celulares = o.getValue("celulares").jsonArray.map { it.jsonObject }.map {
            CelularDelViaje(
                it.valor("dispositivo").content, it.valor("integrante").content, it.valor("nombre").content, it.valor("visto").longOrNull,
                it.valor("seq").long, it.valor("pendientes").long, it.valor("revocado").boolean,
            )
        }
        return Familia(celulares, o.valor("cabeza").long, o.valor("ahora").long)
    }

    companion object {
        const val ARCHIVO = "familia-de-los-viajes"
    }
}
