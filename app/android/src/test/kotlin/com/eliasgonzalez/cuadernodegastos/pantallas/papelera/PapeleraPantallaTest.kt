package com.eliasgonzalez.cuadernodegastos.pantallas.papelera

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.acortado
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsSelected
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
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
class PapeleraPantallaTest {
    @get:Rule
    val compose = createComposeRule()

    private val papelera = PapeleraEstado(
        cargando = false,
        gastos = listOf(
            BorradoEnPantalla(GastoEnPantalla("1", "🛍️", "#F9DCE8", "Remera", "Feria Ciudad del Este", "🦜 Lu · Mar 16 feb", "₲ 85.000", "PYG", false), "🦊 Mamá"),
            BorradoEnPantalla(GastoEnPantalla("2", "🍽️", "#FDE3D3", "Helado", null, "🐢 Nico · Mié 17 feb", "R$ 8,00", "BRL", false), "🦁 Papá"),
        ),
    )
    private val hechas = mutableListOf<String>()
    private val acciones = AccionesDePapelera(
        alRestaurar = { hechas += "restaurar $it" }, alEliminar = { hechas += "eliminar $it" }, alVaciar = { hechas += "vaciar $it" },
        alAbrirGasto = { hechas += "abrir $it" },
    )

    @Test
    fun restaurarVaDirectoYEliminarPreguntaAntes() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, acciones) } }
        compose.onRoot().captureRoboImage("build/capturas/papelera.png")
        compose.onAllNodesWithText("Restaurar").onFirst().performClick()
        compose.onAllNodesWithText("Eliminar para siempre").onFirst().performClick()
        compose.onNodeWithText("Remera · ₲\u00A085.000. No se puede deshacer.").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(listOf("restaurar 1"), hechas)
        compose.onAllNodesWithText("Eliminar para siempre").onFirst().performClick()
        // el del diálogo es el último con ese texto
        compose.onAllNodesWithText("Eliminar para siempre").onLast().performClick()
        assertEquals(listOf("restaurar 1", "eliminar 1"), hechas)
    }

    @Test
    fun vaciarPreguntaConLaCantidad() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, acciones) } }
        compose.onNodeWithText("Vaciar la papelera…").performClick()
        compose.onNodeWithText("Se eliminan para siempre los 2 gastos de la papelera. No se puede deshacer.").assertExists()
        compose.onNodeWithText("Vaciar la papelera").performClick()
        assertEquals(listOf("vaciar [1, 2]"), hechas)
    }

    @Test
    fun mientrasSeVaciaNoSeTocaNada() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, acciones, vaciando = EstadoDeAccion.EN_CURSO) } }
        compose.onNodeWithText("Vaciando…").assertIsNotEnabled()
        compose.onAllNodesWithText("Restaurar").onFirst().performClick()
        compose.onAllNodesWithText("Eliminar para siempre").onFirst().assertIsNotEnabled()
        assertEquals(emptyList<String>(), hechas)
    }

    @Test
    fun vacia() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(PapeleraEstado(cargando = false), acciones) } }
        compose.onNodeWithText("La papelera está vacía.").assertExists()
        compose.onNodeWithText("Vaciar la papelera…").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraAlDoble() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, acciones) } }
        compose.onRoot().captureRoboImage("build/capturas/papelera-letra-200.png")
    }

    @Test
    fun conMuchosGastosVaciarQuedaFijoAbajo() {
        val muchos = papelera.copy(gastos = List(40) { n -> papelera.gastos[n % 2].let { it.copy(fila = it.fila.copy(id = "g$n")) } })
        compose.setContent { TemaCuaderno { PapeleraPantalla(muchos, acciones) } }
        val antes = compose.onNodeWithText("Vaciar la papelera…").assertIsDisplayed().getUnclippedBoundsInRoot()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        assertEquals(antes, compose.onNodeWithText("Vaciar la papelera…").assertIsDisplayed().getUnclippedBoundsInRoot())
        // arriba de la barra de abajo, donde está el botón de cargar en Hoy y Gastos
        val barra = compose.onNodeWithText("Gastos").getUnclippedBoundsInRoot()
        assertTrue(antes.bottom < barra.top)
    }

    @Test
    fun laBarraDeAbajoLlevaALasPestanas() {
        val idas = mutableListOf<Int>()
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, AccionesDePapelera(alIrA = { idas += it })) } }
        compose.onNodeWithText("Gastos").assertIsSelected()
        compose.onNodeWithText("Hoy").performClick()
        assertEquals(listOf(0), idas)
    }

    @Test
    fun unDiálogoQueSeCerróSoloNoReaparece() {
        val e = mutableStateOf(papelera)
        compose.setContent { TemaCuaderno { PapeleraPantalla(e.value, acciones) } }
        compose.onNodeWithText("Vaciar la papelera…").performClick()
        e.value = PapeleraEstado(cargando = false)
        compose.waitForIdle()
        e.value = papelera
        compose.waitForIdle()
        compose.onNodeWithText("¿Vaciar la papelera?").assertDoesNotExist()
    }

    @Test
    fun vaciaSoloLoQueHabiaAlPreguntar() {
        val e = mutableStateOf(papelera.copy(gastos = papelera.gastos.take(1)))
        compose.setContent { TemaCuaderno { PapeleraPantalla(e.value, acciones) } }
        compose.onNodeWithText("Vaciar la papelera…").performClick()
        e.value = papelera
        compose.onNodeWithText("Se elimina para siempre el gasto de la papelera. No se puede deshacer.").assertExists()
        compose.onNodeWithText("Vaciar la papelera").performClick()
        assertEquals(listOf("vaciar [1]"), hechas)
    }

    @Test
    fun ocupadoLosDosBotonesSeVenDeshabilitadosYHaySeparacionConLetraGrande() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera.copy(gastos = papelera.gastos.take(1)), acciones, enCurso = setOf("1")) } }
        compose.onNodeWithText("Restaurar").assertIsNotEnabled()
        val arriba = compose.onNodeWithText("Restaurar").getUnclippedBoundsInRoot()
        val abajo = compose.onNodeWithText("Eliminar para siempre").assertIsNotEnabled().getUnclippedBoundsInRoot()
        assertTrue(abajo.top - arriba.bottom >= 12.dp)
    }

    @Test
    fun muestraComoVaLaSincronizacion() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera.copy(sincronizacion = "Sin conexión"), acciones) } }
        compose.onNodeWithText("Sin conexión", substring = true).assertExists()
    }

    private fun elAvisoNoTapaElUltimoGasto(aviso: AvisoDeGastos) {
        val muchos = papelera.copy(gastos = List(12) { n -> papelera.gastos[0].let { it.copy(fila = it.fila.copy(id = "g$n")) } })
        compose.setContent { TemaCuaderno { PapeleraPantalla(muchos, acciones, aviso = aviso) } }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(13)
        val boton = compose.onAllNodesWithText("Eliminar para siempre").onLast().getUnclippedBoundsInRoot()
        val cartel = compose.onNodeWithText("Eliminado para siempre:", substring = true).getUnclippedBoundsInRoot()
        assertTrue("$boton $cartel", boton.bottom <= cartel.top)
    }

    @Test
    fun elAvisoNoTapaElUltimoGasto() = elAvisoNoTapaElUltimoGasto(AvisoDeGastos.Eliminado("R$ 8,00", "Helado"))

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun conLetraAlDobleElAvisoTampocoTapa() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        elAvisoNoTapaElUltimoGasto(AvisoDeGastos.Eliminado("₲ 85.000", "Remera"))
    }

    @Test
    fun enElAvisoUnNombreLargoSeAcorta() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, acciones, aviso = AvisoDeGastos.Restaurado("R$ 8,00", "Cena de despedida en el restaurante frente a la playa")) } }
        compose.onNodeWithText("Restaurado: Cena de despedida en el resta… · R$\u00A08,00").assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun conLetraGrandeYSinLugarElTituloQuedaEntero() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera.copy(sincronizacion = "No se pudo enviar"), acciones) } }
        compose.onRoot().captureRoboImage("build/capturas/papelera-angosta.png")
        val titulo = compose.onNodeWithText("Papelera").getUnclippedBoundsInRoot()
        val indicador = compose.onNodeWithText("No se pudo enviar", substring = true).getUnclippedBoundsInRoot()
        // en un renglón y con el indicador debajo
        assertTrue("$titulo", titulo.right - titulo.left > 120.dp && titulo.bottom - titulo.top < 60.dp)
        assertTrue("$titulo $indicador", indicador.top >= titulo.bottom)
    }

    @Test
    @Config(qualifiers = "w900dp-h400dp-xxhdpi")
    fun enHorizontalElAvisoVaALaPardelBoton() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, acciones, aviso = AvisoDeGastos.Eliminado("R$ 8,00", "Helado")) } }
        assertTrue(compose.onNodeWithText("Eliminado para siempre:", substring = true).getUnclippedBoundsInRoot().left > 150.dp)
    }

    @Test
    fun alAcortarUnNombreNoSeParteUnEmoji() {
        val nombre = "a".repeat(28) + "\uD83D\uDE00abc"
        assertEquals("a".repeat(28) + "…", nombre.acortado())
    }

    @Test
    fun conLaPapeleraVaciaElAvisoNoQuedaPegadoALaBarra() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(PapeleraEstado(cargando = false), acciones, aviso = AvisoDeGastos.PapeleraVaciada(2)) } }
        val aviso = compose.onNodeWithText("Se eliminaron 2 gastos").getUnclippedBoundsInRoot()
        val pestana = compose.onNodeWithText("Hoy").getUnclippedBoundsInRoot()
        assertTrue("$aviso $pestana", pestana.top - aviso.bottom >= 30.dp)
    }

    @Test
    @Config(qualifiers = "w900dp-h400dp-xxhdpi")
    fun enHorizontalConLetraGrandeElIndicadorSigueJuntoAlTitulo() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera.copy(sincronizacion = "Sin conexión"), acciones) } }
        val titulo = compose.onNodeWithText("Papelera").getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithText("Sin conexión", substring = true).getUnclippedBoundsInRoot().top < titulo.bottom)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun enPantallaAngostaConLetraAlgoGrandeElIndicadorVaDebajo() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.2f)
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera.copy(sincronizacion = "No se pudo enviar"), acciones) } }
        val titulo = compose.onNodeWithText("Papelera").getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithText("No se pudo enviar", substring = true).getUnclippedBoundsInRoot().top >= titulo.bottom)
    }

    @Test
    fun enSoloLecturaNoSeRestauraNiSeElimina() {
        compose.setContent { TemaCuaderno { PapeleraPantalla(papelera, acciones, soloLectura = true) } }
        compose.onNodeWithText("Remera").assertExists()
        compose.onNodeWithText("Restaurar").assertDoesNotExist()
        compose.onNodeWithText("Eliminar para siempre").assertDoesNotExist()
        compose.onNodeWithText("Vaciar la papelera…").assertDoesNotExist()
    }

    @Test
    fun enLaCopiaLoPendienteDiceQueNoSeSubioYNoHayIndicador() {
        val pendiente = papelera.copy(sincronizacion = "Ya no estás en el viaje", gastos = listOf(papelera.gastos[0].let { it.copy(fila = it.fila.copy(pendiente = true)) }))
        compose.setContent { TemaCuaderno { PapeleraPantalla(pendiente, acciones, soloLectura = true) } }
        compose.onNodeWithText("No se subió", substring = true).assertExists()
        compose.onNodeWithText("Sin enviar", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Ya no estás en el viaje", substring = true).assertDoesNotExist()
    }
}
