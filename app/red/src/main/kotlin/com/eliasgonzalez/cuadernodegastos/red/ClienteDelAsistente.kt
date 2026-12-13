// El asistente visto por HTTP (/v1/asistente/...). La respuesta a un mensaje llega de a partes por el mismo pedido (SSE) y se
// lee con el lector del canal en vivo. Nunca escribe el token, el secreto de la persona ni la conversación en ningún lado.
package com.eliasgonzalez.cuadernodegastos.red

import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EventoDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.MensajeGuardado
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Rol
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.EstadoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Propuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.TipoDePropuesta
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI

sealed interface Respuesta<out T> {
    data class Bien<T>(val valor: T) : Respuesta<T>

    data class Mal(val falla: FallaDelChat) : Respuesta<Nothing>
}

data class EstadoDelAsistente(val habilitado: Boolean, val personaLigada: Boolean)

/** `hayMas`: vino una página entera, así que puede haber anteriores. */
data class PaginaDelChat(val respondiendo: Boolean, val mensajes: List<MensajeGuardado>, val hayMas: Boolean, val propuestas: List<Propuesta> = emptyList())

/** Con quién se habla y de parte de quién: cada viaje tiene su token. */
class AccesoAlAsistente(
    val base: String,
    val token: () -> String,
    val persona: () -> String,
    val versionDeLaApp: String,
    val esperaMaximaMs: Int = 30_000,
    /** Mientras contesta, el servidor manda señales de vida: sin nada por más de esto se da por cortada. */
    val silencioMaximoMs: Int = 60_000,
)

class ClienteDelAsistente(private val acceso: AccesoAlAsistente) {
    fun estado(): Respuesta<EstadoDelAsistente> = pedir("GET", "/v1/asistente/estado") { texto ->
        val o = Json.parseToJsonElement(texto).jsonObject
        EstadoDelAsistente(booleano(o, "habilitado"), booleano(o, "persona_ligada"))
    }

    /** Liga este dispositivo (el de este token) con la persona. Se puede repetir. */
    fun ligar(): Respuesta<Unit> = pedir("PUT", "/v1/asistente/persona") {}

    fun borrarElChat(): Respuesta<Unit> = pedir("DELETE", "/v1/asistente/chat") {}

    /** Avisa qué decidió la persona sobre un cambio propuesto. Repetirlo no es un error. */
    fun decidir(id: String, estado: EstadoDePropuesta): Respuesta<Unit> =
        pedir("POST", "/v1/asistente/propuestas/$id", "{\"estado\":\"${if (estado == EstadoDePropuesta.CONFIRMADA) "confirmada" else "cancelada"}\"}") {}

    /** De lo más nuevo a lo más viejo; `antes` es el orden desde el que se quiere seguir hacia atrás. */
    fun historial(antes: Long? = null, limite: Int = POR_PAGINA): Respuesta<PaginaDelChat> =
        pedir("GET", "/v1/asistente/mensajes?limite=$limite" + (antes?.let { "&antes=$it" } ?: "")) { texto ->
            val o = Json.parseToJsonElement(texto).jsonObject
            val crudos = o.getValue("mensajes").jsonArray.map { it.jsonObject }
            val mensajes = crudos.map { m ->
                MensajeGuardado(
                    orden = (m.getValue("orden") as JsonPrimitive).content.toLong(),
                    idCliente = cadena(m, "id_cliente")!!,
                    rol = if (cadena(m, "rol") == "usuario") Rol.PERSONA else Rol.ASISTENTE,
                    texto = cadena(m, "texto").orEmpty(),
                    enCurso = cadena(m, "estado") == "en_curso",
                    fallido = cadena(m, "estado") == "fallido",
                )
            }
            val propuestas = (o["propuestas"] as? JsonArray)?.mapNotNull { propuestaDe(it as? JsonObject) }.orEmpty()
            PaginaDelChat(booleano(o, "respondiendo"), mensajes, crudos.size >= limite, propuestas)
        }

    /** Cada envío es de un solo uso, para poder cortarlo. */
    fun envio(): EnvioAlAsistente = EnvioAlAsistente(acceso)

    private fun <T> pedir(metodo: String, ruta: String, cuerpo: String = "{}", leer: (String) -> T): Respuesta<T> {
        val c = try {
            abrir(acceso, metodo, ruta)
        } catch (_: IOException) {
            return Respuesta.Mal(FallaDelChat.SIN_RED)
        }
        return try {
            // en Android, un PUT o un DELETE sin cuerpo salen igual con un Content-Type de formulario que el servidor rechaza:
            // va un JSON vacío
            if (metodo != "GET") {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }
            }
            val estado = c.responseCode
            if (estado in 200..299) {
                Respuesta.Bien(leer(c.inputStream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()))
            } else {
                Respuesta.Mal(fallaDe(estado, c))
            }
        } catch (_: IOException) {
            Respuesta.Mal(FallaDelChat.SIN_RED)
        } catch (_: RuntimeException) {
            // una respuesta que no se entiende (un portal de la red, una versión rara) no rompe la app
            Respuesta.Mal(FallaDelChat.INESPERADA)
        } finally {
            c.disconnect()
        }
    }

    companion object {
        const val POR_PAGINA = 50
    }
}

/** Un mensaje en camino. */
interface EnvioDelChat {
    fun mandar(idCliente: String, texto: String, datos: JsonObject?, alEvento: (EventoDelChat) -> Unit)

    fun detener()
}

class EnvioAlAsistente internal constructor(private val acceso: AccesoAlAsistente) : EnvioDelChat {
    @Volatile
    private var conexion: HttpURLConnection? = null

    @Volatile
    private var detenido = false

    /**
     * Manda el mensaje y va avisando lo que llega. Bloquea. Termina siempre con [EventoDelChat.Fin] o
     * [EventoDelChat.Error], salvo que se lo detenga. Repetir con el mismo `idCliente` no duplica el mensaje.
     */
    override fun mandar(idCliente: String, texto: String, datos: JsonObject?, alEvento: (EventoDelChat) -> Unit) {
        if (detenido) return
        var terminado = false
        fun avisar(e: EventoDelChat) {
            if (terminado || detenido) return
            if (e is EventoDelChat.Fin || e is EventoDelChat.Error) terminado = true
            alEvento(e)
        }
        fun fallar(f: FallaDelChat) = avisar(EventoDelChat.Error(f))
        var empezo = false
        try {
            val cuerpo = buildMap {
                put("id_cliente", JsonPrimitive(idCliente))
                put("texto", JsonPrimitive(texto))
                if (datos != null) put("datos", datos)
            }
            val c = abrir(acceso, "POST", "/v1/asistente/mensajes")
            conexion = c
            if (detenido) return
            c.readTimeout = acceso.silencioMaximoMs
            c.setRequestProperty("Accept", "text/event-stream")
            // sin compresión: un intermediario que comprime juntaría las partes antes de entregarlas
            c.setRequestProperty("Accept-Encoding", "identity")
            c.setRequestProperty("Content-Type", "application/json")
            c.doOutput = true
            c.outputStream.use { it.write(JsonObject(cuerpo).toString().toByteArray(Charsets.UTF_8)) }
            val estado = c.responseCode
            if (estado != 200) return fallar(fallaDe(estado, c))
            empezo = true
            val lector = LectorSse { tipo, contenido -> eventoDe(tipo, contenido)?.let(::avisar) }
            BufferedReader(InputStreamReader(c.inputStream, Charsets.UTF_8)).use { r ->
                var l = r.readLine()
                while (l != null && !terminado && !detenido) {
                    lector.linea(l)
                    if (!terminado) l = r.readLine()
                }
            }
            fallar(FallaDelChat.CORTADA)
        } catch (_: IOException) {
            fallar(if (empezo) FallaDelChat.CORTADA else FallaDelChat.SIN_RED)
        } finally {
            conexion?.disconnect()
            conexion = null
        }
    }

    /** Se deja de escuchar (la pantalla se cerró). El servidor igual termina y guarda la respuesta. */
    override fun detener() {
        detenido = true
        conexion?.disconnect()
    }

    private fun eventoDe(tipo: String, datos: String): EventoDelChat? {
        val o = try {
            Json.parseToJsonElement(datos).jsonObject
        } catch (_: RuntimeException) {
            return null
        }
        return when (tipo) {
            "texto" -> cadena(o, "parte")?.let { EventoDelChat.Texto(it) }
            "herramienta" -> cadena(o, "nombre")?.let { EventoDelChat.Herramienta(it) }
            "fin" -> (o["orden"] as? JsonPrimitive)?.longOrNull?.let { EventoDelChat.Fin(it) }
            "error" -> EventoDelChat.Error(FallaDelChat.deCodigo(cadena(o, "codigo")))
            "propuesta" -> propuestaDe(o)?.let { EventoDelChat.Propone(it) }
            else -> null
        }
    }
}

/** Null si no se entiende (una versión más nueva del servidor): no se muestra una tarjeta a medias. */
private fun propuestaDe(o: JsonObject?): Propuesta? {
    if (o == null) return null
    return Propuesta(
        id = cadena(o, "id") ?: return null,
        tipo = TipoDePropuesta.entries.firstOrNull { it.name.lowercase() == cadena(o, "tipo") } ?: return null,
        estado = EstadoDePropuesta.entries.firstOrNull { it.name.lowercase() == cadena(o, "estado") } ?: return null,
        idCliente = cadena(o, "id_cliente") ?: return null,
        viajeId = cadena(o, "viaje_id") ?: return null,
        gastoId = cadena(o, "gasto_id") ?: return null,
        datos = o["datos"] as? JsonObject ?: return null,
        antes = o["antes"] as? JsonObject ?: JsonObject(emptyMap()),
        sinUbicacion = booleano(o, "sin_ubicacion"),
    )
}

private fun abrir(acceso: AccesoAlAsistente, metodo: String, ruta: String): HttpURLConnection {
    val c = URI.create(acceso.base.trimEnd('/') + ruta).toURL().openConnection() as HttpURLConnection
    c.requestMethod = metodo
    c.connectTimeout = acceso.esperaMaximaMs
    c.readTimeout = acceso.esperaMaximaMs
    c.setRequestProperty("Authorization", "Bearer ${acceso.token()}")
    c.setRequestProperty("X-Persona", acceso.persona())
    c.setRequestProperty("X-App-Version", acceso.versionDeLaApp)
    return c
}

private fun cadena(o: JsonObject, campo: String): String? = (o[campo] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun booleano(o: JsonObject, campo: String): Boolean = (o[campo] as? JsonPrimitive)?.booleanOrNull == true

private fun fallaDe(estado: Int, c: HttpURLConnection): FallaDelChat {
    if (estado == 401) return FallaDelChat.REVOCADO
    if (estado == 426) return FallaDelChat.APP_DESACTUALIZADA
    val codigo = try {
        val texto = c.errorStream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
        cadena(Json.parseToJsonElement(texto).jsonObject.getValue("error").jsonObject, "codigo")
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }
    return when {
        codigo != null -> FallaDelChat.deCodigo(codigo)
        // sin cuerpo nuestro: contestó un intermediario
        estado == 429 -> FallaDelChat.SATURADO
        estado >= 500 -> FallaDelChat.NO_DISPONIBLE
        else -> FallaDelChat.INESPERADA
    }
}
