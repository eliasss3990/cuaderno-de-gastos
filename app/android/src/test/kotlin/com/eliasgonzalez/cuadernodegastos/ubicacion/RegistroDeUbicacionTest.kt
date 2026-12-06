package com.eliasgonzalez.cuadernodegastos.ubicacion

import com.eliasgonzalez.cuadernodegastos.dominio.gastos.LecturaDeUbicacion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroDeUbicacionTest {
    private val guardadas = mutableListOf<Pair<String, Double>>()
    private val horas = mutableListOf<Long>()
    private var oyente: ((LecturaDeUbicacion) -> Unit)? = null
    private var permiso = true
    private var encendidos = 0
    private var apagados = 0
    private var servicios = 0

    private var habilitada = true

    private fun TestScope.registro() = RegistroDeUbicacion(
        { alLeer ->
            if (!permiso) {
                null
            } else {
                oyente = alLeer
                encendidos++
                val cortar: () -> Unit = { apagados++ }
                cortar
            }
        },
        backgroundScope, { BASE + testScheduler.currentTime },
        { v, g, l ->
            guardadas += "$v/$g" to l.precisionM
            horas += l.tomadaEn
        },
        StandardTestDispatcher(testScheduler), { PARED + testScheduler.currentTime }, { servicios++ }, { habilitada },
    )

    private fun TestScope.llega(precision: Double, hace: Long = 0) {
        oyente!!(LecturaDeUbicacion(-25.0, -54.0, precision, BASE + testScheduler.currentTime - hace))
        runCurrent()
    }

    private fun TestScope.pasan(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun seEnciendeAlVerseYSeApagaAlOcultarse() = runTest {
        val r = registro()
        r.alVerse()
        r.alVerse()
        r.alOcultarse()
        assertEquals(1 to 1, encendidos to apagados)
        r.alVerse()
        assertEquals(2, encendidos)
    }

    @Test
    fun conLaUbicacionApagadaEnAjustesNoSeLeeNiSeAnotaNada() = runTest {
        habilitada = false
        val r = registro()
        r.alVerse()
        r.alConfirmar("v", "g")
        pasan(40_000)
        assertEquals(0, encendidos)
        assertEquals(emptyList<Pair<String, Double>>(), guardadas)
        assertEquals(0 to 0, servicios to r.esperando.value)
        // al volver a encenderla, el próximo gasto sí
        habilitada = true
        r.alVerse()
        llega(10.0, hace = 1_000)
        r.alConfirmar("v", "g2")
        pasan(0)
        assertEquals(listOf("v/g2" to 10.0), guardadas)
    }

    @Test
    fun apagarLaUbicacionConUnGastoEsperandoCortaLaLecturaYNoEscribeNada() = runTest {
        val r = registro()
        r.alVerse()
        // una lectura todavía no tan buena: el gasto queda esperando
        llega(80.0)
        r.alConfirmar("v", "g")
        assertEquals(1, r.esperando.value)
        habilitada = false
        r.alCambiarHabilitada(false)
        assertEquals(0 to 1, r.esperando.value to apagados)
        // ni una lectura que llegue ni el paso de los 30 segundos escriben después de apagar
        pasan(40_000)
        assertEquals(emptyList<Pair<String, Double>>(), guardadas)
        // al volver a encenderla y con la app a la vista, vuelve a escuchar
        habilitada = true
        r.alCambiarHabilitada(true)
        assertEquals(2, encendidos)
    }

    @Test
    fun conUnaLecturaMuyBuenaYaLeidaSeRegistraEnElActo() = runTest {
        val r = registro()
        r.alVerse()
        llega(10.0, hace = 4_000)
        r.alConfirmar("v", "g")
        pasan(0)
        assertEquals(listOf("v/g" to 10.0), guardadas)
        assertEquals(listOf(PARED - 4_000), horas)
        assertEquals(0 to 0, servicios to r.esperando.value)
    }

    @Test
    fun apenasLlegaUnaMuyBuenaTerminaSinEsperarLosTreintaSegundos() = runTest {
        val r = registro()
        r.alVerse()
        llega(60.0)
        r.alConfirmar("v", "g")
        assertEquals(1 to 1, servicios to r.esperando.value)
        pasan(3_000)
        llega(8.0)
        assertEquals(listOf("v/g" to 8.0), guardadas)
        assertEquals(0, r.esperando.value)
    }

    @Test
    fun alosTreintaSegundosDeConfirmarQuedaLaMejorHastaCienMetros() = runTest {
        val r = registro()
        r.alVerse()
        pasan(600_000)
        r.alConfirmar("v", "g")
        llega(90.0)
        llega(40.0)
        llega(70.0)
        pasan(29_999)
        assertEquals(emptyList<Pair<String, Double>>(), guardadas)
        pasan(1)
        assertEquals(listOf("v/g" to 40.0), guardadas)
    }

    @Test
    fun peorQueCienMetrosOViejaDeMasDeUnMinutoNoSeRegistra() = runTest {
        val r = registro()
        r.alVerse()
        llega(5.0, hace = 60_001)
        r.alConfirmar("v", "g")
        llega(150.0)
        pasan(30_000)
        assertEquals(emptyList<Pair<String, Double>>(), guardadas)
        assertEquals(0, r.esperando.value)
    }

    @Test
    fun alSalirConUnGastoEsperandoSigueHastaTerminarYRecienAhiSeApaga() = runTest {
        val r = registro()
        r.alVerse()
        r.alConfirmar("v", "g")
        r.alOcultarse()
        assertEquals(0, apagados)
        llega(30.0)
        pasan(30_000)
        assertEquals(listOf("v/g" to 30.0), guardadas)
        assertEquals(1, apagados)
    }

    @Test
    fun dosGastosSeguidosEsperanCadaUnoLoSuyo() = runTest {
        val r = registro()
        r.alVerse()
        r.alConfirmar("v", "a")
        llega(50.0)
        pasan(20_000)
        r.alConfirmar("v", "b")
        pasan(10_000)
        assertEquals(listOf("v/a" to 50.0), guardadas)
        llega(9.0)
        assertEquals(listOf("v/a" to 50.0, "v/b" to 9.0), guardadas)
    }

    @Test
    fun unaLecturaTomadaDespuesDeLaEsperaNoSeRegistraAunqueElRelojSeHayaDormido() = runTest {
        val r = registro()
        r.alVerse()
        r.alConfirmar("v", "g")
        // el celular durmió: la lectura llega fechada cinco minutos después, antes de que venza la espera
        oyente!!(LecturaDeUbicacion(-10.0, -10.0, 8.0, BASE + 300_000))
        pasan(30_000)
        assertEquals(emptyList<Pair<String, Double>>(), guardadas)
        assertEquals(0, r.esperando.value)
    }

    @Test
    fun sigueContandoHastaQueQuedaEscrita() = runTest {
        val r = registro()
        r.alVerse()
        llega(5.0)
        oyente!!(LecturaDeUbicacion(-25.0, -54.0, 5.0, BASE))
        r.alConfirmar("v", "g")
        assertEquals(1, r.esperando.value)
        pasan(0)
        assertEquals(0, r.esperando.value)
    }

    @Test
    fun sinPermisoNoPasaNadaYAlDarloSeEnciende() = runTest {
        permiso = false
        val r = registro()
        r.alVerse()
        r.alConfirmar("v", "g")
        assertEquals(0 to 0, servicios to r.esperando.value)
        permiso = true
        r.alDarPermiso()
        assertEquals(1, encendidos)
    }

    private companion object {
        const val PARED = 1_800_000_000_000L
        const val BASE = 1_000_000L
    }
}
