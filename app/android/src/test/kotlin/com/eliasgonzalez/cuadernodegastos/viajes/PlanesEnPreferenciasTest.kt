package com.eliasgonzalez.cuadernodegastos.viajes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlanesEnPreferenciasTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences(PlanesEnPreferencias.ARCHIVO, Context.MODE_PRIVATE)

    @Test
    fun loAnotadoSeLeeIgualYSeBorra() {
        val plan = PlanPendiente(mapOf("PYG" to 10_000_000L), mapOf("BRL" to 5L), "Conocer \"las\" Cataratas\ny más")
        PlanesEnPreferencias(prefs).guardar("v", plan)
        val otro = PlanesEnPreferencias(prefs)
        assertEquals(plan, otro.leer("v"))
        assertNull(otro.leer("otro"))
        otro.guardar("w", PlanPendiente(emptyMap(), emptyMap(), null))
        assertEquals(PlanPendiente(emptyMap(), emptyMap(), null), otro.leer("w"))
        otro.guardar("r", PlanPendiente(emptyMap(), emptyMap(), null, rechazado = true))
        assertEquals(true, otro.leer("r")!!.rechazado)
        otro.borrar("v")
        assertNull(otro.leer("v"))
        prefs.edit().putString("roto", "no es json").commit()
        assertNull(otro.leer("roto"))
    }
}
