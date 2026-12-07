package com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class DetalleViewModelTest {
    private val hilo = UnconfinedTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private var n = 0
    private val gasto = "018f3a6e-2000-7000-8000-0000000000e1"

    private fun aplicar(tipo: String, entidad: String, id: String, payload: String) {
        n++
        val op = Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 100_000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(payload).jsonObject, 1)
        assertTrue(Ingesta(almacen) { ahora }.procesar(op) is Resultado.Aceptada)
    }

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        aplicar("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"Brasil","zona_horaria":"America/Asuncion","fecha_inicio":"2027-02-15","fecha_fin":"2027-02-28","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        aplicar("expense.create", "expense", gasto, """{"monto_minor":1290,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":1802969280000,"dia_imputado":"2027-02-18"}""")
    }

    @After
    fun despues() = Dispatchers.resetMain()

    @Test
    fun aLaPapeleraUnaSolaVezYSiFallaLoDice() = runTest(hilo) {
        var llamadas = 0
        var respuesta: Resultado? = null
        val vm = DetalleViewModel({ LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { llamadas++; respuesta }, hilo = hilo)
        backgroundScope.launch { vm.estado.collect {} }
        assertEquals("R$ 12,90", vm.estado.value.monto)
        vm.alEnviarAPapelera()
        assertEquals(FalloDeDetalle.PAPELERA to null, vm.fallo.value to vm.enviado.value)
        respuesta = Resultado.Duplicada
        vm.alEnviarAPapelera()
        assertEquals(null, vm.fallo.value)
        assertEquals(gasto to "R$ 12,90", vm.enviado.value)
        // ya mandado: otro toque no manda nada
        vm.alEnviarAPapelera()
        assertEquals(2, llamadas)
    }

    @Test
    fun unGastoQueNoExisteLoDice() = runTest(hilo) {
        val vm = DetalleViewModel({ LectorDelViaje(almacen) }, "018f3a6e-2000-7000-8000-0000000000ff", MutableStateFlow(0L), { null }, hilo = hilo)
        backgroundScope.launch { vm.estado.collect {} }
        assertEquals(true, vm.estado.value.noExiste)
    }

    @Test
    fun restaurarDiceSiNoSePudo() = runTest(hilo) {
        var respuesta: Resultado? = null
        val vm = DetalleViewModel({ LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { null }, restaurar = { respuesta }, hilo = hilo)
        vm.alRestaurar()
        assertEquals(FalloDeDetalle.RESTAURAR, vm.fallo.value)
        respuesta = Resultado.Aceptada(2)
        vm.alRestaurar()
        assertEquals(null, vm.fallo.value)
    }

    @Test
    fun mientrasSeMandaALaPapeleraNoSeVeEnLaPapeleraYRestaurarQuitaElError() = runTest(hilo) {
        val cambios = MutableStateFlow(0L)
        var restauros = 0
        var vm: DetalleViewModel? = null
        vm = DetalleViewModel({ LectorDelViaje(almacen) }, gasto, cambios, {
            aplicar("expense.delete", "expense", gasto, """{"eliminado":1}""")
            cambios.value++
            // durante el registro (antes de volver) el estado nuevo ya llegó: no se dibuja "en la papelera"
            assertEquals(false, vm!!.estado.value.enPapelera)
            Resultado.Aceptada(1)
        }, hilo = hilo)
        backgroundScope.launch { vm.estado.collect {} }
        vm.alEnviarAPapelera()
        assertEquals(false, vm.estado.value.enPapelera)
        // otro detalle del mismo gasto (ya en la papelera): un primer restaurar falla y deja el error; el segundo lo quita
        val otro = DetalleViewModel({ LectorDelViaje(almacen) }, gasto, cambios, { null }, restaurar = { if (restauros++ == 0) null else Resultado.Aceptada(2) }, hilo = hilo)
        otro.alRestaurar()
        assertEquals(FalloDeDetalle.RESTAURAR, otro.fallo.value)
        otro.alRestaurar()
        assertEquals(null, otro.fallo.value)
    }

    @Test
    fun siLaPapeleraSeGuardoYFallóDespuesSeVeQueEstaEnLaPapelera() = runTest(hilo) {
        val cambios = MutableStateFlow(0L)
        val vm = DetalleViewModel({ LectorDelViaje(almacen) }, gasto, cambios, {
            aplicar("expense.delete", "expense", gasto, """{"eliminado":1}""")
            cambios.value++
            throw java.io.IOException("aviso")
        }, hilo = hilo)
        backgroundScope.launch { vm.estado.collect {} }
        vm.alEnviarAPapelera()
        // no salió: lo real se ve (está en la papelera), aunque la emisión llegó mientras salía
        assertEquals(true, vm.estado.value.enPapelera)
    }

    @Test
    fun trasMandarloALaPapeleraSigueEnviandoHastaIrse() = runTest(hilo) {
        val vm = DetalleViewModel({ LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { Resultado.Aceptada(1) }, hilo = hilo)
        backgroundScope.launch { vm.estado.collect {} }
        vm.alEnviarAPapelera()
        // ya salió bien: el botón no vuelve a "Enviar a la papelera" (sería un parpadeo antes de irse)
        assertEquals(com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion.HECHA to (gasto to "R$ 12,90"), vm.accion.value to vm.enviado.value)
    }

    private val foto = "018f3a6e-3000-7000-8000-000000000001"
    private val pdf = "018f3a6e-3000-7000-8000-000000000002"

    private fun adjunto(id: String, mime: String, miniatura: Int) = aplicar("attachment.add", "attachment", id, """{"owner_tipo":"EXPENSE","owner_id":"$gasto","mime":"$mime","bytes":1000,"sha256":"${"ab".repeat(32)}","tiene_miniatura":$miniatura}""")

    @Test
    fun losComprobantesSeListanSeBajanSusMiniaturasYSeAbren() = runTest(hilo) {
        adjunto(foto, "image/jpeg", 1)
        adjunto(pdf, "application/pdf", 0)
        val archivo = java.io.File.createTempFile("min", ".jpg").apply { writeBytes(ByteArray(5)) }
        var abiertos = 0
        val vm = DetalleViewModel(
            { LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { null }, hilo = hilo,
            comprobantes = { LectorDelViaje(almacen).adjuntosDe(it) }, miniatura = { archivo }, abrirComprobante = { abiertos++; com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.Apertura.Lista(archivo) },
            copiaParaVer = { a -> android.net.Uri.parse("content://x/" + a.name) to a },
        )
        backgroundScope.launch { vm.estado.collect {} }
        assertEquals(listOf(foto to false, pdf to true), vm.estado.value.comprobantes.map { it.id to it.esPdf })
        vm.alVerComprobantes(listOf(foto))
        assertEquals(archivo.path, vm.estado.value.comprobantes.first { it.id == foto }.miniatura)
        vm.alAbrirComprobante(foto)
        assertEquals(1, abiertos)
        assertEquals("content://x/" + archivo.name to "image/jpeg", vm.paraVer.value!!.first.toString() to vm.paraVer.value!!.second)
        vm.alAbrirlo()
        assertEquals(null, vm.paraVer.value)
    }

    @Test
    fun sinRedAbrirUnComprobanteLoDiceYQuitarUnoSeReportaSiFalla() = runTest(hilo) {
        adjunto(foto, "image/jpeg", 1)
        var respuesta: Resultado? = null
        val vm = DetalleViewModel(
            { LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { null }, hilo = hilo,
            comprobantes = { LectorDelViaje(almacen).adjuntosDe(it) }, abrirComprobante = { com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.Apertura.SinRed }, quitarComprobante = { respuesta },
        )
        backgroundScope.launch { vm.estado.collect {} }
        vm.alAbrirComprobante(foto)
        assertEquals(com.eliasgonzalez.cuadernodegastos.R.string.comprobante_sin_red, vm.errorDeComprobante.value)
        vm.alQuitarComprobante(foto)
        assertEquals(com.eliasgonzalez.cuadernodegastos.R.string.comprobante_no_se_quito, vm.errorDeComprobante.value)
        respuesta = Resultado.Duplicada
        vm.alQuitarComprobante(foto)
        assertEquals(null, vm.errorDeComprobante.value)
    }

    @Test
    fun siLaCopiaParaElVisorFallaSeDiceYNoSeCaeYUnPngSeAbreComoPng() = runTest(hilo) {
        adjunto(foto, "image/png", 1)
        val archivo = java.io.File.createTempFile("arc", ".png").apply { writeBytes(ByteArray(5)) }
        var falla = true
        val vm = DetalleViewModel(
            { LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { null }, hilo = hilo,
            comprobantes = { LectorDelViaje(almacen).adjuntosDe(it) },
            abrirComprobante = { com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.Apertura.Lista(archivo) },
            // el archivo desapareció o el disco está lleno: la copia lanza
            copiaParaVer = { a -> if (falla) throw java.io.IOException("disco lleno") else android.net.Uri.parse("content://x/1") to a },
        )
        backgroundScope.launch { vm.estado.collect {} }
        vm.alAbrirComprobante(foto)
        assertEquals(com.eliasgonzalez.cuadernodegastos.R.string.comprobante_no_abre, vm.errorDeComprobante.value)
        assertEquals(null, vm.paraVer.value)
        falla = false
        vm.alAbrirComprobante(foto)
        // el visor recibe el tipo del comprobante, no uno inventado
        assertEquals("image/png", vm.paraVer.value!!.second)
    }

    @Test
    fun unaMiniaturaQueNoSePuedeBajarMuestraUnIconoYNoUnSpinnerEterno() = runTest(hilo) {
        adjunto(foto, "image/jpeg", 1)
        adjunto(pdf, "image/jpeg", 0)
        val vm = DetalleViewModel({ LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { null }, hilo = hilo, comprobantes = { LectorDelViaje(almacen).adjuntosDe(it) }, miniatura = { null })
        backgroundScope.launch { vm.estado.collect {} }
        vm.alVerComprobantes(listOf(foto))
        assertEquals(true, vm.estado.value.comprobantes.first { it.id == foto }.fallo)
        // una miniatura que llegó pero no se puede decodificar también
        vm.alRomperseLaMiniatura(pdf)
        assertEquals(true, vm.estado.value.comprobantes.first { it.id == pdf }.fallo)
        // y uno que ni tiene miniatura se sabe desde el principio
        assertEquals(false, vm.estado.value.comprobantes.first { it.id == pdf }.tieneMiniatura)
    }

    @Test
    fun conTresComprobantesNoSeAgregaUnCuarto() = runTest(hilo) {
        for (i in 1..3) adjunto("018f3a6e-3000-7000-8000-00000000010$i", "image/jpeg", 1)
        var preparados = 0
        val vm = DetalleViewModel(
            { LectorDelViaje(almacen) }, gasto, MutableStateFlow(0L), { null }, hilo = hilo,
            comprobantes = { LectorDelViaje(almacen).adjuntosDe(it) },
            preparar = { _, _ -> preparados++; com.eliasgonzalez.cuadernodegastos.adjuntos.ResultadoDePreparar.NoSePudoLeer }, agregarComprobante = { _, _ -> true },
        )
        backgroundScope.launch { vm.estado.collect {} }
        assertEquals(3, vm.estado.value.comprobantes.size)
        vm.alAgregarComprobante(android.net.Uri.parse("content://x/1"))
        assertEquals(0, preparados)
        // y se dice, no se descarta en silencio
        assertEquals(com.eliasgonzalez.cuadernodegastos.R.string.comprobante_lleno, vm.errorDeComprobante.value)
    }

    @Test
    fun uncomprobanteQuitadoYUnoPurgadoNoSeListan() {
        adjunto(foto, "image/jpeg", 1)
        adjunto(pdf, "application/pdf", 0)
        aplicar("attachment.remove", "attachment", foto, """{"quitado":1}""")
        assertEquals(listOf(pdf), LectorDelViaje(almacen).adjuntosDe(gasto).map { it.id })
    }

    @Test
    fun alSalirSeBorranLasCopiasQueSePrestaronAlVisor() = runTest(hilo) {
        adjunto(foto, "image/png", 1)
        val archivo = java.io.File.createTempFile("arc", ".png").apply { writeBytes(ByteArray(5)) }
        val copia = java.io.File.createTempFile("cop", ".png").apply { writeBytes(ByteArray(5)) }
        val comp = com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesDelDueno(
            backgroundScope, MutableStateFlow(0L), hilo, { LectorDelViaje(almacen).adjuntosDe(gasto) }, { null },
            { com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.Apertura.Lista(archivo) }, { null }, null, null,
            { a -> android.net.Uri.parse("content://x/1") to copia }, { "018f3a6e-3000-7000-8000-0000000000aa" },
        )
        backgroundScope.launch { comp.lista.collect {} }
        comp.alAbrir(foto)
        assertTrue(copia.exists())
        comp.alSalir()
        assertEquals(false, copia.exists())
    }
}
