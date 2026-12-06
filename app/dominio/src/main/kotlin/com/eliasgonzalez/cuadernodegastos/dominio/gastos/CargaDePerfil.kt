// Cambiar el perfil propio (apodo, emoji y color): una sola operación con lo que cambió.
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class BorradorDePerfil(val apodo: String, val color: String, val emoji: String)

object CargaDePerfil {
    const val APODO_MAXIMO = 40

    fun como(i: Integrante) = BorradorDePerfil(i.apodo, i.color, i.emoji)

    /** Otro integrante ya se llama así (sin mayúsculas ni tildes ni espacios de más). */
    fun apodoRepetido(integrantes: List<Integrante>, id: String, apodo: String): Boolean {
        fun norm(t: String) = java.text.Normalizer.normalize(t.trim().lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}"), "").replace(Regex("\\s+"), " ")
        return integrantes.any { it.id != id && norm(it.apodo) == norm(apodo) }
    }

    /** Solo lo que cambió; vacío si nada. */
    fun edicion(id: String, antes: BorradorDePerfil, despues: BorradorDePerfil): List<CambioDePlan> {
        val campos = buildMap<String, JsonPrimitive> {
            if (despues.apodo.trim() != antes.apodo) put("apodo", JsonPrimitive(despues.apodo.trim()))
            if (despues.color != antes.color) put("color", JsonPrimitive(despues.color))
            if (despues.emoji != antes.emoji) put("emoji", JsonPrimitive(despues.emoji))
        }
        return if (campos.isEmpty()) emptyList() else listOf(CambioDePlan("member.update", "member", id, JsonObject(campos)))
    }
}
