package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class AntesDeSalirTest {
    @get:Rule
    val compose = createComposeRule()

    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private var n = 0

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        val r = Ingesta(almacen) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
        assertTrue("$r", r is Resultado.Aceptada)
    }

    private fun viaje(fechas: String) = op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion",$fechas"monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")

    private fun resumen() = Hoy.resumen(LectorDelViaje(almacen), ahora)!!

    @Test
    fun conSalidaFuturaMuestraCuantoFaltaYElPlan() {
        val hoy = java.time.LocalDate.parse(resumen0())
        viaje(""""fecha_inicio":"${hoy.plusDays(8)}",""")
        op("currency.update", "trip_currency", "BRL", """{"tope_minor":100000}""")
        op("fixed.create", "fixed_cost", "018f3a6e-5000-7000-8000-000000000001", """{"nombre":"Hotel","monto_unitario_minor":59000,"cantidad":1,"moneda":"BRL"}""")
        val a = resumen().antes!!
        assertEquals(8L, a.faltanDias)
        val e = ArmadoDeHoy.armar(resumen(), null, 0)
        assertEquals(59L, e.antes!!.plan.single().porcentaje)
        assertEquals("Comprometido R$\u00a0590,00 de R$\u00a01.000,00", e.antes!!.plan.single().comprometido)
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy()) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-antes-de-salir.png")
        compose.onNodeWithText("Faltan 8 días").assertExists()
        compose.onNodeWithText("Lo que gastes antes de salir va a aparecer acá.").assertExists()
    }

    private fun resumen0() = com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje.diaEn(ahora, "America/Asuncion")

    private fun gasto(id: Int, dia: String, monto: Int) = op("expense.create", "expense", "018f3a6e-6000-7000-8000-0000000000${id.toString().padStart(2, '0')}", """{"monto_minor":$monto,"moneda":"BRL","categoria_id":"otro","dia_imputado":"$dia","cuando_ocurrio":${ahora - id}}""")

    @Test
    fun laPreparacionVaPorDiaConTopeDeDiezYLoDelViajeSeDice() {
        val hoy = java.time.LocalDate.parse(resumen0())
        viaje(""""fecha_inicio":"${hoy.plusDays(8)}",""")
        for (i in 1..12) gasto(i, hoy.minusDays(((i * 7) % 12).toLong()).toString(), 100)
        gasto(20, hoy.plusDays(9).toString(), 5000)
        val a = resumen().antes!!
        assertEquals(10, a.preparacion.size)
        assertEquals(a.preparacion.map { it.gasto.diaImputado }.sortedDescending(), a.preparacion.map { it.gasto.diaImputado })
        val renglones = ArmadoDeHoy.armar(resumen(), null, 0).antes!!.plan.single().renglones
        assertEquals(listOf("Preparación" to "R$ 12,00", "Ya anotado para el viaje" to "R$ 50,00"), renglones.map { it.nombre to it.monto })
    }

    @Test
    @Config(qualifiers = "w320dp-h700dp-xhdpi", fontScale = 2f)
    fun conLetraGrandeLosRenglonesVanApilados() {
        val e = AntesEnPantalla("Faltan 8 días", "Empieza el viernes 26 de febrero", listOf(PlanEnPantalla("PYG", listOf(RenglonDelPlan("Preparación", "₲ 5.760.000")), "Comprometido ₲\u00a05.760.000 de ₲\u00a010.000.000", 57, com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel.BIEN)), emptyList())
        compose.setContent { TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, titulo = "B", antes = e), AccionesDeHoy(), soloLectura = true) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-antes-letra-200.png")
        // el monto va debajo del nombre, no al lado
        val nombre = compose.onNodeWithText("Preparación", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val monto = compose.onNodeWithText("₲ 5.760.000", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(monto.top >= nombre.bottom)
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("No hay gastos de preparación."))
        compose.onNodeWithText("No hay gastos de preparación.").assertExists()
    }

    @Test
    fun unaMonedaQueYaNoSeOfreceIgualSeMuestraConSuFormato() {
        val hoy = java.time.LocalDate.parse(resumen0())
        viaje(""""fecha_inicio":"${hoy.plusDays(8)}",""")
        op("currency.enable", "trip_currency", "PYG", """{"habilitada":1,"decimales":0,"simbolo":"₲"}""")
        op("expense.create", "expense", "018f3a6e-6000-7000-8000-000000000099", """{"monto_minor":5000,"moneda":"PYG","categoria_id":"otro","dia_imputado":"$hoy","cuando_ocurrio":$ahora}""")
        op("currency.disable", "trip_currency", "PYG", """{"habilitada":0}""")
        val e = ArmadoDeHoy.armar(resumen(), null, 0).antes!!
        assertEquals("₲ 5.000", e.preparacion.single().monto)
        assertEquals(listOf("PYG"), e.plan.map { it.codigo })
    }

    @Test
    fun sinFechaDeSalidaSigueComoSiempre() {
        viaje("")
        assertNull(resumen().antes)
    }
}
