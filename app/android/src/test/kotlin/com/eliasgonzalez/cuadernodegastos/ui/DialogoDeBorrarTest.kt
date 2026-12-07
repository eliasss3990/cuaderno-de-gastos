package com.eliasgonzalez.cuadernodegastos.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeBorrar
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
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
class DialogoDeBorrarTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun siempreNombraQueSeBorraDiceElAlcanceYSeCierraConConservarOBorrar() {
        var conservo = 0
        var borro = 0
        compose.setContent { TemaCuaderno { DialogoDeBorrar("¿Borrar «Hotel»?", "Se pagó con tarjeta.", { conservo++ }, { borro++ }) } }
        compose.onNodeWithText("¿Borrar «Hotel»?").assertExists()
        compose.onNodeWithText("Se pagó con tarjeta. Se borra para toda la familia y no se puede deshacer.").assertExists()
        compose.onNodeWithText("Conservar").performClick()
        compose.onNodeWithText("Borrar").performClick()
        assertEquals(1 to 1, conservo to borro)
    }

    @Test
    fun sinDetalleDiceSoloElAlcance() {
        compose.setContent { TemaCuaderno { DialogoDeBorrar("¿Borrar «Hotel»?", null, {}, {}) } }
        compose.onNodeWithText("Se borra para toda la familia y no se puede deshacer.").assertExists()
    }
}
