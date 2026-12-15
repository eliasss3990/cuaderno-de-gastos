package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import com.eliasgonzalez.cuadernodegastos.red.CelularDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.red.Familia
import com.eliasgonzalez.cuadernodegastos.red.Resultado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViajeViewModelTest {
    private val hilo = StandardTestDispatcher()
    private var respuesta: Resultado<Familia>? = Resultado.SinConexion
    private var alSacar: Resultado<Unit>? = Resultado.Ok(Unit)
    private var pedidas = 0
    private val sacados = mutableListOf<String>()

    @Before
    fun antes() = Dispatchers.setMain(hilo)

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = ViajeViewModel(
        { LectorDelViaje(AlmacenMemoria()) }, { "p" }, { 0 }, MutableStateFlow(0L), MutableStateFlow(null),
        pedirFamilia = { pedidas++; respuesta }, revocar = { sacados += it; alSacar }, hilo = hilo,
    )

    @Test
    fun sacarUnCelularAvisaComoSalioYVuelveAPreguntar() = runTest(hilo) {
        val v = vm()
        advanceUntilIdle()
        v.alSacar("d")
        v.alSacar("d")
        assertEquals(Sacado.SACANDO, v.sacado.value)
        advanceUntilIdle()
        assertEquals(listOf("d"), sacados)
        assertEquals(Sacado.HECHO, v.sacado.value)
        assertEquals(2, pedidas)
        alSacar = Resultado.SinConexion
        v.alSacar("e")
        advanceUntilIdle()
        assertEquals(Sacado.SIN_CONEXION, v.sacado.value)
        alSacar = Resultado.Incierto
        v.alSacar("g")
        advanceUntilIdle()
        assertEquals(Sacado.INCIERTO, v.sacado.value)
        alSacar = null
        v.alSacar("f")
        advanceUntilIdle()
        assertEquals(Sacado.FALLO, v.sacado.value)
        v.alVerSacado()
        assertEquals(Sacado.NADA, v.sacado.value)
    }

    private fun conViaje(pedir: () -> Resultado<Familia>, revocar: () -> Resultado<Unit>, conGasto: Boolean = false, en: kotlinx.coroutines.CoroutineDispatcher = hilo, esperaMs: Long = 7_000): ViajeViewModel {
        val almacen = AlmacenMemoria()
        val ej = com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta(almacen) { 1_802_000_000_000 }
        ej.procesar(operacion("018f3a6e-9000-7000-8000-000000000001", "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"V","zona_horaria":"America/Asuncion","monedas":[{"codigo":"PYG","decimales":0,"simbolo":"x"}]}"""))
        ej.procesar(operacion("018f3a6e-9000-7000-8000-000000000002", "member.join", "member", "018f3a6e-0b00-7000-8000-000000000002", """{"apodo":"Ana","color":"#FFE2B8","emoji":"A","es_organizador":0}"""))
        if (conGasto) {
            ej.procesar(operacion("018f3a6e-9000-7000-8000-000000000004", "category.create", "category", "018f3a6e-0c00-7000-8000-000000000004", """{"nombre":"Comida","color":"#FDE3D3","emoji":"C"}"""))
            val op = "018f3a6e-9000-7000-8000-000000000003"
            almacen.guardarViajeLocal(com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.ViajeLocal("018f3a6e-0000-7000-8000-00000000000a", "018f3a6e-0b00-7000-8000-000000000002"))
            val r = com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Sincronizador(almacen) { 1_802_000_000_000 }.registrar(operacion(op, "expense.create", "expense", "018f3a6e-0e00-7000-8000-000000000001", """{"monto_minor":80000,"moneda":"PYG","categoria_id":"018f3a6e-0c00-7000-8000-000000000004","cuando_ocurrio":1801775700000,"dia_imputado":"2027-02-04","concepto":"Pan","metodo_pago":"DEBITO"}"""))
            assertTrue("$r", r is com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado.Aceptada)
            almacen.fijarAutor(op, "018f3a6e-0b00-7000-8000-000000000002")
        }
        return ViajeViewModel({ LectorDelViaje(almacen) }, { "otro" }, { 0 }, MutableStateFlow(0L), MutableStateFlow(null), pedir, { revocar() }, guardada, { 1_802_000_000_000 }, en, esperaMs)
    }

    private var guardada: FamiliaGuardada = FamiliaEnMemoria()

    private var n = 0

    private fun operacion(op: String, tipo: String, entidad: String, id: String, payload: String) = com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion(
        op, tipo, entidad, id, com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj.formatear(com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc(1_801_999_000_000, n++, "018f3a6e-0000-7000-8000-00000000000a")),
        kotlinx.serialization.json.Json.parseToJsonElement(payload) as kotlinx.serialization.json.JsonObject, 1,
    )

    private val conAna = Resultado.Ok(Familia(listOf(CelularDelViaje("d", "018f3a6e-0b00-7000-8000-000000000002", "Tab", 1_802_000_000_000, 0, 0, false)), 0, 1_802_000_000_000))

    @Test
    fun elSacadoNoReapareceAunqueFalleElRefrescoOLlegueUnaFamiliaVieja() = runTest(hilo) {
        var respuestaDeFamilia: Resultado<Familia> = conAna
        val v = conViaje({ respuestaDeFamilia }, { Resultado.Ok(Unit) })
        advanceUntilIdle()
        assertEquals("Tab", v.estado.value.integrantes.single().celular?.nombre)
        respuestaDeFamilia = Resultado.SinConexion
        v.alSacar("d")
        advanceUntilIdle()
        assertEquals(emptyList<String>(), v.estado.value.integrantes.map { it.apodo })
        respuestaDeFamilia = conAna
        v.actualizar()
        advanceUntilIdle()
        assertEquals(emptyList<String>(), v.estado.value.integrantes.map { it.apodo })
    }

    @Test
    fun elSacadoQueHabiaCargadoUnGastoSigueALaVista() = runTest(hilo) {
        val v = conViaje({ conAna }, { Resultado.Ok(Unit) }, conGasto = true)
        advanceUntilIdle()
        v.alSacar("d")
        advanceUntilIdle()
        assertEquals(listOf("Ana" to true), v.estado.value.integrantes.map { it.apodo to it.sinCelular })
    }

    @Test
    fun verElResultadoNoOlvidaUnoEnCamino() = runTest(hilo) {
        val v = vm()
        advanceUntilIdle()
        v.alSacar("d")
        v.alVerSacado()
        assertEquals(Sacado.SACANDO, v.sacado.value)
        v.alSacar("e")
        advanceUntilIdle()
        assertEquals(listOf("d"), sacados)
    }

    @Test
    fun unPedidoViejoQueQuedaPendienteSeDescarta() = runTest(hilo) {
        var pedidos = 0
        val v = conViaje({ pedidos++; conAna }, { Resultado.Ok(Unit) })
        // dos refrescos antes de que corra ninguno: solo el último llega a preguntar
        v.actualizar()
        v.actualizar()
        advanceUntilIdle()
        assertEquals(1, pedidos)
    }

    @Test
    fun loQueContestaElServidorQuedaGuardado() = runTest(hilo) {
        conViaje({ conAna }, { Resultado.Ok(Unit) })
        advanceUntilIdle()
        assertEquals(conAna.valor, guardada.leer())
    }

    @Test
    fun sinRespuestaSeMuestraLoGuardadoYNoAntes() = runTest(hilo) {
        guardada.guardar(conAna.valor)
        val v = conViaje({ Resultado.SinConexion }, { Resultado.Ok(Unit) })
        // mientras pregunta no hay nada de la vez anterior
        assertEquals(null, v.estado.value.integrantes.firstOrNull()?.celular)
        advanceUntilIdle()
        assertEquals(SinFamilia.SIN_CONEXION, v.estado.value.sinFamilia)
        assertEquals("Tab", v.estado.value.integrantes.single().celular?.nombre)
    }

    @Test
    fun unServidorQueNoContestaSeDejaDeEsperar() {
        val soltar = java.util.concurrent.CountDownLatch(1)
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val v = conViaje({ soltar.await(); conAna }, { Resultado.Ok(Unit) }, en = Dispatchers.IO, esperaMs = 100)
            kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeout(5_000) { v.estado.first { it.sinFamilia == SinFamilia.FALLO } }
            }
        } finally {
            soltar.countDown()
        }
    }
}
