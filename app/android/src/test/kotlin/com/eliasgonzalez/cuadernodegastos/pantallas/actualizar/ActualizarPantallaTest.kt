package com.eliasgonzalez.cuadernodegastos.pantallas.actualizar

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.actualizacion.EstadoDeActualizacion
import com.eliasgonzalez.cuadernodegastos.actualizacion.Fase
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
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
class ActualizarPantallaTest {
    @get:Rule
    val compose = createComposeRule()
    private val hechas = mutableListOf<String>()
    private val acciones = AccionesDeActualizar({ hechas += "actualizar" }, { hechas += "instalar" }, { hechas += "permiso" }, { hechas += "salir" })

    @Test
    fun laObligatoriaOfreceActualizarYSeguirSinHacerlo() {
        compose.setContent { TemaCuaderno { ActualizarPantalla(EstadoDeActualizacion(Fase.HAY, "0.2.0"), "0.1.1", acciones, obligatoria = true) } }
        compose.onRoot().captureRoboImage("build/capturas/actualizar.png")
        compose.onNodeWithText("Actualizar ahora").performClick()
        compose.onNodeWithText("Seguir sin actualizar").performClick()
        assertEquals(listOf("actualizar", "salir"), hechas)
    }

    @Test
    fun bajandoNoSeTocaYMuestraCuanto() {
        compose.setContent { TemaCuaderno { ActualizarPantalla(EstadoDeActualizacion(Fase.BAJANDO, "0.2.0", 40), "0.1.1", acciones, obligatoria = false) } }
        compose.onNodeWithText("Bajando… 40 %").assertIsNotEnabled()
        compose.onNodeWithText("Seguir sin actualizar").assertDoesNotExist()
    }

    @Test
    fun conElArchivoListoYSinPermisoLoPide() {
        compose.setContent { TemaCuaderno { ActualizarPantalla(EstadoDeActualizacion(Fase.LISTA, "0.2.0"), "0.1.1", acciones, obligatoria = false, faltaPermiso = true) } }
        compose.onNodeWithText("Dar el permiso").performClick()
        compose.onNodeWithText("Instalar").assertDoesNotExist()
        assertEquals(listOf("permiso"), hechas)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun conLetraAlDoble() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { ActualizarPantalla(EstadoDeActualizacion(Fase.FALLO, "0.2.0", fallo = com.eliasgonzalez.cuadernodegastos.red.actualizacion.FalloDeActualizacion.NO_SE_PUDO_GUARDAR), "0.1.1", acciones, obligatoria = true) } }
        compose.onRoot().captureRoboImage("build/capturas/actualizar-letra-200.png")
        compose.onNodeWithText("Probar de nuevo").assertExists()
    }
}
