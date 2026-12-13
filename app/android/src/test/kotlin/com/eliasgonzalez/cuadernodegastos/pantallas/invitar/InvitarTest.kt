package com.eliasgonzalez.cuadernodegastos.pantallas.invitar

import com.eliasgonzalez.cuadernodegastos.red.Familia
import com.eliasgonzalez.cuadernodegastos.red.CelularDelViaje
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.eliasgonzalez.cuadernodegastos.red.Invitacion
import com.eliasgonzalez.cuadernodegastos.red.Rechazo
import com.eliasgonzalez.cuadernodegastos.red.Resultado
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
class InvitarTest {
    @get:Rule
    val compose = createComposeRule()
    private val hilo = UnconfinedTestDispatcher()

    @Before
    fun antes() = Dispatchers.setMain(hilo)

    @After
    fun despues() = Dispatchers.resetMain()

    @Test
    fun pideElCodigoDiceCuantoLeQuedaYCadaFalla() {
        var respuesta: Resultado<Invitacion>? = Resultado.Ok(Invitacion("K7M49XQ2", 86_400_000))
        var ahora = 0L
        val v = InvitarViewModel({ "Brasil" to "Mamá" }, { respuesta }, { ahora }, hilo)
        assertEquals(listOf("Brasil", "Mamá", "K7M49XQ2", "vence en 24 h"), v.estado.value.let { listOf(it.viaje, it.reemplazaA, it.codigo, it.vence) })
        ahora = 86_400_000 - 5 * 60_000
        v.alPasarElTiempo()
        assertEquals("vence en 5 min", v.estado.value.vence)
        assertEquals("vencido", venceEn(0, 1))
        for ((r, f) in listOf(
            Resultado.SinConexion to FalloAlInvitar.SIN_CONEXION,
            Resultado.AppDesactualizada to FalloAlInvitar.APP_VIEJA,
            Resultado.Rechazado(Rechazo.DEMASIADAS_INVITACIONES, null) to FalloAlInvitar.DEMASIADAS,
            Resultado.Rechazado(Rechazo.SOLO_ORGANIZADOR, null) to FalloAlInvitar.SOLO_ORGANIZADOR,
            null to FalloAlInvitar.OTRO,
        )) {
            respuesta = r
            v.pedir(true)
            assertEquals(f, v.estado.value.fallo)
            // el código anterior sigue a la vista
            assertEquals("K7M49XQ2", v.estado.value.codigo)
        }
    }

    @Test
    fun seEnteraCuandoUsanElCodigoQueMuestraYNoOtro() {
        val usados = kotlinx.coroutines.flow.MutableStateFlow(mapOf(1L to "Otro"))
        val v = InvitarViewModel({ "Brasil" to null }, { Resultado.Ok(Invitacion("K7M49XQ2", 86_400_000)) }, { 0L }, hilo, usados = usados)
        assertEquals(null, v.estado.value.usadoPor)
        usados.value = usados.value + (86_400_000L to "Ana")
        assertEquals("Ana", v.estado.value.usadoPor)
    }

    @Test
    fun muestraElCodigoEnQrYEnGrande() {
        val compartidos = mutableListOf<String>()
        compose.setContent { TemaCuaderno { InvitarPantalla(InvitarEstado(pidiendo = false, codigo = "K7M49XQ2", vence = "vence en 23 h 58 min"), AccionesDeInvitar(alCompartir = { compartidos += it })) } }
        compose.onRoot().captureRoboImage("build/capturas/invitar.png")
        compose.onNodeWithContentDescription("Código QR de la invitación").assertExists()
        compose.onNodeWithText("K7M4-9XQ2").assertExists()
        compose.onNodeWithText("Compartir código").performScrollTo().performClick()
        assertEquals(listOf("K7M49XQ2"), compartidos)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun conLetraAlDoble() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.setContent { TemaCuaderno { InvitarPantalla(InvitarEstado(pidiendo = false, codigo = "K7M49XQ2", vence = "vence en 5 min", reemplazaA = "Mamá"), AccionesDeInvitar()) } }
        compose.onRoot().captureRoboImage("build/capturas/invitar-letra-200.png")
        compose.onNodeWithText("Compartir código").performScrollTo().assertExists()
    }

    @Test
    fun elCodigoVigenteSeReutilizaHastaQueAlguienSeSumeOSePidaOtro() {
        var ahora = 0L
        var celulares = listOf("a")
        var sinRed = false
        var pedidos = 0
        val codigos = CodigosVigentes { ahora }
        fun obtener(forzar: Boolean = false, destino: String = "v") = (
            codigos.obtener(
                destino, forzar,
                { if (sinRed) Resultado.SinConexion else Resultado.Ok(Familia(celulares.map { CelularDelViaje(it, it, "x", null, 0, 0, false) }, 0, 0)) },
                { if (sinRed) Resultado.SinConexion else Resultado.Ok(Invitacion("C${++pedidos}", ahora + 86_400_000)) },
            ) as? Resultado.Ok
            )?.valor?.codigo
        repeat(7) { assertEquals("C1", obtener()) }
        sinRed = true
        assertEquals("C1", obtener())
        sinRed = false
        assertEquals("C2", obtener(destino = "reemplazo"))
        celulares = listOf("a", "b")
        assertEquals("C3", obtener())
        assertEquals("C4", obtener(forzar = true))
        // con menos de una hora por delante ya no se reutiliza
        ahora += 86_400_000 - 3_600_000
        assertEquals("C5", obtener())
    }

    @Test
    fun unCodigoVencidoNoSeMuestraNiSeComparte() {
        compose.setContent { TemaCuaderno { InvitarPantalla(InvitarEstado(pidiendo = false, codigo = "K7M49XQ2", vence = "vencido", vencido = true, esReemplazo = true), AccionesDeInvitar()) } }
        compose.onNodeWithText("K7M4-9XQ2").assertDoesNotExist()
        compose.onNodeWithText("Compartir código").assertDoesNotExist()
        compose.onNodeWithText("Volver a invitar").assertExists()
        compose.onNodeWithText("Código nuevo").assertExists()
    }

    @Test
    fun siNoSePuedeVerLaFamiliaSoloSinConexionValeElAnteriorYUnoNuevoReemplazaAlViejo() {
        var vista: Resultado<Familia> = Resultado.Ok(Familia(emptyList(), 0, 0))
        var pedidos = 0
        val codigos = CodigosVigentes { 0 }
        fun obtener(forzar: Boolean = false) = (codigos.obtener("v", forzar, { vista }, { Resultado.Ok(Invitacion("C${++pedidos}", 86_400_000)) }) as Resultado.Ok).valor.codigo
        assertEquals("C1", obtener())
        // otra falla (no es falta de red): no se sabe si se usó
        vista = Resultado.Rechazado(Rechazo.OTRO, null)
        assertEquals("C2", obtener())
        // y el viejo ya no vuelve
        vista = Resultado.SinConexion
        assertEquals("C3", obtener())
    }

    @Test
    fun paraCompartirSeDiceHastaCuandoConDiaYHora() {
        assertEquals("el jueves 18 a las 14:32", hastaCuando(1_802_971_920_000L, java.time.ZoneId.of("America/Asuncion")))
    }
}
