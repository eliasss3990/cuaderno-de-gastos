package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class SelectoresTest {
    @get:Rule
    val compose = createComposeRule()

    private val pyg = OpcionDeMoneda("PYG", "₲ Guaraní")
    private val brl = OpcionDeMoneda("BRL", "R$ Real")

    @Test
    fun laMonedaSeOfreceConSimboloYNombreEnTodosLadosYConUnaSolaNoHayQueElegir() {
        assertEquals(OpcionDeMoneda("BRL", "R$ Real"), opcionDeMoneda(Moneda("BRL", 2, "R$")))
        compose.setContent { TemaCuaderno { SelectorDeMoneda(listOf(pyg), "PYG", {}) } }
        compose.onNodeWithText("₲ Guaraní").assertDoesNotExist()
    }

    @Test
    fun conVariasMonedasSeEligeTocandoUna() {
        var elegida = ""
        compose.setContent { TemaCuaderno { SelectorDeMoneda(listOf(pyg, brl), "PYG", { elegida = it }) } }
        compose.onNodeWithText("R$ Real").performClick()
        assertEquals("BRL", elegida)
    }

    @Test
    fun laFormaDePagoSeOfreceEnElOrdenDeSiempreYTocarElElegidoLoSaca() {
        val tocados = mutableListOf<String>()
        compose.setContent { TemaCuaderno { SelectorDePago("PIX", { tocados += it }) } }
        compose.onNodeWithText("Efectivo").performClick()
        compose.onNodeWithText("Pix").performClick()
        assertEquals(listOf("EFECTIVO", "PIX"), tocados)
        assertEquals(listOf("EFECTIVO", "CREDITO", "DEBITO", "PIX", "TRANSFERENCIA", "OTRO"), METODOS_DE_PAGO.map { it.codigo })
    }

    @Test
    fun plegadoMuestraLosCuatroMasComunesElElegidoYOtrasFormas() {
        compose.setContent { TemaCuaderno { SelectorDePago("TRANSFERENCIA", {}, plegado = true) } }
        compose.onNodeWithText("Efectivo").assertExists()
        compose.onNodeWithText("Pix").assertExists()
        // el elegido se ve aunque esté entre las plegadas
        compose.onNodeWithText("Transferencia o QR").assertExists()
        compose.onNodeWithText("Otro").assertDoesNotExist()
        compose.onNodeWithText("Otras formas").performClick()
        compose.onNodeWithText("Otro").assertExists()
        compose.onNodeWithText("Otras formas").assertDoesNotExist()
    }

    @Test
    fun aLoAnchoReparteLasMonedasEnUnaFilaYSiguenElegibles() {
        var elegida = ""
        val pyg = OpcionDeMoneda("PYG", "₲ Guaraní")
        val brl = OpcionDeMoneda("BRL", "R$ Real")
        compose.setContent { TemaCuaderno { SelectorDeMoneda(listOf(pyg, brl), "PYG", { elegida = it }, aLoAncho = true) } }
        compose.onNodeWithText("R$ Real").performClick()
        assertEquals("BRL", elegida)
    }
}
