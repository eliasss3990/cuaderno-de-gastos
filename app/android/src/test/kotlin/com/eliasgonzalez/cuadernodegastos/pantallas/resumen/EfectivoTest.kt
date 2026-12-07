package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onRoot
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.BaseDelEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MovimientoDeEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.SaldoDeEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TipoDeMovimiento
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class EfectivoTest {
    @get:Rule
    val compose = createComposeRule()

    private val zona = ZoneId.of("America/Asuncion")
    // 2027-02-18 14:32 en Asunción
    private val ahora = 1_802_971_920_000L
    private val monedas = mapOf("PYG" to Moneda("PYG", 0, "₲"), "BRL" to Moneda("BRL", 2, "R$"))

    @Test
    fun elMomentoSeLeeConHoyAyerODiaYHora() {
        assertEquals("hoy 14:32", ArmadoDeEfectivo.cuando(ahora, ahora, zona))
        assertEquals("ayer 14:32", ArmadoDeEfectivo.cuando(ahora - 24 * 3_600_000, ahora, zona))
        assertEquals("lun 15 · 14:32", ArmadoDeEfectivo.cuando(ahora - 3 * 24 * 3_600_000, ahora, zona))
    }

    @Test
    fun laTarjetaDiceDeDondeSaleElSaldo() {
        val ajustado = ArmadoDeEfectivo.tarjeta(SaldoDeEfectivo("PYG", 1_200_000, BaseDelEfectivo.AJUSTE_A_MANO, 1_215_000, ahora - 3_600_000, 0, 0, 15_000), monedas, ahora, zona)
        assertEquals(listOf("Efectivo en guaraníes", "₲ 1.200.000", false), listOf(ajustado.titulo, ajustado.saldo, ajustado.negativo))
        assertEquals("Ajustado a mano hoy 13:32 en ₲ 1.215.000 · desde entonces gastaste ₲ 15.000", ajustado.detalle)
        val inicial = ArmadoDeEfectivo.tarjeta(SaldoDeEfectivo("BRL", 56_000, BaseDelEfectivo.EFECTIVO_INICIAL, 40_000, ahora, 23_000, 0, 7_000), monedas, ahora, zona)
        assertEquals("Efectivo inicial R$ 400,00 · recibiste R$ 230,00 (cambios y retiros) · gastos en efectivo R$ 70,00", inicial.detalle)
        val sin = ArmadoDeEfectivo.tarjeta(SaldoDeEfectivo("PYG", -3_000, BaseDelEfectivo.NINGUNA, 0, null, 0, 0, 3_000), monedas, ahora, zona)
        assertEquals(true, sin.negativo)
    }

    @Test
    fun cadaMovimientoSeLeeSegunSuTipo() {
        val c = MovimientoDeEfectivo("c", TipoDeMovimiento.CAMBIO, ahora, "Casa de cambio", "PYG", 322_000, "BRL", 23_000, null, null)
        val r = MovimientoDeEfectivo("r", TipoDeMovimiento.RETIRO, ahora, null, null, null, "BRL", 10_000, null, null)
        val j = MovimientoDeEfectivo("j", TipoDeMovimiento.AJUSTE, ahora, null, null, null, null, null, "PYG", 1_215_000)
        assertEquals(listOf("Cambio", "Entregué ₲ 322.000 · recibí R$ 230,00 · Casa de cambio"), ArmadoDeEfectivo.fila(c, monedas, ahora, zona).let { listOf(it.titulo, it.detalle) })
        assertEquals("Recibí R$ 100,00", ArmadoDeEfectivo.fila(r, monedas, ahora, zona).detalle)
        assertEquals("Ahora tengo ₲ 1.215.000", ArmadoDeEfectivo.fila(j, monedas, ahora, zona).detalle)
    }

    @Test
    fun laPestanaMuestraLasTarjetasYLosMovimientos() {
        val e = ResumenEstado(
            cargando = false,
            efectivo = EfectivoEnPantalla(
                listOf(TarjetaDeEfectivo("PYG", "Efectivo en guaraníes", "₲ 1.200.000", false, "Efectivo inicial ₲ 1.215.000")),
                listOf(FilaDeMovimiento("j", "✏️", "Ajuste manual", "Ahora tengo ₲ 1.215.000", "ayer 21:00")),
            ),
        )
        compose.setContent { TemaCuaderno { ResumenPantalla(e, null, AccionesDeResumen(), pestana = 2) } }
        compose.onRoot().captureRoboImage("build/capturas/resumen-efectivo.png")
        compose.onNodeWithText("Efectivo en guaraníes").assertExists()
        compose.onNodeWithText("Ajuste manual").assertExists()
    }

    @Test
    fun sinMovimientosLoExplicaYSinMonedasTambien() {
        compose.setContent { TemaCuaderno { ResumenPantalla(ResumenEstado(cargando = false, efectivo = EfectivoEnPantalla(listOf(TarjetaDeEfectivo("PYG", "Efectivo en guaraníes", "₲ 0", false, "x")))), null, AccionesDeResumen(), pestana = 2) } }
        compose.onNodeWithText("Todavía no hay movimientos de efectivo", substring = true).assertExists()
    }

    @Test
    fun unSaldoNegativoSeAvisaConTextoYNoSoloConElRojo() {
        val e = ResumenEstado(cargando = false, efectivo = EfectivoEnPantalla(listOf(TarjetaDeEfectivo("PYG", "Efectivo en guaraníes", "-₲\u00a018.505", true, "x"))))
        compose.setContent { TemaCuaderno { ResumenPantalla(e, null, AccionesDeResumen(), pestana = 2) } }
        compose.onNodeWithText("El saldo da negativo", substring = true).assertExists()
    }

    @Test
    fun unSaldoFueraDeRangoNoRompeElResumenYQuedaSinFormato() {
        val fuera = Long.MAX_VALUE / 2
        val t = ArmadoDeEfectivo.tarjeta(SaldoDeEfectivo("PYG", fuera, BaseDelEfectivo.AJUSTE_A_MANO, fuera, ahora, 0, 0, 0), monedas, ahora, zona)
        assertEquals("PYG $fuera", t.saldo.replace('\u00a0', ' '))
    }

    @Test
    fun conElViajeCerradoNoSeOfrecenLosBotonesDeCargarYLosAjustarSeAnuncianConSuMoneda() {
        val e = ResumenEstado(cargando = false, efectivo = EfectivoEnPantalla(listOf(TarjetaDeEfectivo("PYG", "Efectivo en guaraníes", "₲\u00a010", false, "x"))))
        var cerrado by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { TemaCuaderno { ResumenPantalla(e, null, AccionesDeResumen(), pestana = 2, viajeCerrado = cerrado) } }
        compose.onNodeWithText("Cambié plata").assertExists()
        compose.onNodeWithContentDescription("Ajustar: Efectivo en guaraníes").assertExists()
        cerrado = true
        compose.onNodeWithText("Cambié plata").assertDoesNotExist()
        compose.onNodeWithText("Saqué del cajero").assertDoesNotExist()
        compose.onNodeWithText("Ajustar").assertDoesNotExist()
    }
}
