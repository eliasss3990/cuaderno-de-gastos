package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.DetalleDeMoneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.DiaDelResumen
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.FijosDeMoneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MontoPorCategoria
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MontosPorPago
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.PresupuestoDeMoneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TopeDeMoneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArmadoDeResumenTest {
    private val brl = Moneda("BRL", 2, "R$")
    private val pyg = Moneda("PYG", 0, "₲")

    private fun resumen(tope: Long?, gastado: Long, previsto: Long? = 20_000, ritmo: Long? = null, terminado: Boolean = false, fijos: Long = 0, inicio: String = "2027-02-08") = ResumenDelViaje(
        viaje = Viaje("t", "V", "UTC", inicio, null, null, null),
        hoy = "2027-02-18",
        topes = listOf(TopeDeMoneda(brl, PresupuestoDeMoneda("BRL", fijos, 0, gastado, tope, previsto, ritmo))),
        detalles = listOf(
            DetalleDeMoneda(
                brl, if (inicio > "2027-02-18") emptyList() else listOf(MontoPorCategoria(null, 7_500), MontoPorCategoria(null, 2_500)), emptyList(),
                (8..18).map { DiaDelResumen("2027-02-${"%02d".format(it)}", if (it == 18) 21_000 else if (it == 17) 17_000 else 0) },
                DiaDelResumen("2027-02-18", 21_000), 3_454, previsto,
            ),
        ),
        porPago = listOf(MontosPorPago(null, mapOf("BRL" to 100))),
        fijos = if (fijos == 0L) emptyList() else listOf(FijosDeMoneda(brl, fijos, 200)),
        monedaReciente = null,
        terminado = terminado,
    )

    @Test
    fun elTopeDiceCuantoQuedaOCuantoSePaso() {
        val queda = ArmadoDeResumen.armar(resumen(100_000, 60_000)).topes.single()
        assertEquals(Triple("de R$ 1.000,00", 60L, "Quedan R$ 400,00"), Triple(queda.tope, queda.porcentaje, queda.resto))
        assertEquals("⛔ Se pasaron por R$ 1,00", ArmadoDeResumen.armar(resumen(100, 200)).topes.single().resto)
        val sin = ArmadoDeResumen.armar(resumen(null, 200)).topes.single()
        assertNull(sin.tope)
        assertNull(sin.resto)
        assertEquals("R$ 2,00", sin.total)
        // todo "durante el viaje": no se repite como desglose
        assertEquals(emptyList<Parte>(), sin.partes)
        assertEquals(true, ArmadoDeResumen.armar(resumen(null, 0)).topes.single().vacia)
    }

    @Test
    fun losFijosSinPagarSeAvisanYSeDesglosan() {
        val t = ArmadoDeResumen.armar(resumen(null, 200, fijos = 500)).topes.single()
        assertEquals(listOf(Parte("Gastos fijos", "R$ 5,00"), Parte("Durante el viaje", "R$ 2,00")), t.partes)
        assertEquals("Incluye R$ 3,00 de gastos fijos que faltan pagar", t.faltaPagar)
        assertEquals(Triple("R$ 5,00", "R$ 2,00", "R$ 3,00"), ArmadoDeResumen.armar(resumen(null, 200, fijos = 500)).fijos.single().let { Triple(it.total, it.pagado, it.falta) })
        assertNull(ArmadoDeResumen.armar(resumen(null, 200, fijos = 200)).fijos.single().falta)
    }

    @Test
    fun elRitmoSoloMientrasElViajeSigueYSiEntra() {
        fun ritmo(r: Long, terminado: Boolean = false) = ArmadoDeResumen.armar(resumen(1_000, 100, ritmo = r, terminado = terminado)).topes.single().ritmo
        assertEquals("Si siguen así, terminan en R$ 9,00 (dentro del tope)", ritmo(900))
        assertEquals("Si siguen así, terminan en R$ 11,00 (más que el tope)", ritmo(1_100))
        assertNull(ritmo(900, terminado = true))
        assertNull(ritmo(Long.MAX_VALUE))
    }

    @Test
    fun losDiasVanDelMasNuevoAlMasViejoDiciendoComoFue() {
        val d = ArmadoDeResumen.armar(resumen(null, 1)).detalles.single()
        assertEquals(11, d.dias.size)
        assertEquals(listOf("Hoy", "Mié 17 feb", "Mar 16 feb"), d.dias.take(3).map { it.rotulo })
        assertEquals(listOf("⛔ Se pasaron por R$ 10,00", "85 % de lo previsto", "Dentro de lo previsto"), d.dias.take(3).map { it.contra })
        assertEquals(1f, d.dias.first().parte)
        assertEquals("Días dentro de lo previsto: 10 de 11", d.dentro)
        assertEquals("Día más caro: jueves 18 de febrero, R$ 210,00", d.diaMasCaro)
        assertEquals(listOf("75 %", "25 %"), d.categorias.map { it.porciento })
        assertNull(d.vacio)
        val sin = ArmadoDeResumen.armar(resumen(null, 1, previsto = null)).detalles.single()
        assertNull(sin.dentro)
        assertNull(sin.dias.first().contra)
    }

    @Test
    fun sinGastosDelViajeSeDiceUnaSolaCosa() {
        assertEquals("El viaje empieza el 1 de marzo.", ArmadoDeResumen.armar(resumen(null, 0, inicio = "2027-03-01")).detalles.single().vacio)
        val conAntes = resumen(null, 0, inicio = "2027-03-01").let { r -> r.copy(topes = r.topes.map { it.copy(cuentas = it.cuentas.copy(preparacionMinor = 5)) }) }
        assertEquals("El viaje empieza el 1 de marzo. Lo gastado antes está sumado en Presupuesto.", ArmadoDeResumen.armar(conAntes).detalles.single().vacio)
    }

    @Test
    fun elPrimerDiaSinGastosIgualDiceCuantoHayParaGastar() {
        val r = resumen(null, 0).let { it.copy(detalles = it.detalles.map { d -> d.copy(porCategoria = emptyList()) }) }
        assertEquals("Todavía no hay gastos en reales durante el viaje. Para gastar por día: R$ 200,00.", ArmadoDeResumen.armar(r).detalles.single().vacio)
        assertEquals("Todavía no hay gastos en reales durante el viaje.", ArmadoDeResumen.armar(r.copy(terminado = true)).detalles.single().vacio)
    }

    @Test
    fun terminadoElViajeNoSeDiceQueCuentaHoy() {
        assertEquals(true, ArmadoDeResumen.armar(resumen(null, 1)).detalles.single().incluyeHoy)
        assertEquals(false, ArmadoDeResumen.armar(resumen(null, 1).copy(hoy = "2027-03-05")).detalles.single().incluyeHoy)
    }

    @Test
    fun unaParteMinimaNoSeLeeComoCero() {
        val r = resumen(null, 1).let { it.copy(detalles = it.detalles.map { d -> d.copy(porCategoria = listOf(MontoPorCategoria(null, 9_996), MontoPorCategoria(null, 4))) }) }
        assertEquals(listOf("99 %", "menos de 1 %"), ArmadoDeResumen.armar(r).detalles.single().categorias.map { it.porciento })
    }

    @Test
    fun cadaFormaDePagoSoloConLasMonedasQueTienen() {
        val e = ArmadoDeResumen.armar(resumen(null, 1))
        assertEquals("No se anotó cómo" to listOf("BRL" to "R$ 1,00"), e.pagos.single().let { it.nombre to it.montos })
        assertEquals("BRL", e.monedaInicial)
    }
}
