package com.eliasgonzalez.cuadernodegastos.pantallas.categorias

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import com.github.takahirom.roborazzi.captureRoboImage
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
class CategoriasTest {
    @get:Rule
    val compose = createComposeRule()

    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private val cambios = MutableStateFlow(0L)
    private var n = 0
    private var bien = true
    private var ids = 0

    private fun procesar(op: (String, String) -> Operacion) {
        n++
        Ingesta(almacen) { ahora }.procesar(op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))))
    }

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        procesar { id, m -> Operacion(id, "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1) }
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun vm() = CategoriasViewModel({ LectorDelViaje(almacen) }, cambios, { c: List<CambioDePlan> ->
        if (bien) {
            c.forEach { x -> procesar(x::operacion) }
            cambios.value++
        }
        bien
    }, { "018f3a6e-4000-7000-8000-00000000000${++ids}" }, hilo)

    @Test
    fun crearRepetirArchivarYRecuperar() {
        val v = vm()
        v.alNueva()
        v.alGuardar()
        assertEquals(R.string.categoria_falta_nombre, v.estado.value.hoja!!.error)
        v.alCambiarNombre("Comida")
        bien = false
        v.alGuardar()
        assertEquals(R.string.categoria_no_se_guardo, v.estado.value.hoja!!.error)
        bien = true
        v.alGuardar()
        assertEquals(null, v.estado.value.hoja)
        assertEquals(listOf("Comida", "Otro"), v.estado.value.activas.map { it.nombre })
        v.alNueva()
        v.alCambiarNombre("comida ")
        v.alGuardar()
        assertEquals(R.string.categoria_repetida, v.estado.value.hoja!!.error)
        v.alDescartar()
        v.alAbrir("018f3a6e-4000-7000-8000-000000000001")
        v.alArchivar()
        assertEquals(listOf("Comida"), v.estado.value.archivadas.map { it.nombre })
        v.alRecuperar("018f3a6e-4000-7000-8000-000000000001")
        assertEquals(emptyList<String>(), v.estado.value.archivadas.map { it.nombre })
    }

    @Test
    fun recuperarNoDejaDosConElMismoNombre() {
        var id = 0
        val v = CategoriasViewModel({ LectorDelViaje(almacen) }, cambios, { c: List<CambioDePlan> -> c.forEach { x -> procesar(x::operacion) }; cambios.value++; true }, { "018f3a6e-4000-7000-8000-00000000000${++id}" }, hilo)
        v.alNueva()
        v.alCambiarNombre("Súper")
        v.alGuardar()
        v.alAbrir("018f3a6e-4000-7000-8000-000000000001")
        v.alArchivar()
        assertEquals(R.string.categoria_archivada, v.estado.value.mensaje)
        v.alNueva()
        v.alCambiarNombre("super")
        v.alGuardar()
        v.alRecuperar("018f3a6e-4000-7000-8000-000000000001")
        assertEquals(R.string.categoria_recuperar_repetida, v.estado.value.mensaje)
        assertEquals(1, v.estado.value.archivadas.size)
    }

    @Test
    fun cerrarConCambiosPreguntaYUnaNuevaArrancaSinRepetirEmoji() {
        val v = vm()
        v.alNueva()
        assertEquals(true, v.estado.value.hoja!!.emoji != "📦")
        v.alCerrarHoja()
        assertEquals(null, v.estado.value.hoja)
        v.alNueva()
        v.alCambiarNombre("Algo")
        v.alCerrarHoja()
        assertEquals(true, v.estado.value.hoja!!.preguntar)
        v.alSeguirEditando()
        assertEquals(false, v.estado.value.hoja!!.preguntar)
        v.alCerrarHoja()
        v.alDescartar()
        assertEquals(null, v.estado.value.hoja)
    }

    @Test
    fun losErroresSeVenDondeCorrespondeYArchivarNombraLoGuardado() {
        val hoja = androidx.compose.runtime.mutableStateOf(HojaDeCategoria("a", "Nafta", "⛽", "#FDE3D3", nombreGuardado = "Comida", hayCambios = true, error = R.string.categoria_no_se_guardo))
        compose.setContent { TemaCuaderno { ContenidoDeLaHoja(hoja.value, AccionesDeCategorias()) } }
        compose.onNodeWithText("No se pudo guardar. Puede que el viaje ya haya terminado.").assertExists()
        compose.onNodeWithText("Archivar esta categoría").performScrollTo().performClick()
        compose.onNodeWithText("¿Archivar «Comida»?").assertExists()
        compose.onNodeWithText("Lo que cambiaste acá sin guardar se pierde.", substring = true).assertExists()
        compose.onNodeWithText("Conservar").performClick()
        hoja.value = hoja.value.copy(error = R.string.categoria_repetida)
        compose.onNodeWithContentDescription("Ya hay una categoría con ese nombre.").assertExists()
    }

    @Test
    fun enUnaCopiaNoSeInvitaATocar() {
        compose.setContent { TemaCuaderno { CategoriasPantalla(CategoriasEstado(cargando = false, activas = listOf(CategoriaEnLista("a", "Comida", "🍽️", "#FDE3D3", 0, false))), AccionesDeCategorias(), soloLectura = true) } }
        compose.onNodeWithText("Arrastrá las rayitas", substring = true).assertDoesNotExist()
    }

    @Test
    fun arrastrarDesdeElAgarreReordenaYEnUnaCopiaNoHayAgarre() {
        val tres = listOf("a" to "Uno", "b" to "Dos", "c" to "Tres").map { CategoriaEnLista(it.first, it.second, "🎁", "#FFF0CC", 0, false) }
        var quedo = emptyList<String>()
        val copia = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { TemaCuaderno { CategoriasPantalla(CategoriasEstado(cargando = false, activas = tres), AccionesDeCategorias(alReordenar = { quedo = it }), soloLectura = copia.value) } }
        compose.onNodeWithContentDescription("Mover Uno").performTouchInput {
            down(center)
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, 60f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("b", "c", "a"), quedo)
        assertEquals(listOf("b", "a", "c"), mover(listOf("a", "b", "c"), 0, 1))
        copia.value = true
        compose.onNodeWithContentDescription("Mover Uno").assertDoesNotExist()
    }

    @Test
    fun moverOfreceDeshacerYNoSePierdeUnSegundoMovimiento() {
        val v = vm()
        v.alNueva()
        v.alCambiarNombre("Comida")
        v.alGuardar()
        val antes = v.estado.value.activas.map { it.id }
        v.alMover(antes.first(), 1)
        assertEquals(antes.reversed(), v.estado.value.activas.map { it.id })
        assertEquals(R.string.categoria_orden_cambiado, v.estado.value.mensaje)
        v.alDeshacerOrden()
        assertEquals(antes, v.estado.value.activas.map { it.id })
        assertEquals(R.string.categoria_orden_deshecho, v.estado.value.mensaje)
        bien = false
        v.alMover(antes.first(), 1)
        assertEquals(1, v.estado.value.fallosDeOrden)
        assertEquals(antes, v.estado.value.activas.map { it.id })
    }

    @Test
    fun variosMovimientosSeguidosSeDeshacenJuntosYNingunoSePierde() {
        val lento = kotlinx.coroutines.test.StandardTestDispatcher()
        var demorar = false
        val despacho = object : kotlinx.coroutines.CoroutineDispatcher() {
            override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) {
                if (demorar) lento.dispatch(context, block) else block.run()
            }
        }
        val v = CategoriasViewModel({ LectorDelViaje(almacen) }, cambios, { c: List<CambioDePlan> ->
            c.forEach { x -> procesar(x::operacion) }
            cambios.value++
            true
        }, { "018f3a6e-4000-7000-8000-00000000000${++ids}" }, despacho)
        for (nombre in listOf("Aaa", "Bbb")) {
            v.alNueva()
            v.alCambiarNombre(nombre)
            v.alGuardar()
        }
        val antes = v.estado.value.activas.map { it.id }
        demorar = true
        // el segundo llega mientras el primero todavía se guarda
        v.alReordenar(listOf(antes[1], antes[0], antes[2]))
        v.alReordenar(listOf(antes[1], antes[2], antes[0]))
        demorar = false
        lento.scheduler.advanceUntilIdle()
        assertEquals(listOf(antes[1], antes[2], antes[0]), v.estado.value.activas.map { it.id })
        v.alDeshacerOrden()
        assertEquals(antes, v.estado.value.activas.map { it.id })
    }

    @Test
    fun loQueLlegaDeOtroCelularDuranteElArrastreNoSeGuardaComoPropio() {
        assertEquals(listOf("a", "b", "nueva", "otro"), conLasDeAhora(listOf("a", "b", "otro"), listOf("a", "b", "nueva", "otro")))
        assertEquals(listOf("b", "a", "nueva", "otro"), conLasDeAhora(listOf("b", "a", "otro"), listOf("a", "b", "nueva", "otro")))
        val dos = listOf("a" to "Uno", "b" to "Dos").map { CategoriaEnLista(it.first, it.second, "🎁", "#FFF0CC", 0, false) }
        val filas = androidx.compose.runtime.mutableStateOf(dos)
        var guardados = 0
        compose.setContent { TemaCuaderno { CategoriasPantalla(CategoriasEstado(cargando = false, activas = filas.value), AccionesDeCategorias(alReordenar = { guardados++ })) } }
        // se toma "Uno" y se mueve apenas; mientras, llega una nueva
        compose.onNodeWithContentDescription("Mover Uno").performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(0f, 40f))
        }
        compose.runOnIdle { filas.value = dos + CategoriaEnLista("c", "Tres", "🎁", "#FFF0CC", 0, false) }
        compose.onNodeWithContentDescription("Mover Uno").performTouchInput {
            moveBy(androidx.compose.ui.geometry.Offset(0f, 2f))
            up()
        }
        compose.runOnIdle { assertEquals(0, guardados) }
    }

    @Test
    fun enLaHojaSeSubeYBajaSinArrastrar() {
        var movido = 0
        compose.setContent { TemaCuaderno { ContenidoDeLaHoja(HojaDeCategoria("a", "Comida", "🍽️", "#FDE3D3"), AccionesDeCategorias(alMover = { _, n -> movido = n }), lugar = 0, cuantas = 2) } }
        compose.onNodeWithText("Ahora está 1.ª de 2").assertExists()
        compose.onNodeWithText("Subir").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Bajar").performClick()
        assertEquals(1, movido)
    }

    @Test
    fun laListaYQueOtroNoSeArchiva() {
        val estado = CategoriasEstado(cargando = false, activas = listOf(CategoriaEnLista("a", "Comida", "🍽️", "#FDE3D3", 5, false), CategoriaEnLista("otro", "Otro", "📦", "#EEE8D8", 1, true)), archivadas = listOf(CategoriaEnLista("b", "Vieja", "🎁", "#FFF0CC", 0, false)))
        var recuperada = ""
        compose.setContent { TemaCuaderno { CategoriasPantalla(estado, AccionesDeCategorias(alRecuperar = { recuperada = it })) } }
        compose.onRoot().captureRoboImage("build/capturas/categorias.png")
        compose.onNodeWithText("5 gastos").assertExists()
        compose.onNodeWithContentDescription("Recuperar Vieja").performScrollTo().performClick()
        assertEquals("b", recuperada)
    }

    @Test
    fun laHojaPideConfirmacionParaArchivarYNoLoOfreceEnOtro() {
        var archivadas = 0
        val hoja = androidx.compose.runtime.mutableStateOf(HojaDeCategoria("a", "Comida", "🍽️", "#FDE3D3"))
        compose.setContent { TemaCuaderno { ContenidoDeLaHoja(hoja.value, AccionesDeCategorias(alArchivar = { archivadas++ })) } }
        compose.onRoot().captureRoboImage("build/capturas/categoria-hoja.png")
        compose.onNodeWithText("Archivar esta categoría").performScrollTo().performClick()
        compose.onNodeWithText("Archivar").performClick()
        assertEquals(1, archivadas)
        hoja.value = hoja.value.copy(id = "otro", esOtro = true)
        compose.onNodeWithText("Archivar esta categoría").assertDoesNotExist()
    }
}
