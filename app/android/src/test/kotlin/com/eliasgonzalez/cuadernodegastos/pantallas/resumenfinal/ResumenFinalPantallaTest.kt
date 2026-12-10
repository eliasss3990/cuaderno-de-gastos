package com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal

import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.app.Activity
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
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
class ResumenFinalPantallaTest {
    @get:Rule
    val compose = createComposeRule()

    private val estado = ResumenFinalEstado(
        listOf(
            Lamina("BRASIL 2027 · 14 DÍAS", "Ustedes anotaron 143 gastos", listOf(TarjetaDeLamina("En total gastaron", listOf(LineaDeLamina("R$ 5.310,00", grande = true)), "con fijos y preparación"))),
            Lamina("LOS DÍAS", "Del día más caro al más tranqui", emptyList(), pie = "Sin contar los gastos fijos ni la preparación."),
        ),
    )

    @Test
    fun muestraLaPrimeraLaminaYSeDeslizaALaSiguiente() {
        compose.setContent { TemaCuaderno { ResumenFinalPantalla(estado) } }
        compose.onNodeWithText("Ustedes anotaron 143 gastos").assertIsDisplayed()
        compose.onNodeWithText("R$ 5.310,00").assertIsDisplayed()
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText("Del día más caro al más tranqui").assertIsDisplayed()
    }

    @Test
    fun compartirEntregaLaImagenDeLaLaminaQueSeVe() {
        var entregadas = 0
        var numero = 0
        var ancho = 0
        compose.setContent { TemaCuaderno { ResumenFinalPantalla(estado, alCompartir = { imagen, n -> entregadas++; numero = n; ancho = imagen.width }) } }
        // en Robolectric nada se dibuja hasta que se pide una captura; en el celular la capa ya se grabó al mostrarse
        compose.onRoot().captureToImage()
        compose.onNodeWithText("Compartir como imagen").performClick()
        compose.waitForIdle()
        assertEquals(listOf(1, 1), listOf(entregadas, numero))
        assertTrue(ancho > 0)
    }

    @Test
    fun laImagenSeGuardaEnLaCacheYSoloQuedaLaUltima() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val a = CompartirLamina.guardar(app, bmp, 1)!!
        val b = CompartirLamina.guardar(app, bmp, 2)!!
        assertTrue(!a.exists() && b.exists() && b.length() > 0)
    }

    @Test
    fun elTextoBlancoSeLeeSobreTodosLosFondosYSobreSusTarjetas() {
        fun contraste(fondo: Color) = 1.05f / (fondo.luminance() + 0.05f)
        for ((arriba, abajo) in FONDOS_DE_LAMINA) for (i in 0..10) {
            val fondo = lerp(arriba, abajo, i / 10f)
            assertTrue("fondo $fondo: ${contraste(fondo)}", contraste(fondo) >= 4.5f)
            val tarjeta = VELO_DE_TARJETA.compositeOver(fondo)
            assertTrue("tarjeta $tarjeta: ${contraste(tarjeta)}", contraste(tarjeta) >= 4.5f)
        }
    }

    @Test
    fun lasBarrasDelSistemaVanClarasMientrasSeVeYVuelvenAlSalirAunqueHayaDos() {
        var cuantos by mutableStateOf(0)
        lateinit var barras: WindowInsetsControllerCompat
        compose.setContent {
            val vista = LocalView.current
            barras = remember { WindowCompat.getInsetsController((vista.context as Activity).window, vista).apply { isAppearanceLightStatusBars = true } }
            TemaCuaderno { for (i in 0 until cuantos) key(i) { ResumenFinalPantalla(estado) } }
        }
        fun claras(): Boolean { compose.waitForIdle(); return !barras.isAppearanceLightStatusBars }
        assertEquals(false, claras())
        cuantos = 2
        assertEquals(true, claras())
        cuantos = 1
        assertEquals(true, claras())
        cuantos = 0
        assertEquals(false, claras())
    }
}
