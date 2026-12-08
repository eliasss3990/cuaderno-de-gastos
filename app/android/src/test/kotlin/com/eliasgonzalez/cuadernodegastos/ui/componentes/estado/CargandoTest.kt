package com.eliasgonzalez.cuadernodegastos.ui.componentes.estado

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class CargandoTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun Pantalla(cargando: Boolean) {
        val listo = rememberCuerpoListo()
        if (cargando || !listo) Cargando() else Text("CUERPO")
    }

    @Test
    fun elCirculoSeAnunciaComoCargando() {
        compose.setContent { TemaCuaderno { Cargando() } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
    }

    @Test
    fun elPrimerCuadroMuestraElCirculoYElCuerpoEntraEnElSiguiente() {
        compose.mainClock.autoAdvance = false
        compose.setContent { TemaCuaderno { Pantalla(cargando = false) } }
        // primer cuadro: la pantalla ya está, con el círculo y sin el cuerpo
        compose.onNodeWithContentDescription("Cargando").assertExists()
        compose.onNodeWithText("CUERPO").assertDoesNotExist()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("CUERPO").assertExists()
        compose.onNodeWithContentDescription("Cargando").assertDoesNotExist()
    }

    @Test
    fun mientrasLosDatosNoEstanElCirculoSigueAunqueYaPasaronLosCuadros() {
        compose.mainClock.autoAdvance = false
        compose.setContent { TemaCuaderno { Pantalla(cargando = true) } }
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithContentDescription("Cargando").assertExists()
        compose.onNodeWithText("CUERPO").assertDoesNotExist()
    }
}
