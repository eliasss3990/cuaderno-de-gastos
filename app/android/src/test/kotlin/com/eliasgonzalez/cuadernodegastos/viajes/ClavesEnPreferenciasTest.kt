package com.eliasgonzalez.cuadernodegastos.viajes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.eliasgonzalez.cuadernodegastos.sesion.Cifrador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClavesEnPreferenciasTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences(ClavesEnPreferencias.ARCHIVO, Context.MODE_PRIVATE)
    private var ahora = 1_000_000L

    private class Invertir(var roto: Boolean = false) : Cifrador {
        override fun cifrar(claro: ByteArray) = if (roto) error("llavero") else claro.reversedArray()

        override fun descifrar(cifrado: ByteArray) = if (roto) error("llavero") else cifrado.reversedArray()
    }

    private val cifrador = Invertir()

    private fun claves() = ClavesEnPreferencias(prefs, cifrador) { ahora }

    @Test
    fun laMismaMientrasValeAunqueSeCierreLaAppYNadaEnClaro() {
        val clave = claves().para("unirse ABCD2345")
        assertEquals(clave, claves().para("unirse ABCD2345"))
        assertNotEquals(clave, claves().para("unirse ZZZZ2345"))
        val guardado = prefs.all.toString()
        assertTrue(clave !in guardado && "ABCD2345" !in guardado)
        ahora += ClavesEnPreferencias.VIGENCIA_MS - 1
        assertEquals(clave, claves().para("unirse ABCD2345"))
        ahora += 1
        assertNotEquals(clave, claves().para("unirse ABCD2345"))
    }

    @Test
    fun olvidadaOIlegibleSeHaceOtraYSinCifradoNoSeGuarda() {
        val clave = claves().para("p")
        claves().olvidar("p")
        assertNotEquals(clave, claves().para("p"))
        cifrador.roto = true
        prefs.edit().clear().commit()
        assertTrue(claves().para("q").length == 43)
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun unRelojQueSeCorrigeHaciaAtrasNoDescartaLaClave() {
        val clave = claves().para("p")
        ahora -= 5_000
        assertEquals(clave, claves().para("p"))
        ahora -= ClavesEnPreferencias.VIGENCIA_MS
        assertNotEquals(clave, claves().para("p"))
    }

    @Test
    fun siElLlaveroFallaSeSigueUsandoLaMismaYNoSePisaLaGuardada() {
        // sin poder cifrar: la misma mientras la app siga abierta
        cifrador.roto = true
        val abierta = claves()
        val sinGuardar = abierta.para("p")
        assertEquals(sinGuardar, abierta.para("p"))
        cifrador.roto = false
        val buena = claves().para("q")
        // falla pasajera al leer: se usa otra por ahora, pero la guardada sigue ahí
        cifrador.roto = true
        assertNotEquals(buena, claves().para("q"))
        cifrador.roto = false
        assertEquals(buena, claves().para("q"))
    }

    @Test
    fun lasVencidasSeBorran() {
        claves().para("p")
        ahora += ClavesEnPreferencias.VIGENCIA_MS
        claves().para("q")
        assertEquals(1, prefs.all.size)
    }

    @Test
    fun alRecuperarseElLlaveroLaGuardadaLeGanaALaProvisoria() {
        val buena = claves().para("p")
        val abierta = claves()
        cifrador.roto = true
        assertNotEquals(buena, abierta.para("p"))
        cifrador.roto = false
        assertEquals(buena, abierta.para("p"))
    }

    /** Límite conocido: con el llavero fallando y la app cerrada, la clave que no se pudo guardar se pierde. */
    @Test
    fun sinPoderCifrarYCerrandoLaAppLaClaveSePierde() {
        cifrador.roto = true
        assertNotEquals(claves().para("p"), claves().para("p"))
    }
}
