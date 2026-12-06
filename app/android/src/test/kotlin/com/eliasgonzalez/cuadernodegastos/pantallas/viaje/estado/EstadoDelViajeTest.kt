package com.eliasgonzalez.cuadernodegastos.pantallas.viaje.estado

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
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
class EstadoDelViajeTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private val cambios = MutableStateFlow(0L)
    private val viaje = "018f3a6e-1000-7000-8000-000000000001"
    private var n = 0
    private var bien = true

    private fun procesar(op: (String, String) -> Operacion) {
        n++
        Ingesta(almacen) { ahora }.procesar(op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))))
    }

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        procesar { id, m -> Operacion(id, "trip.create", "trip", viaje, m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","fecha_inicio":"2027-01-01","fecha_fin":"2027-01-10","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1) }
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = EstadoDelViajeViewModel(viaje, { LectorDelViaje(almacen) }, cambios, { c: List<CambioDePlan> ->
        if (bien) {
            c.forEach { x -> procesar(x::operacion) }
            cambios.value++
        }
        bien
    }, { ahora }, hilo)

    @Test
    fun terminadoSeReabreYSiNoSeGuardaSeDice() {
        val v = vm()
        assertEquals(EstadoViaje.CERRADO, v.estado.value.estado)
        assertEquals(Motivo.TERMINO, v.estado.value.motivo)
        bien = false
        v.alReabrir()
        assertEquals(true, v.estado.value.fallo)
        assertEquals(0, v.estado.value.guardados)
        bien = true
        v.alElegirFin(com.eliasgonzalez.cuadernodegastos.dominio.gastos.NuevoFin.SIN_FECHA)
        v.alReabrir()
        assertEquals(EstadoViaje.EN_CURSO, v.estado.value.estado)
        assertEquals(Motivo.SIN_FIN, v.estado.value.motivo)
        assertEquals(1, v.estado.value.guardados)
        v.alCerrar()
        assertEquals(Motivo.CERRADO_A_MANO, v.estado.value.motivo)
        assertEquals(false, v.estado.value.pideFin)
        v.alReabrir()
        assertEquals(EstadoViaje.EN_CURSO, v.estado.value.estado)
    }

    @Test
    fun siElMotivoCambioSinVerseNoSeGuarda() {
        var reloj = ahora
        val v = EstadoDelViajeViewModel(viaje, { LectorDelViaje(almacen) }, cambios, { true }, { reloj }, hilo)
        // se veía terminado por fechas; con otra hora ya no lo está
        reloj = 1_798_800_000_000L
        v.alReabrir()
        assertEquals(0, v.estado.value.guardados)
        assertEquals(false, v.estado.value.pideFin)
    }

    @Test
    fun volverALasFechasQueCerrariaPideConfirmar() {
        var volvio = 0
        compose.setContent { TemaCuaderno { ContenidoDelEstado(EstadoEnHoja(cargando = false, estado = EstadoViaje.EN_CURSO, aMano = true, motivo = Motivo.EMPEZADO_A_MANO, enAutomatico = EstadoViaje.CERRADO), AccionesDeEstado(alVolverAlAutomatico = { volvio++ })) } }
        compose.onNodeWithText("El viaje quedaría cerrado.").assertExists()
        compose.onNodeWithText("Volver al cambio automático").performScrollTo().performClick()
        assertEquals(0, volvio)
        compose.onNodeWithText("Cerrar el viaje").performClick()
        assertEquals(1, volvio)
    }

    @Test
    fun cerrarPideConfirmar() {
        var cerrado = 0
        compose.setContent { TemaCuaderno { ContenidoDelEstado(EstadoEnHoja(cargando = false, estado = EstadoViaje.EN_CURSO, motivo = Motivo.SIN_FIN), AccionesDeEstado(alCerrar = { cerrado++ })) } }
        compose.onNodeWithText("Cerrar el viaje ahora").performScrollTo().performClick()
        assertEquals(0, cerrado)
        compose.onNodeWithText("Cerrar el viaje").performClick()
        assertEquals(1, cerrado)
    }

    @Test
    fun laHojaDeUnViajeTerminado() {
        val e = vm().estado.value
        compose.setContent { TemaCuaderno { ContenidoDelEstado(e, AccionesDeEstado()) } }
        compose.onRoot().captureRoboImage("build/capturas/viaje-cerrado.png")
        compose.onNodeWithText("Terminó el 10 de enero", substring = true).assertExists()
        compose.onNodeWithText("Reabrir el viaje").assertExists()
    }
}
