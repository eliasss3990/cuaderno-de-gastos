package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EstadoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EventoDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Propuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.TipoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.MensajeGuardado
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Rol
import com.eliasgonzalez.cuadernodegastos.red.EnvioDelChat
import com.eliasgonzalez.cuadernodegastos.red.PaginaDelChat
import com.eliasgonzalez.cuadernodegastos.red.Respuesta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AsistenteViewModelTest {
    private val hilo = UnconfinedTestDispatcher()

    @Before
    fun antes() = Dispatchers.setMain(hilo)

    @After
    fun despues() = Dispatchers.resetMain()

    private var impedimento: FallaDelChat? = null
    private var pagina: Respuesta<PaginaDelChat> = Respuesta.Bien(PaginaDelChat(false, emptyList(), false))
    private var borrado: Respuesta<Unit> = Respuesta.Bien(Unit)
    private var guion: List<EventoDelChat> = listOf(EventoDelChat.Texto("Son 10."), EventoDelChat.Fin(2))
    private val mandados = mutableListOf<Pair<String, String>>()
    private var hayEnvio = true
    private var revienta = false

    private val puertos = PuertosDelChat(
        viaje = { ViajeDelChat("Brasil") },
        pendientes = { 2 },
        ligar = { impedimento },
        historial = { pagina },
        borrar = { borrado },
        envio = {
            if (!hayEnvio) null else object : EnvioDelChat {
                override fun mandar(idCliente: String, texto: String, datos: JsonObject?, alEvento: (EventoDelChat) -> Unit) {
                    mandados += idCliente to texto
                    if (revienta) error("algo")
                    guion.forEach(alEvento)
                }

                override fun detener() = Unit
            }
        },
        datos = { JsonObject(emptyMap()) },
    )

    private var id = 0
    private fun vm() = AsistenteViewModel(puertos, hilo, { "id${++id}" })
    private val AsistenteViewModel.c get() = estado.value.conversacion

    @Test
    fun abreConElHistorialElViajeYElAvisoDePendientes() {
        pagina = Respuesta.Bien(PaginaDelChat(false, listOf(MensajeGuardado(1, "a", Rol.PERSONA, "hola", false, false)), false))
        val vm = vm()
        assertFalse(vm.estado.value.cargando)
        assertEquals("Brasil", vm.estado.value.viaje.nombre)
        assertTrue(vm.estado.value.hayPendientes)
        assertEquals(listOf("hola"), vm.c.burbujas.map { it.texto })
    }

    @Test
    fun enviarArmaLaRespuestaYDevuelveSiSeMando() {
        val vm = vm()
        assertTrue(vm.alEnviar("¿cuánto?"))
        assertEquals(listOf("¿cuánto?", "Son 10."), vm.c.burbujas.map { it.texto })
        assertFalse(vm.c.respondiendo)
        assertFalse(vm.alEnviar("   "))
    }

    @Test
    fun trasUnCorteReintentarRepiteElMismoId() {
        guion = listOf(EventoDelChat.Error(FallaDelChat.CORTADA))
        val vm = vm()
        vm.alEnviar("hola")
        guion = listOf(EventoDelChat.Texto("ya"), EventoDelChat.Fin(2))
        vm.alReintentar()
        assertEquals(listOf("id1" to "hola", "id1" to "hola"), mandados)
        assertNull(vm.c.falla)
    }

    @Test
    fun siNoSePudoAbrirReintentarVuelveACargar() {
        impedimento = FallaDelChat.SIN_RED
        val vm = vm()
        assertEquals(FallaDelChat.SIN_RED, vm.c.falla)
        // sin el chat a la vista no se manda nada: lo escrito se conserva
        assertFalse(vm.alEnviar("hola"))
        impedimento = null
        vm.alReintentar()
        assertNull(vm.c.falla)
        assertTrue(vm.alEnviar("hola"))
    }

    @Test
    fun unFalloInesperadoNoDejaElChatEsperandoParaSiempre() {
        val vm = vm()
        revienta = true
        vm.alEnviar("hola")
        assertFalse(vm.c.respondiendo)
        assertEquals(FallaDelChat.INESPERADA, vm.c.falla)
        // sin credencial del viaje no hay a quién mandarle
        revienta = false
        hayEnvio = false
        vm.alEnviar("otra")
        assertEquals(FallaDelChat.REVOCADO, vm.c.falla)
    }

    @Test
    fun siNoSePudoBorrarSeDiceEsoYElChatQueda() {
        val vm = vm()
        vm.alEnviar("hola")
        borrado = Respuesta.Mal(FallaDelChat.SIN_RED)
        vm.alBorrar()
        assertTrue(vm.estado.value.noSeBorro)
        assertNull(vm.c.falla)
        assertEquals(2, vm.c.burbujas.size)
        borrado = Respuesta.Bien(Unit)
        vm.alBorrar()
        assertFalse(vm.estado.value.noSeBorro)
        assertTrue(vm.c.burbujas.isEmpty())
    }

    private fun propuesta() = Propuesta("p1", TipoDePropuesta.CARGAR, EstadoDePropuesta.PENDIENTE, "id1", "v", "g", JsonObject(emptyMap()), JsonObject(emptyMap()), false)

    private val aplicadas = mutableListOf<String>()
    private val avisadas = mutableListOf<EstadoDePropuesta>()

    private fun conPropuesta(resultado: ResultadoDeAplicar): AsistenteViewModel {
        guion = listOf(EventoDelChat.Propone(propuesta()), EventoDelChat.Fin(2))
        val con = PuertosDelChat(
            puertos.viaje, puertos.pendientes, puertos.ligar, puertos.historial, puertos.borrar, puertos.envio, puertos.datos,
            aplicar = { aplicadas += it.id; resultado }, decidir = { _, e -> avisadas += e },
        )
        return AsistenteViewModel(con, hilo, { "id1" }).also { it.alEnviar("anotá") }
    }

    @Test
    fun nadaSeGuardaSinConfirmarYConfirmarDosVecesGuardaUna() {
        val vm = conPropuesta(ResultadoDeAplicar.HECHO)
        assertEquals(emptyList<String>(), aplicadas)
        vm.alConfirmar("p1")
        vm.alConfirmar("p1")
        vm.alCancelar("p1")
        assertEquals(listOf("p1"), aplicadas)
        assertEquals(listOf(EstadoDePropuesta.CONFIRMADA), avisadas)
        assertEquals(EstadoDePropuesta.CONFIRMADA, vm.c.propuestas.single().estado)
    }

    @Test
    fun unaCargaCuyoGastoYaEstaSeMuestraGuardadaYSeAvisa() {
        pagina = Respuesta.Bien(PaginaDelChat(false, emptyList(), false, listOf(propuesta())))
        val con = PuertosDelChat(
            puertos.viaje, puertos.pendientes, puertos.ligar, puertos.historial, puertos.borrar, puertos.envio, puertos.datos,
            decidir = { _, e -> avisadas += e }, yaGuardada = { true },
        )
        val vm = AsistenteViewModel(con, hilo, { "id1" })
        assertEquals(EstadoDePropuesta.CONFIRMADA, vm.c.propuestas.single().estado)
        assertEquals(listOf(EstadoDePropuesta.CONFIRMADA), avisadas)
    }

    @Test
    fun siNoSePudoSigueEsperandoYCancelarNoAplica() {
        val vm = conPropuesta(ResultadoDeAplicar.CAMBIO)
        vm.alConfirmar("p1")
        assertEquals(EstadoDePropuesta.PENDIENTE, vm.c.propuestas.single().estado)
        assertTrue("p1" in vm.estado.value.problemas)
        vm.alCancelar("p1")
        assertEquals(EstadoDePropuesta.CANCELADA, vm.c.propuestas.single().estado)
        assertEquals(listOf("p1"), aplicadas)
        assertEquals(listOf(EstadoDePropuesta.CANCELADA), avisadas)
    }
}
