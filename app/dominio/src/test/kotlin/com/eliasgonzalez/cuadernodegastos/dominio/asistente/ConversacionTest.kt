package com.eliasgonzalez.cuadernodegastos.dominio.asistente

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import java.io.File

class ConversacionTest {
    private fun m(orden: Long, id: String, rol: Rol, texto: String, enCurso: Boolean = false, fallido: Boolean = false) =
        MensajeGuardado(orden, id, rol, texto, enCurso, fallido)

    private val enviada = Conversacion().enviar("  ¿cuánto gastamos?  ", "a")

    @Test
    fun enviarPoneLaBurbujaRecortadaYBloqueaOtroEnvio() {
        assertEquals("¿cuánto gastamos?", enviada.burbujas.single().texto)
        assertTrue(enviada.respondiendo)
        assertFalse(enviada.puedeEnviar)
        assertSame(enviada, enviada.enviar("otra", "b"))
    }

    @Test
    fun noSeMandaLoVacioNiLoDemasiadoLargo() {
        val vacia = Conversacion()
        assertSame(vacia, vacia.enviar("   ", "a"))
        assertSame(vacia, vacia.enviar("x".repeat(2001), "a"))
        assertTrue(vacia.enviar("x".repeat(2000), "a").respondiendo)
    }

    @Test
    fun laRespuestaSeArmaDeAPartesYLaConsultaSeMuestraHastaQueSigueElTexto() {
        val consultando = enviada.alRecibir(EventoDelChat.Texto("Miro. ")).alRecibir(EventoDelChat.Herramienta("total_gastado"))
        assertEquals(Actividad.SUMANDO, consultando.actividad)
        val lista = consultando.alRecibir(EventoDelChat.Texto("Son R$ 10.")).alRecibir(EventoDelChat.Fin(5))
        assertEquals(listOf("¿cuánto gastamos?", "Miro. Son R$ 10."), lista.burbujas.map { it.texto })
        assertNull(lista.actividad)
        assertNull(lista.pendiente)
        assertTrue(lista.puedeEnviar)
    }

    @Test
    fun loQueLlegaSinEstarEsperandoNadaSeIgnora() {
        val vacia = Conversacion()
        assertSame(vacia, vacia.alRecibir(EventoDelChat.Texto("suelto")))
    }

    @Test
    fun trasUnCorteSeReintentaConElMismoIdYLoQueLlegoAMediasSeDescarta() {
        val cortada = enviada.alRecibir(EventoDelChat.Texto("Son")).alFallar(FallaDelChat.CORTADA)
        assertTrue(cortada.puedeReintentar)
        assertEquals(2, cortada.burbujas.size)
        val otra = cortada.reintentar()
        assertEquals("a", otra.pendiente?.idCliente)
        assertEquals(listOf(Rol.PERSONA), otra.burbujas.map { it.rol })
        assertTrue(otra.respondiendo)
        assertNull(otra.falla)
    }

    @Test
    fun loQueNoTieneArregloNoOfreceReintentar() {
        for (falla in listOf(FallaDelChat.MUY_LARGO, FallaDelChat.OTRA_PERSONA, FallaDelChat.NO_REINTENTABLE, FallaDelChat.DESHABILITADO, FallaDelChat.REVOCADO, FallaDelChat.APP_DESACTUALIZADA)) {
            val c = enviada.alRecibir(EventoDelChat.Error(falla))
            assertFalse(falla.name, c.puedeReintentar)
            assertSame(falla.name, c, c.reintentar())
        }
    }

    @Test
    fun losCodigosDelServidorSeTraducenYLoDesconocidoEsInesperado() {
        assertEquals(FallaDelChat.OTRA_PERSONA, FallaDelChat.deCodigo("persona_distinta"))
        assertEquals(FallaDelChat.SATURADO, FallaDelChat.deCodigo("asistente_saturado"))
        assertEquals(FallaDelChat.OCUPADO, FallaDelChat.deCodigo("asistente_ocupado"))
        assertEquals(FallaDelChat.INESPERADA, FallaDelChat.deCodigo("algo_nuevo"))
        assertEquals(FallaDelChat.INESPERADA, FallaDelChat.deCodigo(null))
    }

    @Test
    fun elHistorialSeOrdenaJuntaLosTrozosDeUnaRespuestaYSaltaLosVacios() {
        val c = Conversacion().conHistorial(
            listOf(
                m(4, "a", Rol.ASISTENTE, "Son 10."),
                m(3, "a", Rol.ASISTENTE, " "),
                m(2, "a", Rol.ASISTENTE, "Miro."),
                m(1, "a", Rol.PERSONA, "¿cuánto?"),
            ),
            respondiendo = false,
            hayMas = true,
        )
        assertEquals(listOf("¿cuánto?", "Miro.\n\nSon 10."), c.burbujas.map { it.texto })
        assertEquals(1L, c.anterioresDesde)
        assertNull(c.falla)
        assertNull(c.pendiente)
    }

    @Test
    fun alVolverConLaRespuestaEnCursoSigueEsperandoYSiFalloDejaReintentar() {
        val enCurso = Conversacion().conHistorial(listOf(m(1, "a", Rol.PERSONA, "hola", enCurso = true)), respondiendo = true, hayMas = false)
        assertTrue(enCurso.respondiendo)
        assertNull(enCurso.falla)
        assertNull(enCurso.anterioresDesde)
        val fallida = Conversacion().conHistorial(listOf(m(1, "a", Rol.PERSONA, "hola", fallido = true)), respondiendo = false, hayMas = false)
        assertTrue(fallida.puedeReintentar)
        assertEquals("a", fallida.pendiente?.idCliente)
    }

    @Test
    fun losAnterioresVanArribaSinRepetir() {
        val c = Conversacion().conHistorial(listOf(m(3, "b", Rol.PERSONA, "tres")), respondiendo = false, hayMas = true)
        val con = c.conAnteriores(listOf(m(3, "b", Rol.PERSONA, "tres"), m(2, "a", Rol.ASISTENTE, "dos"), m(1, "a", Rol.PERSONA, "uno")), hayMas = false)
        assertEquals(listOf("uno", "dos", "tres"), con.burbujas.map { it.texto })
        assertNull(con.anterioresDesde)
    }

    @Test
    fun volverAPedirLaUltimaPaginaNoPierdeLoMasViejoYaTraido() {
        val con = Conversacion()
            .conHistorial(listOf(m(3, "b", Rol.PERSONA, "tres")), respondiendo = true, hayMas = true)
            .conAnteriores(listOf(m(1, "a", Rol.PERSONA, "uno")), hayMas = false)
            .conHistorial(listOf(m(3, "b", Rol.PERSONA, "tres"), m(4, "b", Rol.ASISTENTE, "va")), respondiendo = false, hayMas = true)
        assertEquals(listOf("uno", "tres", "va"), con.burbujas.map { it.texto })
        assertNull(con.anterioresDesde)
    }

    @Test
    fun laPropuestaLlegaSeDecideYUnMensajeNuevoDescartaLaQueEsperaba() {
        val p = Propuesta("p1", TipoDePropuesta.CARGAR, EstadoDePropuesta.PENDIENTE, "a", "v", "g", kotlinx.serialization.json.JsonObject(emptyMap()), kotlinx.serialization.json.JsonObject(emptyMap()), false)
        val con = enviada.alRecibir(EventoDelChat.Propone(p)).alRecibir(EventoDelChat.Fin(2))
        assertEquals(listOf(p), con.propuestas)
        assertEquals(EstadoDePropuesta.DESCARTADA, con.enviar("era en efectivo", "b").propuestas.single().estado)
        val confirmada = con.conDecision("p1", EstadoDePropuesta.CONFIRMADA)
        assertEquals(EstadoDePropuesta.CONFIRMADA, confirmada.enviar("otra", "b").propuestas.single().estado)
        // lo que diga el servidor reemplaza, sin repetir
        assertEquals(1, con.conHistorial(listOf(m(1, "a", Rol.PERSONA, "x")), false, false, listOf(p.copy(estado = EstadoDePropuesta.CANCELADA))).propuestas.size)
    }

    @Test
    fun dosPropuestasEnUnaRespuestaDejanSoloLaUltimaEsperando() {
        fun p(id: String) = Propuesta(id, TipoDePropuesta.CARGAR, EstadoDePropuesta.PENDIENTE, "m1", "v", "g$id", JsonObject(emptyMap()), JsonObject(emptyMap()), false)
        val c = Conversacion().enviar("anotá", "m1").alRecibir(EventoDelChat.Propone(p("1"))).alRecibir(EventoDelChat.Propone(p("2")))
        assertEquals(listOf(EstadoDePropuesta.DESCARTADA, EstadoDePropuesta.PENDIENTE), c.propuestas.map { it.estado })
    }

    @Test
    fun decidirSobreLoQueYaNoEsperaNoSeReintenta() {
        assertFalse(FallaDelChat.deCodigo("propuesta_no_existe").reintentable)
        assertFalse(FallaDelChat.deCodigo("propuesta_ya_decidida").reintentable)
    }

    @Test
    fun cadaConsultaPublicadaTieneQueDecirMientrasCorre() {
        var carpeta: File? = File("").absoluteFile
        while (carpeta != null && !File(carpeta, "conformance").isDirectory) carpeta = carpeta.parentFile
        val nombres = Json.parseToJsonElement(File(carpeta, "conformance/asistente-herramientas.json").readText())
            .jsonObject.getValue("herramientas").jsonArray.map { it.jsonPrimitive.content }
        assertEquals(nombres.toSet(), Actividad.POR_HERRAMIENTA.keys)
        assertEquals(Actividad.REVISANDO_EL_VIAJE, Actividad.de("una_nueva"))
    }

    @Test
    fun elSecretoTiene43CaracteresDeUrlYNoSeRepite() {
        val a = SecretoDePersona.nuevo()
        assertTrue(a, SecretoDePersona.esValido(a))
        assertNotEquals(a, SecretoDePersona.nuevo())
        assertFalse(SecretoDePersona.esValido(a.dropLast(1)))
        assertFalse(SecretoDePersona.esValido("$a="))
    }
}
