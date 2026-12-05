// Cuánto se gastó en cada lugar. Es el mismo lugar si coincide sin mirar mayúsculas, tildes ni espacios de más; se muestra
// como se escribió la última vez. Entran todos los gastos (también los de antes del viaje); los de la papelera no.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import java.text.Normalizer
import java.util.Locale

/** [precisionM] null: no la tomó el celular (o no se sabe). */
data class Coordenadas(val lat: Double, val lon: Double, val precisionM: Double? = null)

data class LugarVisitado(
    /** El nombre normalizado: identifica al lugar. */
    val clave: String,
    val nombre: String,
    /** Cuántos gastos hay en el lugar. */
    val visitas: Int,
    /** Por código de moneda. */
    val totales: Map<String, Long>,
    /**
     * La elegida a mano más reciente; si no, la del gasto más reciente anotado el mismo día al que cuenta (anotado otro día,
     * el celular ya estaba en otro lado); null si ninguna.
     */
    val coordenadas: Coordenadas?,
    /** Del más reciente al más viejo. */
    val gastos: List<GastoDeHoy>,
)

object Lugares {
    private val marcas = Regex("\\p{Mn}+")
    private val espacios = Regex("[\\s\\u00A0]+")

    fun normalizar(texto: String): String =
        Normalizer.normalize(texto, Normalizer.Form.NFD).replace(marcas, "").replace(espacios, " ").trim().lowercase(Locale.ROOT)

    /** Del más visitado al menos; a igual cantidad, primero el más reciente. Vacía si ningún gasto dice dónde fue. */
    fun armar(lector: LectorDelViaje): List<LugarVisitado> {
        val categorias = lector.categorias().associateBy { it.id }
        val integrantes = lector.integrantes().associateBy { it.id }
        val zona = lector.viaje()?.zonaHoraria
        // el lector ya los da del más reciente al más viejo: el primero de cada grupo es el último
        return lector.gastos().filter { !it.eliminado }
            .groupBy { normalizar(it.lugar.orEmpty()) }
            .filterKeys { it.isNotEmpty() }
            .map { (clave, gastos) ->
                LugarVisitado(
                    clave = clave,
                    nombre = gastos.first().lugar.orEmpty().replace(espacios, " ").trim(),
                    visitas = gastos.size,
                    totales = gastos.groupBy { it.moneda }.toSortedMap().mapValues { (_, g) -> g.sumOf { it.montoMinor } },
                    coordenadas = gastos.firstNotNullOfOrNull { g -> g.coordenadas?.takeIf { it.precisionM == null } }
                        ?: gastos.firstNotNullOfOrNull { g -> g.coordenadas?.takeIf { zona == null || EstadoDelViaje.diaEn(g.cuandoOcurrio, zona) == g.diaImputado } },
                    gastos = gastos.map { GastoDeHoy(it, categorias[it.categoriaId], it.autor?.let(integrantes::get)) },
                )
            }
            .sortedWith(compareByDescending<LugarVisitado> { it.visitas }.thenByDescending { it.gastos.first().gasto.cuandoOcurrio }.thenBy { it.clave })
    }
}
