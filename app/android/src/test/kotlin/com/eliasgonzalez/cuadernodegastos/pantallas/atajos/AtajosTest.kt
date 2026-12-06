package com.eliasgonzalez.cuadernodegastos.pantallas.atajos

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.R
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
class AtajosTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private val cambios = MutableStateFlow(0L)
    private var n = 0
    private var bien = true
    private val uno = "018f3a6e-4000-7000-8000-000000000001"
    private val dos = "018f3a6e-4000-7000-8000-000000000002"

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        Ingesta(almacen) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("shortcut.create", "shortcut", uno, """{"nombre":"Peaje","monto_minor":1290,"moneda":"BRL","categoria_id":"otro","metodo_pago":"PIX","orden":0}""")
        op("shortcut.create", "shortcut", dos, """{"nombre":"Cafe","monto_minor":1500,"moneda":"BRL","categoria_id":"otro","orden":1}""")
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = AtajosViewModel({ LectorDelViaje(almacen) }, cambios, { c: List<CambioDePlan> ->
        if (bien) {
            c.forEach { x -> op(x.tipo, x.entidad, x.entidadId, x.payload.toString()) }
            cambios.value++
        }
        bien
    }, hilo)

    @Test
    fun editarCambiaSoloLoEscritoYSinCambiosNoPideConfirmar() {
        val v = vm()
        assertEquals(listOf("Peaje", "Cafe"), v.estado.value.atajos.map { it.nombre })
        v.alAbrir(uno)
        // sin cambios se cierra de una
        v.alCerrarHoja()
        assertEquals(null, v.estado.value.hoja)
        v.alAbrir(uno)
        v.alCambiarNombre("Peaje 277")
        v.alCambiarMonto("20,50")
        v.alCerrarHoja()
        assertEquals(true, v.estado.value.hoja!!.preguntar)
        v.alSeguirEditando()
        bien = false
        v.alGuardar()
        assertEquals(R.string.atajo_no_se_guardo, v.estado.value.hoja!!.error)
        bien = true
        v.alGuardar()
        assertEquals(null, v.estado.value.hoja)
        val a = LectorDelViaje(almacen).atajos().first { it.id == uno }
        assertEquals(listOf("Peaje 277", 2050L), listOf(a.nombre, a.montoMinor))
    }

    @Test
    fun sinNombreOSinMontoNoSeGuardaYBorrarYMoverFuncionan() {
        val v = vm()
        v.alAbrir(dos)
        v.alCambiarNombre("  ")
        v.alGuardar()
        assertEquals(R.string.atajo_falta_nombre, v.estado.value.hoja!!.error)
        v.alCambiarNombre("Cafe")
        v.alCambiarMonto("0")
        v.alGuardar()
        assertEquals(R.string.atajo_falta_monto, v.estado.value.hoja!!.error)
        v.alDescartar()
        v.alMover(dos, -1)
        assertEquals(listOf("Cafe", "Peaje"), v.estado.value.atajos.map { it.nombre })
        v.alAbrir(dos)
        v.alBorrar()
        assertEquals(listOf("Peaje"), v.estado.value.atajos.map { it.nombre })
        assertEquals(R.string.atajo_borrado, v.estado.value.mensaje)
        // uno que otro celular ya borró
        v.alAbrir(dos)
        assertEquals(R.string.atajo_ya_no_esta, v.estado.value.mensaje)
    }

    @Test
    fun siOtroCelularLoBorroGuardarAvisaYUnFalloAlMoverSeVeEnLaHoja() {
        val v = vm()
        v.alAbrir(uno)
        bien = false
        v.alMover(uno, 1)
        assertEquals(R.string.atajo_no_se_guardo, v.estado.value.hoja!!.error)
        bien = true
        v.alDescartar()
        v.alAbrir(dos)
        v.alCambiarNombre("Cafe grande")
        op("shortcut.delete", "shortcut", dos, "{}")
        v.alGuardar()
        assertEquals(R.string.atajo_ya_no_esta, v.estado.value.hoja!!.error)
    }

    @Test
    fun unLugarGuardadoVacioNoCuentaComoCambio() {
        op("shortcut.update", "shortcut", uno, """{"lugar":"  ","nombre":" Peaje "}""")
        val v = vm()
        v.alAbrir(uno)
        v.alElegirMetodo("PIX")
        v.alElegirMetodo("PIX")
        assertEquals(false, v.estado.value.hoja!!.hayCambios)
    }

    @Test
    fun laListaSeVeYTocarUnoAbreSuHoja() {
        val v = vm()
        var abierto = ""
        val estado = v.estado.value
        compose.setContent { TemaCuaderno { AtajosPantalla(estado, AccionesDeAtajos(alAbrir = { abierto = it })) } }
        compose.onRoot().captureRoboImage("build/capturas/atajos-lista.png")
        compose.onNodeWithText("Peaje").performClick()
        assertEquals(uno, abierto)
    }
}
