package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import org.junit.Assert.assertEquals
import org.junit.Test

class EfectivoTest {
    private val viaje = Viaje("v", "B", "America/Asuncion", "2027-02-15", "2027-02-28", null, null)
    private val inicio = EstadoDelViaje.inicioDelDia("2027-02-15", "America/Asuncion")
    private val hora = 3_600_000L
    private val brl = MonedaDelPlan(Moneda("BRL", 2, "R$"), true, null, 40_000)
    private val pyg = MonedaDelPlan(Moneda("PYG", 0, "₲"), true, null, 1_000_000)

    private fun gasto(id: String, monto: Long, moneda: String, cuando: Long, pago: String? = "EFECTIVO", eliminado: Boolean = false) =
        Gasto(id, monto, moneda, "otro", cuando, "2027-02-16", null, null, pago, null, null, eliminado, "a", false)

    private fun fijo(monto: Long, moneda: String, pagadoEn: Long?, pago: String? = "EFECTIVO", cantidad: Long = 2) =
        GastoFijo("f", "Hotel", moneda, monto, cantidad, pago, pagadoEn)

    private fun cambio(id: String, cuando: Long, sale: Long, entra: Long) =
        MovimientoDeEfectivo(id, TipoDeMovimiento.CAMBIO, cuando, null, "PYG", sale, "BRL", entra, null, null)

    private fun ajuste(id: String, cuando: Long, moneda: String, saldo: Long) =
        MovimientoDeEfectivo(id, TipoDeMovimiento.AJUSTE, cuando, null, null, null, null, null, moneda, saldo)

    private fun retiro(id: String, cuando: Long, moneda: String, monto: Long) =
        MovimientoDeEfectivo(id, TipoDeMovimiento.RETIRO, cuando, null, null, null, moneda, monto, null, null)

    private fun saldos(g: List<Gasto> = emptyList(), f: List<GastoFijo> = emptyList(), m: List<MovimientoDeEfectivo> = emptyList()) =
        Efectivo.saldos(viaje, listOf(brl, pyg), g, f, m).associateBy { it.moneda }

    @Test
    fun sinMovimientosElSaldoEsElEfectivoInicialDesdeElInicioDelViaje() {
        val s = saldos()
        assertEquals(listOf(BaseDelEfectivo.EFECTIVO_INICIAL, 40_000L, inicio), listOf(s["BRL"]!!.base, s["BRL"]!!.saldoMinor, s["BRL"]!!.baseEn))
        assertEquals(1_000_000L, s["PYG"]!!.saldoMinor)
    }

    @Test
    fun descuentaGastosYFijosEnEfectivoSoloDespuesDeLaBaseYNadaMasQueEfectivo() {
        val s = saldos(
            g = listOf(
                gasto("a", 7_000, "BRL", inicio + hora),
                // antes de la base: ese dinero ya no estaba en el efectivo inicial
                gasto("b", 9_999, "BRL", inicio - hora),
                gasto("c", 500, "BRL", inicio + hora, pago = "CREDITO"),
                gasto("d", 700, "BRL", inicio + hora, eliminado = true),
                gasto("e", 20_000, "PYG", inicio + hora),
            ),
            f = listOf(fijo(1_000, "BRL", inicio + 2 * hora), fijo(1_000, "BRL", null), fijo(1_000, "BRL", inicio + hora, pago = "CREDITO")),
        )
        assertEquals(listOf(40_000L - 7_000 - 2_000, 9_000L), listOf(s["BRL"]!!.saldoMinor, s["BRL"]!!.gastadoMinor))
        assertEquals(980_000L, s["PYG"]!!.saldoMinor)
    }

    @Test
    fun cambiosYRetirosSumanYRestanYUnAjusteEsLaNuevaBase() {
        val m = listOf(cambio("c1", inicio + hora, 322_000, 23_000), retiro("r1", inicio + 2 * hora, "BRL", 10_000))
        val s = saldos(g = listOf(gasto("a", 7_000, "BRL", inicio + 3 * hora)), m = m)
        assertEquals(40_000L + 23_000 + 10_000 - 7_000, s["BRL"]!!.saldoMinor)
        assertEquals(1_000_000L - 322_000, s["PYG"]!!.saldoMinor)
        assertEquals(listOf(33_000L, 0L), listOf(s["BRL"]!!.recibidoMinor, s["BRL"]!!.entregadoMinor))
        // «ahora tengo R$ 560»: lo anterior no cuenta y lo posterior sí
        val tras = saldos(g = listOf(gasto("a", 7_000, "BRL", inicio + 3 * hora), gasto("z", 1_000, "BRL", inicio + 5 * hora)), m = m + ajuste("j1", inicio + 4 * hora, "BRL", 56_000))
        assertEquals(listOf(BaseDelEfectivo.AJUSTE_A_MANO, 55_000L, inicio + 4 * hora), listOf(tras["BRL"]!!.base, tras["BRL"]!!.saldoMinor, tras["BRL"]!!.baseEn))
        // el de guaraníes no tiene ajuste: sigue con su base inicial
        assertEquals(BaseDelEfectivo.EFECTIVO_INICIAL, tras["PYG"]!!.base)
    }

    @Test
    fun conVariosAjustesManda_elMasReciente_ySinBaseSeCuentaTodo() {
        val s = saldos(m = listOf(ajuste("j1", inicio + hora, "BRL", 10_000), ajuste("j2", inicio + 3 * hora, "BRL", 20_000), ajuste("j0", inicio + 2 * hora, "BRL", 99)))
        assertEquals(20_000L, s["BRL"]!!.saldoMinor)
        val sinBase = Efectivo.saldos(viaje, listOf(MonedaDelPlan(Moneda("USD", 2, "US$"), true, null, null)), listOf(gasto("a", 500, "USD", 5)), emptyList(), listOf(retiro("r", 7, "USD", 2_000)))
        assertEquals(listOf(BaseDelEfectivo.NINGUNA, 1_500L, null), listOf(sinBase[0].base, sinBase[0].saldoMinor, sinBase[0].baseEn))
    }

    @Test
    fun sinFechaDeInicioLaBaseEsElMomentoEnQueSeGuardoElEfectivoInicial() {
        val sinFecha = viaje.copy(fechaInicio = null)
        val m = brl.copy(efectivoInicialEn = 5_000)
        val s = Efectivo.saldos(sinFecha, listOf(m), listOf(gasto("a", 1_000, "BRL", 4_000), gasto("b", 2_000, "BRL", 6_000)), emptyList(), emptyList())
        assertEquals(listOf(5_000L, 38_000L), listOf(s[0].baseEn, s[0].saldoMinor))
        // y una moneda deshabilitada no tiene tarjeta
        assertEquals(emptyList<SaldoDeEfectivo>(), Efectivo.saldos(viaje, listOf(brl.copy(habilitada = false)), emptyList(), emptyList(), emptyList()))
    }

    @Test
    fun unAjusteGanaAunqueSeaMasViejoQueElEfectivoInicialYUnEmpateSeDesempataPorId() {
        // anterior al inicio del viaje: la regla dice «el último ajuste», no «el más nuevo que la base inicial»
        val viejo = Efectivo.saldos(viaje, listOf(brl), emptyList(), emptyList(), listOf(ajuste("j", inicio - hora, "BRL", 5_000)))
        assertEquals(listOf(BaseDelEfectivo.AJUSTE_A_MANO, 5_000L), listOf(viejo[0].base, viejo[0].saldoMinor))
        // dos ajustes en el mismo instante: siempre el de id mayor, venga como venga la lista
        val a = ajuste("a", inicio + hora, "BRL", 1_000)
        val b = ajuste("b", inicio + hora, "BRL", 2_000)
        assertEquals(2_000L, Efectivo.saldos(viaje, listOf(brl), emptyList(), emptyList(), listOf(a, b))[0].saldoMinor)
        assertEquals(2_000L, Efectivo.saldos(viaje, listOf(brl), emptyList(), emptyList(), listOf(b, a))[0].saldoMinor)
    }

    @Test
    fun loDelMismoInstanteQueLaBaseYaEstaEnLaBaseYUnAjusteFuturoDejaFueraTodoLoPosterior() {
        val en = inicio + hora
        val s = Efectivo.saldos(viaje, listOf(brl), listOf(gasto("a", 700, "BRL", en), gasto("b", 300, "BRL", en + 1)), emptyList(), listOf(ajuste("j", en, "BRL", 10_000)))
        assertEquals(9_700L, s[0].saldoMinor)
        // un ajuste «en el futuro» pasa a ser la base: lo que ya pasó antes no descuenta
        val futuro = Efectivo.saldos(viaje, listOf(brl), listOf(gasto("a", 700, "BRL", en)), emptyList(), listOf(ajuste("j", en + 10 * hora, "BRL", 10_000)))
        assertEquals(10_000L, futuro[0].saldoMinor)
    }

    @Test
    fun unAjusteSinSaldoOdeUnaMonedaQueNoEstaNoEsBase() {
        val sinSaldo = MovimientoDeEfectivo("j", TipoDeMovimiento.AJUSTE, inicio + hora, null, null, null, null, null, "BRL", null)
        assertEquals(BaseDelEfectivo.EFECTIVO_INICIAL, Efectivo.saldos(viaje, listOf(brl), emptyList(), emptyList(), listOf(sinSaldo))[0].base)
        val deOtra = ajuste("j2", inicio + hora, "USD", 9_999)
        assertEquals(BaseDelEfectivo.EFECTIVO_INICIAL, Efectivo.saldos(viaje, listOf(brl), emptyList(), emptyList(), listOf(deOtra))[0].base)
    }

    @Test
    fun sinFechaDeInicioNiMomentoDelEfectivoInicialNoHayBaseYElSaldoPuedeSerNegativo() {
        val m = Efectivo.saldos(viaje.copy(fechaInicio = null), listOf(brl.copy(efectivoInicialEn = null)), listOf(gasto("a", 700, "BRL", 5)), emptyList(), emptyList())
        assertEquals(listOf(BaseDelEfectivo.NINGUNA, -700L), listOf(m[0].base, m[0].saldoMinor))
    }
}
