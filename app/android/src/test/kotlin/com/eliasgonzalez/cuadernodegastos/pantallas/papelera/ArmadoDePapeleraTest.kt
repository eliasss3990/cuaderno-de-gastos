package com.eliasgonzalez.cuadernodegastos.pantallas.papelera

import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoBorrado
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoDeHoy
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArmadoDePapeleraTest {
    private val papa = Integrante("m1", "Papá", "#FFE2B8", "🦁", true)
    private val nico = Integrante("m2", "Nico", "#FFE2B8", "🐢", false)
    private val gasto = Gasto("g", 800, "BRL", "otro", 1802969280000, "2027-02-17", "Helado", null, null, null, null, true, "m2", false)

    @Test
    fun laFilaDiceDeQueDiaEraYQuienLoBorro() {
        val e = ArmadoDePapelera.armar(listOf(GastoBorrado(GastoDeHoy(gasto, null, nico), papa), GastoBorrado(GastoDeHoy(gasto, null, null), null)), mapOf("BRL" to Moneda("BRL", 2, "R$")), "America/Asuncion")
        assertEquals(false, e.cargando)
        val (a, b) = e.gastos
        assertEquals(listOf("Helado", "R$ 8,00", "🐢 Nico · Mié 17 feb"), listOf(a.fila.titulo, a.fila.monto, a.fila.quien))
        assertEquals("🦁 Papá", a.borradoPor)
        assertEquals("Mié 17 feb", b.fila.quien)
        assertNull(b.borradoPor)
    }
}
