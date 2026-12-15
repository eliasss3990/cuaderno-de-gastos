package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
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
class ViajePantallaTest {
    @get:Rule
    val compose = createComposeRule()

    private val familia = ViajeEstado(
        cargando = false, nombre = "Brasil 2027", situacion = "En curso", fechas = "15 feb al 28 feb · día 4 de 14", soyOrganizador = true, sinFamilia = SinFamilia.NADA, sincronizacion = "Al día",
        integrantes = listOf(
            IntegranteEnPantalla("p", "Papá", "🦁", "#FFE2B8", true, true, CelularEnPantalla("d1", "Poco X7", "este celular", "Al día", Tono.BIEN)),
            IntegranteEnPantalla("m", "Mamá", "🦊", "#FFD6CC", false, false, CelularEnPantalla("d2", "Samsung A25", "hace 2 min", "Al día", Tono.BIEN)),
            IntegranteEnPantalla("n", "Nico", "🐢", "#D6F0D6", false, false, CelularEnPantalla("d3", "Galaxy Tab A7", "hace 3 h", "4 sin enviar", Tono.PENDIENTE, pendientes = 4)),
        ),
    )
    private val hechas = mutableListOf<String>()
    private val acciones = AccionesDeViaje(alInvitar = { hechas += "invitar" }, alVolverAInvitar = { hechas += "volver $it" }, alSacar = { hechas += "sacar $it" })

    @Test
    fun quienOrganizaInvitaYSacaConConfirmacion() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia, acciones) } }
        compose.onRoot().captureRoboImage("build/capturas/viaje.png")
        compose.onNodeWithText("Invitar").performScrollTo().performClick()
        compose.onNodeWithText("Mamá").performClick()
        // con celular solo se puede sacar
        compose.onNodeWithText("Reemplazar celular").assertDoesNotExist()
        compose.onNodeWithText("Volver a invitar").assertDoesNotExist()
        compose.onNodeWithText("Sacar el celular de Mamá").performClick()
        compose.onNodeWithText("¿Sacar el celular de Mamá?").assertExists()
        compose.onNodeWithText("Sacar").performClick()
        assertEquals(listOf("invitar", "sacar d2"), hechas)
    }

    @Test
    fun conElPropioCelularNoSeOfreceSacarlo() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia, acciones) } }
        compose.onNodeWithText("Papá").performClick()
        compose.onNodeWithText("Volver a invitar").assertDoesNotExist()
        compose.onNodeWithText("Sacar el celular", substring = true).assertDoesNotExist()
    }

    @Test
    fun quienNoOrganizaMiraPeroNoInvita() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia.copy(soyOrganizador = false), acciones) } }
        compose.onNodeWithText("Invitar").assertDoesNotExist()
        compose.onNodeWithText("Mamá").performClick()
        compose.onNodeWithText("Sacar el celular", substring = true).assertDoesNotExist()
    }

    @Test
    fun sinConexionNoHayAvisoNiBotonDeReintento() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia.copy(sinFamilia = SinFamilia.SIN_CONEXION), acciones) } }
        compose.onNodeWithText("Probar de nuevo").assertDoesNotExist()
        compose.onNodeWithText("Sin conexión: no se puede ver", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Mamá").assertExists()
    }

    @Test
    fun enLaCopia() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia, acciones, soloLectura = true) } }
        compose.onNodeWithText("Invitar").assertDoesNotExist()
        compose.onNodeWithText("Volver a unirme").assertExists()
        compose.onNodeWithText("Mamá").performClick()
        compose.onNodeWithText("Sacar el celular", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun conLetraAlDoble() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { ViajePantalla(familia, acciones) } }
        compose.onRoot().captureRoboImage("build/capturas/viaje-letra-200.png")
        compose.onNodeWithText("Invitar").performScrollTo().assertExists()
    }

    @Test
    fun antesDeSacarDiceLoQueSeVaAPerder() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia.copy(integrantes = familia.integrantes.map { if (it.id == "n") it.copy(celular = it.celular!!.copy(pendientes = 4)) else it }), acciones) } }
        compose.onNodeWithText("Nico").performScrollTo().performClick()
        compose.onNodeWithText("Sacar el celular de Nico").performClick()
        compose.onNodeWithText("Tiene 4 cambios sin enviar", substring = true).assertExists()
    }

    @Test
    fun conCuatroCelularesNoSeOfreceInvitar() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia.copy(lleno = true), acciones, sacado = Sacado.INCIERTO) } }
        compose.onNodeWithText("Invitar").assertDoesNotExist()
        compose.onNodeWithText("Ya hay 4 celulares", substring = true).assertExists()
        compose.onNodeWithText("puede que ya se haya sacado", substring = true).assertExists()
    }

    private val conAnaSinCelular = familia.copy(integrantes = familia.integrantes + IntegranteEnPantalla("a", "Ana", "🐼", "#E8E8E8", false, false, null, sinCelular = true, conGastos = true))

    @Test
    fun quienNoTieneCelularSeDiceYSeLoPuedeInvitar() {
        compose.setContent { TemaCuaderno { ViajePantalla(conAnaSinCelular, acciones) } }
        compose.onNodeWithText("Ya no están").assertExists()
        compose.onNodeWithText("Ana").performScrollTo().performClick()
        compose.onNodeWithText("Sacar el celular", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Volver a invitar").performClick()
        assertEquals(listOf("volver a"), hechas)
    }

    @Test
    fun alSacarDiceSiVaASeguirALaVista() {
        val nicoConGastos = familia.copy(integrantes = familia.integrantes.map { if (it.id == "n") it.copy(conGastos = true) else it })
        compose.setContent { TemaCuaderno { ViajePantalla(nicoConGastos, acciones) } }
        compose.onNodeWithText("Ya no están").assertDoesNotExist()
        compose.onNodeWithText("Nico").performScrollTo().performClick()
        compose.onNodeWithText("lo podés volver a invitar", substring = true).assertExists()
    }

    @Test
    fun sinGastosAvisaQueDejaDeAparecer() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia, acciones) } }
        compose.onNodeWithText("Mamá").performClick()
        compose.onNodeWithText("deja de aparecer", substring = true).assertExists()
    }

    @Test
    fun conCambiosSinEnviarNoSeAfirmaQueNoTengaGastos() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia, acciones) } }
        compose.onNodeWithText("Nico").performScrollTo().performClick()
        compose.onNodeWithText("Sacar el celular de Nico").performClick()
        compose.onNodeWithText("Tiene 4 cambios sin enviar", substring = true).assertExists()
        compose.onNodeWithText("deja de aparecer", substring = true).assertDoesNotExist()
    }

    @Test
    fun avisaQuienEntroConElCodigo() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia, acciones, seSumo = "Ana") } }
        compose.onNodeWithText("Ana ya entró con el código.").assertExists()
    }

    @Test
    fun conElViajeLlenoNoSeOfreceUnCodigoQueNoServiria() {
        compose.setContent { TemaCuaderno { ViajePantalla(conAnaSinCelular.copy(lleno = true), acciones) } }
        compose.onNodeWithText("Ana").performScrollTo().performClick()
        compose.onNodeWithText("Volver a invitar").assertDoesNotExist()
        compose.onNodeWithText("Para que Ana vuelva, primero sacá otro", substring = true).assertExists()
    }

    @Test
    fun mientrasPreguntaLaTarjetaDeFamiliaSoloMuestraLaEspera() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia.copy(sinFamilia = SinFamilia.PIDIENDO), acciones) } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
        compose.onNodeWithText("Mamá").assertDoesNotExist()
        compose.onNodeWithText("Invitar").assertDoesNotExist()
    }

    @Test
    fun enLaCopiaNingunaFilaDiceNadaDeLosCelulares() {
        compose.setContent { TemaCuaderno { ViajePantalla(familia.copy(sinFamilia = SinFamilia.SIN_CONEXION), acciones, soloLectura = true) } }
        compose.onNodeWithText("Mamá").assertExists()
        for (texto in listOf("Samsung A25", "Al día", "sin enviar", "No sabemos")) compose.onNodeWithText(texto, substring = true).assertDoesNotExist()
    }

    @Test
    fun lasSeccionesDelViajeConSuDato() {
        var fijos = 0
        compose.setContent { com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno { ViajePantalla(familia.copy(fijosPorPagar = 1, categorias = 3), AccionesDeViaje(alVerFijos = { fijos++ })) } }
        compose.onRoot().captureRoboImage("build/capturas/viaje-reagrupado.png")
        compose.onNodeWithText("3 categorías").assertExists()
        compose.onNodeWithText("1 por pagar").performClick()
        assertEquals(1, fijos)
    }
}
