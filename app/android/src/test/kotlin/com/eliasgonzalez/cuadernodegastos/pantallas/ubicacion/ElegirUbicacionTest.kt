package com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto.AccionesDeDetalle
import com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto.DetalleEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto.DetallePantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto.UbicacionEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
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
class ElegirUbicacionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun soloSeUsaElPuntoConElMapaALaVistaYSinNadaPendiente() {
        var estado by mutableStateOf(EstadoDelMapa.CARGANDO)
        var falta by mutableStateOf<Falta?>(null)
        var usos = 0
        var reintentos = 0
        compose.setContent { TemaCuaderno { ElegirUbicacionPantalla(estado, falta, AccionesDelMapa(alUsar = { usos++ }, alProbarDeNuevo = { reintentos++ })) { Box(it.background(Tema.colores.pista)) } } }
        compose.onNodeWithText("Usar este punto").assertIsNotEnabled()
        estado = EstadoDelMapa.SIN_MAPA
        compose.onNodeWithText("Probar de nuevo").performClick()
        compose.onNodeWithText("Usar este punto").assertIsNotEnabled()
        estado = EstadoDelMapa.LISTO
        falta = Falta.ACERCAR
        compose.onNodeWithText("Acercá el mapa hasta ver las calles.").assertExists()
        compose.onNodeWithText("Usar este punto").assertIsNotEnabled()
        falta = null
        compose.onNodeWithText("OpenStreetMap", substring = true).assertExists()
        compose.onNodeWithText("Usar este punto").assertIsEnabled().performClick()
        assertEquals(1 to 1, usos to reintentos)
        compose.onRoot().captureRoboImage("build/capturas/elegir-ubicacion.png")
    }

    @Test
    fun noSeGuardaUnPuntoQueNadieEligio() {
        val prestado = com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Coordenadas(1.0, 2.0)
        assertEquals(Falta.ACERCAR, Eleccion.falta(null, prestado, true))
        assertEquals(Falta.ACERCAR, Eleccion.falta(Vista(3.0, 3.0, 5.0), null, false))
        assertEquals(Falta.MOVER, Eleccion.falta(Vista(1.0, 2.00008, 17.0), prestado, false))
        // sin ninguna ubicación en el viaje, acercarse sin mover tampoco elige
        assertEquals(Falta.MOVER, Eleccion.falta(Vista(-25.5, -54.6, 17.0), null, false))
        assertEquals(null, Eleccion.falta(Vista(1.0, 2.001, 17.0), prestado, false))
        assertEquals(null, Eleccion.falta(Vista(1.0, 2.0, 17.0), prestado, true))
        assertEquals(false, Eleccion.movido(Vista(1.0, 2.0, 12.0), prestado, true))
        // unos ocho metros: sobre el punto propio es una corrección
        assertEquals(true, Eleccion.movido(Vista(1.0, 2.00008, 19.0), prestado, true))
    }

    private val gasto = DetalleEstado(cargando = false, monto = "R$ 1,00", subtitulo = "Almuerzo", ubicacion = UbicacionEnPantalla("Tomada por el celular (± 9 m)", "1.0,2.0"))

    @Test
    fun enElDetalleSeCambiaYQuitarPideConfirmacion() {
        var cambios = 0
        var quitadas = 0
        compose.setContent { TemaCuaderno { DetallePantalla(gasto, AccionesDeDetalle(alCambiarUbicacion = { cambios++ }, alQuitarUbicacion = { quitadas++ })) } }
        compose.onRoot().captureRoboImage("build/capturas/detalle-ubicacion.png")
        compose.onNodeWithText("Cambiar").performClick()
        compose.onNodeWithText("Quitar").performClick()
        compose.onNodeWithText("Conservar").performClick()
        assertEquals(1 to 0, cambios to quitadas)
    }

    @Test
    fun sinUbicacionSeOfreceAgregarlaYEnUnaCopiaNo() {
        var copia by mutableStateOf(false)
        compose.setContent { TemaCuaderno { DetallePantalla(gasto.copy(ubicacion = null), AccionesDeDetalle(), soloLectura = copia) } }
        compose.onNodeWithText("Agregar ubicación").assertExists()
        copia = true
        compose.onNodeWithText("Agregar ubicación").assertDoesNotExist()
    }
}
