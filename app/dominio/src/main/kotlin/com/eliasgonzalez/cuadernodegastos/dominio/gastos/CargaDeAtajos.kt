// Atajos: crear uno desde un gasto ya cargado y registrar un gasto con un toque.
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Atajo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object CargaDeAtajos {
    /** Cuántos atajos puede haber en un viaje (el servidor rechaza el séptimo). */
    const val MAXIMO = 6

    const val LARGO_DEL_NOMBRE = 100

    /** El nombre que se ofrece al crear un atajo desde un gasto: el concepto, si no el lugar, si no la categoría. */
    fun nombreSugerido(g: Gasto, categoria: String?): String =
        (g.concepto ?: g.lugar ?: categoria?.takeIf { it != "Otro" } ?: "").trim().take(LARGO_DEL_NOMBRE)

    /** El atajo nuevo, al final de la lista. */
    fun desdeGasto(g: Gasto, id: String, nombre: String, orden: Long): List<CambioDePlan> {
        val campos = buildMap<String, JsonElement> {
            put("nombre", JsonPrimitive(nombre.trim()))
            put("monto_minor", JsonPrimitive(g.montoMinor))
            put("moneda", JsonPrimitive(g.moneda))
            put("categoria_id", JsonPrimitive(g.categoriaId))
            g.metodoPago?.let { put("metodo_pago", JsonPrimitive(it)) }
            g.aliasTarjeta?.let { put("alias_tarjeta", JsonPrimitive(it)) }
            g.lugar?.let { put("lugar", JsonPrimitive(it)) }
            put("orden", JsonPrimitive(orden))
        }
        return listOf(CambioDePlan("shortcut.create", "shortcut", id, JsonObject(campos)))
    }

    /** El gasto que registra un toque: con el nombre del atajo como concepto, a la hora de ahora y contando para [hoy]. */
    fun gastoDesde(a: Atajo, ahoraMs: Long, hoy: String, opId: String, gastoId: String, marca: String): Operacion = CargaDeGastos.alta(
        BorradorDeGasto(a.montoMinor, a.moneda, a.categoriaId, ahoraMs, hoy, concepto = a.nombre, lugar = a.lugar, metodoPago = a.metodoPago, aliasTarjeta = a.aliasTarjeta),
        opId, gastoId, marca,
    )

    /** El día al que cuenta el gasto de un atajo: hoy, pero nunca después del fin del viaje (como al cargar a mano). */
    fun dia(hoy: String, fechaFin: String?): String = if (fechaFin != null && hoy > fechaFin) fechaFin else hoy

    /** El orden del próximo atajo: después del último. */
    fun ordenSiguiente(atajos: List<Atajo>): Long = (atajos.maxOfOrNull { it.orden } ?: -1) + 1
}
