package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Hoy
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class AtajosTest {
    @get:Rule
    val compose = createComposeRule()

    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private var n = 0

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        Ingesta(almacen) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    @Test
    fun losAtajosSeVenYUnToqueLosRegistraYUnaMonedaQueNoEstaNoSeOfrece() {
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("shortcut.create", "shortcut", "018f3a6e-4000-7000-8000-000000000001", """{"nombre":"Peaje","monto_minor":1290,"moneda":"BRL","categoria_id":"otro","metodo_pago":"PIX","orden":0}""")
        op("shortcut.create", "shortcut", "018f3a6e-4000-7000-8000-000000000002", """{"nombre":"Cafe","monto_minor":1500,"moneda":"PYG","categoria_id":"otro","orden":1}""")
        // una moneda deshabilitada tampoco se ofrece
        op("currency.enable", "trip_currency", "USD", """{"habilitada":1,"decimales":2,"simbolo":"US$"}""")
        op("shortcut.create", "shortcut", "018f3a6e-4000-7000-8000-000000000003", """{"nombre":"Taxi","monto_minor":500,"moneda":"USD","categoria_id":"otro","orden":2}""")
        op("currency.disable", "trip_currency", "USD", """{"habilitada":0}""")
        val e = ArmadoDeHoy.armar(Hoy.resumen(LectorDelViaje(almacen), ahora)!!, null, 0)
        // el de una moneda que el viaje no tiene no se ofrece
        assertEquals(listOf("Peaje"), e.atajos.map { it.nombre })
        var tocado = ""
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy(alTocarAtajo = { tocado = it })) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-atajos.png")
        compose.onNodeWithContentDescription("Registrar Peaje por R$ 12,90").performClick()
        assertEquals("018f3a6e-4000-7000-8000-000000000001", tocado)
    }

    @Test
    fun mientrasSeRegistraNoSeVuelveATocar() {
        val e = HoyEstado(cargando = false, titulo = "B", atajos = listOf(AtajoEnPantalla("a", "Peaje", "R$ 12,90", "📦")))
        var toques = 0
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy(alTocarAtajo = { toques++ }), atajoEnCurso = true) } }
        compose.onNodeWithContentDescription("Registrar Peaje por R$ 12,90").performClick()
        assertEquals(0, toques)
    }
}
