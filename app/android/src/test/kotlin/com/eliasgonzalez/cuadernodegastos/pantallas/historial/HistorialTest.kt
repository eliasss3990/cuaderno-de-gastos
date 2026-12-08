package com.eliasgonzalez.cuadernodegastos.pantallas.historial

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.CambioDeHistorial
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Categoria
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.EntradaDeHistorial
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoDeHoy
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.HistorialDelGasto
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class HistorialTest {
    @get:Rule
    val compose = createComposeRule()

    private val zona = ZoneId.of("America/Asuncion")
    private val brl = Moneda("BRL", 2, "R$")
    private val mama = Integrante("i1", "Mamá", "#E8743B", "🦊", false)
    private fun ms(dia: Int, hora: Int, min: Int) = ZonedDateTime.of(2027, 2, dia, hora, min, 0, 0, zona).toInstant().toEpochMilli()
    private val ahora = ms(18, 15, 0)

    private fun historial(vararg e: EntradaDeHistorial) = HistorialDelGasto(
        GastoDeHoy(
            Gasto(id = "g", montoMinor = 13750, moneda = "BRL", categoriaId = "c1", cuandoOcurrio = 0, diaImputado = "2027-02-18", concepto = "Almuerzo en familia", lugar = null, metodoPago = null, aliasTarjeta = null, nota = null, eliminado = false, autor = "i1", sinConfirmar = false),
            Categoria("c1", "Comida", "#000", "🍽️", false), mama,
        ),
        brl, mapOf("BRL" to brl), "America/Asuncion", mapOf("c1" to "🍽️ Comida"), e.toList(),
    )

    private fun texto(c: CambioDeHistorial, autor: Integrante? = mama) =
        ArmadoDeHistorial.armar(historial(EntradaDeHistorial(autor, ms(18, 13, 55), c)), ahora).filas.single().frase.joinToString("") { it.texto }

    @Test
    fun diceQuienCambioQueDeQueAQue() {
        assertEquals("Mamá creó el gasto", texto(CambioDeHistorial.Creado))
        assertEquals("Mamá cambió Lugar: «Do Porto» → «Restaurante Do Porto»", texto(CambioDeHistorial.Campo("lugar", JsonPrimitive("Do Porto"), JsonPrimitive("Restaurante Do Porto"))))
        assertEquals("Mamá cambió Monto: «R$\u00a0137,50» → «R$\u00a0150,00»".replace("\u00a0", " "), texto(CambioDeHistorial.Campo("monto_minor", JsonPrimitive(13750), JsonPrimitive(15000))).replace("\u00a0", " "))
        assertEquals("Mamá cambió Categoría: «🍽️ Comida» → «🛒 Super»".replace("🛒 Super", "c2"), texto(CambioDeHistorial.Campo("categoria_id", JsonPrimitive("c1"), JsonPrimitive("c2"))))
        assertEquals("Mamá agregó Nota: «sin sal»", texto(CambioDeHistorial.Campo("nota", null, JsonPrimitive("sin sal"))))
        assertEquals("Mamá quitó Nota", texto(CambioDeHistorial.Campo("nota", JsonPrimitive("sin sal"), null)))
    }

    @Test
    fun laUbicacionLaPapeleraYLosComprobantes() {
        assertEquals("Mamá agregó la ubicación (±12 m)", texto(CambioDeHistorial.PonerUbicacion(false, 12.0)))
        assertEquals("Mamá cambió la ubicación", texto(CambioDeHistorial.PonerUbicacion(true, null)))
        assertEquals("Mamá quitó la ubicación", texto(CambioDeHistorial.QuitarUbicacion))
        assertEquals("Mamá envió el gasto a la papelera", texto(CambioDeHistorial.Papelera))
        assertEquals("Mamá agregó un comprobante", texto(CambioDeHistorial.ComprobanteAgregado))
        assertEquals("Alguien cambió algo del gasto", texto(CambioDeHistorial.SinDetalle, autor = null))
    }

    @Test
    fun laHoraSeDiceComoHoyAyerOLaFecha() {
        assertEquals("Hoy 13:55", ArmadoDeHistorial.cuando(ms(18, 13, 55), ahora, zona))
        assertEquals("Ayer 20:10", ArmadoDeHistorial.cuando(ms(17, 20, 10), ahora, zona))
        assertEquals("15 feb 09:05", ArmadoDeHistorial.cuando(ms(15, 9, 5), ahora, zona).replace("febrero", "feb"))
    }

    @Test
    fun laPantallaMuestraElGastoYCadaFila() {
        val e = ArmadoDeHistorial.armar(historial(EntradaDeHistorial(mama, ms(18, 13, 55), CambioDeHistorial.Papelera), EntradaDeHistorial(mama, ms(18, 13, 48), CambioDeHistorial.Creado)), ahora)
        compose.setContent { TemaCuaderno { HistorialPantalla(e) } }
        compose.onNodeWithText("Almuerzo en familia", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Mamá creó el gasto").assertIsDisplayed()
        compose.onNodeWithText("Hoy 13:48").assertIsDisplayed()
    }
}
