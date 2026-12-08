package com.eliasgonzalez.cuadernodegastos.pantallas.unirse

import com.eliasgonzalez.cuadernodegastos.Enlaces

import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.red.Perfil
import com.eliasgonzalez.cuadernodegastos.red.Rechazo
import com.eliasgonzalez.cuadernodegastos.red.Resultado
import com.eliasgonzalez.cuadernodegastos.viajes.AltaDeViaje
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnirseViewModelTest {
    private val hilo = UnconfinedTestDispatcher()
    private var respuesta: AltaDeViaje = AltaDeViaje.Lista("v1")
    private val pedidos = mutableListOf<Pair<String, Perfil>>()
    private lateinit var vm: UnirseViewModel

    /** A qué viaje pidió entrar (la pantalla navega con eso). */
    private val entradas get() = listOfNotNull(vm.estado.value.entrarA)

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        vm = UnirseViewModel({ c, p -> pedidos += c to p; respuesta }, "Pixel 9", hilo)
    }

    @After
    fun despues() = Dispatchers.resetMain()

    private fun cargar() {
        vm.alCambiarCodigo("k7m4-9xq2")
        vm.alCambiarApodo("  Lu ")
        vm.alElegirEmoji(3)
    }

    @Test
    fun conTodoCargadoSeUneConElPerfilElegidoYEntraAlViaje() {
        cargar()
        vm.alUnirse()
        // el código en mayúsculas y el color que va con el emoji (el 3 de la lista)
        assertEquals(listOf("K7M4-9XQ2" to Perfil("Pixel 9", "Lu", com.eliasgonzalez.cuadernodegastos.pantallas.comun.Perfiles.colores[3], "🦜")), pedidos)
        assertEquals(listOf("v1"), entradas)
    }

    @Test
    fun sinCodigoNiNombreMarcaLosDosEnSuCampoYNoLlama() {
        vm.alCambiarApodo("   ")
        vm.alUnirse()
        assertEquals(mapOf("codigo" to R.string.unirse_falta_codigo, "apodo" to R.string.unirse_falta_nombre), vm.estado.value.errores)
        vm.alCambiarCodigo("X")
        assertEquals(setOf("apodo"), vm.estado.value.errores.keys)
        assertNull(vm.estado.value.mensaje)
        assertEquals(emptyList<Any>(), pedidos)
    }

    @Test
    fun unaFallaSeMuestraYSePuedeVolverAIntentar() {
        respuesta = AltaDeViaje.Fallo(Resultado.Rechazado(Rechazo.CODIGO_INVALIDO, "x"))
        cargar()
        vm.alUnirse()
        // el código que no sirve va en su campo, no como aviso general
        assertEquals(mapOf("codigo" to R.string.alta_codigo_invalido), vm.estado.value.errores)
        assertNull(vm.estado.value.mensaje)
        assertFalse(vm.estado.value.enviando)
        assertEquals(emptyList<String>(), entradas)
        respuesta = AltaDeViaje.Fallo(Resultado.Incierto)
        vm.alUnirse()
        assertEquals(R.string.alta_incierta, vm.estado.value.mensaje)
        respuesta = AltaDeViaje.Fallo(Resultado.SinConexion)
        vm.alUnirse()
        assertEquals(R.string.alta_sin_conexion, vm.estado.value.mensaje)
    }

    @Test
    fun siYaEstabaEntraSinAviso() {
        respuesta = AltaDeViaje.YaEstaba("v2")
        cargar()
        vm.alUnirse()
        assertNull(vm.estado.value.mensaje)
        assertEquals(listOf("v2"), entradas)
    }

    @Test
    fun mientrasEnviaNoManda2Veces() {
        val hiloLento = kotlinx.coroutines.test.StandardTestDispatcher()
        val lento = UnirseViewModel({ c, p -> pedidos += c to p; respuesta }, "Pixel", hiloLento)
        lento.alCambiarCodigo("X")
        lento.alCambiarApodo("Lu")
        lento.alUnirse()
        lento.alUnirse()
        assertEquals(true, lento.estado.value.enviando)
        assertEquals(emptyList<Any>(), pedidos)
        // al terminar, una sola llamada aunque se haya tocado dos veces
        hiloLento.scheduler.advanceUntilIdle()
        assertEquals(1, pedidos.size)
    }

    @Test
    fun elCodigoPegadoConEspaciosQuedaLimpio() {
        vm.alCambiarCodigo(" k7m4 9xq2\n")
        assertEquals("K7M49XQ2", vm.estado.value.codigo)
    }

    @Test
    fun loEscaneadoCompletaElCodigoYLoQueNoSirveSeDice() {
        vm.alEscanear("cuaderno:K7M49XQ2")
        assertEquals("K7M49XQ2", vm.estado.value.codigo)
        vm.alEscanear("https://ejemplo.com")
        assertEquals(com.eliasgonzalez.cuadernodegastos.R.string.unirse_qr_ajeno, vm.estado.value.mensaje)
        assertEquals("K7M49XQ2", vm.estado.value.codigo)
        vm.alEscanear(null)
        assertEquals(com.eliasgonzalez.cuadernodegastos.R.string.unirse_sin_lector, vm.estado.value.mensaje)
    }

    @Test
    fun conElCodigoDeUnEnlaceArrancaEscritoPeroNuncaSeUneSolo() {
        vm = UnirseViewModel({ c, p -> pedidos += c to p; respuesta }, "Pixel 9", hilo, codigoInicial = "K7M49XQ2")
        assertEquals("K7M49XQ2", vm.estado.value.codigo)
        vm.alUnirse()
        // falta el apodo: no pide nada hasta que la persona lo escriba y toque «Unirme»
        assertEquals(emptyList<Pair<String, Perfil>>(), pedidos)
        assertEquals(R.string.unirse_falta_nombre, vm.estado.value.errores["apodo"])
    }

    @Test
    fun sinEnlaceElCodigoArrancaVacio() {
        assertEquals("", vm.estado.value.codigo)
    }

    @Test
    fun unQrConElEnlaceDeLaInvitacionRellenaElCodigo() {
        vm.alEscanear("${Enlaces.SERVIDOR}/unirse#k7m4-9xq2")
        assertEquals("K7M49XQ2", vm.estado.value.codigo)
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun alAbrirseDesdeUnEnlaceSeAvisaDeDondeVino() {
        vm = UnirseViewModel({ c, p -> pedidos += c to p; respuesta }, "Pixel 9", hilo, codigoInicial = "K7M49XQ2")
        assertEquals(listOf(true, false), vm.estado.value.let { listOf(it.llegoPorEnlace, it.enlaceMalo) })
        // abierta a mano no hay aviso
        assertEquals(listOf(false, false), UnirseViewModel({ c, p -> pedidos += c to p; respuesta }, "Pixel 9", hilo).estado.value.let { listOf(it.llegoPorEnlace, it.enlaceMalo) })
    }

    @Test
    fun unEnlaceSinCodigoQueSirvaAbreVacioYLoDice() {
        vm = UnirseViewModel({ c, p -> pedidos += c to p; respuesta }, "Pixel 9", hilo, enlaceMalo = true)
        assertEquals(listOf("", true, true), vm.estado.value.let { listOf(it.codigo, it.llegoPorEnlace, it.enlaceMalo) })
    }
}
