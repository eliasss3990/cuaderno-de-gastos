package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.OpcionDeMoneda
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoFijo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MonedaDelPlan
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
class FijosTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private val guardados = mutableListOf<List<CambioDePlan>>()
    private var bien = true

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        Ingesta(almacen) { ahora }.procesar(
            Operacion("018f3a6e-9000-7000-8000-000000000001", "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", Reloj.formatear(Hlc(ahora - 10, 0, "018f3a6e-0000-7000-8000-000000000001")),
                Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-28","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"},{"codigo":"PYG","decimales":0,"simbolo":"₲"}]}""").jsonObject, 1),
        )
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = FijoViewModel({ LectorDelViaje(almacen) }, { ahora }, { guardados += it; bien }, { "nuevo" }, hilo = hilo)

    @Test
    fun calculaElTotalSugiereLosDiasYGuarda() {
        val v = vm()
        v.alGuardar()
        assertEquals(setOf("nombre", "monto"), v.estado.value.errores.keys)
        v.alCambiarNombre("Hotel")
        v.alElegirMoneda("BRL")
        v.alCambiarMonto("280,")
        v.alUsarLosDias()
        assertEquals(Triple("14", "días", "R$ 3.920,00"), v.estado.value.let { Triple(it.cantidad, it.unidad, it.total) })
        bien = false
        v.alGuardar()
        assertEquals(R.string.fijo_no_se_guardo, v.estado.value.mensaje)
        bien = true
        v.alGuardar()
        assertTrue(v.estado.value.listo)
        assertEquals(listOf("nuevo", "nuevo"), guardados.map { it.single().entidadId })
    }

    @Test
    fun editarUnoQueYaNoEstaLoDice() {
        val v = FijoViewModel({ LectorDelViaje(almacen) }, { ahora }, { true }, { "x" }, editar = "no", hilo = hilo)
        assertEquals(true to R.string.fijo_ya_no_esta, v.estado.value.leyendo to v.estado.value.mensaje)
    }

    @Test
    fun pasarAUnaMonedaSinDecimalesNoMultiplicaElMonto() {
        val v = vm()
        v.alElegirMoneda("BRL")
        v.alCambiarMonto("280,50")
        v.alElegirMoneda("PYG")
        assertEquals("280" to true, v.estado.value.monto to v.estado.value.sinCentavos)
    }

    @Test
    fun laCantidadVaciaValeUnoYConNochesSeSugiereUnaMenos() {
        val v = vm()
        v.alElegirMoneda("BRL")
        v.alCambiarMonto("10")
        assertEquals("" to "R$ 10,00", v.estado.value.cantidad to v.estado.value.total)
        v.alCambiarUnidad("noches")
        v.alUsarLosDias()
        assertEquals("13", v.estado.value.cantidad)
    }

    @Test
    fun elAvisoDeLosCentavosSeVeEnPantalla() {
        val e = vm().estado.value.copy(monto = "280", sinCentavos = true)
        compose.setContent { TemaCuaderno { FijoPantalla(e, AccionesDeFijo()) } }
        compose.onNodeWithText("Se quitaron los centavos: esta moneda no los usa.").assertExists()
    }

    private val auto = "018f3a6e-5000-7000-8000-000000000001"
    private var n = 1

    private fun aplicar(c: CambioDePlan) {
        n++
        Ingesta(almacen) { ahora }.procesar(c.operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 100 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))))
    }

    // guarda de verdad: deshacer mira lo que quedó
    private fun lista(momento: () -> Long = { ahora }): FijosViewModel {
        aplicar(CambioDePlan("fixed.create", "fixed_cost", auto, Json.parseToJsonElement("""{"nombre":"Auto","moneda":"BRL","monto_unitario_minor":100,"cantidad":2}""").jsonObject))
        return FijosViewModel({ LectorDelViaje(almacen) }, kotlinx.coroutines.flow.MutableStateFlow(0L), hilo, momento, { c -> guardados += c; if (bien) c.forEach(::aplicar); bien })
    }

    private fun pagadoEn() = LectorDelViaje(almacen).gastosFijos().single().pagadoEn

    @Test
    fun pagarDesdeLaListaYDeshacer() {
        val v = lista()
        v.alPagar(auto)
        assertEquals(ahora, pagadoEn())
        assertEquals(R.string.fijo_marcado_pagado to true, v.estado.value.aviso!!.let { it.texto to it.seDeshace })
        v.alDeshacer()
        assertEquals(null, pagadoEn())
        assertEquals(R.string.fijo_marcado_pendiente to false, v.estado.value.aviso!!.let { it.texto to it.seDeshace })
    }

    @Test
    fun noSeDeshaceElPagoDeOtro() {
        val v = lista()
        // ya lo pagó otro: se dice, sin ofrecer deshacer
        aplicar(CambioDePlan("fixed.update", "fixed_cost", auto, Json.parseToJsonElement("""{"pagado_en":5}""").jsonObject))
        v.alPagar(auto)
        assertTrue(guardados.isEmpty())
        assertEquals(R.string.fijo_ya_estaba_pagado to false, v.estado.value.aviso!!.let { it.texto to it.seDeshace })
        // pagado por este toque y después cambiado por otro: deshacer no lo pisa
        aplicar(CambioDePlan("fixed.update", "fixed_cost", auto, Json.parseToJsonElement("""{"pagado_en":null}""").jsonObject))
        v.alPagar(auto)
        aplicar(CambioDePlan("fixed.update", "fixed_cost", auto, Json.parseToJsonElement("""{"pagado_en":7}""").jsonObject))
        v.alDeshacer()
        assertEquals(7L, pagadoEn())
    }

    @Test
    fun dosFallosSegurosSonDosAvisos() {
        bien = false
        val v = lista()
        v.alPagar(auto)
        val primero = v.estado.value.aviso!!
        v.alPagar(auto)
        assertEquals(R.string.fijo_no_se_pudo_marcar, v.estado.value.aviso!!.texto)
        assertTrue(primero != v.estado.value.aviso)
        v.alVencerElAviso()
        assertEquals(null, v.estado.value.aviso)
    }

    @Test
    fun soloLoPendienteOfrecePagar() {
        var pagado = ""
        compose.setContent { TemaCuaderno { FijosPantalla(lista, {}, {}, {}, alPagar = { pagado = it }) } }
        compose.onNodeWithContentDescription("Marcar Hotel Cataratas como pagado").assertDoesNotExist()
        compose.onNodeWithContentDescription("Marcar Auto como pagado").performClick()
        assertEquals("b", pagado)
    }

    private val lista = ArmadoDeFijos.armar(
        listOf(
            GastoFijo("a", "Hotel Cataratas", "BRL", 28_000, 10, "CREDITO", 1, "noches", "Visa", "Foz", null),
            GastoFijo("b", "Auto", "BRL", 1_000, 14, null, null),
        ),
        listOf(MonedaDelPlan(Moneda("BRL", 2, "R$"), true, null, null)),
    )

    @Test
    fun laListaConSusTotales() {
        assertEquals(TotalDeFijos("Reales", "R$ 2.940,00", "R$ 2.800,00", "R$ 140,00"), lista.totales.single())
        assertEquals("R$ 280,00 × 10 noches" to "Crédito · Visa · Foz", lista.fijos.first().let { it.cuenta to it.detalle })
        var abierto = ""
        compose.setContent { TemaCuaderno { FijosPantalla(lista, {}, {}, { abierto = it }) } }
        compose.onRoot().captureRoboImage("build/capturas/gastos-fijos.png")
        compose.onNodeWithText("Hotel Cataratas").performClick()
        assertEquals("a", abierto)
    }

    @Test
    fun elFormularioPreguntaAntesDeBorrarYDeSalir() {
        var borrados = 0
        var cerrado = 0
        val e = vm().estado.value.copy(editando = true, hayCambios = true, nombre = "Hotel")
        compose.setContent { TemaCuaderno { FijoPantalla(e, AccionesDeFijo(alBorrar = { borrados++ }, alCerrar = { cerrado++ })) } }
        compose.onRoot().captureRoboImage("build/capturas/gasto-fijo.png")
        compose.onNodeWithContentDescription("Cerrar").performClick()
        compose.onNodeWithText("Seguir editando").performClick()
        assertEquals(0 to 0, borrados to cerrado)
        compose.onNodeWithText("Borrar este gasto fijo").performScrollTo().performClick()
        compose.onNodeWithText("Borrar").performClick()
        assertEquals(1, borrados)
    }

    @Test
    fun losComprobantesSoloSeOfrecenAlEditarUnFijoYSeQuitanConConfirmacion() {
        val quitados = mutableListOf<String>()
        val com = com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesEnPantalla(
            listOf(com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobanteEnDetalle("018f3a6e-3000-7000-8000-000000000001", false, "image/jpeg", false)),
            trabajando = false, error = null,
            acciones = com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.AccionesDeComprobantes(alQuitar = { quitados += it }),
        )
        val editando = FijoEstado(leyendo = false, editando = true, nombre = "Hotel", monedas = listOf(OpcionDeMoneda("BRL", "R$ Real")), moneda = "BRL", monto = "100,00", cantidad = "1")
        compose.setContent { TemaCuaderno { FijoPantalla(editando, AccionesDeFijo(), com) } }
        compose.onNodeWithText("Comprobantes").performScrollTo().assertExists()
        compose.onNodeWithText("Quitar foto").performScrollTo().performClick()
        // pide confirmar antes de quitar
        assertTrue(quitados.isEmpty())
        compose.onNodeWithText("¿Quitar Foto 1?").assertExists()
        compose.onAllNodesWithText("Quitar foto").onLast().performClick()
        assertEquals(listOf("018f3a6e-3000-7000-8000-000000000001"), quitados)
    }

    @Test
    fun unFijoNuevoNoMuestraComprobantes() {
        val nuevo = FijoEstado(leyendo = false, editando = false, nombre = "", monedas = listOf(OpcionDeMoneda("BRL", "R$ Real")), moneda = "BRL")
        val com = com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesEnPantalla(emptyList(), false, null, com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.AccionesDeComprobantes())
        compose.setContent { TemaCuaderno { FijoPantalla(nuevo, AccionesDeFijo(), com) } }
        compose.onNodeWithText("Comprobantes").assertDoesNotExist()
    }

    private val hotel = FijoEstado(leyendo = false, editando = true, nombre = "Hotel", monedas = listOf(OpcionDeMoneda("BRL", "R$ Real")), moneda = "BRL", monto = "100,00", cantidad = "1")

    @Test
    fun unFijoQueSeEditaOfreceAgregarLaUbicacionEnElMapa() {
        var cambio = 0
        compose.setContent { TemaCuaderno { FijoPantalla(hotel, AccionesDeFijo(alCambiarUbicacion = { cambio++ })) } }
        compose.onNodeWithText("Agregar ubicación").performScrollTo().performClick()
        assertEquals(1, cambio)
    }

    @Test
    fun conUbicacionSePuedeVerCambiarYQuitarlaConConfirmacion() {
        val vistas = mutableListOf<String>()
        var quitada = 0
        val u = com.eliasgonzalez.cuadernodegastos.pantallas.comun.UbicacionEnPantalla(null, "-25.5,-54.6")
        compose.setContent { TemaCuaderno { FijoPantalla(hotel, AccionesDeFijo(alVerEnElMapa = { vistas += it }, alQuitarUbicacion = { quitada++ }), ubicacion = u) } }
        compose.onNodeWithText("📍 Abrir en Maps").performScrollTo().performClick()
        assertEquals(listOf("-25.5,-54.6"), vistas)
        compose.onNodeWithText("Cambiar").performScrollTo().assertExists()
        compose.onNodeWithText("Quitar").performScrollTo().performClick()
        // pide confirmar antes de quitarla
        assertEquals(0, quitada)
        compose.onAllNodesWithText("Quitar").onLast().performClick()
        assertEquals(1, quitada)
    }

    @Test
    fun unFijoNuevoNoMuestraLaUbicacion() {
        val nuevo = hotel.copy(editando = false, nombre = "")
        compose.setContent { TemaCuaderno { FijoPantalla(nuevo, AccionesDeFijo()) } }
        compose.onNodeWithText("Agregar ubicación").assertDoesNotExist()
    }

    @Test
    fun conElViajeCerradoLaListaSeVePeroNoOfreceNuevoNiPagar() {
        compose.setContent { TemaCuaderno { FijosPantalla(lista, {}, {}, {}, cerrado = true) } }
        compose.onNodeWithText("Viaje cerrado: los gastos fijos se pueden ver, pero ya no cambiar.").assertExists()
        compose.onNodeWithText("Gasto fijo").assertDoesNotExist()
        compose.onNodeWithText("Marcar como pagado").assertDoesNotExist()
        compose.onNodeWithText("Hotel Cataratas", substring = true).assertExists()
    }

    @Test
    fun conElViajeCerradoElFormularioSoloMuestraLosDatosSinGuardarNiBorrar() {
        var quitada = 0
        val u = com.eliasgonzalez.cuadernodegastos.pantallas.comun.UbicacionEnPantalla(null, "-25.5,-54.6")
        compose.setContent { TemaCuaderno { FijoPantalla(hotel.copy(lugar = "Foz", total = "R$ 100,00"), AccionesDeFijo(alQuitarUbicacion = { quitada++ }), ubicacion = u, cerrado = true) } }
        compose.onNodeWithText("Viaje cerrado: los gastos fijos se pueden ver, pero ya no cambiar.").assertExists()
        compose.onNodeWithText("Hotel").assertExists()
        compose.onNodeWithText("Foz").assertExists()
        compose.onNodeWithText("Guardar gasto fijo").assertDoesNotExist()
        compose.onNodeWithText("Borrar este gasto fijo").assertDoesNotExist()
        // la ubicación se puede ver en el mapa, pero no cambiar ni quitar
        compose.onNodeWithText("📍 Abrir en Maps").performScrollTo().assertExists()
        compose.onNodeWithText("Cambiar").assertDoesNotExist()
        compose.onNodeWithText("Quitar").assertDoesNotExist()
        assertEquals(0, quitada)
    }

    @Test
    fun laListaMarcaLosFijosSinEnviarYLosQueElServidorNoAcepto() {
        val marcados = ArmadoDeFijos.armar(
            listOf(
                GastoFijo("a", "Hotel Cataratas", "BRL", 28_000, 10, "CREDITO", 1, "noches", "Visa", "Foz", null, sinConfirmar = true),
                GastoFijo("b", "Auto", "BRL", 1_000, 14, null, null, enCuarentena = true),
                GastoFijo("c", "Seguro", "BRL", 500, 1, null, null),
            ),
            listOf(MonedaDelPlan(Moneda("BRL", 2, "R$"), true, null, null)),
        )
        compose.setContent { TemaCuaderno { FijosPantalla(marcados, {}, {}, {}) } }
        compose.onNodeWithText("Sin enviar").performScrollTo().assertExists()
        compose.onNodeWithText("No aceptado").performScrollTo().assertExists()
    }
}
