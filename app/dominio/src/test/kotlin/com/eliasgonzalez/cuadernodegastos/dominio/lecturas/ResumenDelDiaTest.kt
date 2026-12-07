package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ResumenDelDiaTest {
    // 2027-02-18 en Asunción
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private var n = 0
    private var g = 0

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        Ingesta(a) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    private fun gasto(monto: Long, moneda: String, dia: String, concepto: String, cuando: Long = ahora - 60_000L * (20 - g)) {
        g++
        op("expense.create", "expense", "018f3a6e-2000-7000-8000-${g.toString().padStart(12, '0')}", """{"monto_minor":$monto,"moneda":"$moneda","categoria_id":"otro","cuando_ocurrio":$cuando,"dia_imputado":"$dia","concepto":"$concepto"}""")
    }

    @Before
    fun antes() {
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-28","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("currency.enable", "trip_currency", "PYG", """{"habilitada":1,"decimales":0,"simbolo":"₲"}""")
    }

    @Test
    fun sinGastosHoyElResumenVieneVacioPeroExiste() {
        gasto(5_000, "BRL", "2027-02-17", "Ayer")
        val r = ResumenDeUnDia.armar(LectorDelViaje(a), ahora)!!
        assertEquals(listOf(0, 0), listOf(r.gastos, r.personas))
        assertEquals(emptyList<GastoDeHoy>(), r.masPesaron)
    }

    @Test
    fun cuentaSoloLoDeHoyYElMasPesadoDeCadaMoneda() {
        gasto(13_750, "BRL", "2027-02-18", "Almuerzo")
        gasto(41_000, "BRL", "2027-02-18", "Churrascaria")
        gasto(250_000, "PYG", "2027-02-18", "Nafta")
        gasto(999_999, "BRL", "2027-02-17", "De ayer")
        val r = ResumenDeUnDia.armar(LectorDelViaje(a), ahora)!!
        assertEquals(3, r.gastos)
        assertEquals(listOf("Churrascaria", "Nafta"), r.masPesaron.sortedBy { it.gasto.moneda }.map { it.gasto.concepto })
    }

    @Test
    fun unGastoEnLaPapeleraNoCuenta() {
        gasto(13_750, "BRL", "2027-02-18", "Almuerzo")
        gasto(99_999, "BRL", "2027-02-18", "Borrado")
        op("expense.delete", "expense", "018f3a6e-2000-7000-8000-000000000002", """{"eliminado":1}""")
        val r = ResumenDeUnDia.armar(LectorDelViaje(a), ahora)!!
        assertEquals(1, r.gastos)
        assertEquals("Almuerzo", r.masPesaron.single().gasto.concepto)
    }

    @Test
    fun sinViajeNoHayResumen() {
        assertNull(ResumenDeUnDia.armar(LectorDelViaje(AlmacenMemoria()), ahora))
    }

    @Test
    fun unGastoDeUnaMonedaDeshabilitadaNoDescuadraLaCuenta() {
        gasto(13_750, "BRL", "2027-02-18", "Almuerzo")
        gasto(7_000, "PYG", "2027-02-18", "Solo guaraníes")
        op("currency.disable", "trip_currency", "PYG", """{"habilitada":0}""")
        val r = ResumenDeUnDia.armar(LectorDelViaje(a), ahora)!!
        // la cuenta es la de las tarjetas: solo lo de BRL
        assertEquals(1, r.gastos)
        assertEquals(listOf("BRL"), r.masPesaron.map { it.gasto.moneda })
    }

    @Test
    fun unGastoSinAutorNoSumaUnaPersonaDeMas() {
        gasto(1_000, "BRL", "2027-02-18", "Sin autor")
        val r = ResumenDeUnDia.armar(LectorDelViaje(a), ahora)!!
        assertEquals(1, r.gastos)
        // sin saber quién lo anotó no se inventa una persona
        assertEquals(0, r.personas)
    }
}
