package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CargaDeFijosTest {
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private val ingesta = Ingesta(a) { ahora }
    private var n = 0
    private val id = "018f3a6e-5000-7000-8000-000000000001"
    private val hotel = BorradorDeFijo(" Hotel ", "BRL", 28_000, 10, "noches", "CREDITO", "Visa", "Foz", null, true)

    private fun aplicar(op: (String, String) -> Operacion) {
        n++
        val o = op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")))
        val r = ingesta.procesar(o)
        assertTrue("${o.tipo} ${o.payload} $r", r is Resultado.Aceptada)
    }

    private fun aplicar(c: List<CambioDePlan>) = c.forEach { x -> aplicar(x::operacion) }

    private fun fijos() = LectorDelViaje(a).gastosFijos()

    @Before
    fun antes() = aplicar { op, m ->
        Operacion(op, "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1)
    }

    @Test
    fun elAltaPagadaSeAceptaYSeLeeEntera() {
        aplicar(CargaDeFijos.alta(id, hotel, ahora))
        val f = fijos().single()
        assertEquals(hotel.copy(nombre = "Hotel"), CargaDeFijos.como(f))
        assertEquals(280_000L to ahora, f.totalMinor to f.pagadoEn)
    }

    @Test
    fun alEditarViajaSoloLoQueCambioYSePuedeBorrar() {
        aplicar(CargaDeFijos.alta(id, hotel.copy(pagado = false), ahora))
        val antes = CargaDeFijos.como(fijos().single())
        assertEquals(emptyList<CambioDePlan>(), CargaDeFijos.edicion(id, antes, antes, ahora))
        val despues = antes.copy(cantidad = 12, metodoPago = "PIX", pagado = true)
        val c = CargaDeFijos.edicion(id, antes, despues, ahora)
        assertEquals(setOf("moneda", "monto_unitario_minor", "cantidad", "metodo_pago", "alias_tarjeta", "pagado_en"), c.single().payload.keys)
        aplicar(c)
        assertEquals(despues.copy(aliasTarjeta = null), CargaDeFijos.como(fijos().single()))
        aplicar(CargaDeFijos.edicion(id, CargaDeFijos.como(fijos().single()), CargaDeFijos.como(fijos().single()).copy(pagado = false), ahora))
        assertEquals(null, fijos().single().pagadoEn)
        aplicar(CargaDeFijos.borrado(id))
        assertEquals(0, fijos().size)
    }

    @Test
    fun laCategoriaSeGuardaSeQuitaYTieneQueExistir() {
        aplicar(CargaDeFijos.alta(id, hotel.copy(categoriaId = "otro", pagado = false), ahora))
        assertEquals("otro", fijos().single().categoriaId)
        val antes = CargaDeFijos.como(fijos().single())
        aplicar(CargaDeFijos.edicion(id, antes, antes.copy(categoriaId = null), ahora))
        assertEquals(null, fijos().single().categoriaId)
        val c = CargaDeFijos.edicion(id, antes.copy(categoriaId = null), antes.copy(categoriaId = "018f3a6e-4000-7000-8000-0000000000ff"), ahora).single()
        val r = ingesta.procesar(c.operacion("018f3a6e-9000-7000-8000-0000000000fe", Reloj.formatear(Hlc(ahora, 0, "018f3a6e-0000-7000-8000-000000000001"))))
        assertTrue("$r", r is Resultado.Rechazada)
    }

    @Test
    fun elTotalTieneTope() {
        assertTrue(CargaDeFijos.totalValido(Dinero.MAX_MONTO_MINOR, 1))
        assertEquals(false, CargaDeFijos.totalValido(Dinero.MAX_MONTO_MINOR, 2))
        assertEquals(false, CargaDeFijos.totalValido(1, 0))
        assertEquals(false, CargaDeFijos.totalValido(1, 100_001))
    }

    @Test
    fun laUbicacionElegidaEnElMapaSeLeeSeCambiaYSeQuita() {
        aplicar(CargaDeFijos.alta(id, hotel, ahora))
        assertEquals(null, fijos().single().coordenadas)
        aplicar { op, m -> CargaDeFijos.ubicarAMano(id, -25.5, -54.6, op, m) }
        val c = fijos().single().coordenadas!!
        assertEquals(listOf(-25.5, -54.6), listOf(c.lat, c.lon))
        aplicar { op, m -> CargaDeFijos.ubicarAMano(id, -25.6, -54.7, op, m) }
        assertEquals(-25.6, fijos().single().coordenadas!!.lat, 0.0)
        aplicar { op, m -> CargaDeFijos.quitarUbicacion(id, op, m) }
        assertEquals(null, fijos().single().coordenadas)
        // lo demás del fijo no se toca
        assertEquals(hotel.copy(nombre = "Hotel"), CargaDeFijos.como(fijos().single()))
    }

    @Test
    fun elMapaDelFijoAbreDondeYaEstaOEnLaUbicacionMasReciente() {
        aplicar(CargaDeFijos.alta(id, hotel, ahora))
        // sin ninguna ubicación en el viaje no hay dónde abrir
        assertEquals(null, com.eliasgonzalez.cuadernodegastos.dominio.lecturas.PuntoDeArranque.paraFijo(LectorDelViaje(a), id))
        aplicar { op, m -> CargaDeFijos.ubicarAMano(id, -25.5, -54.6, op, m) }
        assertEquals(-25.5, com.eliasgonzalez.cuadernodegastos.dominio.lecturas.PuntoDeArranque.paraFijo(LectorDelViaje(a), id)!!.lat, 0.0)
    }

    @Test
    fun unFijoRecienAplicadoNoEstaSinConfirmarNiRechazadoEnEsteAlmacen() {
        aplicar(CargaDeFijos.alta(id, hotel, ahora))
        // el almacén de pruebas aplica directo (no pasa por la cola de envío): las marcas arrancan apagadas
        val f = fijos().single()
        assertEquals(false to false, f.sinConfirmar to f.enCuarentena)
    }
}
