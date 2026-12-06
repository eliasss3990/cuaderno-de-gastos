package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import org.junit.Assert.assertEquals
import org.junit.Test

class BusquedaTest {
    private val comida = Categoria("c1", "Comida", "#FDE3D3", "🍽️", false)
    private val nafta = Categoria("c2", "Nafta", "#E1E9F7", "⛽", false)

    private fun g(
        id: String, monto: Long = 1000, moneda: String = "BRL", cat: Categoria = comida, autor: String? = "ana", pago: String? = "PIX",
        concepto: String? = null, lugar: String? = null, nota: String? = null, alias: String? = null, dia: String = "2027-02-18", cuando: Long = 1000,
        eliminado: Boolean = false,
    ) = GastoDeHoy(Gasto(id, monto, moneda, cat.id, cuando, dia, concepto, lugar, pago, alias, nota, eliminado, autor, false), cat, null)

    private val todos = listOf(
        g("a", 13750, concepto = "Almuerzo en familia", lugar = "Restaurante Do Porto", cuando = 3),
        g("b", 20250, concepto = "Cena", lugar = "Restaurante Do Porto", autor = "beto", dia = "2027-02-15", cuando = 1),
        g("c", 5000, "PYG", nafta, "ana", "EFECTIVO", lugar = "Shell", nota = "Tanque lleno", cuando = 2),
        g("d", 700, alias = "Visa 1234", pago = "CREDITO", cuando = 4),
        g("e", 999, concepto = "Borrado de la papelera", lugar = "Do Porto", eliminado = true),
    )

    private fun ids(c: CriteriosDeBusqueda) = Busqueda.buscar(todos, c).gastos.map { it.gasto.id }

    @Test
    fun sinTextoNiFiltrosNoHayNadaQueBuscar() {
        assertEquals(true, CriteriosDeBusqueda().vacio)
        assertEquals(true, CriteriosDeBusqueda(texto = "   ").vacio)
        assertEquals(emptyList<String>(), ids(CriteriosDeBusqueda()))
    }

    @Test
    fun elTextoNoDistingueMayusculasNiTildesYBuscaEnTodosLosCampos() {
        assertEquals(listOf("a", "b"), ids(CriteriosDeBusqueda(texto = "DO PORTO")))
        assertEquals(listOf("a"), ids(CriteriosDeBusqueda(texto = "almuérzo")))
        assertEquals(listOf("c"), ids(CriteriosDeBusqueda(texto = "tanque")))
        assertEquals(listOf("d"), ids(CriteriosDeBusqueda(texto = "visa")))
        // el nombre de la categoría también cuenta
        assertEquals(listOf("c"), ids(CriteriosDeBusqueda(texto = "nafta")))
        // todas las palabras, en cualquier orden
        assertEquals(listOf("b"), ids(CriteriosDeBusqueda(texto = "porto cena")))
        assertEquals(emptyList<String>(), ids(CriteriosDeBusqueda(texto = "porto shell")))
    }

    @Test
    fun losFiltrosSeCombinanYLaPapeleraNoApareceNunca() {
        assertEquals(listOf("d", "a"), ids(CriteriosDeBusqueda(autores = setOf("ana"), moneda = "BRL")))
        assertEquals(listOf("d", "a", "b"), ids(CriteriosDeBusqueda(categorias = setOf("c1"))))
        assertEquals(listOf("d", "a", "c", "b"), ids(CriteriosDeBusqueda(categorias = setOf("c1", "c2"))))
        assertEquals(listOf("d"), ids(CriteriosDeBusqueda(pago = "CREDITO")))
        assertEquals(listOf("b"), ids(CriteriosDeBusqueda(dia = "2027-02-15")))
        assertEquals(listOf("a"), ids(CriteriosDeBusqueda(texto = "porto", autores = setOf("ana"))))
        // el de la papelera tiene el texto pero no sale
        assertEquals(listOf("a", "b"), ids(CriteriosDeBusqueda(texto = "porto")))
    }

    @Test
    fun elTotalEsPorMonedaYElOrdenVaDelMasRecienteAlMasViejo() {
        val r = Busqueda.buscar(todos, CriteriosDeBusqueda(categorias = setOf("c1", "c2")))
        assertEquals(listOf("d", "a", "c", "b"), r.gastos.map { it.gasto.id })
        assertEquals(mapOf("BRL" to 34_700L, "PYG" to 5_000L), r.totales)
    }
}
