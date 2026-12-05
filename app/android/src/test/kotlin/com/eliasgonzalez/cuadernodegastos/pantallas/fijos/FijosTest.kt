package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import androidx.compose.ui.test.junit4.createComposeRule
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
}
