package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class HistorialDelGastoTest {
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private var n = 0
    private val gasto = "018f3a6e-2000-7000-8000-000000000001"

    /** [ms]: la marca de la operación (cuándo valía); por defecto, la siguiente a la anterior. */
    private fun op(tipo: String, entidad: String, id: String, json: String, ms: Long = ahora - 10_000 + n * 1_000L) {
        n++
        Ingesta(a) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ms, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    @Before
    fun antes() {
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-28","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("expense.create", "expense", gasto, """{"monto_minor":13750,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":$ahora,"dia_imputado":"2027-02-18","lugar":"Do Porto"}""")
    }

    private fun entradas() = Historial.armar(LectorDelViaje(a), gasto)!!.entradas

    @Test
    fun cuentaElAltaYCadaCambioConSuAntesYSuDespuesDelMasRecienteAlMasViejo() {
        op("expense.update", "expense", gasto, """{"lugar":"Restaurante Do Porto"}""")
        op("expense.update", "expense", gasto, """{"monto_minor":15000,"lugar":"Restaurante Do Porto"}""")
        val e = entradas().map { it.cambio }
        // el lugar repetido no es un cambio; el monto sí
        assertEquals(
            listOf(
                CambioDeHistorial.Campo("monto_minor", JsonPrimitive(13750), JsonPrimitive(15000), "BRL"),
                CambioDeHistorial.Campo("lugar", JsonPrimitive("Do Porto"), JsonPrimitive("Restaurante Do Porto")),
                CambioDeHistorial.Creado,
            ),
            e,
        )
    }

    @Test
    fun laPapeleraYRestaurarQuedanEnElOrdenEnQuePasaron() {
        op("expense.delete", "expense", gasto, """{"eliminado":1}""")
        op("expense.restore", "expense", gasto, """{"eliminado":0}""")
        assertEquals(listOf(CambioDeHistorial.Restaurado, CambioDeHistorial.Papelera, CambioDeHistorial.Creado), entradas().map { it.cambio })
    }

    @Test
    fun laUbicacionSeDiceAparteConSuPrecision() {
        op("expense.update", "expense", gasto, """{"lat":-25.36,"lon":-57.36,"precision_m":12.0,"ubicacion_tomada_en":$ahora}""")
        op("expense.update", "expense", gasto, """{"lat":-25.37,"lon":-57.37,"precision_m":3.0,"ubicacion_tomada_en":$ahora}""")
        op("expense.update", "expense", gasto, """{"lat":null,"lon":null,"precision_m":null,"ubicacion_tomada_en":null}""")
        assertEquals(
            listOf(CambioDeHistorial.QuitarUbicacion, CambioDeHistorial.PonerUbicacion(true, 3.0), CambioDeHistorial.PonerUbicacion(false, 12.0), CambioDeHistorial.Creado),
            entradas().map { it.cambio },
        )
    }

    @Test
    fun unCambioQueLlegoTardePeroValiaAntesVaEnSuLugar() {
        // dos cambios del lugar: el de las 10 llega después que el de las 11, pero «antes» del segundo es lo que valía a su hora
        op("expense.update", "expense", gasto, """{"lugar":"Segundo"}""", ms = ahora - 3_000)
        op("expense.update", "expense", gasto, """{"lugar":"Primero"}""", ms = ahora - 5_000)
        val campos = entradas().map { it.cambio }.filterIsInstance<CambioDeHistorial.Campo>()
        assertEquals(listOf("Do Porto" to "Primero", "Primero" to "Segundo"), campos.reversed().map { (it.antes as JsonPrimitive).content to (it.despues as JsonPrimitive).content })
    }

    @Test
    fun sinElGastoNoHayHistorial() {
        assertNull(Historial.armar(LectorDelViaje(AlmacenMemoria()), gasto))
    }

    @Test
    fun unMontoSeDiceConLaMonedaQueTeniaEnEseMomento() {
        op("currency.enable", "trip_currency", "PYG", """{"habilitada":1,"decimales":0,"simbolo":"₲"}""")
        op("expense.update", "expense", gasto, """{"moneda":"PYG","monto_minor":50000}""")
        val h = Historial.armar(LectorDelViaje(a), gasto)!!
        val monto = h.entradas.map { it.cambio }.filterIsInstance<CambioDeHistorial.Campo>().first { it.campo == "monto_minor" }
        assertEquals("PYG", monto.moneda)
        assertEquals(listOf("BRL", "PYG"), h.monedas.keys.sorted())
    }

    @Test
    fun repetirUnValorONullContraNullNoEsUnCambio() {
        op("expense.update", "expense", gasto, """{"lugar":"Do Porto","nota":null}""")
        // el lugar es el mismo y la nota no existía: no hay nada que contar
        assertEquals(listOf<CambioDeHistorial>(CambioDeHistorial.Creado), entradas().map { it.cambio })
    }
}
