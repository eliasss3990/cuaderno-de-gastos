package com.eliasgonzalez.cuadernodegastos.red

import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EventoDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ClienteDelAsistenteTest {
    private class Pedido(val metodo: String, val ruta: String, val cabeceras: Map<String, String?>, val cuerpo: String)

    private var estado = 200
    private var respuesta = "{}"
    private var guion: ((java.io.OutputStream) -> Unit)? = null
    private var recibido: Pedido? = null
    private val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/v1/asistente/") { x ->
            val h = x.requestHeaders
            recibido = Pedido(
                x.requestMethod,
                x.requestURI.toString(),
                listOf("Authorization", "X-persona", "X-app-version", "Content-type").associateWith { h.getFirst(it) },
                x.requestBody.readBytes().toString(Charsets.UTF_8),
            )
            try {
                val sse = guion
                if (sse != null && estado == 200) {
                    x.responseHeaders.add("Content-Type", "text/event-stream")
                    x.sendResponseHeaders(200, 0)
                    x.responseBody.use { sse(it) }
                } else if (estado == 204) {
                    x.sendResponseHeaders(204, -1)
                } else {
                    val bytes = respuesta.toByteArray()
                    x.sendResponseHeaders(estado, bytes.size.toLong())
                    x.responseBody.use { it.write(bytes) }
                }
            } catch (_: java.io.IOException) {
            }
            x.close()
        }
        executor = java.util.concurrent.Executors.newCachedThreadPool()
        start()
    }

    @After
    fun cerrar() = http.stop(0)

    private fun acceso(base: String = "http://127.0.0.1:${http.address.port}", silencio: Int = 60_000) =
        AccesoAlAsistente(base, { "tok" }, { "secreto" }, "1.2.0", silencioMaximoMs = silencio)

    private val cliente get() = ClienteDelAsistente(acceso())

    private fun escribir(o: java.io.OutputStream, s: String) {
        o.write(s.toByteArray())
        o.flush()
    }

    private fun mandar(envio: EnvioAlAsistente = cliente.envio()): List<EventoDelChat> {
        val eventos = mutableListOf<EventoDelChat>()
        envio.mandar("m1", "hola \"vos\"", null) { eventos += it }
        return eventos
    }

    @Test
    fun cadaPedidoLlevaElTokenLaPersonaYLaVersionYLoQueCambiaVaComoJson() {
        estado = 204
        assertEquals(Respuesta.Bien(Unit), cliente.ligar())
        val p = recibido!!
        assertEquals("PUT /v1/asistente/persona", "${p.metodo} ${p.ruta}")
        assertEquals("Bearer tok", p.cabeceras["Authorization"])
        assertEquals("secreto", p.cabeceras["X-persona"])
        assertEquals("1.2.0", p.cabeceras["X-app-version"])
        // Android le pondría un tipo de formulario a un PUT sin cuerpo
        assertEquals("application/json", p.cabeceras["Content-type"])
        assertEquals("{}", p.cuerpo)
        assertEquals(Respuesta.Bien(Unit), cliente.borrarElChat())
        assertEquals("DELETE /v1/asistente/chat", "${recibido!!.metodo} ${recibido!!.ruta}")
        assertEquals("application/json" to "{}", recibido!!.cabeceras["Content-type"] to recibido!!.cuerpo)
    }

    @Test
    fun leeElEstadoYElHistorial() {
        respuesta = """{"habilitado":true,"persona_ligada":false}"""
        assertEquals(Respuesta.Bien(EstadoDelAsistente(true, false)), cliente.estado())
        respuesta = """{"respondiendo":true,"mensajes":[{"orden":2,"id_cliente":"a","rol":"asistente","texto":"Va","estado":"en_curso","creado_en":1},{"orden":1,"id_cliente":"a","rol":"usuario","texto":"hola","estado":"fallido","creado_en":1}]}"""
        val pagina = (cliente.historial(antes = 9, limite = 2) as Respuesta.Bien).valor
        assertEquals("/v1/asistente/mensajes?limite=2&antes=9", recibido!!.ruta)
        assertEquals(true, pagina.respondiendo)
        assertEquals(true, pagina.hayMas)
        assertEquals(listOf(true to false, false to true), pagina.mensajes.map { it.enCurso to it.fallido })
    }

    @Test
    fun losRechazosSeTraducenPorElCodigoDelServidor() {
        val casos = listOf(
            Triple(409, """{"error":{"codigo":"persona_distinta","mensaje":"x"}}""", FallaDelChat.OTRA_PERSONA),
            Triple(503, """{"error":{"codigo":"asistente_saturado","mensaje":"x"}}""", FallaDelChat.SATURADO),
            Triple(401, "{}", FallaDelChat.REVOCADO),
            Triple(426, "{}", FallaDelChat.APP_DESACTUALIZADA),
            Triple(502, "<html>portal</html>", FallaDelChat.NO_DISPONIBLE),
            Triple(429, "", FallaDelChat.SATURADO),
        )
        for ((codigo, cuerpo, falla) in casos) {
            estado = codigo
            respuesta = cuerpo
            assertEquals("$codigo", Respuesta.Mal(falla), cliente.ligar())
            assertEquals("$codigo al mandar", listOf<EventoDelChat>(EventoDelChat.Error(falla)), mandar())
        }
    }

    @Test
    fun unaRespuestaQueNoSeEntiendeEsInesperadaYSinServidorEsSinRed() {
        respuesta = "<html>"
        assertEquals(Respuesta.Mal(FallaDelChat.INESPERADA), cliente.estado())
        val apagado = ClienteDelAsistente(acceso(base = "http://127.0.0.1:1"))
        assertEquals(Respuesta.Mal(FallaDelChat.SIN_RED), apagado.estado())
        assertEquals(listOf<EventoDelChat>(EventoDelChat.Error(FallaDelChat.SIN_RED)), mandar(apagado.envio()))
    }

    @Test
    fun laRespuestaLlegaDeAPartesYTerminaEnElFin() {
        guion = { o ->
            escribir(o, ":\n\n")
            escribir(o, "event: herramienta\ndata: {\"nombre\":\"total_gastado\"}\n\n")
            escribir(o, "event: texto\ndata: {\"parte\":\"Son \"}\n\n")
            escribir(o, "event: novedad\ndata: {}\n\nevent: texto\ndata: roto\n\n")
            escribir(o, "event: texto\ndata: {\"parte\":\"10\"}\n\nevent: fin\ndata: {\"orden\":4}\n\n")
            escribir(o, "event: texto\ndata: {\"parte\":\"de más\"}\n\n")
        }
        assertEquals(
            listOf(EventoDelChat.Herramienta("total_gastado"), EventoDelChat.Texto("Son "), EventoDelChat.Texto("10"), EventoDelChat.Fin(4)),
            mandar(),
        )
        assertEquals("""{"id_cliente":"m1","texto":"hola \"vos\""}""", recibido!!.cuerpo)
        assertEquals("application/json", recibido!!.cabeceras["Content-type"])
    }

    @Test
    fun leeLasPropuestasYAvisaLaDecision() {
        val p = """{"id":"p1","tipo":"editar","estado":"pendiente","id_cliente":"m1","viaje_id":"v","gasto_id":"g","datos":{"monto_minor":5},"antes":{"monto_minor":4},"sin_ubicacion":true}"""
        guion = { o -> escribir(o, "event: propuesta\ndata: $p\n\nevent: propuesta\ndata: {\"id\":\"x\",\"tipo\":\"nuevo\"}\n\nevent: fin\ndata: {\"orden\":1}\n\n") }
        val eventos = mandar()
        assertEquals(2, eventos.size)
        val propuesta = (eventos.first() as EventoDelChat.Propone).propuesta
        assertEquals(true, propuesta.sinUbicacion)
        guion = null
        respuesta = """{"respondiendo":false,"mensajes":[],"propuestas":[$p]}"""
        assertEquals(listOf(propuesta), (cliente.historial() as Respuesta.Bien).valor.propuestas)
        estado = 204
        assertEquals(Respuesta.Bien(Unit), cliente.decidir("p1", com.eliasgonzalez.cuadernodegastos.dominio.asistente.EstadoDePropuesta.CANCELADA))
        assertEquals("POST /v1/asistente/propuestas/p1", "${recibido!!.metodo} ${recibido!!.ruta}")
        assertEquals("""{"estado":"cancelada"}""", recibido!!.cuerpo)
    }

    @Test
    fun siSeCortaSinTerminarAvisaQueSeCorto() {
        guion = { o -> escribir(o, "event: texto\ndata: {\"parte\":\"Son\"}\n\n") }
        assertEquals(listOf(EventoDelChat.Texto("Son"), EventoDelChat.Error(FallaDelChat.CORTADA)), mandar())
    }

    @Test
    fun unSilencioLargoSeDaPorCortado() {
        val soltar = CountDownLatch(1)
        guion = { o ->
            escribir(o, ":\n\n")
            soltar.await(5, TimeUnit.SECONDS)
        }
        val eventos = mandar(ClienteDelAsistente(acceso(silencio = 200)).envio())
        soltar.countDown()
        assertEquals(listOf<EventoDelChat>(EventoDelChat.Error(FallaDelChat.CORTADA)), eventos)
    }

    @Test
    fun detenidoNoAvisaNadaMas() {
        val envio = cliente.envio()
        val eventos = mutableListOf<EventoDelChat>()
        guion = { o ->
            escribir(o, "event: texto\ndata: {\"parte\":\"a\"}\n\n")
            Thread.sleep(200)
            escribir(o, "event: texto\ndata: {\"parte\":\"b\"}\n\n")
        }
        envio.mandar("m1", "hola", null) {
            eventos += it
            envio.detener()
        }
        assertEquals(listOf<EventoDelChat>(EventoDelChat.Texto("a")), eventos)
        assertEquals(emptyList<EventoDelChat>(), mandar(envio))
    }
}
