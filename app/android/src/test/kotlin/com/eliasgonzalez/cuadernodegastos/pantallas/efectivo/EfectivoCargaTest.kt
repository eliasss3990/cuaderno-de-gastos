package com.eliasgonzalez.cuadernodegastos.pantallas.efectivo

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TipoDeMovimiento
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class EfectivoCargaTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private var n = 0
    private var bien = true
    private var ids = 0
    private val mandadas = mutableListOf<CambioDePlan>()

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        Ingesta(almacen) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("currency.enable", "trip_currency", "PYG", """{"habilitada":1,"decimales":0,"simbolo":"₲"}""")
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = EfectivoViewModel({ LectorDelViaje(almacen) }, { ahora }, { c ->
        if (bien) {
            mandadas += c
            c.forEach { x -> op(x.tipo, x.entidad, x.entidadId, x.payload.toString()) }
        }
        bien
    }, { "018f3a6e-5000-7000-8000-00000000000${++ids}" }, hilo)

    @Test
    fun ajustarArrancaConLaMonedaDeLaTarjetaYGuardaElSaldoQueSeEscribio() {
        val v = vm()
        v.alAbrir(TipoDeHoja.AJUSTAR, "PYG")
        assertEquals("PYG", v.hoja.value!!.monedaA)
        v.alGuardar()
        assertEquals(R.string.efectivo_falta_monto, v.hoja.value!!.error)
        v.alCambiarMonto(0, "1215000")
        assertEquals("1.215.000", v.hoja.value!!.montoA)
        v.alCambiarNota("contado")
        bien = false
        v.alGuardar()
        assertEquals(R.string.efectivo_no_se_guardo, v.hoja.value!!.error)
        bien = true
        v.alGuardar()
        assertEquals(null, v.hoja.value)
        val m = LectorDelViaje(almacen).movimientosDeEfectivo().single()
        assertEquals(listOf(TipoDeMovimiento.AJUSTE, "PYG", 1_215_000L, "contado", ahora), listOf(m.tipo, m.monedaAjuste, m.saldoAjusteMinor, m.nota, m.cuando))
    }

    @Test
    fun ajustarEnCeroSePuedeYUnRetiroEnCeroNo() {
        val v = vm()
        v.alAbrir(TipoDeHoja.AJUSTAR, "BRL")
        v.alCambiarMonto(0, "0")
        v.alGuardar()
        assertEquals(null, v.hoja.value)
        assertEquals(0L, LectorDelViaje(almacen).movimientosDeEfectivo().single().saldoAjusteMinor)
        v.alAbrir(TipoDeHoja.RETIRO, "BRL")
        v.alCambiarMonto(0, "0")
        v.alGuardar()
        assertEquals(R.string.efectivo_falta_monto, v.hoja.value!!.error)
    }

    @Test
    fun unCambioNuncaTieneLasDosMonedasIgualesYGuardaLosDosMontos() {
        val v = vm()
        v.alAbrir(TipoDeHoja.CAMBIO, "PYG")
        assertEquals("PYG" to "BRL", v.hoja.value!!.let { it.monedaA to it.monedaB })
        // elegir arriba la que está abajo las intercambia en vez de dejar dos iguales
        v.alElegirMoneda(0, "BRL")
        assertEquals("BRL" to "PYG", v.hoja.value!!.let { it.monedaA to it.monedaB })
        v.alElegirMoneda(0, "PYG")
        v.alCambiarMonto(0, "322000")
        v.alCambiarMonto(1, "230,50")
        assertEquals("230,50", v.hoja.value!!.montoB)
        v.alGuardar()
        val m = LectorDelViaje(almacen).movimientosDeEfectivo().single()
        assertEquals(listOf(TipoDeMovimiento.CAMBIO, "PYG", 322_000L, "BRL", 23_050L), listOf(m.tipo, m.monedaSale, m.montoSaleMinor, m.monedaEntra, m.montoEntraMinor))
    }

    @Test
    fun reintentarTrasUnFalloNoCargaDosVecesYSalirConAlgoEscritoPregunta() {
        val v = vm()
        v.alAbrir(TipoDeHoja.RETIRO, "BRL")
        v.alCerrar()
        // sin nada escrito se cierra de una
        assertEquals(null, v.hoja.value)
        v.alAbrir(TipoDeHoja.RETIRO, "BRL")
        v.alCambiarMonto(0, "100")
        v.alCerrar()
        assertEquals(true, v.hoja.value!!.preguntar)
        v.alSeguirEditando()
        bien = false
        v.alGuardar()
        bien = true
        v.alGuardar()
        v.alGuardar()
        assertEquals(1, LectorDelViaje(almacen).movimientosDeEfectivo().size)
        // un segundo toque al abrir no pisa la hoja
        v.alAbrir(TipoDeHoja.AJUSTAR, "BRL")
        v.alAbrir(TipoDeHoja.CAMBIO, "BRL")
        assertEquals(TipoDeHoja.AJUSTAR, v.hoja.value!!.tipo)
    }

    @Test
    fun laHojaMuestraSusCamposYElBotonGuarda() {
        var guardo = 0
        val h = HojaDeMovimiento(TipoDeHoja.CAMBIO, listOf(OpcionDeMoneda("PYG", "₲ Guaraní"), OpcionDeMoneda("BRL", "R$ Real")), "PYG", "322.000", "BRL", "230,00")
        compose.setContent { TemaCuaderno { HojaDeEfectivo(h, AccionesDeEfectivo(alGuardar = { guardo++ })) } }
        compose.onNodeWithText("Entregué").assertExists()
        compose.onNodeWithText("Recibí").assertExists()
        compose.onNodeWithText("Guardar cambio").performClick()
        assertEquals(1, guardo)
    }
}
