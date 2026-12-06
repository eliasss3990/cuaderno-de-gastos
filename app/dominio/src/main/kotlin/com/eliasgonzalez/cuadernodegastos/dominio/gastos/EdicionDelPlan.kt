// Editar el plan de un viaje: de lo que se vio al abrir y lo que quedó, salen solo las operaciones de lo que cambió
// (lo que otro celular tocó mientras tanto y acá no se cambió, no se pisa).
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MonedaDelPlan
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class MonedaEditada(val moneda: Moneda, val habilitada: Boolean, val topeMinor: Long?, val efectivoMinor: Long?)

data class PlanEditable(
    val nombre: String,
    val fechaInicio: String?,
    val fechaFin: String?,
    val objetivos: String?,
    val monedas: List<MonedaEditada>,
)

/** Una operación del plan, a falta de su id y su marca. */
data class CambioDePlan(val tipo: String, val entidad: String, val entidadId: String, val payload: JsonObject) {
    fun operacion(opId: String, marca: String) = Operacion(opId, tipo, entidad, entidadId, marca, payload, 1)
}

object EdicionDelPlan {
    fun de(viaje: Viaje, monedas: List<MonedaDelPlan>) = PlanEditable(
        viaje.nombre, viaje.fechaInicio, viaje.fechaFin, viaje.objetivos,
        monedas.map { MonedaEditada(it.moneda, it.habilitada, it.topeMinor, it.efectivoInicialMinor) },
    )

    /**
     * Las monedas que entran, sus montos y las que salen, y el viaje: primero si queda abierto (una fecha nueva puede
     * reabrirlo) y al final si [cierra] (cerrado, ya no aceptaría lo demás). Cada fecha viaja solo si se cambió.
     */
    fun cambios(viajeId: String, antes: PlanEditable, despues: PlanEditable, cierra: Boolean = false): List<CambioDePlan> {
        val delViaje = buildMap<String, JsonElement> {
            if (despues.nombre != antes.nombre) put("nombre", JsonPrimitive(despues.nombre))
            if (despues.fechaInicio != antes.fechaInicio) put("fecha_inicio", texto(despues.fechaInicio))
            if (despues.fechaFin != antes.fechaFin) put("fecha_fin", texto(despues.fechaFin))
            if (despues.objetivos != antes.objetivos) put("objetivos", texto(despues.objetivos))
            // aunque al abrir no hubiera nada puesto a mano: otro pudo cerrarlo mientras tanto
            if (despues.fechaInicio != antes.fechaInicio || despues.fechaFin != antes.fechaFin) put("estado_manual", JsonNull)
        }
        val previas = antes.monedas.associateBy { it.moneda.codigo }
        val entran = mutableListOf<CambioDePlan>()
        val montos = mutableListOf<CambioDePlan>()
        val salen = mutableListOf<CambioDePlan>()
        for (m in despues.monedas) {
            val codigo = m.moneda.codigo
            val a = previas[codigo]
            fun cambio(tipo: String, campos: Map<String, JsonElement>) = CambioDePlan(tipo, "trip_currency", codigo, JsonObject(campos))
            if (m.habilitada && a?.habilitada != true) {
                // una que ya existía conserva sus decimales y su símbolo
                val moneda = a?.moneda ?: m.moneda
                entran += cambio("currency.enable", mapOf("habilitada" to JsonPrimitive(1), "decimales" to JsonPrimitive(moneda.decimales), "simbolo" to JsonPrimitive(moneda.simbolo)))
            }
            if (!m.habilitada) {
                if (a?.habilitada == true) salen += cambio("currency.disable", mapOf("habilitada" to JsonPrimitive(0)))
                continue
            }
            val campos = buildMap<String, JsonElement> {
                if (m.topeMinor != a?.topeMinor) put("tope_minor", numero(m.topeMinor))
                if (m.efectivoMinor != a?.efectivoMinor) put("efectivo_inicial_minor", numero(m.efectivoMinor))
            }
            if (campos.isNotEmpty()) montos += cambio("currency.update", campos)
        }
        val viaje = if (delViaje.isEmpty()) emptyList() else listOf(CambioDePlan("trip.update", "trip", viajeId, JsonObject(delViaje)))
        val monedas = entran + montos + salen
        return if (cierra) monedas + viaje else viaje + monedas
    }

    private fun texto(v: String?): JsonElement = v?.let(::JsonPrimitive) ?: JsonNull

    private fun numero(v: Long?): JsonElement = v?.let(::JsonPrimitive) ?: JsonNull
}
