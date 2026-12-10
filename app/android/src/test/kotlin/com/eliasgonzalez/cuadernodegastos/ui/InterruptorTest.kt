package com.eliasgonzalez.cuadernodegastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Interruptor
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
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
class InterruptorTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun apagadoSeDistingueDeLaTarjetaBlanca() {
        compose.setContent { TemaCuaderno { Box(Modifier.testTag("caja").background(Color.White).padding(8.dp)) { Interruptor(false) } } }
        val p = compose.onNodeWithTag("caja").captureToImage().toPixelMap()
        // los píxeles que llegan a 3:1 contra el blanco: el borde y la bolita
        var oscuros = 0
        for (x in 0 until p.width) for (y in 0 until p.height) if (1.05f / (p[x, y].luminance() + 0.05f) >= 3f) oscuros++
        assertTrue("píxeles con contraste suficiente: $oscuros", oscuros > 500)
        // y la bolita, a la izquierda, se distingue de la pista: se ve de qué lado está (8 dp de margen y 16 dp hasta su centro)
        val bolita = p[(p.width * 0.32f).toInt(), p.height / 2]
        assertTrue("bolita $bolita", 1.05f / (bolita.luminance() + 0.05f) >= 3f)
    }
}
