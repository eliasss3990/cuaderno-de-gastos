// Cargar un movimiento de efectivo: cambio de moneda, retiro de cajero o ajuste a mano (una sola operación cada uno).
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MovimientoDeEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TipoDeMovimiento
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Lo que se puede cambiar de un movimiento: el tipo y la hora no (los fija el alta). Cambio: A es lo que salió y B lo que entró. */
data class BorradorDeMovimiento(val tipo: TipoDeMovimiento, val monedaA: String, val montoA: Long, val monedaB: String? = null, val montoB: Long? = null, val nota: String? = null)

object CargaDeEfectivo {
    /** Cómo está hoy un movimiento, para compararlo con lo editado. Null si le faltan datos. */
    fun como(m: MovimientoDeEfectivo): BorradorDeMovimiento? = when (m.tipo) {
        TipoDeMovimiento.AJUSTE -> BorradorDeMovimiento(m.tipo, m.monedaAjuste ?: return null, m.saldoAjusteMinor ?: return null, nota = m.nota)
        TipoDeMovimiento.RETIRO -> BorradorDeMovimiento(m.tipo, m.monedaEntra ?: return null, m.montoEntraMinor ?: return null, nota = m.nota)
        TipoDeMovimiento.CAMBIO -> BorradorDeMovimiento(m.tipo, m.monedaSale ?: return null, m.montoSaleMinor ?: return null, m.monedaEntra ?: return null, m.montoEntraMinor ?: return null, m.nota)
    }

    private fun campos(b: BorradorDeMovimiento): Map<String, JsonPrimitive> = when (b.tipo) {
        TipoDeMovimiento.AJUSTE -> mapOf("moneda_ajuste" to JsonPrimitive(b.monedaA), "saldo_ajuste_minor" to JsonPrimitive(b.montoA))
        TipoDeMovimiento.RETIRO -> mapOf("moneda_entra" to JsonPrimitive(b.monedaA), "monto_entra_minor" to JsonPrimitive(b.montoA))
        TipoDeMovimiento.CAMBIO -> mapOf(
            "moneda_sale" to JsonPrimitive(b.monedaA), "monto_sale_minor" to JsonPrimitive(b.montoA),
            "moneda_entra" to JsonPrimitive(b.monedaB!!), "monto_entra_minor" to JsonPrimitive(b.montoB!!),
        )
    }

    /**
     * La corrección: solo lo que cambió. Moneda y monto de cada lado viajan juntos (si no, con otro celular podrían quedar
     * mezclados); una nota vaciada viaja como null, que la borra. Vacío si no cambió nada.
     */
    /**
     * El momento de un movimiento pasado a [dia] (en la zona del viaje): conserva la hora que tenía ([referenciaMs]) y nunca queda
     * en el futuro, así sigue ordenándose bien contra los demás movimientos del mismo día.
     */
    fun cuandoEnDia(dia: String, referenciaMs: Long, zona: java.time.ZoneId, ahoraMs: Long): Long {
        val hora = java.time.Instant.ofEpochMilli(referenciaMs).atZone(zona).toLocalTime()
        return minOf(java.time.LocalDate.parse(dia).atTime(hora).atZone(zona).toInstant().toEpochMilli(), ahoraMs)
    }

    /** [cuando]: el nuevo momento si se cambió el día (null: no se toca). */
    fun edicion(id: String, antes: BorradorDeMovimiento, despues: BorradorDeMovimiento, cuando: Long? = null): List<CambioDePlan> {
        require(antes.tipo == despues.tipo) { "el tipo de un movimiento no cambia" }
        val previos = campos(antes)
        val nuevos = campos(despues)
        val lados = when (antes.tipo) {
            TipoDeMovimiento.AJUSTE -> listOf(listOf("moneda_ajuste", "saldo_ajuste_minor"))
            TipoDeMovimiento.RETIRO -> listOf(listOf("moneda_entra", "monto_entra_minor"))
            TipoDeMovimiento.CAMBIO -> listOf(listOf("moneda_sale", "monto_sale_minor"), listOf("moneda_entra", "monto_entra_minor"))
        }
        val payload = buildMap<String, kotlinx.serialization.json.JsonElement> {
            for (lado in lados) if (lado.any { nuevos[it] != previos[it] }) for (c in lado) put(c, nuevos.getValue(c))
            cuando?.let { put("cuando", JsonPrimitive(it)) }
            val n = despues.nota?.trim()?.takeIf { it.isNotEmpty() }
            if (n != antes.nota?.trim()?.takeIf { it.isNotEmpty() }) put("nota", n?.let(::JsonPrimitive) ?: kotlinx.serialization.json.JsonNull)
        }
        return if (payload.isEmpty()) emptyList() else listOf(CambioDePlan("cashmove.update", "cash_movement", id, JsonObject(payload)))
    }

    /** Borrar un movimiento: es definitivo (no se puede deshacer). */
    fun borrar(id: String) = listOf(CambioDePlan("cashmove.delete", "cash_movement", id, JsonObject(emptyMap())))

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
