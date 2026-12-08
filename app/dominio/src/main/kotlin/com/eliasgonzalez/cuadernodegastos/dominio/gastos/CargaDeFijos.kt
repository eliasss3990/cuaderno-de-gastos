// Los gastos fijos (hotel, auto, seguro): sin día, cuentan contra el tope pagados o no. Se registran como cambios del
// plan: al editar viaja solo lo que cambió, y marcarlo pagado guarda cuándo.
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoFijo
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class BorradorDeFijo(
    val nombre: String,
    val moneda: String,
    val montoUnitarioMinor: Long,
    val cantidad: Long,
    val unidad: String?,
    val metodoPago: String?,
    val aliasTarjeta: String?,
    val lugar: String?,
    val nota: String?,
    val pagado: Boolean,
    val categoriaId: String? = null,
)

object CargaDeFijos {
    const val CANTIDAD_MAXIMA = 100_000L

    /** El total entra en un monto (el servidor rechaza lo que no). */
    fun totalValido(unitario: Long, cantidad: Long): Boolean = cantidad in 1..CANTIDAD_MAXIMA && unitario >= 0 && unitario <= Dinero.MAX_MONTO_MINOR / cantidad

    private fun limpio(t: String?) = t?.trim()?.takeIf { it.isNotEmpty() }

    private fun campos(b: BorradorDeFijo): Map<String, JsonElement> {
        fun texto(v: String?): JsonElement = limpio(v)?.let(::JsonPrimitive) ?: JsonNull
        // el alias solo tiene sentido con tarjeta
        val alias = b.aliasTarjeta.takeIf { b.metodoPago == "CREDITO" || b.metodoPago == "DEBITO" }
        return linkedMapOf(
            "nombre" to JsonPrimitive(b.nombre.trim()), "moneda" to JsonPrimitive(b.moneda),
            "monto_unitario_minor" to JsonPrimitive(b.montoUnitarioMinor), "cantidad" to JsonPrimitive(b.cantidad),
            "unidad" to texto(b.unidad), "metodo_pago" to texto(b.metodoPago), "alias_tarjeta" to texto(alias),
            "lugar" to texto(b.lugar), "nota" to texto(b.nota), "categoria_id" to texto(b.categoriaId),
        )
    }

    private fun cambio(tipo: String, id: String, c: Map<String, JsonElement>) = CambioDePlan(tipo, "fixed_cost", id, JsonObject(c))

    fun alta(id: String, b: BorradorDeFijo, ahoraMs: Long): List<CambioDePlan> {
        val alta = cambio("fixed.create", id, campos(b).filterValues { it != JsonNull })
        // "pagado" no viaja en el alta: es una edición aparte
        return if (b.pagado) listOf(alta, cambio("fixed.update", id, mapOf("pagado_en" to JsonPrimitive(ahoraMs)))) else listOf(alta)
    }

    fun como(f: GastoFijo) = BorradorDeFijo(f.nombre, f.moneda, f.montoUnitarioMinor, f.cantidad, f.unidad, f.metodoPago, f.aliasTarjeta, f.lugar, f.nota, f.pagadoEn != null, f.categoriaId)

    /** Lo que cambió respecto de lo que se vio al abrir; vacío si nada. */
    fun edicion(id: String, antes: BorradorDeFijo, despues: BorradorDeFijo, ahoraMs: Long): List<CambioDePlan> {
        val previos = campos(antes)
        val distintos = campos(despues).filter { (k, v) -> previos[k] != v }.toMutableMap()
        // moneda, monto y cantidad son un solo dato: mezclados con la edición de otro celular darían otro importe
        if ("moneda" in distintos || "monto_unitario_minor" in distintos || "cantidad" in distintos) {
            distintos["moneda"] = JsonPrimitive(despues.moneda)
            distintos["monto_unitario_minor"] = JsonPrimitive(despues.montoUnitarioMinor)
            distintos["cantidad"] = JsonPrimitive(despues.cantidad)
        }
        if (antes.pagado != despues.pagado) distintos["pagado_en"] = if (despues.pagado) JsonPrimitive(ahoraMs) else JsonNull
        return if (distintos.isEmpty()) emptyList() else listOf(cambio("fixed.update", id, distintos))
    }

    fun borrado(id: String): List<CambioDePlan> = listOf(cambio("fixed.delete", id, emptyMap()))

    /** Pone la ubicación elegida en el mapa (un fijo no tiene precisión ni hora de toma). */
    fun ubicarAMano(fijoId: String, lat: Double, lon: Double, opId: String, marca: String) = cambiarUbicacion(fijoId, JsonPrimitive(lat), JsonPrimitive(lon), opId, marca)

    fun quitarUbicacion(fijoId: String, opId: String, marca: String) = cambiarUbicacion(fijoId, JsonNull, JsonNull, opId, marca)

    private fun cambiarUbicacion(fijoId: String, lat: JsonElement, lon: JsonElement, opId: String, marca: String) = com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion(
        opId, "fixed.update", "fixed_cost", fijoId, marca, JsonObject(mapOf("lat" to lat, "lon" to lon)), 1,
    )
}
