// Cargar un movimiento de efectivo: cambio de moneda, retiro de cajero o ajuste a mano (una sola operación cada uno).
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object CargaDeEfectivo {
    private fun crear(id: String, campos: Map<String, JsonPrimitive>, cuando: Long, nota: String?) = CambioDePlan(
        "cashmove.create", "cash_movement", id,
        JsonObject(buildMap {
            putAll(campos)
            put("cuando", JsonPrimitive(cuando))
            nota?.trim()?.takeIf { it.isNotEmpty() }?.let { put("nota", JsonPrimitive(it)) }
        }),
    )

    /** «Ahora tengo [saldoMinor]»: desde ese momento es la base del saldo de esa moneda (puede ser cero). */
    fun ajuste(id: String, moneda: String, saldoMinor: Long, cuando: Long, nota: String? = null) = crear(
        id, mapOf("tipo" to JsonPrimitive("AJUSTE"), "moneda_ajuste" to JsonPrimitive(moneda), "saldo_ajuste_minor" to JsonPrimitive(saldoMinor)), cuando, nota,
    )

    /** Se sacó plata de un cajero: suma lo recibido a esa moneda. */
    fun retiro(id: String, moneda: String, montoMinor: Long, cuando: Long, nota: String? = null) = crear(
        id, mapOf("tipo" to JsonPrimitive("RETIRO"), "moneda_entra" to JsonPrimitive(moneda), "monto_entra_minor" to JsonPrimitive(montoMinor)), cuando, nota,
    )

    /** Se entregó una moneda y se recibió otra (las dos monedas tienen que ser distintas): se anotan los dos montos tal cual. */
    fun cambio(id: String, monedaSale: String, saleMinor: Long, monedaEntra: String, entraMinor: Long, cuando: Long, nota: String? = null) = crear(
        id,
        mapOf(
            "tipo" to JsonPrimitive("CAMBIO"), "moneda_sale" to JsonPrimitive(monedaSale), "monto_sale_minor" to JsonPrimitive(saleMinor),
            "moneda_entra" to JsonPrimitive(monedaEntra), "monto_entra_minor" to JsonPrimitive(entraMinor),
        ),
        cuando, nota,
    )
}
