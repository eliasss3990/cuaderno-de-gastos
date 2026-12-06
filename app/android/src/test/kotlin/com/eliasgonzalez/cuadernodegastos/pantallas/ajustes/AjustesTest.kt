package com.eliasgonzalez.cuadernodegastos.pantallas.ajustes

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
class AjustesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun losInterruptoresSeLeenYSeCambianTocandoLaFila() {
        var ubicacion: Boolean? = null
        var wifi: Boolean? = null
        compose.setContent {
            TemaCuaderno { AjustesPantalla(AjustesEstado(ubicacion = true, permisoDeUbicacion = true, soloWifi = false, version = "0.5.0"), AccionesDeAjustes(alCambiarUbicacion = { ubicacion = it }, alCambiarSoloWifi = { wifi = it })) }
        }
        compose.onRoot().captureRoboImage("build/capturas/ajustes.png")
        compose.onNodeWithText("Tomar la ubicación en cada gasto").assertIsOn()
        compose.onNodeWithText("Subir comprobantes solo con Wi-Fi").assertIsOff()
        compose.onNodeWithText("Permiso concedido ✓").assertExists()
        compose.onNodeWithText("Tomar la ubicación en cada gasto").performClick()
        compose.onNodeWithText("Subir comprobantes solo con Wi-Fi").performClick()
        assertEquals(false to true, ubicacion to wifi)
        compose.onNodeWithText("Versión 0.5.0").assertExists()
        // la de desarrollo no sabe buscar actualizaciones
        compose.onNodeWithText("Buscar actualización").assertDoesNotExist()
    }

    @Test
    fun modoSerioYVibrarSeCambianYElModoSerioExplicaQueApagaLaVibracion() {
        var serio: Boolean? = null
        var vibrar: Boolean? = null
        compose.setContent { TemaCuaderno { AjustesPantalla(AjustesEstado(modoSerio = false, vibrar = true), AccionesDeAjustes(alCambiarModoSerio = { serio = it }, alCambiarVibrar = { vibrar = it })) } }
        compose.onNodeWithText("Modo serio").assertIsOff()
        compose.onNodeWithText("Vibrar al guardar").assertIsOn()
        compose.onNodeWithText("Modo serio").performClick()
        compose.onNodeWithText("Vibrar al guardar").performClick()
        assertEquals(true to false, serio to vibrar)
    }

    @Test
    fun conElModoSerioLaVibracionDiceQueEstaApagadaPorEl() {
        compose.setContent { TemaCuaderno { AjustesPantalla(AjustesEstado(modoSerio = true, vibrar = true), AccionesDeAjustes()) } }
        compose.onNodeWithText("Apagada por el modo serio").assertExists()
    }

    @Test
    fun sinPermisoDelSistemaLoDiceYOfreceIrASusAjustes() {
        var abrio = 0
        compose.setContent { TemaCuaderno { AjustesPantalla(AjustesEstado(ubicacion = true, permisoDeUbicacion = false), AccionesDeAjustes(alAbrirAjustesDelSistema = { abrio++ })) } }
        compose.onNodeWithText("El sistema no le dio permiso a la app").assertExists()
        compose.onNodeWithText("Abrir los ajustes del sistema").performClick()
        assertEquals(1, abrio)
    }

    @Test
    fun conLaUbicacionApagadaNoPideElPermisoNiSeQueja() {
        compose.setContent { TemaCuaderno { AjustesPantalla(AjustesEstado(ubicacion = false, permisoDeUbicacion = false), AccionesDeAjustes()) } }
        compose.onNodeWithText("Los gastos nuevos no llevan ubicación").assertExists()
        compose.onNodeWithText("Abrir los ajustes del sistema").assertDoesNotExist()
    }

    @Test
    fun enUnaCopiaDeSoloLecturaNoSeOfreceSincronizar() {
        compose.setContent { TemaCuaderno { AjustesPantalla(AjustesEstado(), AccionesDeAjustes(), soloLectura = true) } }
        compose.onNodeWithText("Sincronizar ahora").assertDoesNotExist()
    }
}
