package com.eliasgonzalez.cuadernodegastos.pantallas.viajes

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ViajeEnLista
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
class ViajesTest {
    @get:Rule
    val compose = createComposeRule()

    private fun lista(id: String, nombre: String, estado: EstadoViaje, inicio: String?, fin: String?, personas: Int = 4, gastos: Int = 0, totales: Map<String, Long> = emptyMap()) =
        ViajeEnLista(Viaje(id, nombre, "America/Asuncion", inicio, fin, null, null), estado, personas, gastos, totales, mapOf("PYG" to Moneda("PYG", 0, "₲")))

    @Test
    fun elPeriodoSeLeeCortoEnTodosLosCasos() {
        assertEquals("15 al 28 feb", ArmadoDeViajes.periodo("2027-02-15", "2027-02-28"))
        assertEquals("28 feb al 3 mar", ArmadoDeViajes.periodo("2027-02-28", "2027-03-03"))
        assertEquals("Desde el 1 dic", ArmadoDeViajes.periodo("2026-12-01", null))
        assertEquals("Hasta el 7 ene", ArmadoDeViajes.periodo(null, "2027-01-07"))
        assertEquals("Sin fechas", ArmadoDeViajes.periodo(null, null))
    }

    @Test
    fun elDetalleDiceLasPersonasYElTotalDeUnCerradoEsPorMoneda() {
        val v = ArmadoDeViajes.armar(lista("a", "Encarnación", EstadoViaje.CERRADO, "2026-01-03", "2026-01-07", personas = 1, gastos = 61, totales = mapOf("PYG" to 2_140_000)), actual = false)
        assertEquals("3 al 7 ene · 1 persona", v.detalle)
        assertEquals("₲ 2.140.000", v.total)
        assertEquals(null, ArmadoDeViajes.armar(lista("b", "Vacío", EstadoViaje.PLANIFICADO, null, null), true).total)
    }

    @Test
    fun laPantallaSeparaLosCerradosYTocarUnoLoElige() {
        var elegido = ""
        val viajes = listOf(
            ArmadoDeViajes.armar(lista("a", "Brasil 2027", EstadoViaje.EN_CURSO, "2027-02-15", "2027-02-28"), true),
            ArmadoDeViajes.armar(lista("b", "Encarnación 2026", EstadoViaje.CERRADO, "2026-01-03", "2026-01-07", gastos = 61, totales = mapOf("PYG" to 2_140_000)), false),
        )
        compose.setContent { TemaCuaderno { ViajesPantalla(viajes, false, AccionesDeViajes(alElegir = { elegido = it })) } }
        compose.onRoot().captureRoboImage("build/capturas/viajes.png")
        compose.onNodeWithText("CERRADOS · SOLO LECTURA").assertExists()
        compose.onNodeWithText("Encarnación 2026").performClick()
        assertEquals("b", elegido)
    }

    @Test
    fun elViajeActualSeAnunciaConTextoYNoSoloConElTilde() {
        val viajes = listOf(
            ArmadoDeViajes.armar(lista("a", "Brasil 2027", EstadoViaje.EN_CURSO, "2027-02-15", "2027-02-28"), true),
            ArmadoDeViajes.armar(lista("b", "Otro viaje", EstadoViaje.PLANIFICADO, "2027-07-01", null), false),
        )
        compose.setContent { TemaCuaderno { ViajesPantalla(viajes, false, AccionesDeViajes()) } }
        compose.onNodeWithText("Brasil 2027").assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "Viaje actual"))
        compose.onNodeWithText("Otro viaje").assert(androidx.compose.ui.test.SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsProperties.StateDescription))
    }

    @Test
    fun laPantallaDeViajesOfreceCrearYUnirseConUnCodigo() {
        var crear = 0
        var unirse = 0
        compose.setContent { TemaCuaderno { ViajesPantalla(emptyList(), false, AccionesDeViajes(alCrear = { crear++ }, alUnirse = { unirse++ })) } }
        compose.onNodeWithText("Unirme a un viaje con un código").performClick()
        compose.onNodeWithText("Crear un viaje nuevo", substring = true).performClick()
        assertEquals(1 to 1, unirse to crear)
    }

    @Test
    fun laHojaDeViajesTambienOfreceUnirseConUnCodigoAunqueYaHayaViajes() {
        var unirse = 0
        val viajes = listOf(ArmadoDeViajes.armar(lista("a", "Brasil 2027", EstadoViaje.EN_CURSO, "2027-02-15", "2027-02-28"), true))
        compose.setContent { TemaCuaderno { SelectorDeViaje(viajes, AccionesDeViajes(alUnirse = { unirse++ }), alCerrar = {}) } }
        compose.onNodeWithText("Brasil 2027").assertExists()
        compose.onNodeWithText("Unirme a un viaje con un código").performScrollTo().performClick()
        assertEquals(1, unirse)
    }
}
