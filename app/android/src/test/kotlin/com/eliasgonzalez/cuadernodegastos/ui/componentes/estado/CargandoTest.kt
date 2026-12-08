package com.eliasgonzalez.cuadernodegastos.ui.componentes.estado

import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

    @Test
    fun laListaConservaSuPosicionAunqueSeDejeDeComponerMientrasCarga() {
        lateinit var estadoDeLista: androidx.compose.foundation.lazy.LazyListState
        var listo by androidx.compose.runtime.mutableStateOf(true)
        compose.setContent {
            TemaCuaderno {
                estadoDeLista = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = 20)
                // el patrón de las pantallas: el estado de la lista vive afuera y la lista no se compone mientras carga
                if (!listo) Cargando() else androidx.compose.foundation.lazy.LazyColumn(androidx.compose.ui.Modifier, state = estadoDeLista) {
                    items(100) { Text("fila $it") }
                }
            }
        }
        compose.waitForIdle()
        org.junit.Assert.assertEquals(20, estadoDeLista.firstVisibleItemIndex)
        listo = false
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cargando").assertExists()
        listo = true
        compose.waitForIdle()
        org.junit.Assert.assertEquals(20, estadoDeLista.firstVisibleItemIndex)
    }
}
