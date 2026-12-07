package com.eliasgonzalez.cuadernodegastos.pantallas.efectivo

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.OpcionDeMoneda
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
        val h = HojaDeMovimiento(TipoDeHoja.CAMBIO, listOf(OpcionDeMoneda("PYG", "₲ Guaraní"), OpcionDeMoneda("BRL", "R$ Real")), "PYG", "322.000", "BRL", "230,00", dia = "2027-02-18", hoy = "2027-02-18")
        compose.setContent { TemaCuaderno { HojaDeEfectivo(h, AccionesDeEfectivo(alGuardar = { guardo++ })) } }
        compose.onNodeWithText("Entregué").assertExists()
        compose.onNodeWithText("Recibí").assertExists()
        compose.onNodeWithText("Guardar cambio").performClick()
        assertEquals(1, guardo)
    }

    private fun cargarCambio(): String {
        val v = vm()
        v.alAbrir(TipoDeHoja.CAMBIO, "PYG")
        v.alCambiarMonto(0, "322000")
        v.alCambiarMonto(1, "230,00")
        v.alCambiarNota("Casa de cambio")
        v.alGuardar()
        return LectorDelViaje(almacen).movimientosDeEfectivo().single().id
    }

    @Test
    fun tocarUnMovimientoLoAbreConSusDatosYSinCambiosNoMandaNadaNiPregunta() {
        val id = cargarCambio()
        mandadas.clear()
        val v = vm()
        v.alAbrirMovimiento(id)
        val h = v.hoja.value!!
        assertEquals(listOf(TipoDeHoja.CAMBIO, "PYG", "322.000", "BRL", "230,00", "Casa de cambio", id), listOf(h.tipo, h.monedaA, h.montoA, h.monedaB, h.montoB, h.nota, h.editando))
        assertEquals(false, h.hayCambios)
        v.alGuardar()
        assertEquals(null, v.hoja.value)
        assertEquals(emptyList<CambioDePlan>(), mandadas)
        v.alAbrirMovimiento(id)
        v.alCerrar()
        assertEquals(null, v.hoja.value)
    }

    @Test
    fun corregirManda_unSoloUpdate_conLoQueCambioYElMovimientoQuedaIgualDeAntiguo() {
        val id = cargarCambio()
        val cuandoAntes = LectorDelViaje(almacen).movimientosDeEfectivo().single().cuando
        mandadas.clear()
        val v = vm()
        v.alAbrirMovimiento(id)
        v.alCambiarMonto(1, "240,50")
        assertEquals(true, v.hoja.value!!.hayCambios)
        v.alCerrar()
        assertEquals(true, v.hoja.value!!.preguntar)
        v.alSeguirEditando()
        bien = false
        v.alGuardar()
        assertEquals(R.string.efectivo_no_se_guardo, v.hoja.value!!.error)
        bien = true
        v.alGuardar()
        assertEquals(null, v.hoja.value)
        assertEquals(listOf("cashmove.update"), mandadas.map { it.tipo })
        assertEquals(setOf("moneda_entra", "monto_entra_minor"), mandadas.single().payload.keys)
        val m = LectorDelViaje(almacen).movimientosDeEfectivo().single()
        assertEquals(listOf(24_050L, cuandoAntes), listOf(m.montoEntraMinor, m.cuando))
    }

    @Test
    fun borrarEsDefinitivoYUnMovimientoQueYaNoEstaNoAbreLaHoja() {
        val id = cargarCambio()
        val v = vm()
        v.alAbrirMovimiento(id)
        bien = false
        v.alBorrar()
        assertEquals(R.string.efectivo_no_se_guardo, v.hoja.value!!.error)
        bien = true
        v.alBorrar()
        assertEquals(null, v.hoja.value)
        assertEquals(0, LectorDelViaje(almacen).movimientosDeEfectivo().size)
        v.alAbrirMovimiento(id)
        assertEquals(null, v.hoja.value)
    }

    @Test
    fun unaMonedaDeshabilitadaDespuesSigueSiendoLaDelMovimientoAlCorregirlo() {
        val id = cargarCambio()
        op("currency.disable", "trip_currency", "BRL", """{"habilitada":0}""")
        val v = vm()
        v.alAbrirMovimiento(id)
        val h = v.hoja.value!!
        assertEquals(listOf("PYG", "BRL"), listOf(h.monedaA, h.monedaB))
        assertEquals(true, h.monedas.any { it.codigo == "BRL" })
    }

    @Test
    fun laHojaDeCorreccionOfreceBorrarYGuardarCambios() {
        var borro = 0
        val h = HojaDeMovimiento(TipoDeHoja.RETIRO, listOf(OpcionDeMoneda("BRL", "R$ Real")), "BRL", "100,00", editando = "x", inicial = listOf("BRL", "100,00", "", "", "", "2027-02-18"), dia = "2027-02-18", hoy = "2027-02-18", resumen = "Retiro del cajero · Recibí R$ 100,00")
        compose.setContent { TemaCuaderno { HojaDeEfectivo(h, AccionesDeEfectivo(alBorrar = { borro++ })) } }
        compose.onNodeWithText("Guardar cambios").assertExists()
        // corrigiendo también se puede cambiar el día
        compose.onNodeWithText("18 de febrero (hoy)", substring = true).assertExists()
        compose.onNodeWithText("Borrar movimiento").performClick()
        compose.onNodeWithText("¿Borrar este movimiento?").assertExists()
        // dice cuál es y que vale para toda la familia, como las demás confirmaciones de borrar
        compose.onNodeWithText("Retiro del cajero · Recibí R$ 100,00", substring = true).assertExists()
        compose.onNodeWithText("para toda la familia", substring = true).assertExists()
        compose.onNodeWithText("Conservar").assertExists()
        compose.onNodeWithText("Borrar").performClick()
        assertEquals(1, borro)
    }

    @Test
    fun conUnaSolaMonedaEnElPlanSePuedeCorregirUnAjuste() {
        op("currency.disable", "trip_currency", "PYG", """{"habilitada":0}""")
        val v = vm()
        v.alAbrir(TipoDeHoja.AJUSTAR, "BRL")
        v.alCambiarMonto(0, "300")
        v.alGuardar()
        val id = LectorDelViaje(almacen).movimientosDeEfectivo().single().id
        v.alAbrirMovimiento(id)
        val h = v.hoja.value!!
        assertEquals(listOf("BRL", "300,00", id), listOf(h.monedaA, h.montoA, h.editando))
        v.alCambiarMonto(0, "350")
        v.alGuardar()
        assertEquals(35_000L, LectorDelViaje(almacen).movimientosDeEfectivo().single().saldoAjusteMinor)
    }

    @Test
    fun siOtroCelularBorroElMovimientoConLaHojaAbiertaCorregirAvisaYNoSePierdeEnSilencio() {
        val id = cargarCambio()
        val v = vm()
        v.alAbrirMovimiento(id)
        v.alCambiarMonto(1, "999")
        op("cashmove.delete", "cash_movement", id, "{}")
        mandadas.clear()
        v.alGuardar()
        assertEquals(R.string.efectivo_ya_no_esta, v.hoja.value!!.error)
        assertEquals(emptyList<CambioDePlan>(), mandadas)
    }

    private fun cuandoGuardado() = LectorDelViaje(almacen).movimientosDeEfectivo().single().cuando

    @Test
    fun unMovimientoNuevoPuedeAnotarseEnUnDiaAnteriorConLaHoraDeAhora() {
        val v = vm()
        v.alAbrir(TipoDeHoja.RETIRO, "BRL")
        assertEquals(v.hoja.value!!.hoy, v.hoja.value!!.dia)
        v.alCambiarMonto(0, "100")
        v.alElegirDia(java.time.LocalDate.parse(v.hoja.value!!.hoy).minusDays(2).toString())
        v.alGuardar()
        val zona = java.time.ZoneId.of("America/Asuncion")
        val guardado = java.time.Instant.ofEpochMilli(cuandoGuardado()).atZone(zona)
        assertEquals(java.time.Instant.ofEpochMilli(ahora).atZone(zona).toLocalDate().minusDays(2), guardado.toLocalDate())
        assertEquals(java.time.Instant.ofEpochMilli(ahora).atZone(zona).toLocalTime(), guardado.toLocalTime())
    }

    @Test
    fun corregirElMontoNoMuevePorSiSoloLaHoraDelAlta_YCorregirElDiaSiLoMueve() {
        val v = vm()
        v.alAbrir(TipoDeHoja.RETIRO, "BRL")
        v.alCambiarMonto(0, "100")
        v.alGuardar()
        val alta = cuandoGuardado()
        mandadas.clear()
        v.alAbrirMovimiento("018f3a6e-5000-7000-8000-000000000001")
        v.alCambiarMonto(0, "120")
        v.alGuardar()
        assertEquals(false, mandadas.single().payload.containsKey("cuando"))
        assertEquals(alta, cuandoGuardado())

        mandadas.clear()
        v.alAbrirMovimiento("018f3a6e-5000-7000-8000-000000000001")
        v.alElegirDia(java.time.LocalDate.parse(v.hoja.value!!.hoy).minusDays(1).toString())
        v.alGuardar()
        assertEquals(true, mandadas.single().payload.containsKey("cuando"))
        assertEquals(alta - 86_400_000, cuandoGuardado())
    }

    @Test
    fun cambiarSoloElDiaCuentaComoUnCambioYNoPermiteCerrarSinPreguntar() {
        val v = vm()
        v.alAbrir(TipoDeHoja.RETIRO, "BRL")
        v.alCambiarMonto(0, "100")
        v.alGuardar()
        v.alAbrirMovimiento("018f3a6e-5000-7000-8000-000000000001")
        assertEquals(false, v.hoja.value!!.hayCambios)
        v.alElegirDia(java.time.LocalDate.parse(v.hoja.value!!.hoy).minusDays(1).toString())
        assertEquals(true, v.hoja.value!!.hayCambios)
    }
}
