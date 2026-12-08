package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.ui.test.junit4.createComposeRule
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
class MarcaDeEnvioTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sinNadaQueMarcarNoDibujaNada() {
        compose.setContent { TemaCuaderno { MarcaDeEnvio(pendiente = false, rechazado = false) } }
        compose.onNodeWithText("Sin enviar").assertDoesNotExist()
        compose.onNodeWithText("No aceptado").assertDoesNotExist()
    }

    @Test
    fun pendienteDiceSinEnviar() {
        compose.setContent { TemaCuaderno { MarcaDeEnvio(pendiente = true, rechazado = false) } }
        compose.onNodeWithText("Sin enviar").assertExists()
    }

    @Test
    fun rechazadoManda_aunqueTambienEsteSinEnviar() {
        compose.setContent { TemaCuaderno { MarcaDeEnvio(pendiente = true, rechazado = true) } }
        compose.onNodeWithText("No aceptado").assertExists()
        compose.onNodeWithText("Sin enviar").assertDoesNotExist()
    }
}
