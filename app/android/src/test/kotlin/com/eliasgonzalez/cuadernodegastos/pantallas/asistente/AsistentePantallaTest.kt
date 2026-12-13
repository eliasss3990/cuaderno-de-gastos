package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Conversacion
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EventoDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class AsistentePantallaTest {
    @get:Rule
    val compose = createComposeRule()

    private fun lineas(desde: Int, cuantas: Int) = (desde until desde + cuantas).joinToString("") { "- renglón $it\n" }

    private var estado by mutableStateOf(
        AsistenteEstado(
            conversacion = Conversacion().enviar("la pregunta", "a").alRecibir(EventoDelChat.Texto(lineas(1, 60))),
            cargando = false,
            abierto = true,
        ),
    )

    private fun abrir() {
        compose.setContent { TemaCuaderno { AsistentePantalla(estado, AccionesDelAsistente()) } }
        compose.waitForIdle()
    }

    private fun sigueEscribiendo(desde: Int) {
        estado = estado.copy(conversacion = estado.conversacion.alRecibir(EventoDelChat.Texto(lineas(desde, 20))))
        compose.waitForIdle()
    }

    private fun respuesta() = compose.onNodeWithContentDescription("renglón 1 ", substring = true)

    /** Hasta dónde llega la respuesta: si se sigue el texto, el final queda en el mismo lugar. */
    private fun abajoDeLaRespuesta(): Dp = respuesta().getUnclippedBoundsInRoot().bottom

    private fun arribaDeLaRespuesta(): Dp = respuesta().getUnclippedBoundsInRoot().top

    @Test
    fun estandoAlFinalSigueElTextoQueLlega() {
        abrir()
        val abajo = abajoDeLaRespuesta()
        val arriba = arribaDeLaRespuesta()
        sigueEscribiendo(61)
        assertEquals(abajo.value, abajoDeLaRespuesta().value, 1f)
        assertTrue("subió para mostrar lo nuevo", arribaDeLaRespuesta() < arriba)
    }

    @Test
    fun alSubirALeerSeQuedaAhiYAlVolverAbajoVuelveASeguir() {
        abrir()
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.6f) }
        compose.waitForIdle()
        val leyendo = arribaDeLaRespuesta()
        sigueEscribiendo(61)
        sigueEscribiendo(81)
        assertEquals("no se movió", leyendo.value, arribaDeLaRespuesta().value, 1f)

        repeat(6) { compose.onRoot().performTouchInput { swipeUp(startY = height * 0.6f, endY = height * 0.1f) } }
        compose.waitForIdle()
        val abajo = abajoDeLaRespuesta()
        sigueEscribiendo(101)
        assertEquals(abajo.value, abajoDeLaRespuesta().value, 1f)
        respuesta().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun enHorizontalElCampoYElBotonEntranLadoALado() {
        abrir()
        val campo = compose.onNodeWithText("Tu pregunta").getUnclippedBoundsInRoot()
        val boton = compose.onNodeWithText("Enviar").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("el botón va a la derecha del campo", boton.left > campo.left)
        assertTrue("el campo conserva lugar", (boton.left - campo.left).value > 300f)
    }

    @Test
    fun sinPoderTraerElChatNoSeMuestraComoNuevo() {
        estado = AsistenteEstado(conversacion = Conversacion().alFallar(FallaDelChat.SIN_RED), cargando = false)
        abrir()
        compose.onNodeWithText("No pude traer tu conversación.").assertIsDisplayed()
        compose.onNodeWithText("Preguntale a tus gastos").assertDoesNotExist()
    }
}
