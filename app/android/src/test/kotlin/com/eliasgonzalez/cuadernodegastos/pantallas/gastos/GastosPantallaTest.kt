package com.eliasgonzalez.cuadernodegastos.pantallas.gastos

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
class GastosPantallaTest {
    @get:Rule
    val compose = createComposeRule()

    private val lista = GastosEstado(
        cargando = false, sincronizacion = "Al día",
        delViaje = listOf(
            DiaEnPantalla(
                "2027-02-18", "JUEVES 18 FEB", "R$ 150,40 · ₲ 235.000",
                listOf(
                    GastoEnPantalla("1", "🍽️", "#FDE3D3", "Almuerzo en familia", "Restaurante Do Porto · Crédito", "🦁 Papá · 13:48", "R$ 137,50", "BRL", false),
                    GastoEnPantalla("2", "🛣️", "#E8E4F3", "Peaje", "Ruta BR-277 · Pix", "🦊 Mamá · 12:10", "R$ 12,90", "BRL", true),
                    GastoEnPantalla("3", "🛒", "#E3F1E4", "Supermercado", "Super Ñandú · Débito", "🦜 Lu · 08:05", "₲ 235.000", "PYG", false),
                ),
            ),
            DiaEnPantalla(
                "2027-02-17", "MIÉRCOLES 17 FEB", "R$ 95,00",
                listOf(GastoEnPantalla("4", "🎟️", "#FFF1CC", "Cataratas · entradas", "Parque Nacional · Efectivo", "🦊 Mamá · 10:02", "R$ 95,00", "BRL", false)),
            ),
        ),
    )

    @Test
    fun losDiasConSuTotalYTocarUnoAbreSuDetalle() {
        var abierto = ""
        var pestana = -1
        var ir = -1
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 0, AccionesDeGastos(alAbrirGasto = { abierto = it }, alElegirPestana = { pestana = it }, alIrA = { ir = it })) } }
        compose.onRoot().captureRoboImage("build/capturas/gastos.png")
        compose.onNodeWithText("R$ 150,40 · ₲ 235.000", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Peaje", useUnmergedTree = true).performClick()
        assertEquals("2", abierto)
        compose.onNodeWithText("Previos").performClick()
        compose.onNodeWithText("Hoy").performClick()
        assertEquals(1 to 0, pestana to ir)
    }

    private val fijos = com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijosEstado(
        cargando = false,
        fijos = listOf(com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijoEnLista("🏨", "#DDF0F0", "f1", "Hotel", "₲ 3.000.000", false, "₲ 600.000 × 5 noches", null)),
    )

    @Test
    fun enFijosSePagaSeAbreYSeAgregaYNoHayBuscadorNiCargar() {
        val hechos = mutableListOf<String>()
        compose.setContent {
            TemaCuaderno {
                GastosPantalla(lista, 2, AccionesDeGastos(alPagarFijo = { hechos += "pagar $it" }, alAbrirFijo = { hechos += "abrir $it" }, alNuevoFijo = { hechos += "nuevo" }), fijos = fijos)
            }
        }
        compose.onNodeWithText("Buscar gastos").assertDoesNotExist()
        compose.onNodeWithText("Cargar gasto", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Marcar como pagado", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Hotel", useUnmergedTree = true).performClick()
        compose.onNodeWithText("＋  Gasto fijo").performClick()
        assertEquals(listOf("pagar f1", "abrir f1", "nuevo"), hechos)
    }

    @Test
    fun conElViajeCerradoLosFijosSeVenSinPagarNiAgregar() {
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 2, AccionesDeGastos(), fijos = fijos, fijosCerrado = true) } }
        compose.onNodeWithText("Hotel", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Marcar como pagado").assertDoesNotExist()
        compose.onNodeWithText("Gasto fijo", substring = true, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("los gastos fijos se pueden ver", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-xxhdpi")
    fun enHorizontalConLetraGrandeLaListaSigueTeniendoLugar() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 0, AccionesDeGastos()) } }
        compose.onRoot().captureRoboImage("build/capturas/gastos-horizontal-letra-200.png")
        compose.onNodeWithText("Cargar gasto", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Del viaje").assertExists()
    }

    @Test
    fun preparacionVaciaExplicaQueVaAhi() {
        compose.setContent { TemaCuaderno { GastosPantalla(lista.copy(antesDe = "15 feb"), 1, AccionesDeGastos()) } }
        compose.onRoot().captureRoboImage("build/capturas/gastos-preparacion-vacia.png")
        compose.onNodeWithText("Todavía no anotaron gastos de antes del viaje", substring = true).assertExists()
    }

    @Test
    fun enviadoALaPapeleraOfreceDeshacer() {
        var deshecho = 0
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 0, AccionesDeGastos(alDeshacer = { deshecho++ }), AvisoDeGastos.EnPapelera("1", "R$ 137,50")) } }
        compose.onNodeWithText("Gasto enviado a la papelera: R$ 137,50").assertExists()
        compose.onRoot().captureRoboImage("build/capturas/gastos-a-la-papelera.png")
        compose.onNodeWithText("Deshacer").performClick()
        assertEquals(1, deshecho)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraAlDoble() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 0, AccionesDeGastos()) } }
        compose.onRoot().captureRoboImage("build/capturas/gastos-letra-200.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraAlDobleUnaFilaLargaSinEnviarYConMontoGrande() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        val largo = lista.copy(
            delViaje = listOf(
                DiaEnPantalla(
                    "2027-02-18", "HOY · JUEVES 18 FEB", "R\$ 123.456.789,00",
                    listOf(GastoEnPantalla("9", "🏨", "#E8E4F3", "Pousada das Flores Balneario", "Efectivo", "🦁 Papá · 13:48", "R\$ 123.456.789,00", "BRL", true)),
                ),
            ),
        )
        compose.setContent { TemaCuaderno { GastosPantalla(largo, 0, AccionesDeGastos()) } }
        compose.onRoot().captureRoboImage("build/capturas/gastos-letra-200-fila-larga.png")
    }

    @Test
    fun preparacionSinFechaDeInicioYErrorDeLectura() {
        var estado by androidx.compose.runtime.mutableStateOf(lista.copy(antesDe = null))
        compose.setContent { TemaCuaderno { GastosPantalla(estado, 1, AccionesDeGastos()) } }
        compose.onNodeWithText("El viaje todavía no tiene fecha de salida", substring = true).assertExists()
        estado = GastosEstado(cargando = false, noSePudoLeer = true)
        compose.onNodeWithText("No se pudieron leer los gastos.").assertExists()
    }

    @Test
    fun laPapeleraVaciaEstaIgualJuntoAlBoton() {
        var papelera = 0
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 0, AccionesDeGastos(alAbrirPapelera = { papelera++ })) } }
        compose.onNodeWithContentDescription("Papelera").performTouchInput { click(center) }
        assertEquals(1, papelera)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraAlDobleLaPapeleraNoQuedaTapada() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        var papelera = 0
        compose.setContent { TemaCuaderno { GastosPantalla(lista.copy(enPapelera = 12), 0, AccionesDeGastos(alAbrirPapelera = { papelera++ })) } }
        compose.onRoot().captureRoboImage("build/capturas/gastos-papelera-letra-200.png")
        compose.onNodeWithContentDescription("Papelera, 12 gastos").performTouchInput { click(center) }
        assertEquals(1, papelera)
    }

    @Test
    fun sinElViajeBajadoNingunaPestanaAfirmaNadaYSePuedeProbar() {
        var pruebas = 0
        val sinViaje = GastosEstado(cargando = false, descargando = true, espera = com.eliasgonzalez.cuadernodegastos.pantallas.comun.Espera.SIN_CONEXION)
        compose.setContent { TemaCuaderno { GastosPantalla(sinViaje, 1, AccionesDeGastos(alProbarAhora = { pruebas++ })) } }
        compose.onNodeWithText("fecha de salida", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Todavía falta bajar el viaje", substring = true).assertExists()
        compose.onNodeWithText("Cargar gasto", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Probar ahora").performClick()
        assertEquals(1, pruebas)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1000dp-h625dp-xxhdpi")
    fun enTabletApaisadaLaListaYElPanelDelGastoElegidoSeVenJuntos() {
        var abierto = ""
        compose.setContent {
            TemaCuaderno {
                GastosPantalla(lista, 0, AccionesDeGastos(alAbrirGasto = { abierto = it }), elegido = "2", panel = { androidx.compose.material3.Text("PANEL DEL GASTO 2") })
            }
        }
        compose.onNodeWithText("PANEL DEL GASTO 2").assertIsDisplayed()
        compose.onNodeWithText("Almuerzo en familia", useUnmergedTree = true).assertIsDisplayed()
        // la fila elegida se anuncia como seleccionada (y solo ella)
        compose.onNode(androidx.compose.ui.test.isSelected() and androidx.compose.ui.test.hasText("Peaje", substring = true)).assertExists()
        compose.onNode(androidx.compose.ui.test.isSelected() and androidx.compose.ui.test.hasText("Supermercado", substring = true)).assertDoesNotExist()
        // las pestañas laterales siguen a la vista
        compose.onNodeWithText("Plata").assertIsDisplayed()
        // tocar otra fila avisa cuál (la ruta decide qué panel mostrar)
        compose.onNodeWithText("Supermercado", useUnmergedTree = true).performClick()
        assertEquals("3", abierto)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1000dp-h625dp-xxhdpi")
    fun sinGastoElegidoElPanelExplicaQueHacer() {
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 0, AccionesDeGastos(), panel = { SinGastoElegido() }) } }
        compose.onNodeWithText("Elegí un gasto de la lista para verlo acá").assertIsDisplayed()
    }

    @Test
    fun enPantallaAngostaNoHayPanel() {
        compose.setContent { TemaCuaderno { GastosPantalla(lista, 0, AccionesDeGastos()) } }
        compose.onNodeWithText("Elegí un gasto de la lista para verlo acá").assertDoesNotExist()
        // sin panel ninguna fila lleva la marca de seleccionada (el lector no anuncia «no seleccionado» en cada una)
        for (t in listOf("Almuerzo en familia", "Peaje", "Supermercado", "Cataratas")) {
            compose.onNode(androidx.compose.ui.test.isSelected() and androidx.compose.ui.test.hasText(t, substring = true)).assertDoesNotExist()
        }
    }
}
