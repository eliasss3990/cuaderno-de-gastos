package com.eliasgonzalez.cuadernodegastos.pantallas.buscar

import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.CriteriosDeBusqueda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
class BuscarTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private val cambios = MutableStateFlow(0L)
    private var n = 0

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        Ingesta(almacen) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"},{"codigo":"PYG","decimales":0,"simbolo":"₲"}]}""")
        op("expense.create", "expense", "018f3a6e-2000-7000-8000-000000000001", """{"monto_minor":13750,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":${ahora - 1000},"dia_imputado":"2027-02-18","concepto":"Almuerzo","lugar":"Do Porto","metodo_pago":"PIX"}""")
        op("expense.create", "expense", "018f3a6e-2000-7000-8000-000000000002", """{"monto_minor":20250,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":${ahora - 2000},"dia_imputado":"2027-02-17","concepto":"Cena","lugar":"Do Porto","metodo_pago":"EFECTIVO"}""")
        op("expense.create", "expense", "018f3a6e-2000-7000-8000-000000000003", """{"monto_minor":5000,"moneda":"PYG","categoria_id":"otro","cuando_ocurrio":${ahora - 3000},"dia_imputado":"2027-02-18","lugar":"Shell"}""")
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm(texto: String = "") = BuscarViewModel({ LectorDelViaje(almacen) }, cambios, hilo, texto)

    @Test
    fun sinNadaEscritoPideEscribirYConTextoMuestraLoEncontradoConSuTotal() {
        val v = vm()
        assertEquals(true to emptyList<String>(), v.estado.value.criterios.vacio to v.estado.value.encontrados.map { it.titulo })
        v.alCambiarTexto("porto")
        assertEquals(listOf("Almuerzo", "Cena"), v.estado.value.encontrados.map { it.titulo })
        assertEquals("R$ 340,00", v.estado.value.total)
        v.alTocarPago("PIX")
        assertEquals(listOf("Almuerzo"), v.estado.value.encontrados.map { it.titulo })
        // tocar el mismo pago lo saca; limpiar vuelve a no listar nada
        v.alTocarPago("PIX")
        assertEquals(2, v.estado.value.encontrados.size)
        v.alLimpiar()
        assertEquals(CriteriosDeBusqueda(), v.estado.value.criterios)
        assertEquals(0, v.estado.value.encontrados.size)
    }

    @Test
    fun elTotalEsPorMonedaYElDiaYLaMonedaFiltran() {
        val v = vm()
        v.alElegirDia("2027-02-18")
        assertEquals("R$ 137,50 · ₲ 5.000", v.estado.value.total)
        assertEquals("JUEVES 18 FEB", v.estado.value.diaLeido)
        v.alTocarMoneda("PYG")
        assertEquals("₲ 5.000", v.estado.value.total)
        assertEquals(listOf("BRL", "PYG"), v.estado.value.monedas.map { it.id })
        // se leen como en el resto de la app, no por su código
        assertEquals(listOf("R$ Real", "₲ Guaraní"), v.estado.value.monedas.map { it.texto })
    }

    @Test
    fun loEscritoSeVeAlInstanteSinEsperarALaBusqueda() {
        // el campo lee de criterios (no del resultado): sin pasar por el hilo de la búsqueda
        val v = BuscarViewModel({ LectorDelViaje(almacen) }, cambios, kotlinx.coroutines.test.StandardTestDispatcher())
        v.alCambiarTexto("ca")
        v.alCambiarTexto("caf")
        assertEquals("caf", v.criterios.value.texto)
    }

    @Test
    fun unGastoNuevoAparecePorElCambioDelViaje() {
        val v = vm("cafe")
        assertEquals(0, v.estado.value.encontrados.size)
        op("expense.create", "expense", "018f3a6e-2000-7000-8000-000000000004", """{"monto_minor":900,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":$ahora,"dia_imputado":"2027-02-18","concepto":"Café"}""")
        cambios.value++
        assertEquals(listOf("Café"), v.estado.value.encontrados.map { it.titulo })
    }

    @Test
    fun laPantallaMuestraResultadosYTocarUnoLoAbre() {
        val v = vm("porto")
        var abierto = ""
        val estado = v.estado.value
        compose.setContent { TemaCuaderno { BuscarPantalla(estado, AccionesDeBuscar(alAbrirGasto = { abierto = it })) } }
        compose.onRoot().captureRoboImage("build/capturas/buscar.png")
        compose.onNodeWithText("2 gastos").assertExists()
        compose.onNodeWithText("Cena").performClick()
        assertEquals("018f3a6e-2000-7000-8000-000000000002", abierto)
    }

    @Test
    fun alEntrarElCampoTieneElFocoYLosFiltrosEstanCerrados() {
        val estado = vm().estado.value
        compose.setContent { TemaCuaderno { BuscarPantalla(estado, AccionesDeBuscar()) } }
        compose.onNode(hasSetTextAction()).assertIsFocused()
        compose.onNodeWithText("Filtros").assertExists()
        compose.onNodeWithText("Cómo se pagó").assertDoesNotExist()
    }

    @Test
    fun siYaLlegaConTextoNoTomaElFoco() {
        val estado = vm("porto").estado.value
        compose.setContent { TemaCuaderno { BuscarPantalla(estado, AccionesDeBuscar()) } }
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun losFiltrosSeAbrenYSeCierranSolosAlEscribir() {
        val v = vm()
        compose.setContent {
            val e by v.estado.collectAsState()
            val c by v.criterios.collectAsState()
            TemaCuaderno { BuscarPantalla(e, AccionesDeBuscar(alCambiarTexto = v::alCambiarTexto), c) }
        }
        compose.onNodeWithText("Filtros").performClick()
        compose.onNodeWithText("Cómo se pagó").assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("porto")
        compose.onNodeWithText("Cómo se pagó").assertDoesNotExist()
        compose.onNodeWithText("2 gastos").assertIsDisplayed()
    }

    @Test
    fun alVolverNoSeVuelveATomarElFocoYLosFiltrosQuedanComoEstaban() {
        val estado = vm().estado.value
        val restauracion = StateRestorationTester(compose)
        restauracion.setContent { TemaCuaderno { BuscarPantalla(estado, AccionesDeBuscar()) } }
        compose.onNodeWithText("Filtros").performClick()
        restauracion.emulateSavedInstanceStateRestore()
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
        compose.onNodeWithText("Cómo se pagó").assertExists()
    }

    @Test
    fun laLupaDelTecladoSueltaElCampo() {
        val estado = vm().estado.value
        compose.setContent { TemaCuaderno { BuscarPantalla(estado, AccionesDeBuscar()) } }
        compose.onNode(hasSetTextAction()).assertIsFocused().performImeAction()
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
    }
}
