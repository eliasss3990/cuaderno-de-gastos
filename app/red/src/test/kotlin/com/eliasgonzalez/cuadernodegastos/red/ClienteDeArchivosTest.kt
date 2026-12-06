package com.eliasgonzalez.cuadernodegastos.red

import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.ResultadoDeArchivo
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress

class ClienteDeArchivosTest {
    private lateinit var servidor: HttpServer
    private var estado = 200
    private var retryAfter: String? = null
    private val recibido = mutableListOf<Triple<String, String, Int>>()
    private var cuerpoRecibido = ByteArray(0)
    private var cabeceras = emptyMap<String, String>()
    private val respuesta = ByteArray(300) { it.toByte() }

    @Before
    fun antes() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { x ->
            recibido += Triple(x.requestMethod, x.requestURI.path, 0)
            cabeceras = mapOf("auth" to (x.requestHeaders.getFirst("Authorization") ?: ""), "tipo" to (x.requestHeaders.getFirst("Content-Type") ?: ""))
            cuerpoRecibido = x.requestBody.readBytes()
            retryAfter?.let { x.responseHeaders.add("Retry-After", it) }
            if (x.requestMethod == "GET" && estado == 200) {
                x.sendResponseHeaders(200, respuesta.size.toLong())
                x.responseBody.use { it.write(respuesta) }
            } else {
                x.sendResponseHeaders(estado, -1)
            }
            x.close()
        }
        servidor.start()
    }

    @After
    fun despues() = servidor.stop(0)

    private fun cliente() = ClienteDeArchivos("http://127.0.0.1:${servidor.address.port}", viaje, { "secreto" }, "1.0")

    private val id = "018f3a6e-3000-7000-8000-000000000001"
    private val viaje = "018f3a6e-1000-7000-8000-000000000001"

    @Test
    fun subeLosBytesTalCualConElTipoYElToken() {
        val f = File.createTempFile("adj", ".jpg").apply { writeBytes(ByteArray(5000) { (it % 7).toByte() }); deleteOnExit() }
        assertEquals(ResultadoDeArchivo.Listo, cliente().subir(id, f, "image/jpeg", miniatura = false))
        assertEquals(listOf("PUT" to "/v1/trips/$viaje/attachments/$id"), recibido.map { it.first to it.second })
        assertEquals(f.readBytes().toList(), cuerpoRecibido.toList())
        assertEquals("Bearer secreto" to "image/jpeg", cabeceras["auth"] to cabeceras["tipo"])
        cliente().subir(id, f, "image/jpeg", miniatura = true)
        assertEquals("/v1/trips/$viaje/attachments/$id/thumb", recibido.last().second)
    }

    @Test
    fun cadaEstadoTieneSuSalida() {
        val f = File.createTempFile("adj", ".jpg").apply { writeBytes(ByteArray(10)); deleteOnExit() }
        fun con(e: Int, ra: String? = null): ResultadoDeArchivo { estado = e; retryAfter = ra; return cliente().subir(id, f, "image/jpeg", false) }
        assertEquals(ResultadoDeArchivo.Revocado, con(401))
        assertEquals(ResultadoDeArchivo.Reintentar(4_000), con(503, "4"))
        assertEquals(ResultadoDeArchivo.Reintentar(null), con(429))
        assertEquals(ResultadoDeArchivo.Rechazado, con(415))
        assertEquals(ResultadoDeArchivo.Rechazado, con(404))
        assertEquals(ResultadoDeArchivo.Rechazado, con(413))
        // app vieja: espera larga; y un Retry-After enorme no congela el adjunto
        assertEquals(ResultadoDeArchivo.Reintentar(15 * 60_000L), con(426))
        assertEquals(ResultadoDeArchivo.Reintentar(15 * 60_000L), con(503, "999999"))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { cliente().subir("../x", f, "image/jpeg", false) }
    }

    @Test
    fun bajaLosBytesYSinServidorSeReintenta() {
        val salida = ByteArrayOutputStream()
        assertEquals(ResultadoDeArchivo.Listo, cliente().bajar(id, false, salida))
        assertEquals(respuesta.toList(), salida.toByteArray().toList())
        estado = 404
        assertEquals(ResultadoDeArchivo.Rechazado, cliente().bajar(id, true, ByteArrayOutputStream()))
        servidor.stop(0)
        assertTrue(cliente().bajar(id, false, ByteArrayOutputStream()) is ResultadoDeArchivo.Reintentar)
    }
}
