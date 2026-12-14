package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.ui.test.assertIsDisplayed
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Espera
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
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
class HoyPantallaTest {
    @get:Rule
    val compose = createComposeRule()

    /** El jueves 18 del viaje de ejemplo, como lo arma ArmadoDeHoy. */
    private val dia = HoyEstado(
        cargando = false,
        titulo = "Brasil 2027 🌴",
        fecha = "HOY · JUEVES 18 DE FEBRERO",
        dia = "día 4 de 14",
        totales = listOf(
            TotalEnPantalla("Guaraníes", "PYG", "₲ 250.000", "Para hoy: ₲ 290.000", 86, Nivel.CERCA, queda = "₲ 40.000", deCuanto = "de ₲ 290.000"),
            TotalEnPantalla("Reales", "BRL", "R$ 150,40", "Para hoy: R$ 200,00", 75, Nivel.BIEN, queda = "R$ 49,60", deCuanto = "de R$ 200,00"),
        ),
        gastos = listOf(
            GastoEnPantalla("1", "🍽️", "#FDE3D3", "Almuerzo en familia", "Restaurante Do Porto · Crédito", "🦁 Papá · 13:48", "R$ 137,50", "BRL", false),
            GastoEnPantalla("2", "🛣️", "#E8E4F3", "Peaje", "Ruta BR-277 · Pix", "🦊 Mamá · 12:10", "R$ 12,90", "BRL", true),
            GastoEnPantalla("3", "🍽️", "#FDE3D3", "Café", "Efectivo", "🦁 Papá · 09:20", "₲ 15.000", "PYG", false),
            GastoEnPantalla("4", "🛒", "#E3F1E4", "Supermercado", "Super Ñandú · Débito", "🦜 Lu · 08:05", "₲ 235.000", "PYG", false),
        ),
        sincronizacion = "Al día",
        tono = Tono.BIEN,
    )

    @Test
    fun unDiaConGastos() {
        var cargar = 0
        compose.setContent { TemaCuaderno { HoyPantalla(dia, AccionesDeHoy(alCargarGasto = { cargar++ })) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy.png")
        compose.onNodeWithText("usaste 86 %").assertExists()
        compose.onNodeWithText("Sin enviar", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("＋  Cargar gasto").performClick()
        assertEquals(1, cargar)
    }

    @Test
    fun sinTopeNiDatosNoSalenLasTarjetasNiLasFichas() {
        val sinTope = dia.copy(gastos = emptyList(), totales = dia.totales.map { it.copy(previsto = null, porcentaje = null, queda = null, deCuanto = null) })
        compose.setContent { TemaCuaderno { HoyPantalla(sinTope, AccionesDeHoy()) } }
        for (texto in listOf("Hoy pueden gastar", "Del viaje quedan", "Efectivo")) compose.onNodeWithText(texto).assertDoesNotExist()
        compose.onNodeWithText("Por pagar", substring = true).assertDoesNotExist()
    }

    @Test
    fun lasFichasYVerTodosLlevanASuLugar() {
        var fijos = 0
        var pestana = 0
        val e = dia.copy(efectivo = listOf(SaldoEnPantalla("PYG", "₲ 850.000")), porPagar = PorPagarEnPantalla(2, listOf("₲ 2.760.000")))
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy(alVerFijos = { fijos++ }, alIrA = { pestana = it })) } }
        compose.onNodeWithText("₲ 850.000").assertExists()
        compose.onNodeWithText("Por pagar · 2").performClick()
        compose.onNodeWithText("Ver todos").performClick()
        assertEquals(1 to 1, fijos to pestana)
    }

    @Test
    fun hoyMuestraComoMuchoTresAtajos() {
        val e = dia.copy(atajos = (1..5).map { AtajoEnPantalla("$it", "Atajo $it", "₲ $it", "☕") })
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy()) } }
        compose.onNodeWithText("☕ Atajo 3", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("☕ Atajo 4", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w1007dp-h601dp-land-mdpi")
    fun enTabletApaisadaSeVenLosGastosSinBajar() {
        val e = dia.copy(efectivo = listOf(SaldoEnPantalla("PYG", "₲ 850.000")), atajos = listOf(AtajoEnPantalla("1", "Peaje", "R$ 12,90", "🛣️")))
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy()) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-tableta-apaisada.png")
        compose.onNodeWithText("Almuerzo en familia", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("₲ 850.000").assertIsDisplayed()
        compose.onNodeWithText("Cargar gasto", substring = true).assertIsDisplayed()
    }

    @Test
    fun unDiaSinGastos() {
        compose.setContent { TemaCuaderno { HoyPantalla(
                    dia.copy(
                        gastos = emptyList(),
                        // a primera hora, sin gastos: todo en cero y lo que hay para hoy a la vista
                        totales = listOf(
                            TotalEnPantalla("Guaraníes", "PYG", "₲ 0", "Para hoy: ₲ 290.000", 0, Nivel.BIEN),
                            TotalEnPantalla("Reales", "BRL", "R$ 0,00", "Para hoy: R$ 200,00", 0, Nivel.BIEN),
                        ),
                    ),
                    AccionesDeHoy(),
                ) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-vacio.png")
        compose.onNodeWithText("Todavía no hay gastos de hoy").assertExists()
    }

    @Test
    fun conUnViajeAElegirElTituloSeToca() {
        var elegir = 0
        compose.setContent { TemaCuaderno { HoyPantalla(dia, AccionesDeHoy(alElegirViaje = { elegir++ })) } }
        compose.onNodeWithText("Brasil 2027 🌴").performClick()
        assertEquals(1, elegir)
    }

    @Test
    fun sinEnviarYPasadoDelTope() {
        val e = dia.copy(
            sincronizacion = "2 sin enviar", tono = Tono.PENDIENTE,
            totales = listOf(TotalEnPantalla("Guaraníes", "PYG", "₲ 12.500.000", "Para hoy: ₲ 290.000", 112, Nivel.SUPERADO), dia.totales[1]),
        )
        compose.setContent { TemaCuaderno { HoyPantalla(e, AccionesDeHoy()) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-sin-enviar-y-pasado.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraAlDoble() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { HoyPantalla(dia, AccionesDeHoy()) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-letra-200.png")
    }

    @Test
    fun elAvisoDeGuardadoTieneDeshacerYLosDemasNo() {
        var deshecho = 0
        var aviso by androidx.compose.runtime.mutableStateOf<AvisoDeGastos?>(AvisoDeGastos.Guardado("g1", "₲ 150.005"))
        compose.setContent { TemaCuaderno { HoyPantalla(dia, AccionesDeHoy(alDeshacerGasto = { deshecho++ }), aviso) } }
        // el símbolo y el número no se separan de renglón (espacio sin corte)
        compose.onNodeWithText("Gasto guardado: ₲\u00a0150.005").assertExists()
        compose.onRoot().captureRoboImage("build/capturas/hoy-gasto-guardado.png")
        compose.onNodeWithText("Deshacer").performClick()
        assertEquals(1, deshecho)
        aviso = AvisoDeGastos.NoSePudoDeshacer
        compose.onNodeWithText("No se pudo deshacer. El gasto sigue cargado.").assertExists()
        compose.onRoot().captureRoboImage("build/capturas/hoy-no-se-pudo-deshacer.png")
        compose.onNodeWithText("Deshacer").assertDoesNotExist()
        aviso = AvisoDeGastos.Guardado("g2", "R$ 12,00", "2027-02-18")
        compose.onNodeWithText("R$ 12,00 guardado para el jueves 18 de febrero").assertExists()
    }


    @Test
    fun tocarUnGastoAbreSuDetalle() {
        var abierto = ""
        compose.setContent { TemaCuaderno { HoyPantalla(dia, AccionesDeHoy(alAbrirGasto = { abierto = it })) } }
        compose.onNodeWithText("Peaje", useUnmergedTree = true).performClick()
        assertEquals("2", abierto)
    }

    @Test
    fun laPapeleraEstaJuntoAlBotonConSuCantidad() {
        var papelera = 0
        compose.setContent { TemaCuaderno { HoyPantalla(dia.copy(enPapelera = 2), AccionesDeHoy(alAbrirPapelera = { papelera++ })) } }
        compose.onRoot().captureRoboImage("build/capturas/hoy-con-papelera.png")
        compose.onNodeWithContentDescription("Papelera, 2 gastos").assertWidthIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Papelera, 2 gastos").performTouchInput { click(center) }
        assertEquals(1, papelera)
    }

    @Test
    fun bajandoElViajeLoDiceYNoOfreceCargar() {
        compose.setContent { TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, descargando = true, sincronizacion = "Sin conexión"), AccionesDeHoy()) } }
        compose.onNodeWithText("Bajando el viaje", substring = true).assertExists()
        compose.onNodeWithText("Cargar gasto", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Papelera").assertDoesNotExist()
    }

    @Test
    fun avisaSiElPlanTodaviaNoSeGuardo() {
        compose.setContent { TemaCuaderno { HoyPantalla(dia.copy(planPendiente = true), AccionesDeHoy()) } }
        compose.onNodeWithText("Falta guardar parte del plan", substring = true).assertExists()
    }

    @Test
    fun enSoloLecturaNoSeCargaPeroLaPapeleraSeMira() {
        compose.setContent { TemaCuaderno { HoyPantalla(dia, AccionesDeHoy(), soloLectura = true) } }
        compose.onNodeWithText("Cargar gasto", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Papelera").assertExists()
    }

    @Test
    fun enLaCopiaLosTextosNoPrometenNadaYSePuedeVolverAUnirse() {
        var salidas = 0
        compose.setContent { TemaCuaderno { HoyPantalla(dia.copy(gastos = emptyList(), planPendiente = true), AccionesDeHoy(alSalirDeLaCopia = { salidas++ }), soloLectura = true) } }
        compose.onNodeWithText("No hay gastos de hoy en tu copia.").assertExists()
        compose.onNodeWithText("Cargar gasto", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Se guarda", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Volver a unirme").performClick()
        assertEquals(1, salidas)
    }

    @Test
    fun sinElViajeDiceElMotivoYDejaProbar() {
        var pruebas = 0
        compose.setContent { TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, descargando = true, espera = Espera.SIN_CONEXION), AccionesDeHoy(alProbarAhora = { pruebas++ })) } }
        compose.onNodeWithText("Todavía falta bajar el viaje", substring = true).assertExists()
        compose.onNodeWithText("Tu viaje").assertExists()
        compose.onNodeWithText("Probar ahora").performClick()
        assertEquals(1, pruebas)
    }

    @Test
    fun loRechazadoDelPlanSeAvisaYSeDescarta() {
        var vistos = 0
        compose.setContent { TemaCuaderno { HoyPantalla(dia.copy(planRechazado = true), AccionesDeHoy(alDescartarPlan = { vistos++ })) } }
        compose.onNodeWithText("no se pudo guardar", substring = true).assertExists()
        compose.onNodeWithText("Entendido").performClick()
        assertEquals(1, vistos)
    }

    @Test
    fun conLaAppViejaNoPrometeSeguirProbando() {
        compose.setContent { TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, descargando = true, espera = Espera.APP_VIEJA), AccionesDeHoy()) } }
        compose.onNodeWithText("hay que actualizar la app", substring = true).assertExists()
        compose.onNodeWithText("Probar ahora").assertDoesNotExist()
    }

    @Test
    fun conLaVersionRechazadaSeOfreceActualizarAunSinElViajeBajado() {
        var pedidos = 0
        compose.setContent { TemaCuaderno { HoyPantalla(HoyEstado(cargando = false, descargando = true, espera = Espera.APP_VIEJA), AccionesDeHoy(alActualizar = { pedidos++ }), hayQueActualizar = true) } }
        compose.onNodeWithText("Hay que actualizar la app. Actualizar").performClick()
        assertEquals(1, pedidos)
    }
}
