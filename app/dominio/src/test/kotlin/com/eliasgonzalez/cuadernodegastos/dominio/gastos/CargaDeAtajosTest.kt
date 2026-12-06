package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CargaDeAtajosTest {
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private val ingesta = Ingesta(a) { ahora }
    private var n = 0
    private val id = "018f3a6e-4000-7000-8000-000000000001"

    private fun procesar(op: (String, String) -> Operacion): Resultado {
        n++
        return ingesta.procesar(op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))))
    }

    private fun aplicar(c: List<CambioDePlan>) = c.forEach { x -> val r = procesar(x::operacion); assertTrue("${x.tipo} $r", r is Resultado.Aceptada) }

    private val viaje = "018f3a6e-1000-7000-8000-000000000001"
    private val gasto = "018f3a6e-2000-7000-8000-000000000001"

    @Before
    fun antes() {
        procesar { op, m -> Operacion(op, "trip.create", "trip", viaje, m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1) }
        procesar { op, m -> Operacion(op, "expense.create", "expense", gasto, m, Json.parseToJsonElement("""{"monto_minor":1290,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":$ahora,"dia_imputado":"2027-02-18","concepto":"Peaje","lugar":"BR-277","metodo_pago":"PIX"}""").jsonObject, 1) }
    }

    private fun elGasto() = LectorDelViaje(a).gastos().single()

    @Test
    fun unGastoSeGuardaComoAtajoYSeRegistraConUnToque() {
        aplicar(CargaDeAtajos.desdeGasto(elGasto(), "018f3a6e-4000-7000-8000-000000000001", " Peaje ", 0))
        val atajo = LectorDelViaje(a).atajos().single()
        assertEquals(listOf("Peaje", 1290L, "BRL", "PIX", "BR-277", 0L), listOf(atajo.nombre, atajo.montoMinor, atajo.moneda, atajo.metodoPago, atajo.lugar, atajo.orden))
        // el toque: un gasto nuevo con el nombre como concepto, hoy, con los mismos datos
        val r = procesar { op, m -> CargaDeAtajos.gastoDesde(atajo, ahora, "2027-02-19", op, "018f3a6e-2000-7000-8000-000000000002", m) }
        assertTrue("$r", r is Resultado.Aceptada)
        val nuevo = LectorDelViaje(a).gastos().first { it.id == "018f3a6e-2000-7000-8000-000000000002" }
        assertEquals(listOf(1290L, "Peaje", "2027-02-19", "PIX"), listOf(nuevo.montoMinor, nuevo.concepto, nuevo.diaImputado, nuevo.metodoPago))
    }

    @Test
    fun elNombreSugeridoYElOrdenDeLosAtajos() {
        val g = elGasto()
        assertEquals("Peaje", CargaDeAtajos.nombreSugerido(g, "Peajes"))
        assertEquals("BR-277", CargaDeAtajos.nombreSugerido(g.copy(concepto = null), "Peajes"))
        assertEquals("Peajes", CargaDeAtajos.nombreSugerido(g.copy(concepto = null, lugar = null), "Peajes"))
        assertEquals("", CargaDeAtajos.nombreSugerido(g.copy(concepto = null, lugar = null), "Otro"))
        assertEquals(0L, CargaDeAtajos.ordenSiguiente(emptyList()))
        aplicar(CargaDeAtajos.desdeGasto(g, "018f3a6e-4000-7000-8000-000000000001", "Uno", 0))
        aplicar(CargaDeAtajos.desdeGasto(g, "018f3a6e-4000-7000-8000-000000000002", "Dos", CargaDeAtajos.ordenSiguiente(LectorDelViaje(a).atajos())))
        assertEquals(listOf("Uno", "Dos"), LectorDelViaje(a).atajos().map { it.nombre })
    }

    @Test
    fun elSeptimoLoRechazaElMotor() {
        for (i in 1..6) aplicar(CargaDeAtajos.desdeGasto(elGasto(), "018f3a6e-4000-7000-8000-00000000010$i", "A$i", i.toLong()))
        val c = CargaDeAtajos.desdeGasto(elGasto(), "018f3a6e-4000-7000-8000-000000000107", "A7", 7).single()
        assertTrue(procesar(c::operacion) is Resultado.Rechazada)
    }

    @Test
    fun elDiaDelGastoDeUnAtajoNuncaPasaDelFinDelViaje() {
        assertEquals("2027-02-19", CargaDeAtajos.dia("2027-02-19", null))
        assertEquals("2027-02-19", CargaDeAtajos.dia("2027-02-19", "2027-02-28"))
        assertEquals("2027-02-28", CargaDeAtajos.dia("2027-03-05", "2027-02-28"))
    }

    private val otro = "018f3a6e-4000-7000-8000-000000000002"

    private fun dosAtajos() {
        aplicar(CargaDeAtajos.desdeGasto(elGasto(), id, "Peaje", 0))
        aplicar(CargaDeAtajos.desdeGasto(elGasto(), otro, "Cafe", 1))
    }

    @Test
    fun editarUnAtajoMandaSoloLoQueCambiaYMontoYMonedaJuntos() {
        dosAtajos()
        val antes = CargaDeAtajos.como(LectorDelViaje(a).atajos().first())
        assertTrue(CargaDeAtajos.edicion(id, antes, antes).isEmpty())
        val solo = CargaDeAtajos.edicion(id, antes, antes.copy(nombre = " Peaje 277 ", lugar = ""))
        assertEquals(setOf("nombre", "lugar"), solo.single().payload.keys)
        val monto = CargaDeAtajos.edicion(id, antes, antes.copy(montoMinor = 1500))
        assertEquals(setOf("monto_minor", "moneda"), monto.single().payload.keys)
        aplicar(solo + monto)
        val a1 = LectorDelViaje(a).atajos().first { it.id == id }
        assertEquals(listOf("Peaje 277", 1500L, null), listOf(a1.nombre, a1.montoMinor, a1.lugar))
    }

    @Test
    fun reordenarSoloMueveLosQueCambianDeLugar() {
        dosAtajos()
        val atajos = LectorDelViaje(a).atajos()
        assertTrue(CargaDeAtajos.reordenar(atajos, listOf(id, otro)).isEmpty())
        val c = CargaDeAtajos.reordenar(atajos, listOf(otro, id))
        assertEquals(2, c.size)
        aplicar(c)
        assertEquals(listOf(otro, id), LectorDelViaje(a).atajos().map { it.id })
    }

    @Test
    fun unAtajoBorradoDejaDeVerse() {
        dosAtajos()
        aplicar(CargaDeAtajos.borrar(id))
        assertEquals(listOf(otro), LectorDelViaje(a).atajos().map { it.id })
    }
}
