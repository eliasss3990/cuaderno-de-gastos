package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.eliasgonzalez.cuadernodegastos.red.CelularDelViaje
import com.eliasgonzalez.cuadernodegastos.red.Familia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FamiliaGuardadaTest {
    private val preferencias = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences(FamiliaEnPreferencias.ARCHIVO, Context.MODE_PRIVATE)

    @Test
    fun vuelveIgualYCadaViajeTieneLaSuya() {
        val familia = Familia(listOf(CelularDelViaje("d", "m", "Tab \"de casa\"", null, 3, 1, false), CelularDelViaje("e", "n", "A32", 5, 0, 0, true)), 9, 10)
        FamiliaEnPreferencias(preferencias, "a").guardar(familia)
        assertEquals(familia, FamiliaEnPreferencias(preferencias, "a").leer())
        assertNull(FamiliaEnPreferencias(preferencias, "b").leer())
    }

    @Test
    fun algoIlegibleEsComoNoTenerNada() {
        preferencias.edit().putString("a", "{roto").apply()
        assertNull(FamiliaEnPreferencias(preferencias, "a").leer())
    }
}
