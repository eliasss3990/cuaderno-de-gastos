package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Alerta
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Hoy
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class AlertasTest {
    @get:Rule
    val compose = createComposeRule()

    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private var n = 0
    private val hoy = LocalDate.parse(EstadoDelViaje.diaEn(ahora, "America/Asuncion"))

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        val r = Ingesta(almacen) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
        assertTrue("$r", r is Resultado.Aceptada)
    }

    private fun viaje(tope: Int) {
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","fecha_inicio":"${hoy.minusDays(1)}","fecha_fin":"${hoy.plusDays(8)}","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("currency.update", "trip_currency", "BRL", """{"tope_minor":$tope}""")
    }

    private fun gasto(monto: Int) = op("expense.create", "expense", "018f3a6e-6000-7000-8000-000000000001", """{"monto_minor":$monto,"moneda":"BRL","categoria_id":"otro","dia_imputado":"$hoy","cuando_ocurrio":$ahora}""")

    private fun alertas() = Hoy.resumen(LectorDelViaje(almacen), ahora)!!.alertas.map { it.alerta }

    @Test
    fun deLoMasGraveUnaSola() {
        viaje(100_000)
        assertEquals(emptyList<Alerta>(), alertas())
        // 30 % en dos de diez días: a este ritmo termina en 150 %
        gasto(30_000)
        assertEquals(listOf(Alerta.RITMO), alertas())
        op("currency.update", "trip_currency", "BRL", """{"tope_minor":35000}""")
        assertEquals(listOf(Alerta.CERCA), alertas())
        op("currency.update", "trip_currency", "BRL", """{"tope_minor":20000}""")
        assertEquals(listOf(Alerta.PASADO), alertas())
        op("trip.update", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"estado_manual":"CERRADO"}""")
        assertEquals(emptyList<Alerta>(), alertas())
    }

    private fun textos() = ArmadoDeHoy.armar(Hoy.resumen(LectorDelViaje(almacen), ahora)!!, null, 0).alertas.map { it.titulo to it.detalle.replace('\u00a0', ' ') }

    @Test
    fun losBordesYLoQueDiceCadaUna() {
        viaje(30_000)
        gasto(30_000)
        assertEquals(listOf("⚠ Llegaron al tope en reales" to "Van R$ 300,00: no queda nada."), textos())
        op("currency.update", "trip_currency", "BRL", """{"tope_minor":37500}""")
        // 80 % justo
        assertEquals(listOf("⚠ Cerca del tope en reales" to "Van R$ 300,00 de R$ 375,00. Quedan R$ 75,00."), textos())
        op("currency.update", "trip_currency", "BRL", """{"tope_minor":150000}""")
        // a este ritmo justo el tope: no se avisa
        assertEquals(emptyList<Pair<String, String>>(), textos())
        op("currency.update", "trip_currency", "BRL", """{"tope_minor":100000}""")
        assertEquals(listOf("📈 A este ritmo se pasan en reales" to "Terminarían en R$ 1.500,00 y el tope es R$ 1.000,00."), textos())
        op("fixed.create", "fixed_cost", "018f3a6e-5000-7000-8000-000000000001", """{"nombre":"Hotel","monto_unitario_minor":80000,"cantidad":1,"moneda":"BRL"}""")
        assertEquals("Contando los gastos fijos, van R$ 1.100,00 de R$ 1.000,00: R$ 100,00 de más.", textos().single().second)
    }

    @Test
    fun laTarjetaEnHoyLlevaAlResumen() {
        viaje(20_000)
        gasto(30_000)
        val e = ArmadoDeHoy.armar(Hoy.resumen(LectorDelViaje(almacen), ahora)!!, null, 0)
        var pestana = -1
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy(alIrA = { pestana = it })) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-alerta.png")
        compose.onNodeWithText("⛔ Se pasaron del tope en reales").performClick()
        assertEquals(2, pestana)
    }
}
