package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class PersonalidadTest {
    @get:Rule
    val compose = createComposeRule()

    private val frases = arrayOf("Uno %s", "Dos %s", "Tres %s")

    @Test
    fun laFraseDeUnGastoEsSiempreLaMismaYLlevaElMonto() {
        val a = Frases.deGuardado(frases, "gasto-a", "₲ 750")
        assertEquals(a, Frases.deGuardado(frases, "gasto-a", "₲ 750"))
        assertTrue("₲ 750" in a && "%s" !in a)
        // con ids distintos rota entre todas
        val usadas = (1..60).map { Frases.deGuardado(frases, "g$it", "x") }.toSet()
        assertEquals(3, usadas.size)
        // sin frases queda el monto solo
        assertEquals("₲ 1", Frases.deGuardado(emptyArray(), "g", "₲ 1"))
    }

    @Test
    fun conElModoSerioElAvisoDeGuardadoEsElNeutro() {
        compose.setContent { TemaCuaderno { AvisoDeAbajo(AvisoDeGastos.Guardado("a", "₲ 750"), {}) } }
        // el neutro de siempre (LocalModoSerio arranca en serio)
        compose.onNodeWithText("Gasto guardado", substring = true).assertExists()
    }

    @Test
    fun sinElModoSerioElAvisoEsUnaFraseCalidaConElMonto() {
        compose.setContent { TemaCuaderno { CompositionLocalProvider(LocalModoSerio provides false) { AvisoDeAbajo(AvisoDeGastos.Guardado("a", "₲ 750"), {}) } } }
        compose.onNodeWithText("₲\u00a0750", substring = true).assertExists()
        compose.onNodeWithText("Gasto guardado", substring = true).assertDoesNotExist()
    }

    @Test
    fun cadaFraseLlevaExactamenteUnMontoYNingunaPrometeLoQueNoSabe() {
        val frases = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().resources.getStringArray(com.eliasgonzalez.cuadernodegastos.R.array.frases_de_guardado)
        assertTrue(frases.isNotEmpty())
        for (f in frases) assertEquals(f, 1, f.split("%s").size - 1)
        // el gasto puede no haber llegado todavía a los demás (sin conexión): ninguna dice que la familia ya lo ve
        assertTrue(frases.none { "familia" in it.lowercase() })
    }

    @Test
    fun vibraSoloSiEstaActivoYNoHayModoSerio() {
        val ajustes = com.eliasgonzalez.cuadernodegastos.ajustes.AjustesDelCelular(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getSharedPreferences("prueba-personalidad", android.content.Context.MODE_PRIVATE),
        )
        ajustes.vibrarAlGuardar(true)
        ajustes.modoSerio(false)
        assertTrue(ajustes.vibra())
        ajustes.modoSerio(true)
        assertEquals(false, ajustes.vibra())
        ajustes.modoSerio(false)
        ajustes.vibrarAlGuardar(false)
        assertEquals(false, ajustes.vibra())
    }
}
