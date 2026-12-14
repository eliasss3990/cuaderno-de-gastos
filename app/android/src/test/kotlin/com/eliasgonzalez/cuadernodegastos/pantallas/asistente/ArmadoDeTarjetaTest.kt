package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EstadoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Propuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.TipoDePropuesta
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ArmadoDeTarjetaTest {
    private val datos = JsonObject(mapOf("lugar" to JsonPrimitive("Bar")))

    private fun armar(tipo: TipoDePropuesta, otroViaje: String? = null, quien: String? = null, hayUbicacion: Boolean = true) =
        ArmadoDeTarjeta.armar(
            Propuesta("p1", tipo, EstadoDePropuesta.PENDIENTE, "m1", "v", "g", datos, datos, false),
            emptyList(), emptyList(), emptyList(), emptyMap(), 0, otroViaje, quien, hayUbicacion,
        ).filas.associate { it.rotulo to it.valor }

    @Test
    fun diceElViajeSoloSiNoEsElQueSeEstaMirando() {
        assertEquals("Chile", armar(TipoDePropuesta.CARGAR, otroViaje = "Chile")[R.string.asistente_viaje])
        assertEquals(null, armar(TipoDePropuesta.CARGAR)[R.string.asistente_viaje])
    }

    @Test
    fun sinPermisoOApagadaNoPrometeUbicacion() {
        assertEquals("no", armar(TipoDePropuesta.CARGAR, hayUbicacion = false)[R.string.asistente_ubicacion])
        assertEquals("si", armar(TipoDePropuesta.CARGAR)[R.string.asistente_ubicacion])
    }

    @Test
    fun alCambiarOBorrarDiceQuienLoCargo() {
        assertEquals("Ana", armar(TipoDePropuesta.PAPELERA, quien = "Ana")[R.string.asistente_quien])
        assertEquals("Ana", armar(TipoDePropuesta.EDITAR, quien = "Ana")[R.string.asistente_quien])
    }
}
