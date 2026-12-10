package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import org.junit.Assert.assertEquals
import org.junit.Test

class DuracionDeAvisosTest {
    @Test
    fun conDeshacerSonOchoSegundosYSinElCuatro() {
        assertEquals(8_000L, duracionDelAviso(null, seDeshace = true))
        assertEquals(4_000L, duracionDelAviso(null))
    }
}
