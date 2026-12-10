package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ContraLimite
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.DiaDelResumen
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MonedaFinal
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenFinalDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal.ArmadoDeResumenFinal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmadoDeResumenFinalTest {
    private val brl = Moneda("BRL", 2, "R$")
    private val viaje = Viaje("v", "Brasil 2027", "America/Asuncion", "2027-02-15", "2027-02-28", null, null)
    private fun moneda(uso: ContraLimite?, promedio: Long? = 17_928, previsto: Long? = 20_000) = MonedaFinal(
        moneda = brl, totalMinor = uso?.gastadoMinor ?: 531_000, topeMinor = uso?.limiteMinor, usoDelTope = uso, gastoMasGrande = null, categoriaTop = null,
        diaMasCaro = DiaDelResumen("2027-02-20", 48_950), diaMasBarato = DiaDelResumen("2027-02-19", 4_100), promedioMinor = promedio, previstoMinor = previsto,
    )
    private fun resumen(m: MonedaFinal) = ResumenFinalDelViaje(viaje, 143, 14, listOf(Integrante("i", "Leo", "#000", "🦁", true)), listOf(m))

    @Test
    fun hayCuatroLaminasYLosDiasNoCuentanFijosNiPreparacion() {
        val l = ArmadoDeResumenFinal.armar(resumen(moneda(ContraLimite(531_000, 560_000)))).laminas
        assertEquals(4, l.size)
        assertEquals("BRASIL 2027 · 14 DÍAS", l[0].rotulo)
        assertTrue(l[0].titular.startsWith("Ustedes anotaron 143 gastos"))
        assertTrue(l[0].tarjetas[0].nota!!.endsWith("dentro del tope ✓"))
        assertTrue(l[1].pie!!.contains("Sin contar los gastos fijos"))
        assertEquals("Más caro · sáb 20 feb", l[1].tarjetas[0].lineas[0].izquierda.removePrefix("📈 "))
        assertEquals("✓ Se quedaron por debajo", l[2].tarjetas[1].nota)
        assertEquals(listOf("🦁"), l[3].emojis)
    }

    @Test
    fun siSePasaronDelTopeOdeLoPrevistoLoDice() {
        val l = ArmadoDeResumenFinal.armar(resumen(moneda(ContraLimite(600_000, 560_000), promedio = 25_000))).laminas
        assertTrue(l[0].tarjetas[0].nota!!.endsWith("se pasaron del tope"))
        assertEquals("Se pasaron de lo previsto", l[2].tarjetas[1].nota)
        assertEquals("Se pasaron del tope", l[3].tarjetas[0].titulo)
    }

    @Test
    fun sinTopeNiPrevistoNoHayVeredictoNiTarjetaDePrevisto() {
        val l = ArmadoDeResumenFinal.armar(resumen(moneda(null, previsto = null))).laminas
        assertEquals("con fijos y preparación", l[0].tarjetas[0].nota)
        assertEquals(1, l[2].tarjetas.size)
        assertEquals("En total gastaron", l[3].tarjetas[0].titulo)
    }

    @Test
    fun conUnasMonedasDentroYOtrasPasadasCadaUnaDiceSuEstado() {
        val pyg = Moneda("PYG", 0, "₲")
        val dentro = moneda(ContraLimite(531_000, 560_000))
        val pasada = dentro.copy(moneda = pyg, usoDelTope = ContraLimite(600, 500), totalMinor = 600)
        val r = ResumenFinalDelViaje(viaje, 143, 14, emptyList(), listOf(dentro, pasada))
        val l = ArmadoDeResumenFinal.armar(r).laminas
        assertEquals("con fijos y preparación", l[0].tarjetas[0].nota)
        assertEquals("Contra el tope", l[3].tarjetas[0].titulo)
        assertTrue(l[3].tarjetas[0].lineas[0].izquierda.endsWith("✓"))
        assertTrue(l[3].tarjetas[0].lineas[1].izquierda.endsWith("⛔"))
    }

    @Test
    fun losTitulosLlevanSuEmojiYAlFinalHayDespedida() {
        val l = ArmadoDeResumenFinal.armar(resumen(moneda(ContraLimite(531_000, 560_000)))).laminas
        assertEquals("Ustedes anotaron 143 gastos 🎉", l[0].titular)
        assertEquals("Del día más caro al más tranqui 📅", l[1].titular)
        assertEquals("Gracias por anotar todo 💸", l[3].titular)
        assertEquals("¡Buen viaje de vuelta! 🚙", l[3].pie)
    }

    @Test
    fun conUnSoloGastoVaEnSingular() {
        val l = ArmadoDeResumenFinal.armar(resumen(moneda(null)).copy(gastos = 1)).laminas
        assertEquals("Ustedes anotaron 1 gasto 🎉", l[0].titular)
        assertEquals(true, l[2].titular.startsWith("1 gasto en "))
    }
}
