// Buscar gastos por texto y filtrar por categoría, quién, moneda, forma de pago y día; todo se combina con «y».
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

data class CriteriosDeBusqueda(
    val texto: String = "",
    val categorias: Set<String> = emptySet(),
    /** Ids de integrante. */
    val autores: Set<String> = emptySet(),
    val moneda: String? = null,
    val pago: String? = null,
    /** AAAA-MM-DD al que cuenta el gasto. */
    val dia: String? = null,
) {
    /** Sin texto ni filtros: no hay nada que buscar. */
    val vacio: Boolean get() = texto.isBlank() && categorias.isEmpty() && autores.isEmpty() && moneda == null && pago == null && dia == null
}

data class ResultadoDeBusqueda(
    /** Del más reciente al más viejo. */
    val gastos: List<GastoDeHoy>,
    /** Lo encontrado por moneda, en orden de código. */
    val totales: Map<String, Long>,
)

object Busqueda {
    /** Sin mayúsculas ni tildes, para comparar lo escrito con lo guardado. */
    private val MARCAS = Regex("\\p{Mn}")
    private val ESPACIOS = Regex("\\s+")

    fun normalizar(t: String): String = java.text.Normalizer.normalize(t.lowercase(), java.text.Normalizer.Form.NFD).replace(MARCAS, "")

    /** Todas las palabras escritas tienen que estar en alguna parte del gasto (concepto, lugar, nota, alias o categoría). */
    private fun coincide(g: GastoDeHoy, palabras: List<String>): Boolean {
        if (palabras.isEmpty()) return true
        val paja = normalizar(listOfNotNull(g.gasto.concepto, g.gasto.lugar, g.gasto.nota, g.gasto.aliasTarjeta, g.categoria?.nombre).joinToString(" "))
        return palabras.all { it in paja }
    }

    fun buscar(gastos: List<GastoDeHoy>, c: CriteriosDeBusqueda): ResultadoDeBusqueda {
        if (c.vacio) return ResultadoDeBusqueda(emptyList(), emptyMap())
        val palabras = normalizar(c.texto).split(ESPACIOS).filter { it.isNotEmpty() }
        val encontrados = gastos.filter { g ->
            !g.gasto.eliminado &&
                (c.categorias.isEmpty() || g.gasto.categoriaId in c.categorias) &&
                (c.autores.isEmpty() || g.gasto.autor in c.autores) &&
                (c.moneda == null || g.gasto.moneda == c.moneda) &&
                (c.pago == null || g.gasto.metodoPago == c.pago) &&
                (c.dia == null || g.gasto.diaImputado == c.dia) &&
                coincide(g, palabras)
        }.sortedWith(compareByDescending<GastoDeHoy> { it.gasto.cuandoOcurrio }.thenBy { it.gasto.id })
        return ResultadoDeBusqueda(encontrados, encontrados.groupBy { it.gasto.moneda }.toSortedMap().mapValues { (_, l) -> l.sumOf { it.gasto.montoMinor } })
    }
}
