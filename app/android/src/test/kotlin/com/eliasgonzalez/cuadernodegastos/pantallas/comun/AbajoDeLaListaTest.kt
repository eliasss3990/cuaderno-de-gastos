package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xxhdpi")
class AbajoDeLaListaTest {
    @get:Rule
    val compose = createComposeRule()

    private var abiertas = 0

    private fun noSePisan(letra: Float) {
        RuntimeEnvironment.setFontScale(letra)
        compose.setContent { TemaCuaderno { AbajoDeLaLista(null, {}, 12, { abiertas++ }, {}) } }
        val nodo = compose.onNodeWithContentDescription("Papelera, 12 gastos")
        nodo.assertHasClickAction().performClick()
        assertEquals(1, abiertas)
        val papelera = nodo.getUnclippedBoundsInRoot()
        val cargar = compose.onNode(hasText("Cargar gasto", substring = true)).getUnclippedBoundsInRoot()
        // el globo sobresale 4 del círculo que se toca
        assertTrue("$papelera $cargar", cargar.left >= papelera.right + 4.dp)
        assertTrue("$cargar", cargar.right <= 344.dp)
    }

    @Test fun conLetraNormal() = noSePisan(1f)

    @Test fun conLetraAlgoGrande() = noSePisan(1.15f)

    @Test fun conLetraMasGrande() = noSePisan(1.29f)

    @Test fun conLetraAlDoble() = noSePisan(2f)

    @Test
    @Config(qualifiers = "w900dp-h400dp-xxhdpi")
    fun enPantallaAnchaLaPapeleraQuedaJuntoALaLista() {
        compose.setContent { TemaCuaderno { AbajoDeLaLista(null, {}, 1, {}, {}) } }
        assertTrue(compose.onNodeWithContentDescription("Papelera, 1 gasto").getUnclippedBoundsInRoot().left > 150.dp)
    }

    @Test
    fun medidaSinAnchoNoCierraLaApp() {
        compose.setContent { TemaCuaderno { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(0.dp)) { AbajoDeLaLista(null, {}, 3, {}, {}) } } }
        compose.waitForIdle()
    }
}
