package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Coordenadas
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.PuntoDeArranque
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UbicacionAManoTest {
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private val ingesta = Ingesta(a) { ahora }
    private var n = 0

    private fun marca() = Reloj.formatear(Hlc(ahora - 10_000 + ++n, 0, "018f3a6e-0000-7000-8000-000000000001"))

    private fun id() = "018f3a6e-9000-7000-8000-${(100 + n).toString().padStart(12, '0')}"

    private fun aplicar(op: Operacion) = assertTrue(op.tipo, ingesta.procesar(op) is Resultado.Aceptada)

    private fun gasto(sufijo: String, cuando: Long, extra: String = "", en: Double? = null): String {
        val g = "018f3a6e-2000-7000-8000-0000000000$sufijo"
        val m = marca()
        aplicar(Operacion(id(), "expense.create", "expense", g, m, Json.parseToJsonElement("""{"monto_minor":1,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":$cuando,"dia_imputado":"2027-02-18"$extra}""").jsonObject, 1))
        if (en != null) {
            val u = marca()
            aplicar(CargaDeGastos.ubicarAMano(g, en, en, id(), u))
        }
        return g
    }

    private fun coordenadas(g: String) = LectorDelViaje(a).gastos().single { it.id == g }.coordenadas

    @Before
    fun antes() {
        val m = marca()
        aplicar(Operacion(id(), "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1))
    }

    @Test
    fun seEligeAManoSinPrecisionYSeQuita() {
        val g = gasto("e1", ahora)
        var m = marca()
        aplicar(CargaDeGastos.ubicar(g, LecturaDeUbicacion(-1.0, -2.0, 9.0, ahora), id(), m))
        m = marca()
        aplicar(CargaDeGastos.ubicarAMano(g, -25.6, -54.4, id(), m))
        assertEquals(Coordenadas(-25.6, -54.4, null), coordenadas(g))
        m = marca()
        aplicar(CargaDeGastos.quitarUbicacion(g, id(), m))
        assertNull(coordenadas(g))
    }

    @Test
    fun elMapaArrancaEnElGastoSiNoEnSuLugarYSiNoEnElMasReciente() {
        val sin = gasto("e1", ahora - 5_000, ",\"lugar\":\"Do Porto\"")
        assertNull(PuntoDeArranque.para(LectorDelViaje(a), sin))
        gasto("e2", ahora - 4_000, ",\"lugar\":\"otro\"", 1.0)
        gasto("e3", ahora - 9_000, ",\"lugar\":\"do  porto\"", 2.0)
        assertEquals(2.0, PuntoDeArranque.para(LectorDelViaje(a), sin)!!.lat, 0.0)
        val suyo = gasto("e4", ahora, en = 3.0)
        assertEquals(3.0, PuntoDeArranque.para(LectorDelViaje(a), suyo)!!.lat, 0.0)
        val otro = gasto("e5", ahora - 1_000)
        assertEquals(3.0, PuntoDeArranque.para(LectorDelViaje(a), otro)!!.lat, 0.0)
    }
}
