package com.eliasgonzalez.cuadernodegastos.ui.navegacion

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnaVezTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun alVolverALaPantallaNoSeAbreDeNuevo() {
        val pasa = mutableStateOf(true)
        val aLaVista = mutableStateOf(true)
        var veces = 0
        compose.setContent {
            val guardado = rememberSaveableStateHolder()
            if (aLaVista.value) guardado.SaveableStateProvider("unirse") { UnaVez(pasa.value) { veces++ } }
        }
        compose.waitForIdle()
        // se abre otra pantalla encima y se vuelve
        aLaVista.value = false
        compose.waitForIdle()
        aLaVista.value = true
        compose.waitForIdle()
        assertEquals(1, veces)
        // otro intento que vuelve a fallar sí se atiende
        pasa.value = false
        compose.waitForIdle()
        pasa.value = true
        compose.waitForIdle()
        assertEquals(2, veces)
    }
}
