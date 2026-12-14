package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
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
class ResumenPantallaTest {
    @get:Rule
    val compose = createComposeRule()

    private fun detalle(codigo: String, plural: String) = DetalleEnPantalla(
        codigo, "${if (codigo == "BRL") "R$" else "₲"} $plural", plural,
        listOf(FilaConBarra("🍽️", "Comida en $plural", "R$ 340,00", 0.62f, "62 %"), FilaConBarra("🎟️", "Entradas", "R$ 95,00", 0.18f, "18 %")),
        listOf(FilaConBarra("🦁", "Papá", "R$ 145,00", 0.27f, "27 %")),
        listOf(FilaDeDia("Hoy", "R$ 170,00", 0.81f, Nivel.CERCA, 85, "85 % de lo previsto"), FilaDeDia("Mié 17 feb", "R$ 0,00", 0f, Nivel.BIEN, 0, "Dentro de lo previsto")) +
            (16 downTo 10).map { FilaDeDia("Día $it feb", "R$ 210,00", 1f, Nivel.SUPERADO, 105, "⛔ Se pasaron por R$ 10,00") },
        "Día más caro: lunes 15 de febrero, R$ 210,00", "En promedio, R$ 117,50 por día", "R$ 200,00", "Días dentro de lo previsto: 3 de 9",
    )

    private val estado = ResumenEstado(
        cargando = false,
        topes = listOf(
            TopeEnPantalla("BRL", "Reales", "R$ 3.344,00", false, "de R$ 5.600,00", 59, Nivel.BIEN, "Quedan R$ 2.256,00", listOf(Parte("Gastos fijos", "R$ 2.800,00"), Parte("Durante el viaje", "R$ 544,00")), null, "Si siguen así, terminan en R$ 4.704,00 (dentro del tope)"),
            TopeEnPantalla("PYG", "Guaraníes", "₲ 10.500.000", false, "de ₲ 10.000.000", 105, Nivel.SUPERADO, "⛔ Se pasaron por ₲ 500.000", listOf(Parte("Gastos fijos", "₲ 5.760.000"), Parte("Antes del viaje", "₲ 180.000"), Parte("Durante el viaje", "₲ 4.560.000")), "Incluye ₲ 2.760.000 de gastos fijos que faltan pagar", null),
        ),
        detalles = listOf(detalle("BRL", "Reales"), detalle("PYG", "Guaraníes")),
        pagos = listOf(PagoEnPantalla("Efectivo", listOf("BRL" to "R$ 70,00", "PYG" to "₲ 100.000.000")), PagoEnPantalla("Transferencia o QR", listOf("BRL" to "R$ 134,00"))),
        fijos = listOf(FijoEnPantalla("Guaraníes", "₲ 5.760.000", "₲ 3.000.000", "₲ 2.760.000")),
        monedaInicial = "PYG",
    )

    private fun bajarHasta(texto: String) = compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(texto))

    @Test
    fun seMuestraLaMonedaInicialYSeCambiaConSuBoton() {
        var moneda by mutableStateOf<String?>(null)
        var vista by mutableStateOf(0)
        compose.setContent { TemaCuaderno { ResumenPantalla(estado, moneda, AccionesDeResumen(alElegirMoneda = { moneda = it }, alElegirVista = { vista = it }), pestana = 1, vista = vista) } }
        compose.onRoot().captureRoboImage("build/capturas/resumen.png")
        bajarHasta("Por categoría · Guaraníes")
        compose.onRoot().captureRoboImage("build/capturas/resumen-por-dia.png")
        bajarHasta("R$ Reales")
        compose.onNodeWithText("R$ Reales").performClick()
        assertEquals("BRL", moneda)
        bajarHasta("Quién")
        compose.onNodeWithText("Quién").performClick()
        bajarHasta("Quién lo anotó · Reales")
        compose.onRoot().captureRoboImage("build/capturas/resumen-final.png")
    }

    @Test
    fun seVenSieteDiasYSePuedenVerTodos() {
        compose.setContent { TemaCuaderno { ResumenPantalla(estado, "PYG", AccionesDeResumen(), pestana = 1) } }
        bajarHasta("Ver todos los días")
        compose.onNodeWithText("Día 10 feb").assertDoesNotExist()
        compose.onNodeWithText("Ver todos los días").performClick()
        compose.onNodeWithText("Día 10 feb").assertExists()
        bajarHasta("Ver solo los últimos 7")
        compose.onNodeWithText("Ver solo los últimos 7").performClick()
        compose.onNodeWithText("Día 10 feb").assertDoesNotExist()
        compose.onNodeWithText("Últimos 7 días · Guaraníes").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraGrande() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { ResumenPantalla(estado, "BRL", AccionesDeResumen(), pestana = 1, vista = 3) } }
        compose.onRoot().captureRoboImage("build/capturas/resumen-letra-200.png")
        bajarHasta("Cómo pagaron durante el viaje")
        compose.onRoot().captureRoboImage("build/capturas/resumen-pagos-letra-200.png")
        bajarHasta("Últimos 7 días · Reales")
        compose.onRoot().captureRoboImage("build/capturas/resumen-dias-letra-200.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun pagosEnAnchoAngostoConLetraAlgoMayor() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
        compose.setContent { TemaCuaderno { ResumenPantalla(estado, "BRL", AccionesDeResumen(), pestana = 1, vista = 3) } }
        bajarHasta("Cómo pagaron durante el viaje")
        bajarHasta("Durante el viaje")
        compose.onRoot().captureRoboImage("build/capturas/resumen-pagos-angosto.png")
    }

    @Test
    fun sinTopeNoHablaDeTopeSinGastosDiceUnaSolaCosaYLaBarraLlevaALasOtrasPestanas() {
        var ida = -1
        val sin = estado.copy(
            topes = listOf(TopeEnPantalla("BRL", "Reales", "R$ 0,00", true, null, null, null, null, emptyList(), null, null)),
            detalles = listOf(detalle("BRL", "Reales").copy(vacio = "Todavía no hay gastos en reales durante el viaje.")), pagos = emptyList(), fijos = emptyList(),
        )
        compose.setContent { TemaCuaderno { ResumenPantalla(sin, null, AccionesDeResumen(alIrA = { ida = it })) } }
        compose.onNodeWithText("Total del viaje").assertExists()
        compose.onNodeWithText("Cuánto llevan del tope").assertDoesNotExist()
        compose.onNodeWithText("Gastos").performClick()
        assertEquals(1, ida)
    }

    @Test
    fun sinGastosDeLaMonedaEnQueSeVaLoDiceYSigueOfreciendoLasVistas() {
        val sin = estado.copy(detalles = listOf(detalle("BRL", "Reales").copy(vacio = "Todavía no hay gastos en reales durante el viaje.")))
        compose.setContent { TemaCuaderno { ResumenPantalla(sin, null, AccionesDeResumen(), pestana = 1) } }
        compose.onNodeWithText("Todavía no hay gastos en reales durante el viaje.").assertExists()
        compose.onNodeWithText("Lugar").assertExists()
    }

    @Test
    fun laVistaDePagoSinPagosNoQuedaEnBlancoYLaDeLugarNoHablaSoloDelViaje() {
        var vista by mutableStateOf(3)
        compose.setContent { TemaCuaderno { ResumenPantalla(estado.copy(pagos = emptyList()), null, AccionesDeResumen(), pestana = 1, vista = vista) } }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Todavía no hay gastos para mostrar acá."))
        vista = 1
        compose.onNodeWithText("Durante el viaje").assertDoesNotExist()
    }
}
