// La lista de gastos por día: los del viaje (desde el inicio) y los de la preparación (antes), cada día con su total
// por moneda. Lo de la papelera no aparece ahí: tiene su propia lista.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

data class DiaDeGastos(
    /** AAAA-MM-DD. */
    val dia: String,
    /** Por código de moneda, en orden de código; solo las monedas que tienen gastos ese día. */
    val totales: Map<String, Long>,
    /** Del más reciente al más viejo. */
    val gastos: List<GastoDeHoy>,
)

data class GastosDelViaje(
    val viaje: Viaje,
    /** Del día más nuevo al más viejo. */
    val delViaje: List<DiaDeGastos>,
    val preparacion: List<DiaDeGastos>,
    /** Cuántos gastos hay en la papelera. */
    val enPapelera: Int = 0,
)

/** Un gasto de la papelera, con quién lo mandó ahí (null si no se sabe). */
data class GastoBorrado(val gasto: GastoDeHoy, val borradoPor: Integrante?)

object ListaDeGastos {
    /** Null si el viaje todavía no está. */
    fun armar(lector: LectorDelViaje): GastosDelViaje? {
        val viaje = lector.viaje() ?: return null
        val categorias = lector.categorias().associateBy { it.id }
        val integrantes = lector.integrantes().associateBy { it.id }
        val (borrados, vivos) = lector.gastos().partition { it.eliminado }
        // sin fecha de inicio todavía no hay preparación: todo es del viaje
        val (antes, durante) = vivos.partition { viaje.fechaInicio != null && it.diaImputado < viaje.fechaInicio }
        fun porDia(l: List<Gasto>) = l.groupBy { it.diaImputado }.toSortedMap(reverseOrder()).map { (dia, deEseDia) ->
            DiaDeGastos(
                dia = dia,
                totales = deEseDia.groupBy { it.moneda }.toSortedMap().mapValues { (_, g) -> g.sumOf { it.montoMinor } },
                gastos = deEseDia.sortedWith(compareByDescending<Gasto> { it.cuandoOcurrio }.thenBy { it.id })
                    .map { GastoDeHoy(it, categorias[it.categoriaId], it.autor?.let(integrantes::get)) },
            )
        }
        return GastosDelViaje(viaje, porDia(durante), porDia(antes), borrados.size)
    }

    /** Todos los gastos vivos (del viaje y de la preparación) con su categoría y quién los cargó; null si el viaje todavía no está. */
    fun vivos(lector: LectorDelViaje): List<GastoDeHoy>? {
        lector.viaje() ?: return null
        val categorias = lector.categorias().associateBy { it.id }
        val integrantes = lector.integrantes().associateBy { it.id }
        return lector.gastos().filter { !it.eliminado }.map { GastoDeHoy(it, categorias[it.categoriaId], it.autor?.let(integrantes::get)) }
    }

    /** La papelera, de lo enviado más recientemente a lo más viejo; null si el viaje todavía no está. */
    fun papelera(lector: LectorDelViaje): List<GastoBorrado>? {
        lector.viaje() ?: return null
        val categorias = lector.categorias().associateBy { it.id }
        val integrantes = lector.integrantes().associateBy { it.id }
        val gastos = lector.gastos().filter { it.eliminado }
        val borrados = lector.borrados("expense", gastos.map { it.id })
        return gastos.sortedWith(compareByDescending<Gasto> { borrados[it.id]?.marca.orEmpty() }.thenBy { it.id }).map { g ->
            GastoBorrado(
                GastoDeHoy(g, categorias[g.categoriaId], g.autor?.let(integrantes::get)),
                borrados[g.id]?.autor?.let(integrantes::get),
            )
        }
    }

    /** Un gasto con su categoría y quién lo cargó, también si está en la papelera; null si no existe. */
    fun detalle(lector: LectorDelViaje, gastoId: String): GastoDeHoy? {
        val g = lector.gastos().find { it.id == gastoId } ?: return null
        return GastoDeHoy(
            g, lector.categorias().find { it.id == g.categoriaId },
            g.autor?.let { a -> lector.integrantes().find { it.id == a } },
        )
    }
}
