package com.eliasgonzalez.cuadernodegastos.dominio.base

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DineroEscrituraTest {
    private val brl = Moneda("BRL", 2, "R$")
    private val pyg = Moneda("PYG", 0, "₲")

    @Test
    fun loEscritoSeLeeComoMontoYUnaComaAlFinalTodaviaCuentaComoElNumero() {
        assertEquals(1_250L, Dinero.minorEscrito("12,5", brl))
        assertEquals(1_200L, Dinero.minorEscrito("12,", brl))
        assertEquals(1_215_000L, Dinero.minorEscrito("1.215.000", pyg))
        assertNull(Dinero.minorEscrito("", brl))
        assertNull(Dinero.minorEscrito(",", brl))
        assertNull(Dinero.minorEscrito("1,234", brl))
    }

    @Test
    fun ceroSoloSiSePermite() {
        assertNull(Dinero.minorEscrito("0", brl))
        assertEquals(0L, Dinero.minorEscrito("0", brl, permiteCero = true))
        assertNull(Dinero.minorEscrito("", brl, permiteCero = true))
    }

    @Test
    fun unMontoGuardadoVuelveAEscribirseComoSeTeclea() {
        assertEquals("137,50", Dinero.textoDeEntrada(13_750, brl))
        assertEquals("1.215.000", Dinero.textoDeEntrada(1_215_000, pyg))
        assertEquals("0,05", Dinero.textoDeEntrada(5, brl))
        // fuera de rango no rompe: se acota
        assertEquals(Dinero.textoDeEntrada(Dinero.MAX_MONTO_MINOR, pyg), Dinero.textoDeEntrada(Dinero.MAX_MONTO_MINOR + 1, pyg))
        assertEquals("0", Dinero.textoDeEntrada(-5, pyg))
        // ida y vuelta: lo que se muestra se lee igual
        for (m in listOf(0L, 7L, 100L, 123_456_789L)) assertEquals(m, Dinero.minorEscrito(Dinero.textoDeEntrada(m, brl), brl, permiteCero = true))
    }

    @Test
    fun aUnaMonedaSinDecimalesSeCortaEnLaComaYSeDiceLoQueSePerdio() {
        assertEquals(Dinero.EnOtraMoneda("12", ",5"), Dinero.enOtraMoneda("12,5", pyg))
        assertEquals(Dinero.EnOtraMoneda("12", null), Dinero.enOtraMoneda("12,00", pyg))
        assertEquals(Dinero.EnOtraMoneda("12", null), Dinero.enOtraMoneda("12,", pyg))
        assertEquals(Dinero.EnOtraMoneda("", null), Dinero.enOtraMoneda("", pyg))
        // a una con decimales no se pierde nada (se vuelve a dar formato)
        assertEquals(Dinero.EnOtraMoneda("1.200,5", null), Dinero.enOtraMoneda("1200,5", brl))
    }

    @Test
    fun unPuntoRecienTecleadoEsComaDecimalEnReales() {
        assertEquals("12,", Dinero.formatearTecleado("12", "12.", brl))
        assertEquals("12,5", Dinero.formatearTecleado("12,", "12,5", brl))
        assertEquals("1.234,", Dinero.formatearTecleado("1.234", "1.234.", brl))
        assertEquals("0,", Dinero.formatearTecleado("", ".", brl))
        assertEquals("12", Dinero.formatearTecleado("12", "1.2", brl)) // en medio del número no cuenta
        assertEquals("1.234", Dinero.formatearTecleado("1.234", ".1.234", brl))
        assertEquals("1.234", Dinero.formatearTecleado("1.234", "1..234", brl))
    }

    @Test
    fun borrarUnDigitoOPegarTextoNoLeeLosPuntosDeMilesComoDecimales() {
        assertEquals("123", Dinero.formatearTecleado("1.234", "1.23", brl))
        assertEquals("1.234", Dinero.formatearTecleado("", "1.234", brl))
        assertEquals("12,5", Dinero.formatearTecleado("12,", "12,.5", brl))
    }

    @Test
    fun enGuaranisElPuntoSigueSiendoSeparadorDeMiles() {
        assertEquals("125", Dinero.formatearTecleado("12", "12.5", pyg))
        assertEquals("1.215.000", Dinero.formatearTecleado("1.215.00", "1.215.000", pyg))
    }

    @Test
    fun unTextoPegadoConUnPuntoYUnoODosDecimalesEsDecimalPeroConTresDigitosSonMiles() {
        assertEquals("12,50", Dinero.formatearTecleado("", "12.50", brl))
        assertEquals("45,9", Dinero.formatearTecleado("", "45.9", brl))
        assertEquals("1.250", Dinero.formatearTecleado("", "1.250", brl))
        assertEquals("1.234.567", Dinero.formatearTecleado("", "1.234.567", brl))
        assertEquals("1.250", Dinero.formatearTecleado("", "1.250", pyg))
        assertEquals("1250", Dinero.formatearTecleado("", "12.50", pyg).replace(".", ""))
    }

    @Test
    fun pegarSobreUnaSeleccionTambienLeeElPuntoDecimal() {
        assertEquals("12,5", Dinero.formatearTecleado("1.234.567", "12.5", brl))
        assertEquals("125", Dinero.formatearTecleado("1.234.567", "125", brl))
    }
}
