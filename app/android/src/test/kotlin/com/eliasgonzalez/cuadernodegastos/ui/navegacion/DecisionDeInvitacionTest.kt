package com.eliasgonzalez.cuadernodegastos.ui.navegacion

import org.junit.Assert.assertEquals
import org.junit.Test

class DecisionDeInvitacionTest {
    private fun decidir(ruta: String?, invitacion: String = "K7M49XQ2", codigoDeUnirse: String? = null) = decidirInvitacion(ruta, invitacion, codigoDeUnirse)

    @Test
    fun sinSaberLaPantallaTodaviaEspera() {
        assertEquals(DecisionDeInvitacion.Esperar, decidir(null))
    }

    @Test
    fun conAlgoSinGuardarEsperaYAvisa() {
        for (ruta in listOf(Rutas.CARGAR_GASTO, Rutas.EDITAR, Rutas.NUEVO_VIAJE, Rutas.PLAN, Rutas.FIJO, Rutas.UBICACION, Rutas.UBICACION_FIJO, Rutas.ACTUALIZAR)) {
            assertEquals(ruta, DecisionDeInvitacion.EsperarConAviso, decidir(ruta))
        }
    }

    @Test
    fun enLasDemasPantallasAbreUnirse() {
        for (ruta in listOf(Rutas.HOY, Rutas.GASTOS, Rutas.RESUMEN, Rutas.VIAJE, Rutas.VIAJES, Rutas.BIENVENIDA, Rutas.AJUSTES, Rutas.PAPELERA)) {
            assertEquals(ruta, DecisionDeInvitacion.Abrir(reemplazandoUnirse = false), decidir(ruta))
        }
    }

    @Test
    fun conUnirseYaAbiertaConElMismoCodigoNoLaTocaParaNoBorrarLoEscrito() {
        assertEquals(DecisionDeInvitacion.YaEstaAbierta, decidir(Rutas.UNIRSE, "K7M49XQ2", codigoDeUnirse = "K7M49XQ2"))
        // un enlace sin código que sirva sobre una pantalla abierta a mano o también sin código
        assertEquals(DecisionDeInvitacion.YaEstaAbierta, decidir(Rutas.UNIRSE, "", codigoDeUnirse = null))
    }

    @Test
    fun conUnirseAbiertaConOtroCodigoLaReemplaza() {
        assertEquals(DecisionDeInvitacion.Abrir(reemplazandoUnirse = true), decidir(Rutas.UNIRSE, "23456789", codigoDeUnirse = "K7M49XQ2"))
        assertEquals(DecisionDeInvitacion.Abrir(reemplazandoUnirse = true), decidir(Rutas.UNIRSE, "K7M49XQ2", codigoDeUnirse = null))
    }
}
