package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import kotlinx.coroutines.flow.map
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResumenViewModelTest {
    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private var n = 0

    private fun aplicar(tipo: String, entidad: String, id: String, payload: String) {
        n++
        val op = Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 100_000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(payload).jsonObject, 1)
        assertTrue(Ingesta(almacen) { ahora }.procesar(op) is Resultado.Aceptada)
    }

    @Before
    fun antes() = Dispatchers.setMain(hilo)

    @After
    fun despues() = Dispatchers.resetMain()

    private var reloj = MutableStateFlow(0)
    private var momento = ahora

    private fun vm() = ResumenViewModel({ LectorDelViaje(almacen) }, cambios, flowOf(null), hilo, { momento }, reloj.map { })

    private val cambios = MutableStateFlow(0L)

    @Test
    fun sinElViajeSeEsperaYAlLlegarSeArmaYSeRearmaConCadaCambio() = runTest(hilo) {
        val v = vm()
        assertEquals(true, v.estado.value.descargando)
        aplicar("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"Brasil","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-28","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        cambios.value = 1
        assertEquals("R$ 0,00", v.estado.value.topes.single().total)
        aplicar("expense.create", "expense", "018f3a6e-2000-7000-8000-0000000000e1", """{"monto_minor":1290,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":1802969280000,"dia_imputado":"2027-02-18"}""")
        cambios.value = 2
        assertEquals("R$ 12,90", v.estado.value.topes.single().total)
    }

    @Test
    fun alCambiarElDiaSeRearmaSinQueCambienLosDatos() = runTest(hilo) {
        aplicar("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"Brasil","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-28","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        val v = vm()
        assertEquals(4, v.estado.value.detalles.single().dias.size)
        momento += 86_400_000
        reloj.value = 1
        assertEquals(5, v.estado.value.detalles.single().dias.size)
    }

    @Test
    fun siNoSePuedeLeerLoDice() = runTest(hilo) {
        val v = ResumenViewModel({ error("base rota") }, cambios, flowOf(null), hilo, { ahora }, reloj.map { })
        assertTrue(v.estado.value.noSePudoLeer)
    }
}
