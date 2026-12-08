package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.material3.Text
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class PestanasDelViajeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun mostrar(alIrA: (Int) -> Unit = {}) = compose.setContent {
        TemaCuaderno { ConPestanasDelViaje(1, alIrA) { Text("CONTENIDO") } }
    }

    @Test
    fun enUnaPantallaAngostaLasPestanasVanAbajoDelContenido() {
        mostrar()
        val contenido = compose.onNodeWithText("CONTENIDO").getUnclippedBoundsInRoot()
        val pestana = compose.onNodeWithText("Hoy").getUnclippedBoundsInRoot()
        assertTrue("las pestañas deben ir debajo", pestana.top > contenido.top)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h600dp-xxhdpi")
    fun enUnaPantallaAnchaLasPestanasVanALaIzquierdaDelContenido() {
        mostrar()
        val contenido = compose.onNodeWithText("CONTENIDO").getUnclippedBoundsInRoot()
        val pestana = compose.onNodeWithText("Hoy").getUnclippedBoundsInRoot()
        assertTrue("las pestañas deben ir a la izquierda", pestana.right <= contenido.left)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h600dp-xxhdpi")
    fun lasCuatroPestanasSeVenYSeTocanTambienEnAncho() {
        val tocadas = mutableListOf<Int>()
        mostrar { tocadas += it }
        for (n in listOf("Hoy", "Gastos", "Resumen", "Viaje")) compose.onNodeWithText(n).performClick()
        assertEquals(listOf(0, 1, 2, 3), tocadas)
    }
}
