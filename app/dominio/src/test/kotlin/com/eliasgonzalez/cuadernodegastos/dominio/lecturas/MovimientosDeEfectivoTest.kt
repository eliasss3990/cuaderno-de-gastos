package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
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

class MovimientosDeEfectivoTest {
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private var n = 0

    private fun op(tipo: String, entidad: String, id: String, json: String): Resultado {
        n++
        return Ingesta(a) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    private val cambio = "018f3a6e-5000-7000-8000-000000000001"
    private val ajuste = "018f3a6e-5000-7000-8000-000000000002"

    @Before
    fun antes() {
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        assertTrue(op("currency.enable", "trip_currency", "PYG", """{"habilitada":1,"decimales":0,"simbolo":"₲"}""") is Resultado.Aceptada)
        assertTrue(op("currency.update", "trip_currency", "BRL", """{"efectivo_inicial_minor":40000}""") is Resultado.Aceptada)
    }

    @Test
    fun seLeenLosMovimientosDelMasRecienteAlMasViejoYElEfectivoInicialConSuMomento() {
        val r1 = op("cashmove.create", "cash_movement", cambio, """{"tipo":"CAMBIO","cuando":${ahora - 5000},"moneda_sale":"PYG","monto_sale_minor":322000,"moneda_entra":"BRL","monto_entra_minor":23000,"nota":"Casa de cambio"}""")
        assertTrue("$r1", r1 is Resultado.Aceptada)
        assertTrue(op("cashmove.create", "cash_movement", ajuste, """{"tipo":"AJUSTE","cuando":${ahora - 1000},"moneda_ajuste":"BRL","saldo_ajuste_minor":56000}""") is Resultado.Aceptada)
        val l = LectorDelViaje(a)
        val m = l.movimientosDeEfectivo()
        assertEquals(listOf(TipoDeMovimiento.AJUSTE, TipoDeMovimiento.CAMBIO), m.map { it.tipo })
        assertEquals(listOf(56_000L, 322_000L, 23_000L, "Casa de cambio"), listOf(m[0].saldoAjusteMinor, m[1].montoSaleMinor, m[1].montoEntraMinor, m[1].nota))
        val brl = l.monedas().first { it.moneda.codigo == "BRL" }
        assertEquals(40_000L, brl.efectivoInicialMinor)
        assertTrue(brl.efectivoInicialEn != null)
    }

    @Test
    fun unMovimientoBorradoNoVuelveAAparecer() {
        op("cashmove.create", "cash_movement", cambio, """{"tipo":"RETIRO","cuando":$ahora,"moneda_entra":"BRL","monto_entra_minor":10000}""")
        assertEquals(1, LectorDelViaje(a).movimientosDeEfectivo().size)
        assertTrue(op("cashmove.delete", "cash_movement", cambio, "{}") is Resultado.Aceptada)
        assertEquals(0, LectorDelViaje(a).movimientosDeEfectivo().size)
    }
}
