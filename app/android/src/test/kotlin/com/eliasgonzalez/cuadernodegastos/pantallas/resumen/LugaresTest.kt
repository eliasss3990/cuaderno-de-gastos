package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import androidx.compose.runtime.mutableStateOf
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Coordenadas
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoDeHoy
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LugarVisitado
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.enlaceDeMapa
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.ZoneId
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
class LugaresTest {
    @get:Rule
    val compose = createComposeRule()

    private val papa = Integrante("m", "Papá", "#FFE2B8", "🦁", true)

    private fun g(id: String, concepto: String?) =
        GastoDeHoy(Gasto(id, 34_000, "BRL", "x", 1802969280000, "2027-02-18", concepto, "Restaurante Do Porto", "CREDITO", null, null, false, "m", false), null, papa)

    private val lugares = ArmadoDeResumen.armarLugares(
        listOf(
            LugarVisitado("do porto", "Restaurante Do Porto", 2, mapOf("BRL" to 68_000, "PYG" to 150_000), null, listOf(g("a", "Almuerzo"), g("b", null))),
            LugarVisitado("parque", "Parque Nacional Iguazú", 1, mapOf("BRL" to 9_500), Coordenadas(-25.69, -54.43), listOf(g("c", "Entradas"))),
        ),
        mapOf("BRL" to Moneda("BRL", 2, "R$"), "PYG" to Moneda("PYG", 0, "₲")), ZoneId.of("America/Asuncion"),
    )

    @Test
    fun cadaLugarConSusVisitasMontosYQueLePideAlMapa() {
        val (a, b) = lugares
        assertEquals(Triple("2 gastos", listOf("R$ 680,00", "₲ 150.000"), "Restaurante Do Porto"), Triple(a.cuantos, a.montos, a.enElMapa))
        assertEquals("1 gasto" to "-25.69,-54.43", b.cuantos to b.enElMapa)
        assertEquals(listOf("Almuerzo", "Gasto sin detalle"), a.gastos.map { it.titulo })
        assertEquals(true, a.gastos.first().quien.startsWith("18 feb · 🦁 Papá"))
        assertEquals("https://www.google.com/maps/search/?api=1&query=Caf%C3%A9+%26+m%C3%A1s", enlaceDeMapa("Café & más"))
    }

    @Test
    fun seCambiaDePestanaSeVenLosGastosYSeAbrenElMapaYElDetalle() {
        var pestana by mutableIntStateOf(0)
        var mapa = ""
        var gasto = ""
        var abiertos by mutableStateOf(listOf<String>())
        compose.setContent {
            TemaCuaderno {
                ResumenPantalla(ResumenEstado(cargando = false, lugares = lugares), null, AccionesDeResumen(alElegirPestana = { pestana = it }, alAbrirMapa = { mapa = it }, alAbrirGasto = { gasto = it }, alAbrirLugar = { abiertos = if (it in abiertos) abiertos - it else abiertos + it }), pestana = pestana, vista = 1, lugaresAbiertos = abiertos)
            }
        }
        compose.onNodeWithText("En qué se va").performClick()
        compose.onNodeWithText("Almuerzo").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/capturas/lugares.png")
        compose.onNodeWithContentDescription("Ver gastos de Restaurante Do Porto").performClick()
        // al pasar a Totales y volver sigue abierto
        compose.onNodeWithText("Presupuesto").performClick()
        compose.onNodeWithText("En qué se va").performClick()
        compose.onRoot().captureRoboImage("build/capturas/lugares-abierto.png")
        compose.onNodeWithText("Almuerzo", substring = true).performClick()
        assertEquals("a", gasto)
        compose.onNodeWithContentDescription("Abrir Parque Nacional Iguazú en Maps").performClick()
        assertEquals("-25.69,-54.43", mapa)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraGrande() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { ResumenPantalla(ResumenEstado(cargando = false, lugares = lugares), null, AccionesDeResumen(), pestana = 1, vista = 1) } }
        compose.onRoot().captureRoboImage("build/capturas/lugares-letra-200.png")
    }

    @Test
    fun unLugarLlamadoFinalNoRompeLaLista() {
        val raro = lugares.first().copy(clave = "final", nombre = "Final")
        compose.setContent { TemaCuaderno { ResumenPantalla(ResumenEstado(cargando = false, lugares = listOf(raro)), null, AccionesDeResumen(), pestana = 1, vista = 1) } }
        compose.onNodeWithText("Final").assertExists()
    }

    @Test
    fun loMandadoALaPapeleraSeAvisaConDeshacer() {
        var deshizo = false
        compose.setContent {
            TemaCuaderno { ResumenPantalla(ResumenEstado(cargando = false, lugares = lugares), null, AccionesDeResumen(alDeshacer = { deshizo = true }), pestana = 1, vista = 1, aviso = AvisoDeGastos.EnPapelera("a", "R$ 1,00")) }
        }
        compose.onNodeWithText("Deshacer").performClick()
        assertEquals(true, deshizo)
    }

    @Test
    fun unLugarConMuchosGastosMuestraDiezYOfreceTodos() {
        val muchos = lugares.first().copy(gastos = (1..14).map { lugares.first().gastos.first().copy(id = "g$it", titulo = "Compra $it") })
        var abiertos by mutableStateOf(listOf(muchos.clave))
        var pestana by mutableIntStateOf(1)
        compose.setContent { TemaCuaderno { ResumenPantalla(ResumenEstado(cargando = false, lugares = listOf(muchos)), null, AccionesDeResumen(alElegirPestana = { pestana = it }, alAbrirLugar = { abiertos = if (it in abiertos) abiertos - it else abiertos + it }), pestana = pestana, vista = 1, lugaresAbiertos = abiertos) } }
        compose.onNodeWithText("Compra 11", substring = true).assertDoesNotExist()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ver los 14 gastos"))
        compose.onNodeWithText("Ver los 14 gastos").performClick()
        compose.onNodeWithText("Compra 14", substring = true).assertExists()
        // al pasar a Totales y volver siguen todos a la vista
        compose.onNodeWithText("Presupuesto").performClick()
        compose.onNodeWithText("En qué se va").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ocultar gastos"))
        compose.onNodeWithText("Ver los 14 gastos").assertDoesNotExist()
    }

    @Test
    fun laFilaSinAutorNiHoraNoDejaUnSeparadorColgando() {
        val g = g("z", "Algo").let { it.copy(autor = null, gasto = it.gasto.copy(autor = null, diaImputado = "2027-02-10")) }
        val l = ArmadoDeResumen.armarLugares(listOf(LugarVisitado("x", "X", 1, mapOf("BRL" to 1), null, listOf(g))), mapOf("BRL" to Moneda("BRL", 2, "R$")), ZoneId.of("America/Asuncion"))
        assertEquals("10 feb", l.single().gastos.single().quien)
    }

    @Test
    fun sinLugaresExplicaDeDondeSalen() {
        compose.setContent { TemaCuaderno { ResumenPantalla(ResumenEstado(cargando = false), null, AccionesDeResumen(), pestana = 1, vista = 1) } }
        compose.onNodeWithText("Todavía no hay lugares", substring = true).assertExists()
    }
}
