package com.eliasgonzalez.cuadernodegastos.pantallas.revocado

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
class RevocadoPantallaTest {
    @get:Rule
    val compose = createComposeRule()

    private val hechas = mutableListOf<String>()

    private fun mostrar(sinSubir: Int) =
        compose.setContent { TemaCuaderno { RevocadoPantalla(RevocadoEstado("Brasil 2027", 26, "hace 2 días", sinSubir), { hechas += "copia" }, { hechas += "unirse" }) } }

    @Test
    fun sinNadaSinSubirSeUneDirecto() {
        mostrar(0)
        compose.onRoot().captureRoboImage("build/capturas/revocado.png")
        compose.onNodeWithText("26 gastos guardados · última sincronización hace 2 días").assertExists()
        compose.onNodeWithText("Ver mi copia").performClick()
        compose.onNodeWithText("Unirme con un código nuevo").performClick()
        assertEquals(listOf("copia", "unirse"), hechas)
    }

    @Test
    fun conCambiosSinSubirAvisaAntesDeUnirse() {
        mostrar(3)
        compose.onNodeWithText("Unirme con un código nuevo").performClick()
        compose.onNodeWithText("Hay 3 cambios que los demás no recibieron", substring = true).assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(emptyList<String>(), hechas)
        compose.onNodeWithText("Unirme con un código nuevo").performClick()
        compose.onNodeWithText("Unirme igual").performClick()
        assertEquals(listOf("unirse"), hechas)
    }

    @Test
    fun haceCuantoEnPalabras() {
        val ahora = 10_000_000_000L
        fun hace(ms: Long) = haceCuanto(ahora - ms, ahora)
        assertEquals(listOf("recién", "hace 5 min", "hace 3 h", "hace 47 h", "hace 2 días"), listOf(hace(20_000), hace(300_000), hace(3 * 3_600_000L), hace(47 * 3_600_000L), hace(48 * 3_600_000L)))
        assertEquals("recién", hace(-5_000))
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-xxhdpi")
    fun enHorizontalConLetraGrandeSeLlegaATodoDesplazando() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        mostrar(0)
        compose.onNodeWithText("Brasil 2027").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Unirme con un código nuevo").performScrollTo().performClick()
        assertEquals(listOf("unirse"), hechas)
    }

    @Test
    fun sinTokenLegibleNoAfirmaQueLoRevocaronYDejaProbarDeNuevo() {
        var pruebas = 0
        compose.setContent { TemaCuaderno { RevocadoPantalla(RevocadoEstado("Brasil", 1, null, 0, porElServidor = false), {}, {}, { pruebas++ }) } }
        compose.onNodeWithText("lo sacó", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Probar de nuevo").performClick()
        assertEquals(1, pruebas)
    }

    @Test
    fun revocadoSinNadaBajadoNoOfreceUnaCopia() {
        compose.setContent { TemaCuaderno { RevocadoPantalla(RevocadoEstado("", 0, null, 0), {}, { hechas += "unirse" }) } }
        compose.onNodeWithText("Ver mi copia").assertDoesNotExist()
        compose.onNodeWithText("antes de que el viaje llegara a bajarse", substring = true).assertExists()
        compose.onNodeWithText("Unirme con un código nuevo").performClick()
        assertEquals(listOf("unirse"), hechas)
    }
}
