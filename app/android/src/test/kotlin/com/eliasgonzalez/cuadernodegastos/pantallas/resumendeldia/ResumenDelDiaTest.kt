package com.eliasgonzalez.cuadernodegastos.pantallas.resumendeldia

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Categoria
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ContraLimite
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoDeHoy
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenDelDia
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TotalDeHoy
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class ResumenDelDiaTest {
    @get:Rule
    val compose = createComposeRule()

    private val pyg = Moneda("PYG", 0, "₲")
    private val viaje = Viaje("v", "B", "America/Asuncion", "2027-02-15", "2027-02-28", null, null)
    private val frases = arrayOf("Frase uno", "Frase dos")

    private fun gasto(monto: Long, concepto: String) = GastoDeHoy(
        Gasto(id = "g", montoMinor = monto, moneda = "PYG", categoriaId = "otro", cuandoOcurrio = 0, diaImputado = "2027-02-18", concepto = concepto, lugar = null, metodoPago = null, aliasTarjeta = null, nota = null, eliminado = false, autor = "i1", sinConfirmar = false),
        Categoria("otro", "Otro", "#000", "🛒", false), null,
    )

    private fun resumen(gastos: Int, personas: Int = 1, previsto: ContraLimite? = ContraLimite(250_000, 290_000)) =
        ResumenDelDia(viaje, "2027-02-18", gastos, personas, listOf(TotalDeHoy(pyg, if (gastos == 0) 0 else 250_000, previsto)), if (gastos == 0) emptyList() else listOf(gasto(235_000, "Supermercado")))

    @Test
    fun armaElTituloDelDiaLaCuentaYLasBarras() {
        val e = ArmadoDeResumenDelDia.armar(resumen(4, personas = 3), serio = false, frases = frases)
        assertEquals("Resumen del jueves", e.titulo)
        assertEquals("4 gastos · 3 personas anotaron", e.cuenta)
        assertEquals(listOf("₲\u00a0250.000 de ₲\u00a0290.000"), e.previstos.map { it.texto })
        assertEquals("Supermercado", e.masPesaron.single().titulo)
        // la frase es siempre la misma para el mismo día
        assertEquals(e.frase, ArmadoDeResumenDelDia.armar(resumen(4), false, frases).frase)
    }

    @Test
    fun enSingularYConElModoSerioSinEmojiNiFrase() {
        val e = ArmadoDeResumenDelDia.armar(resumen(1, personas = 1), serio = true, frases = frases)
        assertEquals("1 gasto · 1 persona anotó", e.cuenta)
        assertEquals("Resumen del día", e.titulo)
        assertNull(e.emoji)
        assertNull(e.frase)
    }

    @Test
    fun sinGastosHoyDiceQueNoHayYNoMuestraTarjetas() {
        val e = ArmadoDeResumenDelDia.armar(resumen(0, 0, null), serio = false, frases = frases)
        assertEquals(true, e.vacio)
        assertNull(e.frase)
        compose.setContent { TemaCuaderno { ResumenDelDiaPantalla(e) } }
        compose.onNodeWithText("Hoy todavía no hay gastos anotados.").assertIsDisplayed()
        compose.onNodeWithText("HOY GASTARON").assertDoesNotExist()
    }

    @Test
    fun muestraLasTresTarjetas() {
        val e = ArmadoDeResumenDelDia.armar(resumen(4, 3), serio = false, frases = frases)
        compose.setContent { TemaCuaderno { ResumenDelDiaPantalla(e) } }
        compose.onNodeWithText("HOY GASTARON").assertIsDisplayed()
        compose.onNodeWithText("CONTRA LO PREVISTO").assertIsDisplayed()
        compose.onNodeWithText("LO QUE MÁS PESÓ").assertIsDisplayed()
        compose.onNodeWithText("Supermercado").assertIsDisplayed()
        compose.onNodeWithText("86 %").assertIsDisplayed()
    }
}
