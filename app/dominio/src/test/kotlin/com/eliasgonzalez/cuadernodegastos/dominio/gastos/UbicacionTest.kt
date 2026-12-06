package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Coordenadas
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

class UbicacionTest {
    private val ahora = 1_802_971_920_000L
    private val gasto = "018f3a6e-2000-7000-8000-0000000000e1"

    private fun marca(n: Int) = Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))

    @Test
    fun laOperacionEsAceptadaYSeLee() {
        val a = AlmacenMemoria()
        val i = Ingesta(a) { ahora }
        fun op(n: Int, tipo: String, entidad: String, id: String, payload: String) =
            Operacion("018f3a6e-9000-7000-8000-00000000000$n", tipo, entidad, id, marca(n), Json.parseToJsonElement(payload).jsonObject, 1)
        assertTrue(i.procesar(op(1, "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")) is Resultado.Aceptada)
        assertTrue(i.procesar(op(2, "expense.create", "expense", gasto, """{"monto_minor":1,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":$ahora,"dia_imputado":"2027-02-18"}""")) is Resultado.Aceptada)
        val r = i.procesar(CargaDeGastos.ubicar(gasto, LecturaDeUbicacion(-25.6953, -54.4367, 12.4, ahora), "018f3a6e-9000-7000-8000-000000000009", marca(3)))
        assertTrue("$r", r is Resultado.Aceptada)
        assertEquals(Coordenadas(-25.6953, -54.4367, 12.4), LectorDelViaje(a).gastos().single().coordenadas)
    }

    @Test
    fun entreLasQueSirvenGanaLaMasPrecisa() {
        fun l(p: Double, hace: Long = 0, lat: Double = 0.0) = LecturaDeUbicacion(lat, 0.0, p, ahora - hace)
        assertEquals(l(20.0), ReglasDeUbicacion.mejor(listOf(l(60.0), l(20.0), l(5.0, 60_001), l(101.0), l(1.0, lat = 95.0)), ahora))
        assertEquals(l(100.0), ReglasDeUbicacion.mejor(listOf(l(100.0)), ahora))
        assertEquals(l(20.0), ReglasDeUbicacion.mejor(listOf(l(20.0, 5_000), l(20.0)), ahora))
        assertEquals(null, ReglasDeUbicacion.mejor(listOf(l(100.1)), ahora))
    }
}
