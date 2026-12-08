package com.eliasgonzalez.cuadernodegastos.dominio.adjuntos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoOp
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.OpDelServidor
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Sincronizador
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.ViajeLocal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest

class GestorDeAdjuntosTest {
    private val yo = "018f3a6e-0000-7000-8000-00000000000a"
    private val viaje = "018f3a6e-1000-7000-8000-000000000001"
    private val gasto = "018f3a6e-2000-7000-8000-000000000001"
    private val adjunto = "018f3a6e-3000-7000-8000-000000000001"
    private val t0 = 1_802_000_000_000L
    private var hora = t0
    private var n = 0
    private var seq = 0L

    private lateinit var carpeta: File
    private val cola = AlmacenMemoria()
    private val registro = RegistroDeAdjuntosEnMemoria()
    private lateinit var sinc: Sincronizador
    private val foto = ByteArray(1000) { (it % 251).toByte() }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** El servidor de archivos de prueba: guarda lo que le suben y contesta lo que se le pida. */
    private inner class ServidorDePrueba : ServidorDeArchivos {
        val subidas = mutableListOf<Pair<String, Boolean>>()
        val respuestas = ArrayDeque<ResultadoDeArchivo>()
        var contenido: ByteArray = foto

        override fun subir(id: String, archivo: File, mime: String, miniatura: Boolean): ResultadoDeArchivo {
            val r = respuestas.removeFirstOrNull() ?: ResultadoDeArchivo.Listo
            if (r == ResultadoDeArchivo.Listo) subidas += id to miniatura
            return r
        }

        override fun bajar(id: String, miniatura: Boolean, destino: OutputStream): ResultadoDeArchivo {
            val r = respuestas.removeFirstOrNull() ?: ResultadoDeArchivo.Listo
            if (r == ResultadoDeArchivo.Listo) destino.write(contenido)
            return r
        }
    }

    private val servidor = ServidorDePrueba()
    private lateinit var gestor: GestorDeAdjuntos

    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun marca(ms: Long, contador: Int = 0) = Reloj.formatear(Hlc(ms, contador, yo))

    @Before
    fun antes() {
        carpeta = java.nio.file.Files.createTempDirectory("adj").toFile()
        gestor = GestorDeAdjuntos(registro, cola, servidor, carpeta) { hora }
        cola.guardarViajeLocal(ViajeLocal(yo, "m1"))
        sinc = Sincronizador(cola) { hora }
        sinc.aplicarBajada(
            listOf(
                OpDelServidor("018f3a6e-9000-7000-8000-000000000001", "trip.create", "trip", viaje, marca(t0 - 10_000), json("""{"nombre":"V","zona_horaria":"America/Asuncion","monedas":[{"codigo":"PYG","decimales":0,"simbolo":"₲"}]}"""), 1, 1),
                OpDelServidor("018f3a6e-9000-7000-8000-000000000002", "member.join", "member", "018f3a6e-0b00-7000-8000-000000000001", marca(t0 - 10_000, 1), json("""{"apodo":"P","color":"#FFE2B8","emoji":"🦁","es_organizador":1}"""), 1, 2),
            ),
            t0,
        )
        sinc.registrar(Operacion("018f3a6e-9000-7000-8000-000000000010", "expense.create", "expense", gasto, sinc.nuevaMarca(), json("""{"monto_minor":5,"moneda":"PYG","categoria_id":"otro","cuando_ocurrio":$t0,"dia_imputado":"2027-02-18"}"""), 1))
    }

    @After
    fun despues() {
        carpeta.deleteRecursively()
    }

    /** Un adjunto hecho acá: sus archivos en la carpeta, la fila y el alta en la cola. */
    private fun nuevo(id: String = adjunto, miniatura: Boolean = true): AdjuntoLocal {
        val a = AdjuntoLocal(id, "image/jpeg", foto.size.toLong(), sha(foto), EstadoAdjunto.PENDIENTE_SUBIDA, miniatura)
        carpeta.mkdirs()
        gestor.archivoDe(a).writeBytes(foto)
        if (miniatura) gestor.miniaturaDe(a).writeBytes(foto.copyOf(10))
        val r = sinc.registrar(
            Operacion(
                "018f3a6e-9000-7000-8000-${(100 + n++).toString().padStart(12, '0')}", "attachment.add", "attachment", id, sinc.nuevaMarca(),
                json("""{"owner_tipo":"EXPENSE","owner_id":"$gasto","mime":"image/jpeg","bytes":${foto.size},"sha256":"${sha(foto)}","tiene_miniatura":${if (miniatura) 1 else 0}}"""), 1,
            ),
        )
        assertTrue("$r", r is com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado.Aceptada)
        gestor.agregar(a)
        return a
    }

    private fun confirmar(id: String = adjunto) {
        val alta = cola.opsDeEntidad("attachment", id).single()
        cola.fijarEstado(alta.op.opId, EstadoOp.CONFIRMADA, ++seq + 100)
    }

    @Test
    fun hayPendientesSoloMientrasUnComprobanteEsperaSubirse() {
        assertFalse(gestor.hayPendientes())
        nuevo()
        assertTrue(gestor.hayPendientes())
        confirmar()
        gestor.subirPendientes()
        assertFalse(gestor.hayPendientes())
    }

    @Test
    fun noSubeHastaQueElServidorAceptoElAltaYDespuesSubeLaMiniaturaYElArchivo() {
        nuevo()
        assertTrue(gestor.subirPendientes() != null)
        assertTrue(servidor.subidas.isEmpty())
        assertEquals(EstadoAdjunto.PENDIENTE_SUBIDA, registro.leer(adjunto)!!.estado)
        confirmar()
        assertNull(gestor.subirPendientes())
        assertEquals(listOf(adjunto to true, adjunto to false), servidor.subidas)
        // la copia queda acá
        assertEquals(EstadoAdjunto.DESCARGADO, registro.leer(adjunto)!!.estado)
    }

    @Test
    fun conElServidorOcupadoReintentaCuandoPideYSiLoRechazaQuedaEnError() {
        nuevo()
        confirmar()
        servidor.respuestas += ResultadoDeArchivo.Reintentar(7_000)
        assertEquals(7_000L, gestor.subirPendientes())
        assertEquals(1, registro.leer(adjunto)!!.intentos)
        // todavía no es la hora
        hora += 3_000
        assertEquals(4_000L, gestor.subirPendientes())
        assertTrue(servidor.subidas.isEmpty())
        hora += 4_000
        servidor.respuestas += ResultadoDeArchivo.Listo
        servidor.respuestas += ResultadoDeArchivo.Rechazado
        assertNull(gestor.subirPendientes())
        assertEquals(EstadoAdjunto.ERROR, registro.leer(adjunto)!!.estado)
    }

    @Test
    fun alPurgarSeBorraLaCopiaPeroNoLoPendienteDeOtroGasto() {
        val a = nuevo()
        val otro = "018f3a6e-3000-7000-8000-000000000002"
        val b = nuevo(otro)
        sinc.aplicarBajada(listOf(OpDelServidor("018f3a6e-9000-7000-8000-000000000050", "expense.purge", "expense", gasto, marca(t0 + 5_000), null, 1, 50)), t0 + 5_000)
        assertTrue(cola.entidadTerminada("attachment", adjunto))
        // un archivo suelto y un temporal viejos también se van
        File(carpeta, "sobra.jpg").apply { writeBytes(foto); setLastModified(t0 - 2 * 24 * 3600 * 1000) }
        File(carpeta, "viejo.tmp").apply { writeBytes(foto); setLastModified(t0 - 2 * 24 * 3600 * 1000) }
        hora = t0 + 5_000
        gestor.limpiar()
        assertNull(registro.leer(adjunto))
        assertFalse(gestor.archivoDe(a).exists() || gestor.miniaturaDe(a).exists())
        assertFalse(File(carpeta, "sobra.jpg").exists() || File(carpeta, "viejo.tmp").exists())
        // el otro adjunto cuelga del mismo gasto purgado: también terminó
        assertNull(registro.leer(otro))
        assertFalse(gestor.archivoDe(b).exists())
    }

    @Test
    fun unArchivoRecienEscritoSinFilaTodaviaNoSeBorra() {
        // la ventana entre escribir el archivo y anotar su fila: es la única copia
        val reciente = File(carpeta.also { it.mkdirs() }, "018f3a6e-3000-7000-8000-0000000000aa.jpg").apply { writeBytes(foto); setLastModified(hora) }
        gestor.limpiar()
        assertTrue(reciente.exists())
    }

    @Test
    fun unAltaEnCuarentenaDejaElAdjuntoEsperandoYUnaDescartadaLoBorra() {
        val a = nuevo()
        val alta = cola.opsDeEntidad("attachment", adjunto).single()
        cola.fijarEstado(alta.op.opId, EstadoOp.CUARENTENA, razon = "limite_superado")
        assertNull(gestor.subirPendientes())
        assertEquals(EstadoAdjunto.PENDIENTE_SUBIDA, registro.leer(adjunto)!!.estado)
        // reintentada y aceptada: sube
        cola.fijarEstado(alta.op.opId, EstadoOp.CONFIRMADA, 77)
        gestor.subirPendientes()
        assertEquals(EstadoAdjunto.DESCARGADO, registro.leer(adjunto)!!.estado)
        // otra cuya alta el usuario descartó: no hay a dónde subir
        val otro = "018f3a6e-3000-7000-8000-000000000002"
        val b = nuevo(otro)
        cola.borrarOp(cola.opsDeEntidad("attachment", otro).single().op.opId)
        gestor.subirPendientes()
        assertNull(registro.leer(otro))
        assertFalse(gestor.archivoDe(b).exists())
        assertTrue(gestor.archivoDe(a).exists())
    }

    @Test
    fun unaFallaConUnoNoFrenaALosDemasYElServidorViejoSoloEspera() {
        val a = nuevo()
        val otro = "018f3a6e-3000-7000-8000-000000000002"
        nuevo(otro)
        confirmar()
        confirmar(otro)
        servidor.respuestas += ResultadoDeArchivo.Reintentar(15 * 60_000)
        assertEquals(15 * 60_000L, gestor.subirPendientes())
        assertEquals(EstadoAdjunto.DESCARGADO, registro.leer(otro)!!.estado)
        assertEquals(EstadoAdjunto.PENDIENTE_SUBIDA, registro.leer(a.id)!!.estado)
    }

    @Test
    fun unaVezConErrorSiTodaviaEstaElArchivoSeAbre() {
        val a = nuevo()
        registro.guardar(registro.leer(adjunto)!!.copy(estado = EstadoAdjunto.ERROR))
        assertTrue(gestor.abrir(adjunto) is Apertura.Lista)
        assertTrue(gestor.archivoDe(a).exists())
    }

    @Test
    fun elIdDeUnAdjuntoTieneQueSerUnUuid() {
        val malo = AdjuntoLocal("../../x", "image/jpeg", 1, sha(foto), EstadoAdjunto.PENDIENTE_SUBIDA, false)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { gestor.archivoDe(malo) }
    }

    @Test
    fun unComprobanteQuitadoNoSeQuedaEnElCelular() {
        val a = nuevo()
        confirmar()
        gestor.subirPendientes()
        // un adjunto bajado de otro celular que alguien quitó: sin la copia ni la fila
        sinc.registrar(Operacion("018f3a6e-9000-7000-8000-000000000999", "attachment.remove", "attachment", adjunto, sinc.nuevaMarca(), json("{\"quitado\":1}"), 1))
        gestor.limpiar()
        assertNull(registro.leer(adjunto))
        assertFalse(gestor.archivoDe(a).exists() || gestor.miniaturaDe(a).exists())
    }

    @Test
    fun noBorraLoQueSigueVivoNiLoPendienteDeSubir() {
        val a = nuevo()
        gestor.limpiar()
        assertEquals(EstadoAdjunto.PENDIENTE_SUBIDA, registro.leer(adjunto)!!.estado)
        assertTrue(gestor.archivoDe(a).isFile && gestor.miniaturaDe(a).isFile)
    }

    @Test
    fun siFaltaElArchivoSeBajaYSeComprueba() {
        val a = nuevo()
        confirmar()
        gestor.subirPendientes()
        gestor.archivoDe(a).delete()
        val r = gestor.abrir(adjunto)
        assertTrue(r is Apertura.Lista)
        assertEquals(foto.toList(), gestor.archivoDe(a).readBytes().toList())
        assertEquals(hora, registro.leer(adjunto)!!.ultimoAccesoEn)
    }

    @Test
    fun unArchivoCambiadoOCortadoNoSeGuardaNiDejaTemporales() {
        val a = nuevo()
        confirmar()
        gestor.subirPendientes()
        gestor.archivoDe(a).delete()
        servidor.contenido = foto.copyOf().also { it[5] = 99 }
        assertEquals(Apertura.NoSePudo, gestor.abrir(adjunto))
        assertEquals(EstadoAdjunto.ERROR, registro.leer(adjunto)!!.estado)
        assertFalse(gestor.archivoDe(a).exists())
        assertTrue(carpeta.listFiles()!!.none { it.name.endsWith(".tmp") })
    }

    @Test
    fun sinRedSePuedeProbarDeNuevo() {
        val a = nuevo()
        confirmar()
        gestor.subirPendientes()
        gestor.archivoDe(a).delete()
        servidor.respuestas += ResultadoDeArchivo.Reintentar()
        assertEquals(Apertura.SinRed, gestor.abrir(adjunto))
        assertEquals(EstadoAdjunto.DESCARGADO, registro.leer(adjunto)!!.estado)
        assertTrue(gestor.abrir(adjunto) is Apertura.Lista)
    }

    @Test
    fun laMiniaturaSeBajaSiFalta() {
        val a = nuevo()
        confirmar()
        gestor.subirPendientes()
        gestor.miniaturaDe(a).delete()
        assertTrue(gestor.miniatura(adjunto)!!.isFile)
    }

    @Test
    fun borrarTodoDejaElViajeSinAdjuntos() {
        nuevo()
        gestor.borrarTodo()
        assertTrue(registro.todos().isEmpty())
        assertFalse(carpeta.exists())
    }

    @Test
    fun liberarEspacioBorraSoloLaCopiaDeLoYaSubidoYSeVuelveABajarAlAbrir() {
        nuevo()
        confirmar()
        gestor.subirPendientes()
        assertEquals(foto.size.toLong(), gestor.espacioLiberable())
        val a = registro.leer(adjunto)!!
        assertEquals(foto.size.toLong(), gestor.liberarEspacio())
        assertFalse(gestor.archivoDe(a).exists())
        // la miniatura se queda y la fila pasa a «sin copia»
        assertTrue(gestor.miniaturaDe(a).exists())
        assertEquals(EstadoAdjunto.SUBIDO, registro.leer(adjunto)!!.estado)
        assertEquals(0L, gestor.espacioLiberable())
        assertEquals(0L, gestor.liberarEspacio())
    }

    @Test
    fun liberarEspacioNuncaTocaLoQueEsperaSubirseQueEsLaUnicaCopia() {
        val a = nuevo()
        assertEquals(0L, gestor.espacioLiberable())
        assertEquals(0L, gestor.liberarEspacio())
        assertTrue(gestor.archivoDe(a).exists())
        assertEquals(EstadoAdjunto.PENDIENTE_SUBIDA, registro.leer(adjunto)!!.estado)
    }

    @Test
    fun conLaCopiaYaAusenteLiberarSoloCorrigeLaFilaYNoSumaNada() {
        nuevo()
        confirmar()
        gestor.subirPendientes()
        gestor.archivoDe(registro.leer(adjunto)!!).delete()
        assertEquals(0L, gestor.espacioLiberable())
        assertEquals(0L, gestor.liberarEspacio())
        assertEquals(EstadoAdjunto.SUBIDO, registro.leer(adjunto)!!.estado)
    }
}
