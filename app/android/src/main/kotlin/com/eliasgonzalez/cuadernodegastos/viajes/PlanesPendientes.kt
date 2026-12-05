// Lo del plan de un viaje nuevo que no se pudo guardar al crearlo (se cortó la conexión): queda en el celular hasta que
// el viaje baje y se pueda registrar. Sobrevive a que se cierre la app.
package com.eliasgonzalez.cuadernodegastos.viajes

import android.content.SharedPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Lo que falta registrar: tope y efectivo por código de moneda, y los objetivos. */
data class PlanPendiente(
    val topes: Map<String, Long>,
    val efectivoInicial: Map<String, Long>,
    val objetivos: String?,
    /** Algo no se pudo guardar nunca (hay que decirlo). */
    val rechazado: Boolean = false,
) {
    val vacio get() = topes.isEmpty() && efectivoInicial.isEmpty() && objetivos == null
}

interface PlanesPendientes {
    fun guardar(viaje: String, plan: PlanPendiente)

    fun leer(viaje: String): PlanPendiente?

    fun borrar(viaje: String)
}

class PlanesEnMemoria : PlanesPendientes {
    private val planes = java.util.concurrent.ConcurrentHashMap<String, PlanPendiente>()

    override fun guardar(viaje: String, plan: PlanPendiente) {
        planes[viaje] = plan
    }

    override fun leer(viaje: String) = planes[viaje]

    override fun borrar(viaje: String) {
        planes.remove(viaje)
    }
}

class PlanesEnPreferencias(private val preferencias: SharedPreferences) : PlanesPendientes {
    companion object {
        const val ARCHIVO = "planes_pendientes"
    }

    override fun guardar(viaje: String, plan: PlanPendiente) {
        val json = buildMap<String, JsonElement> {
            put("topes", JsonObject(plan.topes.mapValues { JsonPrimitive(it.value) }))
            put("efectivo", JsonObject(plan.efectivoInicial.mapValues { JsonPrimitive(it.value) }))
            plan.objetivos?.let { put("objetivos", JsonPrimitive(it)) }
            if (plan.rechazado) put("rechazado", JsonPrimitive(true))
        }
        // commit y no apply: tiene que quedar escrito antes de seguir
        preferencias.edit().putString(viaje, JsonObject(json).toString()).commit()
    }

    override fun leer(viaje: String): PlanPendiente? {
        val texto = preferencias.getString(viaje, null) ?: return null
        return runCatching {
            val o = Json.parseToJsonElement(texto).jsonObject
            fun montos(campo: String) = o[campo]?.jsonObject.orEmpty().mapNotNull { (k, v) -> v.jsonPrimitive.longOrNull?.let { k to it } }.toMap()
            PlanPendiente(montos("topes"), montos("efectivo"), o["objetivos"]?.jsonPrimitive?.content, o["rechazado"] != null)
        }.getOrNull()
    }

    override fun borrar(viaje: String) {
        preferencias.edit().remove(viaje).commit()
    }
}
