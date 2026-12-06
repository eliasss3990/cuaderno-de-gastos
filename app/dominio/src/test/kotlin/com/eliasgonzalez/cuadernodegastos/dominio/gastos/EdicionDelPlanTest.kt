package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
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
import org.junit.Test

class EdicionDelPlanTest {
    private val viaje = "018f3a6e-1000-7000-8000-000000000001"
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private val ingesta = Ingesta(a) { ahora }
    private var n = 0

    private fun aplicar(op: (String, String) -> Operacion) {
        n++
        val o = op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")))
        val r = ingesta.procesar(o)
        assertTrue("${o.tipo} ${o.payload} $r", r is Resultado.Aceptada)
    }

    private fun plan() = LectorDelViaje(a).let { EdicionDelPlan.de(it.viaje()!!, it.monedas()) }

    private fun crear() = aplicar { id, m ->
        Operacion(id, "trip.create", "trip", viaje, m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-28","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1)
    }

    @Test
    fun sinCambiosNoSaleNada() {
        crear()
        assertEquals(emptyList<CambioDePlan>(), EdicionDelPlan.cambios(viaje, plan(), plan()))
    }

    @Test
    fun soloViajaLoQueCambioYTodoSeAcepta() {
        crear()
        val antes = plan()
        val despues = antes.copy(
            nombre = "Brasil", fechaFin = null, objetivos = "playa",
            monedas = antes.monedas.map { it.copy(topeMinor = 5_000) } + MonedaEditada(Moneda("PYG", 0, "₲"), true, null, 900),
        )
        val cambios = EdicionDelPlan.cambios(viaje, antes, despues)
        assertEquals(listOf("trip.update", "currency.enable", "currency.update", "currency.update"), cambios.map { it.tipo })
        assertEquals(setOf("nombre", "fecha_fin", "objetivos", "estado_manual"), cambios.first().payload.keys)
        cambios.forEach { c -> aplicar(c::operacion) }
        assertEquals(despues.copy(monedas = despues.monedas.sortedBy { it.moneda.codigo }), plan())
    }

    @Test
    fun siElPlanNuevoCierraElViajeVaAlFinal() {
        crear()
        val antes = plan()
        val despues = antes.copy(fechaFin = "2027-02-16", monedas = antes.monedas.map { it.copy(topeMinor = 100) })
        // hoy es 18 de febrero: con el viaje primero, el tope se rechazaría por viaje cerrado
        val cambios = EdicionDelPlan.cambios(viaje, antes, despues, cierra = true)
        assertEquals(listOf("currency.update", "trip.update"), cambios.map { it.tipo })
        cambios.forEach { c -> aplicar(c::operacion) }
        assertEquals(despues, plan())
    }

    @Test
    fun unViajeCerradoSeReabreYCambiaElTopeEnElMismoGuardado() {
        crear()
        val original = plan()
        EdicionDelPlan.cambios(viaje, original, original.copy(fechaFin = "2027-02-16"), cierra = true).forEach { c -> aplicar(c::operacion) }
        val cerrado = plan()
        val reabierto = cerrado.copy(fechaFin = "2027-03-10", monedas = cerrado.monedas.map { it.copy(topeMinor = 300) })
        EdicionDelPlan.cambios(viaje, cerrado, reabierto).forEach { c -> aplicar(c::operacion) }
        assertEquals(reabierto, plan())
    }

    @Test
    fun unaMonedaSeSacaYVuelveSinPerderSuTope() {
        crear()
        var antes = plan()
        val conDos = antes.copy(monedas = antes.monedas.map { it.copy(topeMinor = 700) } + MonedaEditada(Moneda("PYG", 0, "₲"), true, null, null))
        EdicionDelPlan.cambios(viaje, antes, conDos).forEach { c -> aplicar(c::operacion) }
        antes = plan()
        val sin = antes.copy(monedas = antes.monedas.map { if (it.moneda.codigo == "BRL") it.copy(habilitada = false) else it })
        val cambios = EdicionDelPlan.cambios(viaje, antes, sin)
        assertEquals(listOf("currency.disable"), cambios.map { it.tipo })
        cambios.forEach { c -> aplicar(c::operacion) }
        antes = plan()
        val vuelve = antes.copy(monedas = antes.monedas.map { it.copy(habilitada = true) })
        assertEquals(listOf("currency.enable"), EdicionDelPlan.cambios(viaje, antes, vuelve).map { it.tipo })
        EdicionDelPlan.cambios(viaje, antes, vuelve).forEach { c -> aplicar(c::operacion) }
        assertEquals(700L, plan().monedas.single { it.moneda.codigo == "BRL" }.topeMinor)
    }
}
