package com.eliasgonzalez.cuadernodegastos.pantallas.ajustes

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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
class MiPerfilTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private val cambios = MutableStateFlow(0L)
    private var n = 0
    private var bien = true
    private val papa = "018f3a6e-3000-7000-8000-000000000001"
    private val mama = "018f3a6e-3000-7000-8000-000000000002"
    private val mandadas = mutableListOf<CambioDePlan>()

    private fun op(tipo: String, entidad: String, id: String, json: String) {
        n++
        Ingesta(almacen) { ahora }.procesar(Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(json).jsonObject, 1))
    }

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        op("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        op("member.join", "member", papa, """{"apodo":"Papá","color":"#E8743B","emoji":"🦁","es_organizador":1}""")
        op("member.join", "member", mama, """{"apodo":"Mamá","color":"#1F4E79","emoji":"🦊","es_organizador":0}""")
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = MiPerfilViewModel({ LectorDelViaje(almacen) }, cambios, { papa }, { c: List<CambioDePlan> ->
        if (bien) {
            mandadas += c
            c.forEach { x -> op(x.tipo, x.entidad, x.entidadId, x.payload.toString()) }
            cambios.value++
        }
        bien
    }, hilo)

    @Test
    fun laFilaMuestraComoSeVeLaPersona() {
        val e = vm().estado.value
        assertEquals(listOf("🦁", "Papá"), listOf(e.perfil?.emoji, e.perfil?.apodo))
    }

    @Test
    fun guardaSoloLoQueCambioYSinCambiosNoMandaNada() {
        val v = vm()
        v.alAbrir()
        assertEquals(setOf("🦊"), v.estado.value.hoja!!.ocupados)
        // sin tocar nada se cierra de una
        v.alCerrar()
        assertEquals(null, v.estado.value.hoja)
        v.alAbrir()
        v.alGuardar()
        assertEquals(emptyList<CambioDePlan>(), mandadas)
        v.alAbrir()
        v.alCambiarApodo(" Papi ")
        v.alElegirEmoji("🐼")
        v.alCerrar()
        assertEquals(true, v.estado.value.hoja!!.preguntar)
        v.alSeguirEditando()
        bien = false
        v.alGuardar()
        assertEquals(R.string.perfil_no_se_guardo, v.estado.value.hoja!!.error)
        bien = true
        v.alGuardar()
        assertEquals(null, v.estado.value.hoja)
        assertEquals(setOf("apodo", "emoji"), mandadas.single().payload.keys)
        assertEquals(listOf("🐼", "Papi"), v.estado.value.perfil!!.let { listOf(it.emoji, it.apodo) })
    }

    @Test
    fun noDejaApodoVacioNiRepetidoNiUnEmojiDeOtro() {
        val v = vm()
        v.alAbrir()
        v.alCambiarApodo("   ")
        v.alGuardar()
        assertEquals(R.string.perfil_falta_apodo, v.estado.value.hoja!!.error)
        v.alCambiarApodo("mama")
        v.alGuardar()
        assertEquals(R.string.perfil_apodo_repetido, v.estado.value.hoja!!.error)
        // un emoji ocupado ni se elige
        v.alCambiarApodo("Papá")
        v.alElegirEmoji("🦊")
        assertEquals("🦁", v.estado.value.hoja!!.emoji)
        assertEquals(emptyList<CambioDePlan>(), mandadas)
    }

    @Test
    fun otroIntegranteSeQuedaConElEmojiMientrasSeEditaYSeAvisa() {
        val v = vm()
        v.alAbrir()
        v.alElegirEmoji("🐼")
        op("member.update", "member", mama, """{"emoji":"🐼"}""")
        v.alGuardar()
        assertEquals(R.string.perfil_emoji_ocupado, v.estado.value.hoja!!.error)
        assertEquals(emptyList<CambioDePlan>(), mandadas)
        // la hoja se pone al día: el emoji tomado se apaga y vuelve al propio (el error no se repite)
        val h = v.estado.value.hoja!!
        assertEquals(true to "🦁", ("🐼" in h.ocupados) to h.emoji)
        v.alElegirEmoji("🐼")
        assertEquals("🦁", v.estado.value.hoja!!.emoji)
    }

    @Test
    fun unSegundoToqueAlAbrirNoPisaLoEscritoYElApodoNoCortaUnEmoji() {
        val v = vm()
        v.alAbrir()
        v.alCambiarApodo("Pa")
        v.alAbrir()
        assertEquals("Pa", v.estado.value.hoja!!.apodo)
        // 39 letras y un emoji de dos unidades: no cabe entero, y no se corta a la mitad
        v.alCambiarApodo("a".repeat(39) + "🦁🦁")
        assertEquals("a".repeat(39), v.estado.value.hoja!!.apodo)
    }

    @Test
    fun unEmojiOcupadoSeAnuncioDeshabilitado() {
        val h = HojaDePerfil("Papá", "🦁", "#E8743B", setOf("🦊"), listOf("🦁", "🦊"))
        compose.setContent { TemaCuaderno { HojaDeMiPerfil(h, AccionesDeMiPerfil()) } }
        compose.onNodeWithContentDescription("🦊: ya lo eligió otro integrante").assertIsNotEnabled()
        compose.onNodeWithContentDescription("🦁: ya lo eligió otro integrante").assertDoesNotExist()
    }

    @Test
    fun enLaPantallaDeAjustesLaFilaAbreLaHoja() {
        var abrio = 0
        compose.setContent {
            TemaCuaderno {
                AjustesPantalla(AjustesEstado(), AccionesDeAjustes(), miPerfil = MiPerfilEstado(PerfilEnPantalla("🦁", "#FFE2B8", "Papá")), accionesDePerfil = AccionesDeMiPerfil(alAbrir = { abrio++ }))
            }
        }
        compose.onNodeWithText("Papá").performClick()
        assertEquals(1, abrio)
    }
}
