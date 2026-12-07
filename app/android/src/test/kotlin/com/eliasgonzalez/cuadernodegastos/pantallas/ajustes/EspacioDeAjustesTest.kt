package com.eliasgonzalez.cuadernodegastos.pantallas.ajustes

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class EspacioDeAjustesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sinNadaParaLiberarNoSeMuestraLaTarjeta() {
        compose.setContent { TemaCuaderno { AjustesPantalla(AjustesEstado(espacioLiberable = 0), AccionesDeAjustes()) } }
        compose.onNodeWithText("ESPACIO").assertDoesNotExist()
    }

    @Test
    fun liberarPideConfirmarYNoBorraHastaQueSeConfirma() {
        var libero = 0
        compose.setContent { TemaCuaderno { AjustesPantalla(AjustesEstado(espacioLiberable = 5_000_000), AccionesDeAjustes(alLiberarEspacio = { libero++ })) } }
        compose.onNodeWithText("ESPACIO").assertExists()
        compose.onNodeWithText("Liberar").performClick()
        compose.onNodeWithText("¿Liberar espacio?").assertExists()
        // los que esperan subirse no se tocan, y se dice
        compose.onNodeWithText("no se tocan", substring = true).assertExists()
        compose.onNodeWithText("Conservar").performClick()
        assertEquals(0, libero)
        compose.onNodeWithText("Liberar").performClick()
        // el botón del diálogo también se llama «Liberar»: es el último
        compose.onAllNodesWithText("Liberar").onLast().performClick()
        assertEquals(1, libero)
    }
}
