package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.BaseDelEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Efectivo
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

class CargaDeEfectivoTest {
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private var n = 0

    private fun procesar(op: (String, String) -> Operacion): Resultado {
        n++
        return Ingesta(a) { ahora }.procesar(op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))))
    }

    private fun aplicar(c: CambioDePlan) = procesar(c::operacion)

    @Before
    fun antes() {
        procesar { op, m -> Operacion(op, "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1) }
        procesar { op, m -> Operacion(op, "currency.enable", "trip_currency", "PYG", m, Json.parseToJsonElement("""{"habilitada":1,"decimales":0,"simbolo":"₲"}""").jsonObject, 1) }
    }

    @Test
    fun losTresMovimientosLoAceptaElMotorYSeLeenIgualYMuevenElSaldo() {
        val id = { i: Int -> "018f3a6e-5000-7000-8000-00000000000$i" }
        assertTrue(aplicar(CargaDeEfectivo.ajuste(id(1), "PYG", 1_215_000, ahora - 5_000, "  contado  ")) is Resultado.Aceptada)
        assertTrue(aplicar(CargaDeEfectivo.cambio(id(2), "PYG", 322_000, "BRL", 23_000, ahora - 4_000)) is Resultado.Aceptada)
        assertTrue(aplicar(CargaDeEfectivo.retiro(id(3), "BRL", 10_000, ahora - 3_000)) is Resultado.Aceptada)
        val l = LectorDelViaje(a)
        val m = l.movimientosDeEfectivo()
        assertEquals(3, m.size)
        // la nota se recorta y una vacía no viaja
        assertEquals("contado", m.first { it.id == id(1) }.nota)
        assertEquals(null, m.first { it.id == id(3) }.nota)
        val s = Efectivo.saldos(l.viaje()!!, l.monedas(), emptyList(), emptyList(), m).associateBy { it.moneda }
        // el ajuste de PYG es anterior al cambio: el cambio resta
        assertEquals(listOf(BaseDelEfectivo.AJUSTE_A_MANO, 1_215_000L - 322_000), listOf(s["PYG"]!!.base, s["PYG"]!!.saldoMinor))
        assertEquals(23_000L + 10_000, s["BRL"]!!.recibidoMinor)
    }

    @Test
    fun unAjusteEnCeroSeAceptaYUnCambioConLaMismaMonedaOMontoCeroNo() {
        val id = "018f3a6e-5000-7000-8000-000000000009"
        assertTrue(aplicar(CargaDeEfectivo.ajuste(id, "BRL", 0, ahora)) is Resultado.Aceptada)
        assertTrue(aplicar(CargaDeEfectivo.cambio("018f3a6e-5000-7000-8000-000000000008", "BRL", 100, "BRL", 100, ahora)) is Resultado.Rechazada)
        assertTrue(aplicar(CargaDeEfectivo.retiro("018f3a6e-5000-7000-8000-000000000007", "BRL", 0, ahora)) is Resultado.Rechazada)
    }
}
