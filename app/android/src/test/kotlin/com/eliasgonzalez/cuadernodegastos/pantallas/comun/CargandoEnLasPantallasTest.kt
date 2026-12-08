package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.AccionesDeFijo
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijoEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijosEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijoPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijosPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.AccionesDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.GastosEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.GastosPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.AccionesDeHoy
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.HoyEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.HoyPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.papelera.PapeleraEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.papelera.PapeleraPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.papelera.AccionesDePapelera
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Mientras una pantalla no tiene sus datos, se ve el círculo de «cargando» (nunca la pantalla vacía ni un cuerpo a medias). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class CargandoEnLasPantallasTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hoyMuestraElCirculoMientrasCarga() {
        compose.setContent { TemaCuaderno { HoyPantalla(HoyEstado(cargando = true), AccionesDeHoy()) } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
        compose.onNodeWithText("Cargar gasto").assertDoesNotExist()
    }

    @Test
    fun gastosMuestraElCirculoMientrasCarga() {
        compose.setContent { TemaCuaderno { GastosPantalla(GastosEstado(cargando = true), 0, AccionesDeGastos()) } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
    }

    @Test
    fun papeleraMuestraElCirculoMientrasCarga() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(PapeleraEstado(cargando = true), AccionesDePapelera()) } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
    }

    @Test
    fun fijosMuestraElCirculoMientrasCarga() {
        compose.setContent { TemaCuaderno { FijosPantalla(FijosEstado(cargando = true), {}, {}, {}) } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
    }

    @Test
    fun elFormularioDelFijoMuestraElCirculoMientrasLee() {
        compose.setContent { TemaCuaderno { FijoPantalla(FijoEstado(leyendo = true, editando = true), AccionesDeFijo()) } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
    }

    @Test
    fun hoyNoAdelantaLosBotonesFlotantesAlPrimerCuadro() {
        compose.mainClock.autoAdvance = false
        compose.setContent { TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, titulo = "Brasil", sincronizacion = "Al día"), AccionesDeHoy()) } }
        // primer cuadro: la barra y el círculo; el botón de cargar entra con el cuerpo
        compose.onNodeWithContentDescription("Cargando").assertExists()
        compose.onAllNodesWithText("Cargar gasto", substring = true).assertCountEquals(0)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        // el botón y el texto vacío del cuerpo
        assertTrue(compose.onAllNodesWithText("Cargar gasto", substring = true).fetchSemanticsNodes().isNotEmpty())
    }
}
