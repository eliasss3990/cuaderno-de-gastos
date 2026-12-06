package com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.PlanEditable
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MonedaDelPlan
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.viajes.AltaDeViaje
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
class EditarPlanTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val guardados = mutableListOf<Pair<PlanEditable, PlanEditable>>()
    private var bien = true
    private val cierres = mutableListOf<Boolean>()
    private var gastos = emptyList<Gasto>()
    private var delViaje = Viaje("v1", "Brasil", "America/Asuncion", "2027-02-15", "2027-02-28", null, null)

    private val edicion = object : EdicionDePlan {
        override fun leer() = PlanLeido(
            delViaje,
            listOf(MonedaDelPlan(Moneda("BRL", 2, "R$"), true, 560_000, null)),
            gastos, ahoraMs = 1_802_971_920_000,
        )

        override fun guardar(viaje: String, antes: PlanEditable, despues: PlanEditable, cierra: Boolean): Boolean {
            cierres += cierra
            guardados += antes to despues
            return bien
        }
    }

    @Before
    fun antes() = Dispatchers.setMain(hilo)

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = NuevoViajeViewModel({ _, _ -> AltaDeViaje.Lista("x") }, "Pixel", "UTC", hilo, { 1_802_971_920_000 }, edicion)

    @Test
    fun arrancaConElPlanYSoloHayCambiosSiSeTocaAlgo() {
        val v = vm()
        val e = v.estado.value
        assertEquals(Triple("Brasil", "America/Asuncion", "5.600,00"), Triple(e.nombre, e.zona, e.topes["BRL"]))
        assertEquals(listOf("BRL" to true, "PYG" to false), e.monedas.map { it.moneda.codigo to it.elegida })
        assertEquals(false, e.cargoAlgo)
        v.alCambiarNombre("Brasil 2")
        assertTrue(v.estado.value.cargoAlgo)
        v.alCambiarNombre("Brasil")
        assertEquals(false, v.estado.value.cargoAlgo)
    }

    @Test
    fun guardaSinPedirApodoYSiFallaLoDice() {
        val v = vm()
        v.alCambiarTope("BRL", "")
        bien = false
        v.alGuardar()
        assertEquals(R.string.plan_no_se_guardo, v.estado.value.mensaje)
        bien = true
        v.alGuardar()
        assertEquals("v1", v.estado.value.entrarA)
        assertEquals(null, guardados.last().second.monedas.single().topeMinor)
        assertEquals(560_000L, guardados.last().first.monedas.single().topeMinor)
    }

    @Test
    fun sinNombreNoGuarda() {
        val v = vm()
        v.alCambiarNombre(" ")
        v.alGuardar()
        assertTrue(guardados.isEmpty())
        assertEquals(R.string.nuevo_falta_nombre, v.estado.value.errores["nombre"])
    }

    private fun gasto(dia: String) = Gasto("g", 60_000, "BRL", "x", 1, dia, null, null, null, null, null, false, null, false)

    @Test
    fun unMontoTerminadoEnComaNoBorraElTope() {
        val v = vm()
        v.alCambiarNombre("B")
        v.alCambiarTope("BRL", "5.600,")
        v.alGuardar()
        assertEquals(560_000L, guardados.single().second.monedas.single().topeMinor)
    }

    @Test
    fun unaMonedaConGastosNoSeSacaYElPromedioLosDescuenta() {
        gastos = listOf(gasto("2027-02-01"))
        val v = vm()
        v.alCambiarMoneda("BRL")
        assertEquals(true, v.estado.value.monedas.first().elegida)
        assertEquals(R.string.plan_moneda_con_gastos, v.estado.value.errores["monedas"])
        // (5.600 − 600 gastados antes de salir) ÷ 14 días
        assertEquals("(5.600,00 − antes de salir 600,00) ÷ 14", v.estado.value.promedios.single().cuenta)
        assertEquals("R$ 357,14", v.estado.value.promedios.single().monto)
    }

    @Test
    fun conElEstadoPuestoAManoSoloCambiarLasFechasPuedeCerrarlo() {
        delViaje = delViaje.copy(fechaInicio = "2027-01-01", fechaFin = "2027-01-10", estadoManual = com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje.EN_CURSO)
        val v = vm()
        v.alCambiarNombre("Otro")
        assertEquals(false, v.estado.value.cierra)
        v.alElegirFin("2027-01-12")
        assertEquals(true, v.estado.value.cierra)
    }

    @Test
    fun cerrarElViajeSeAvisaYSeInforma() {
        val v = vm()
        v.alElegirFin("2027-02-16")
        assertEquals(true, v.estado.value.cierra)
        v.alGuardar()
        assertEquals(listOf(true), cierres)
    }

    @Test
    fun mientrasGuardaNoSeSaleYCerrarElViajePideConfirmacion() {
        var cerrada = 0
        var guardados_ = 0
        val estado = androidx.compose.runtime.mutableStateOf(vm().estado.value.copy(hayCambios = true, enviando = true))
        compose.setContent { TemaCuaderno { NuevoViajePantalla(estado.value, AccionesDeNuevoViaje(alCerrar = { cerrada++ }, alGuardar = { guardados_++ })) } }
        compose.onNodeWithContentDescription("Cerrar").performClick()
        compose.onNodeWithText("Salir sin guardar").assertDoesNotExist()
        estado.value = estado.value.copy(enviando = false, cierra = true)
        compose.onNodeWithText("Guardar cambios").performScrollTo().performClick()
        compose.onNodeWithText("¿Dar el viaje por terminado?").assertExists()
        assertEquals(0, guardados_)
        compose.onNodeWithText("Guardar igual").performClick()
        assertEquals(0 to 1, cerrada to guardados_)
    }

    @Test
    fun unaSolaPantallaSinApodo() {
        val v = vm()
        val leido = v.estado.value
        compose.setContent { TemaCuaderno { NuevoViajePantalla(leido, AccionesDeNuevoViaje()) } }
        compose.onNodeWithText("Editar el plan").assertExists()
        compose.onNodeWithText("Tu apodo", substring = true).assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/capturas/editar-plan.png")
        compose.onNodeWithText("Guardar cambios").performScrollTo().assertIsNotEnabled()
        compose.onRoot().captureRoboImage("build/capturas/editar-plan-final.png")
    }
}
