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

    private val cambio = "018f3a6e-5000-7000-8000-000000000011"

    private fun elCambio() = LectorDelViaje(a).movimientosDeEfectivo().single { it.id == cambio }

    @Test
    fun corregirManda_soloLoQueCambia_ConMonedaYMontoJuntosYSePuedeAplicar() {
        aplicar(CargaDeEfectivo.cambio(cambio, "PYG", 322_000, "BRL", 23_000, ahora, "Casa de cambio"))
        val antes = CargaDeEfectivo.como(elCambio())!!
        assertTrue(CargaDeEfectivo.edicion(cambio, antes, antes).isEmpty())
        // solo la nota: no viajan montos
        val soloNota = CargaDeEfectivo.edicion(cambio, antes, antes.copy(nota = "  Otra  ")).single()
        assertEquals(setOf("nota"), soloNota.payload.keys)
        // un monto: viaja con su moneda, y el otro lado no
        val monto = CargaDeEfectivo.edicion(cambio, antes, antes.copy(montoB = 24_000)).single()
        assertEquals(setOf("moneda_entra", "monto_entra_minor"), monto.payload.keys)
        aplicar(soloNota)
        aplicar(monto)
        val m = elCambio()
        assertEquals(listOf("Otra", 24_000L, 322_000L), listOf(m.nota, m.montoEntraMinor, m.montoSaleMinor))
        // vaciar la nota la borra
        aplicar(CargaDeEfectivo.edicion(cambio, CargaDeEfectivo.como(elCambio())!!, CargaDeEfectivo.como(elCambio())!!.copy(nota = "  ")).single())
        assertEquals(null, elCambio().nota)
    }

    @Test
    fun corregirUnAjusteYUnRetiroTocaSusCamposYElTipoNoCambia() {
        aplicar(CargaDeEfectivo.ajuste("018f3a6e-5000-7000-8000-000000000012", "PYG", 1_000, ahora))
        val antes = CargaDeEfectivo.como(LectorDelViaje(a).movimientosDeEfectivo().single())!!
        val c = CargaDeEfectivo.edicion("018f3a6e-5000-7000-8000-000000000012", antes, antes.copy(montoA = 0)).single()
        assertEquals(setOf("moneda_ajuste", "saldo_ajuste_minor"), c.payload.keys)
        assertTrue(aplicar(c) is Resultado.Aceptada)
        assertEquals(0L, LectorDelViaje(a).movimientosDeEfectivo().single().saldoAjusteMinor)
        try {
            CargaDeEfectivo.edicion("x", antes, antes.copy(tipo = com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TipoDeMovimiento.RETIRO))
            throw AssertionError("tenía que fallar")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun borrarEsDefinitivoYElMovimientoDejaDeVerse() {
        aplicar(CargaDeEfectivo.retiro(cambio, "BRL", 10_000, ahora))
        assertTrue(aplicar(CargaDeEfectivo.borrar(cambio).single()) is Resultado.Aceptada)
        assertEquals(0, LectorDelViaje(a).movimientosDeEfectivo().size)
    }

    @Test
    fun cambiarElDiaConservaLaHoraNuncaVaAlFuturoYSeAplica() {
        val zona = java.time.ZoneId.of("America/Asuncion")
        // un retiro de hoy a la hora de ahora, pasado al día 16: misma hora, otro día
        val ref = ahora - 3_600_000
        val ayer = CargaDeEfectivo.cuandoEnDia("2027-02-16", ref, zona, ahora)
        val h = { ms: Long -> java.time.Instant.ofEpochMilli(ms).atZone(zona) }
        assertEquals(h(ref).toLocalTime(), h(ayer).toLocalTime())
        assertEquals("2027-02-16", h(ayer).toLocalDate().toString())
        // al día de hoy con una hora que todavía no llegó: queda en ahora, no en el futuro
        assertEquals(ahora, CargaDeEfectivo.cuandoEnDia(h(ahora).toLocalDate().toString(), ahora + 3_600_000, zona, ahora))

        aplicar(CargaDeEfectivo.retiro(cambio, "BRL", 10_000, ahora))
        val antes = CargaDeEfectivo.como(elCambio())!!
        val cambios = CargaDeEfectivo.edicion(cambio, antes, antes, cuando = ayer)
        assertEquals(1, cambios.size)
        assertTrue(aplicar(cambios.single()) is Resultado.Aceptada)
        assertEquals(ayer, elCambio().cuando)
    }
}
