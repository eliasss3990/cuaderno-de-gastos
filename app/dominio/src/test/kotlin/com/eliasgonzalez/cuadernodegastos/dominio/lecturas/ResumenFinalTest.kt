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

class ResumenFinalTest {
    // 2027-02-18: el viaje (15 al 20) está en curso y se pueden cargar gastos
    private val ahora = 1_802_971_920_000L

    // 2027-02-21: ya terminó, cuando se mira el resumen final
    private val despues = 1_803_231_120_000L
    private val a = AlmacenMemoria()
    private var n = 0

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        Ingesta(a) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    private var g = 0
    private fun gasto(monto: Long, moneda: String, dia: String, concepto: String? = null, categoria: String = "otro", cuando: Long = ahora - 1000L * (50 - g)) {
        g++
        val c = if (concepto != null) ",\"concepto\":\"$concepto\"" else ""
        op("expense.create", "expense", "018f3a6e-2000-7000-8000-${g.toString().padStart(12, '0')}", """{"monto_minor":$monto,"moneda":"$moneda","categoria_id":"$categoria","cuando_ocurrio":$cuando,"dia_imputado":"$dia"$c}""")
    }

    @Before
    fun antes() {
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"Brasil","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-20","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("currency.enable", "trip_currency", "PYG", """{"habilitada":1,"decimales":0,"simbolo":"₲"}""")
    }

    @Test
    fun sinGastosNoHayNadaQueResumir() {
        assertNull(ResumenFinal.armar(LectorDelViaje(a), despues))
    }

    @Test
    fun cuentaGastosYDiasYArmaLoDeCadaMonedaSoloSiSeGastoAlgo() {
        gasto(13_750, "BRL", "2027-02-16", "Almuerzo")
        gasto(41_000, "BRL", "2027-02-17", "Churrascaria")
        gasto(5_000, "BRL", "2027-02-18")
        gasto(250_000, "PYG", "2027-02-16", "Nafta")
        val r = ResumenFinal.armar(LectorDelViaje(a), despues)!!
        assertEquals(listOf(4, 6), listOf(r.gastos, r.dias))
        assertEquals(listOf("BRL", "PYG"), r.monedas.map { it.moneda.codigo }.sorted())
        val brl = r.monedas.first { it.moneda.codigo == "BRL" }
        assertEquals(59_750L, brl.totalMinor)
        assertEquals("Churrascaria", brl.gastoMasGrande!!.gasto.concepto)
        // el día más caro y el más barato salen de los días con gasto
        assertEquals(listOf("2027-02-17", 41_000L), listOf(brl.diaMasCaro!!.dia, brl.diaMasCaro!!.montoMinor))
        assertEquals(listOf("2027-02-18", 5_000L), listOf(brl.diaMasBarato!!.dia, brl.diaMasBarato!!.montoMinor))
    }

    @Test
    fun laCategoriaQueMasPesoYElPromedioSalenDelResumen() {
        gasto(30_000, "BRL", "2027-02-16", categoria = "otro")
        gasto(10_000, "BRL", "2027-02-17", categoria = "otro")
        val r = ResumenFinal.armar(LectorDelViaje(a), despues)!!
        val brl = r.monedas.single { it.moneda.codigo == "BRL" }
        assertEquals(40_000L, brl.categoriaTop!!.montoMinor)
        // 40.000 repartidos en los 6 días del viaje, hacia abajo
        assertEquals(6_666L, brl.promedioMinor)
    }

    @Test
    fun unGastoEnLaPapeleraNoCuenta() {
        gasto(13_750, "BRL", "2027-02-16", "Almuerzo")
        gasto(99_999, "BRL", "2027-02-17", "Borrado")
        op("expense.delete", "expense", "018f3a6e-2000-7000-8000-000000000002", """{"eliminado":1}""")
        val r = ResumenFinal.armar(LectorDelViaje(a), despues)!!
        assertEquals(1, r.gastos)
        assertEquals("Almuerzo", r.monedas.single().gastoMasGrande!!.gasto.concepto)
    }

    @Test
    fun conUnSoloDiaConGastosNoHayDiaMasBarato() {
        gasto(13_750, "BRL", "2027-02-16")
        gasto(5_000, "BRL", "2027-02-16")
        val brl = ResumenFinal.armar(LectorDelViaje(a), despues)!!.monedas.single { it.moneda.codigo == "BRL" }
        assertEquals("2027-02-16", brl.diaMasCaro!!.dia)
        assertNull(brl.diaMasBarato)
    }

    @Test
    fun unaMonedaConSoloFijosNoTienePromedio() {
        gasto(13_750, "BRL", "2027-02-16")
        op("fixed.create", "fixed_expense", "018f3a6e-3000-7000-8000-000000000001", """{"concepto":"Hotel","monto_minor":900000,"moneda":"PYG","total_minor":900000}""")
        val r = ResumenFinal.armar(LectorDelViaje(a), despues)!!
        val pyg = r.monedas.firstOrNull { it.moneda.codigo == "PYG" }
        // si la moneda entra por sus fijos, no inventa un promedio de gasto por día
        if (pyg != null) assertNull(pyg.promedioMinor)
    }

    @Test
    fun unViajeCerradoAManoSinFechaDeFinNoSigueSumandoDias() {
        gasto(40_000, "BRL", "2027-02-16")
        // sin fecha de fin y cerrado a mano el 18: el 21 sigue valiendo 4 días (15 al 18), no 7
        op("trip.update", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"fecha_fin":null,"estado_manual":"CERRADO"}""")
        val r = ResumenFinal.armar(LectorDelViaje(a), despues)!!
        assertEquals(4, r.dias)
        // 40.000 repartidos en 4 días
        assertEquals(10_000L, r.monedas.single { it.moneda.codigo == "BRL" }.promedioMinor)
    }
}
