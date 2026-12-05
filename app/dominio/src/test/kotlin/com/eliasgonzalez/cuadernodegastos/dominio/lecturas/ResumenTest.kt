package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.ayudas.ViajeDeEjemplo
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResumenTest {
    private val ej = ViajeDeEjemplo.cargar()
    private val r = Resumen.armar(LectorDelViaje(ej.almacen), ViajeDeEjemplo.HOY_MS)!!

    private fun detalle(codigo: String) = r.detalles.single { it.moneda.codigo == codigo }

    @Test
    fun elUsoDelTopeSumaFijosPreparacionYDiaADia() {
        val t = r.topes.associate { it.moneda.codigo to it.cuentas }
        assertEquals(listOf(5_760_000L, 180_000L, 1_340_000L, 7_280_000L), t.getValue("PYG").let { listOf(it.fijosMinor, it.preparacionMinor, it.variableMinor, it.comprometidoMinor) })
        assertEquals(334_400L, t.getValue("BRL").comprometidoMinor)
    }

    @Test
    fun categoriaIntegranteYDiaMiranSoloElDiaADiaYCoincidenEntreSi() {
        val b = detalle("BRL")
        assertEquals(54_400L, b.porCategoria.sumOf { it.montoMinor })
        assertEquals(54_400L, b.porIntegrante.sumOf { it.montoMinor })
        assertEquals(54_400L, b.dias.sumOf { it.montoMinor })
        assertEquals(54_400L, r.porPago.sumOf { it.montos["BRL"] ?: 0 })
        assertEquals("Comida" to 34_000L, b.porCategoria.first().let { it.categoria?.nombre to it.montoMinor })
        assertEquals(b.porCategoria.map { it.montoMinor }.sortedDescending(), b.porCategoria.map { it.montoMinor })
        assertEquals(listOf("2027-02-15", "2027-02-16", "2027-02-17", "2027-02-18"), b.dias.map { it.dia })
        assertEquals("2027-02-15" to 21_000L, b.diaMasCaro!!.let { it.dia to it.montoMinor })
        assertEquals(13_600L, b.promedioMinor)
        assertEquals(20_000L, b.previstoMinor)
    }

    @Test
    fun losFijosSumanLoPagadoAparte() {
        val g = r.fijos.single { it.moneda.codigo == "PYG" }
        assertEquals(5_760_000L, g.totalMinor)
        assertEquals(LectorDelViaje(ej.almacen).gastosFijos().filter { it.moneda == "PYG" && it.pagadoEn != null }.sumOf { it.totalMinor }, g.pagadoMinor)
    }

    // un viaje armado a mano, en UTC
    private val marca = "0000000000064-0000-018f3a6e-0000-7000-8000-00000000000a"
    private val cinco = 1_799_107_200_000L // 2027-01-05 00:00 UTC

    private class Gastito(val monto: Long, val dia: String, val moneda: String = "PYG", val pago: String? = null, val borrado: Boolean = false)

    private fun viaje(vararg gastos: Gastito, inicio: String? = "2027-01-03", fin: String? = "2027-01-10"): ResumenDelViaje {
        val a = AlmacenMemoria()
        fun escribir(tipo: String, id: String, campos: Map<String, Any?>) {
            a.crearEntidad(tipo, id)
            for ((k, v) in campos) if (v != null) a.escribirCampo(tipo, id, k, if (v is String) JsonPrimitive(v) else JsonPrimitive(v as Number), marca)
        }
        escribir("trip", "t1", mapOf("nombre" to "V", "zona_horaria" to "UTC", "fecha_inicio" to inicio, "fecha_fin" to fin))
        escribir("trip_currency", "PYG", mapOf("habilitada" to 1, "decimales" to 0, "simbolo" to "₲"))
        escribir("trip_currency", "USD", mapOf("habilitada" to 0, "decimales" to 2, "simbolo" to "US$"))
        escribir("trip_currency", "BRL", mapOf("habilitada" to 0, "decimales" to 2, "simbolo" to "R$"))
        gastos.forEachIndexed { i, g ->
            escribir("expense", "e$i", mapOf("monto_minor" to g.monto, "moneda" to g.moneda, "categoria_id" to "x", "cuando_ocurrio" to i + 1, "dia_imputado" to g.dia, "metodo_pago" to g.pago, "eliminado" to if (g.borrado) 1 else 0))
        }
        return Resumen.armar(LectorDelViaje(a), cinco)!!
    }

    @Test
    fun papeleraYPreparacionNoEntranEnElDiaADia() {
        val d = viaje(Gastito(40, "2027-01-04"), Gastito(500, "2027-01-04", borrado = true), Gastito(70, "2027-01-01")).detalles.single()
        assertEquals(40L, d.porCategoria.single().montoMinor)
        assertEquals(listOf(0L, 40L, 0L), d.dias.map { it.montoMinor })
        assertEquals(13L, d.promedioMinor)
        assertNull(d.previstoMinor)
    }

    @Test
    fun unaMonedaDeshabilitadaApareceSoloSiTieneAlgo() {
        assertEquals(listOf("PYG"), viaje().detalles.map { it.moneda.codigo })
        assertEquals(listOf("PYG", "USD"), viaje(Gastito(1, "2027-01-04", "USD")).detalles.map { it.moneda.codigo })
    }

    @Test
    fun losDiasSegunLasFechas() {
        assertEquals(emptyList<DiaDelResumen>(), viaje(inicio = "2027-02-01", fin = null).detalles.single().dias)
        // sin inicio se cuenta desde el primer gasto; sin gastos no hay días
        assertEquals("2027-01-02", viaje(Gastito(1, "2027-01-02"), inicio = null).detalles.single().dias.first().dia)
        assertEquals(emptyList<DiaDelResumen>(), viaje(inicio = null).detalles.single().dias)
        // terminado el viaje no se siguen sumando días vacíos
        assertEquals("2027-01-04", viaje(inicio = "2027-01-03", fin = "2027-01-04").detalles.single().dias.last().dia)
        // un gasto fechado más adelante no estira los días ni el promedio
        val futuro = viaje(Gastito(30, "2027-01-04"), Gastito(900, "2027-01-09")).detalles.single()
        assertEquals("2027-01-05" to 10L, futuro.dias.last().dia to futuro.promedioMinor)
        // fechado después del fin: cuenta como gastado, no suma días
        val tarde = viaje(Gastito(30, "2027-01-03"), Gastito(900, "2027-01-05"), inicio = "2027-01-03", fin = "2027-01-04")
        assertEquals(listOf("2027-01-03", "2027-01-04"), tarde.detalles.single().dias.map { it.dia })
        assertEquals(930L, tarde.detalles.single().porCategoria.single().montoMinor)
        assertEquals(true, tarde.terminado)
        assertEquals(false, viaje().terminado)
        // fechas cruzadas (dos ediciones juntadas): no rompe
        assertEquals(emptyList<DiaDelResumen>(), viaje(inicio = "2027-01-06", fin = "2027-01-05").detalles.single().dias)
        assertEquals(400, viaje(inicio = "1990-01-01", fin = null).detalles.single().dias.size)
    }

    @Test
    fun lasFormasDePagoVanEnUnOrdenFijoYSinIndicarAlFinal() {
        val p = viaje(Gastito(1, "2027-01-04"), Gastito(2, "2027-01-04", pago = "PIX"), Gastito(3, "2027-01-04", pago = "EFECTIVO"), Gastito(4, "2027-01-04", "USD", "PIX")).porPago
        assertEquals(listOf("EFECTIVO", "PIX", null), p.map { it.metodo })
        assertEquals(mapOf("PYG" to 2L, "USD" to 4L), p[1].montos)
    }

    @Test
    fun sinViajeNoHayResumen() {
        assertNull(Resumen.armar(LectorDelViaje(AlmacenMemoria()), cinco))
    }
}
