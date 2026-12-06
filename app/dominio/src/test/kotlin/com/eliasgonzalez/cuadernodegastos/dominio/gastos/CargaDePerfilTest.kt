package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CargaDePerfilTest {
    private val papa = Integrante("a", "Papá", "#E8743B", "🦁", true)
    private val mama = Integrante("b", "Mamá", "#1F4E79", "🦊", false)

    @Test
    fun soloViajaLoQueCambioYSinCambiosNoViajaNada() {
        val antes = CargaDePerfil.como(papa)
        assertTrue(CargaDePerfil.edicion("a", antes, antes).isEmpty())
        assertTrue(CargaDePerfil.edicion("a", antes, antes.copy(apodo = "  Papá  ")).isEmpty())
        val c = CargaDePerfil.edicion("a", antes, antes.copy(apodo = " Papi ", emoji = "🐼")).single()
        assertEquals(listOf("member.update", "member", "a"), listOf(c.tipo, c.entidad, c.entidadId))
        assertEquals(setOf("apodo", "emoji"), c.payload.keys)
    }

    @Test
    fun elApodoRepetidoNoDistingueMayusculasTildesNiEspacios() {
        val todos = listOf(papa, mama)
        assertTrue(CargaDePerfil.apodoRepetido(todos, "a", "  MAMA "))
        assertEquals(false, CargaDePerfil.apodoRepetido(todos, "a", "Papa"))
        assertEquals(false, CargaDePerfil.apodoRepetido(todos, "b", "mamá"))
    }
}
