package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class SelloAnotadoTest {
    @get:Rule
    val compose = createComposeRule()

    private val guardado = AvisoDeGastos.Guardado("g1", "₲ 5.000")

    @Test
    fun entraSeQuedaYSeVaEnMenosDeMedioSegundo() {
        compose.mainClock.autoAdvance = false
        compose.setContent { TemaCuaderno { CompositionLocalProvider(LocalModoSerio provides false) { SelloAnotado(guardado) } } }
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("ANOTADO", useUnmergedTree = true).assertExists()
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithText("ANOTADO", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun sinGuardarONoAparece_YConElModoSerioTampoco() {
        compose.mainClock.autoAdvance = false
        compose.setContent { TemaCuaderno { CompositionLocalProvider(LocalModoSerio provides false) { SelloAnotado(AvisoDeGastos.Deshecho("₲ 5")) } } }
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("ANOTADO", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun conElModoSerioNoSeDibujaNada() {
        compose.mainClock.autoAdvance = false
        compose.setContent { TemaCuaderno { CompositionLocalProvider(LocalModoSerio provides true) { SelloAnotado(guardado) } } }
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("ANOTADO", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun laOpacidadYLaEscalaVanDeGolpeAlPrincipioYSeApaganAlFinal() {
        assertEquals(0f, opacidadDelSello(0f), 0f)
        assertEquals(1f, opacidadDelSello(0.5f), 0f)
        assertEquals(0f, opacidadDelSello(1f), 0f)
        assertEquals(1.8f, escalaDelSello(0f), 0.001f)
        assertEquals(1f, escalaDelSello(0.3f), 0f)
    }
}
