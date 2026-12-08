package com.eliasgonzalez.cuadernodegastos.ui.navegacion

import org.junit.Assert.assertEquals
import org.junit.Test

class RutasTest {
    @Test
    fun laRutaDeUnirseLlevaElCodigoYElAvisoDeEnlaceMaloSoloSiHacenFalta() {
        assertEquals("unirse", Rutas.unirse())
        assertEquals("unirse?codigo=K7M49XQ2", Rutas.unirse("K7M49XQ2"))
        assertEquals("unirse?malo=1", Rutas.unirse(enlaceMalo = true))
        assertEquals("unirse?codigo=K7M49XQ2&malo=1", Rutas.unirse("K7M49XQ2", enlaceMalo = true))
    }

    @Test
    fun laRutaDeUnirseDeclaraSusDosArgumentosOpcionales() {
        assertEquals("unirse?codigo={codigo}&malo={malo}", Rutas.UNIRSE)
    }
}
