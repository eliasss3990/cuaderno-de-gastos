// Las categorías del viaje (las comparten todos). No se borran: se archivan, y los gastos viejos las siguen mostrando.
// "Otro" se puede renombrar pero no archivar.
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Categoria
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Lugares
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class BorradorDeCategoria(val nombre: String, val emoji: String, val color: String)

object CargaDeCategorias {
    const val NOMBRE_MAXIMO = 100

    private fun campos(b: BorradorDeCategoria): Map<String, JsonElement> =
        mapOf("nombre" to JsonPrimitive(b.nombre.trim()), "emoji" to JsonPrimitive(b.emoji), "color" to JsonPrimitive(b.color))

    private fun cambio(tipo: String, id: String, c: Map<String, JsonElement>) = CambioDePlan(tipo, "category", id, JsonObject(c))

    fun alta(id: String, b: BorradorDeCategoria) = listOf(cambio("category.create", id, campos(b)))

    fun como(c: Categoria) = BorradorDeCategoria(c.nombre, c.emoji, c.color)

    /** Solo lo que cambió; vacío si nada. */
    fun edicion(id: String, antes: BorradorDeCategoria, despues: BorradorDeCategoria): List<CambioDePlan> {
        val previos = campos(antes)
        val distintos = campos(despues).filter { (k, v) -> previos[k] != v }
        return if (distintos.isEmpty()) emptyList() else listOf(cambio("category.update", id, distintos))
    }

    fun archivar(id: String, archivada: Boolean) = listOf(cambio("category.archive", id, mapOf("archivada" to JsonPrimitive(if (archivada) 1 else 0))))

    /** Deja las de [ids] en ese orden: solo viajan las que cambian de lugar. */
    fun reordenar(categorias: List<Categoria>, ids: List<String>): List<CambioDePlan> {
        val porId = categorias.associateBy { it.id }
        return ids.filter { it in porId }.mapIndexedNotNull { i, id ->
            if (porId.getValue(id).orden == i.toLong()) null else cambio("category.update", id, mapOf("orden" to JsonPrimitive(i)))
        }
    }

    /** Si otra categoría a la vista ya se llama así (sin mirar mayúsculas ni tildes). */
    fun repetida(categorias: List<Categoria>, nombre: String, propia: String?): Boolean =
        categorias.any { !it.archivada && it.id != propia && Lugares.normalizar(it.nombre) == Lugares.normalizar(nombre) }
}
