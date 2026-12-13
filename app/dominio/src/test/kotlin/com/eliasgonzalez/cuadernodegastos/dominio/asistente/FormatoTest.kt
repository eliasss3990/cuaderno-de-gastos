package com.eliasgonzalez.cuadernodegastos.dominio.asistente

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatoTest {
    private fun t(s: String) = Tramo(s)

    private fun n(s: String) = Tramo(s, true)

    @Test
    fun parrafosListasYLineas() {
        assertEquals(
            listOf(
                Bloque.Parrafo(listOf(t("Hola\nsigue"))),
                Bloque.Item("•", listOf(t("uno "), n("dos"))),
                Bloque.Item("2.", listOf(t("tres"))),
                Bloque.Linea,
                Bloque.Parrafo(listOf(n("Total"))),
            ),
            Formato.bloques("Hola\nsigue\n\n- uno **dos**\n2. tres\n---\n## Total\n"),
        )
    }

    @Test
    fun unaNegritaSinCerrarSeMuestraComoVino() {
        assertEquals(listOf(t("son **R$")), Formato.tramos("son **R$"))
        assertEquals(listOf(n("a"), t(" y **b")), Formato.tramos("**a** y **b"))
    }

    @Test
    fun laCursivaSeMuestraSinAsteriscosYUnaMultiplicacionNo() {
        assertEquals(listOf(t("En Brasil 2027, "), n("hoy")), Formato.tramos("En *Brasil 2027*, **hoy**"))
        assertEquals(listOf(t("3 * 4 * 5 y a*b*c")), Formato.tramos("3 * 4 * 5 y a*b*c"))
    }

    @Test
    fun unNumeroConDecimalesNoEsUnaLista() {
        assertEquals(listOf<Bloque>(Bloque.Parrafo(listOf(t("1.500 guaraníes")))), Formato.bloques("1.500 guaraníes"))
    }
}
