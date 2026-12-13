// Crear un viaje, unirse con un código e invitar: lo único que exige conexión. Devuelve las credenciales del celular
// (el token se guarda aparte, cifrado) o por qué no se pudo. El token nunca se escribe en mensajes ni registros.
package com.eliasgonzalez.cuadernodegastos.red

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.URI
import java.net.UnknownHostException

/** Lo que el celular necesita para sincronizar un viaje. */
class Credenciales(val viaje: String, val dispositivo: String, val integrante: String, val token: String) {
    override fun toString() = "Credenciales(viaje=$viaje, dispositivo=$dispositivo, integrante=$integrante)"

    override fun equals(other: Any?) = other is Credenciales && other.viaje == viaje && other.dispositivo == dispositivo &&
        other.integrante == integrante && other.token == token

    override fun hashCode() = listOf(viaje, dispositivo, integrante, token).hashCode()
}

data class MonedaNueva(val codigo: String, val decimales: Int, val simbolo: String)

/** Cómo se presenta el celular ante la familia. */
data class Perfil(val nombreDelDispositivo: String, val apodo: String, val color: String, val emoji: String)

data class ViajeNuevo(
    val nombre: String,
    val zonaHoraria: String,
    val monedas: List<MonedaNueva>,
    val fechaInicio: String? = null,
    val fechaFin: String? = null,
)

enum class Rechazo {
    /** El código no existe, ya se usó o venció. */
    CODIGO_INVALIDO,

    /** Ya hay 4 celulares activos en el viaje. */
    VIAJE_COMPLETO,

    /** Demasiados intentos fallidos desde esta red: esperar. */
    DEMASIADOS_INTENTOS,

    /** Ya hay demasiadas invitaciones sin usar. */
    DEMASIADAS_INVITACIONES,

    /** Solo quien organiza el viaje puede hacerlo. */
    SOLO_ORGANIZADOR,

    /** El celular fue revocado o su token no sirve. */
    REVOCADO,

    /** Algún dato no es válido (el mensaje del servidor dice cuál). */
    DATOS_INVALIDOS,

    /** La clave de idempotencia ya se usó con otro pedido o venció: hay que usar una nueva. */
    CLAVE_REUTILIZADA,

    /** Este celular ya está activo en el viaje del código. */
    YA_ESTAS_EN_EL_VIAJE,

    /** Cualquier otro error del servidor. */
    OTRO,
}

sealed interface Resultado<out T> {
    data class Ok<T>(val valor: T) : Resultado<T>

    data class Rechazado(val motivo: Rechazo, val mensaje: String?, val reintentarEnMs: Long? = null) : Resultado<Nothing>

    /** El pedido no llegó al servidor (sin red) o no hace nada si se repite: se puede volver a probar. */
    data object SinConexion : Resultado<Nothing>

    /**
     * Crear o unirse pudo haber quedado hecho sin que llegara la respuesta (tiempo agotado, falla del servidor o del
     * camino). Repetirlo solo es seguro con la misma clave de idempotencia: el servidor devuelve la misma alta.
     */
    data object Incierto : Resultado<Nothing>

    data object AppDesactualizada : Resultado<Nothing>
}

data class Invitacion(val codigo: String, val venceEn: Long)

/** Un celular del viaje, como lo ve el servidor. */
data class CelularDelViaje(
    val dispositivo: String,
    val integrante: String,
    val nombre: String,
    val ultimoVistoEn: Long?,
    val ultimoSeqVisto: Long,
    val pendientes: Long,
    val revocado: Boolean,
)

/** Los celulares del viaje; [cabeza] es lo último que tiene el servidor y [ahora] su hora. */
data class Familia(val celulares: List<CelularDelViaje>, val cabeza: Long, val ahora: Long)

/** Lo que admite el servidor en `mis_tokens`. */
private const val MAX_TOKENS_PROPIOS = 50

class ClienteDeIdentidad(
    private val base: String,
    private val versionDeLaApp: String,
    private val esperaMaximaMs: Int = 30_000,
) {
    private class Respuesta(val estado: Int, val cuerpo: JsonObject?, val reintentarEnMs: Long?)

    private fun pedir(ruta: String, cuerpo: JsonObject?, token: String? = null, clave: String? = null): Respuesta {
        val c = URI.create(base.trimEnd('/') + ruta).toURL().openConnection() as HttpURLConnection
        try {
            c.requestMethod = if (cuerpo == null) "GET" else "POST"
            c.connectTimeout = esperaMaximaMs
            c.readTimeout = esperaMaximaMs
            if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
            if (clave != null) c.setRequestProperty("Idempotency-Key", clave)
            c.setRequestProperty("X-App-Version", versionDeLaApp)
            c.setRequestProperty("Accept", "application/json")
            if (cuerpo != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(cuerpo.toString().toByteArray(Charsets.UTF_8)) }
            }
            val estado = c.responseCode
            val texto = (if (estado >= 400) c.errorStream else c.inputStream)?.use { it.readBytes().toString(Charsets.UTF_8) }
            val json = try {
                texto?.let { Json.parseToJsonElement(it) as? JsonObject }
            } catch (_: RuntimeException) {
                null
            }
            val reintentar = c.getHeaderField("Retry-After")?.trim()?.toLongOrNull()?.takeIf { it >= 0 }?.times(1000)
            return Respuesta(estado, json, reintentar)
        } finally {
            c.disconnect()
        }
    }

    private fun texto(e: JsonElement?) = (e as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** `repetible`: repetir el pedido no hace daño (invitar); si no, lo que pudo llegar al servidor es incierto. */
    private fun <T> resultado(repetible: Boolean, llamada: () -> Respuesta, esperado: Int = 201, leer: (JsonObject?) -> T): Resultado<T> {
        val dudoso = if (repetible) Resultado.SinConexion else Resultado.Incierto
        val r = try {
            llamada()
        } catch (_: ConnectException) {
            return Resultado.SinConexion // no llegó a conectar: no se mandó nada
        } catch (_: UnknownHostException) {
            return Resultado.SinConexion
        } catch (_: NoRouteToHostException) {
            return Resultado.SinConexion
        } catch (_: IOException) {
            return dudoso
        }
        if (r.estado == esperado) {
            return try {
                Resultado.Ok(leer(r.cuerpo))
            } catch (_: RuntimeException) {
                dudoso // hecho en el servidor, pero la respuesta no se entiende
            }
        }
        if (r.estado == 426) return Resultado.AppDesactualizada
        if (r.estado == 408 || r.estado in 500..599) return dudoso
        val error = r.cuerpo?.get("error") as? JsonObject
        val codigo = texto(error?.get("codigo"))
        val motivo = when (codigo) {
            "codigo_invalido" -> Rechazo.CODIGO_INVALIDO
            "viaje_completo" -> Rechazo.VIAJE_COMPLETO
            "demasiados_intentos" -> Rechazo.DEMASIADOS_INTENTOS
            "demasiadas_invitaciones" -> Rechazo.DEMASIADAS_INVITACIONES
            "solo_organizador" -> Rechazo.SOLO_ORGANIZADOR
            "formato_invalido" -> Rechazo.DATOS_INVALIDOS
            "clave_reutilizada" -> Rechazo.CLAVE_REUTILIZADA
            "ya_estas_en_el_viaje" -> Rechazo.YA_ESTAS_EN_EL_VIAJE
            // 401 (no_autorizado, dispositivo_revocado) y 429 sin cuerpo se reconocen por el estado
            else -> if (r.estado == 429) Rechazo.DEMASIADOS_INTENTOS else if (r.estado == 401) Rechazo.REVOCADO else Rechazo.OTRO
        }
        return Resultado.Rechazado(motivo, texto(error?.get("mensaje")), r.reintentarEnMs)
    }

    private fun credenciales(o: JsonObject?) =
        Credenciales(texto(o!!["trip_id"])!!, texto(o["device_id"])!!, texto(o["member_id"])!!, texto(o["token"])!!)

    private fun perfil(p: Perfil) = mapOf(
        "nombre_dispositivo" to JsonPrimitive(p.nombreDelDispositivo),
        "apodo" to JsonPrimitive(p.apodo),
        "color" to JsonPrimitive(p.color),
        "emoji" to JsonPrimitive(p.emoji),
    )

    /**
     * Crea el viaje con este celular como organizador. Con `clave`, repetir el mismo pedido devuelve la misma alta; sin
     * ella, si la respuesta se pierde, volver a probar crea otro viaje.
     */
    fun crearViaje(viaje: ViajeNuevo, quien: Perfil, clave: String? = null): Resultado<Credenciales> = resultado(false, {
        pedir(
            "/v1/trips",
            JsonObject(
                mapOf(
                    "nombre" to JsonPrimitive(viaje.nombre),
                    "zona_horaria" to JsonPrimitive(viaje.zonaHoraria),
                    "fecha_inicio" to (viaje.fechaInicio?.let(::JsonPrimitive) ?: JsonNull),
                    "fecha_fin" to (viaje.fechaFin?.let(::JsonPrimitive) ?: JsonNull),
                    "monedas" to JsonArray(
                        viaje.monedas.map {
                            JsonObject(mapOf("codigo" to JsonPrimitive(it.codigo), "decimales" to JsonPrimitive(it.decimales), "simbolo" to JsonPrimitive(it.simbolo)))
                        },
                    ),
                ) + perfil(quien),
            ),
            clave = clave,
        )
    }, leer = ::credenciales)

    /**
     * Se une con un código de invitación como integrante nuevo. [misTokens]: los de los viajes que el celular ya tiene, para
     * que el servidor no lo sume dos veces al mismo.
     */
    fun unirse(codigo: String, quien: Perfil, clave: String? = null, misTokens: List<String> = emptyList()): Resultado<Credenciales> = resultado(false, {
        val propios = if (misTokens.isEmpty()) emptyMap() else mapOf("mis_tokens" to JsonArray(misTokens.takeLast(MAX_TOKENS_PROPIOS).map(::JsonPrimitive)))
        pedir("/v1/join", JsonObject(mapOf("codigo" to JsonPrimitive(codigo)) + perfil(quien) + propios), clave = clave)
    }, leer = ::credenciales)

    /** Se une con una invitación de reemplazo: queda como el integrante de siempre (con su apodo, color y emoji). */
    fun reemplazar(codigo: String, nombreDelDispositivo: String, clave: String? = null): Resultado<Credenciales> = resultado(false, {
        pedir("/v1/join", JsonObject(mapOf("codigo" to JsonPrimitive(codigo), "nombre_dispositivo" to JsonPrimitive(nombreDelDispositivo))), clave = clave)
    }, leer = ::credenciales)

    /** Pide un código para sumar a alguien (o para reemplazar el celular de un integrante). */
    fun invitar(c: Credenciales, reemplazaA: String? = null): Resultado<Invitacion> = resultado(true, {
        pedir("/v1/trips/${c.viaje}/invitations", JsonObject(mapOf("reemplaza_member_id" to (reemplazaA?.let(::JsonPrimitive) ?: JsonNull))), c.token)
    }) { o -> Invitacion(texto(o!!["codigo"])!!, numero(o["vence_en"])!!) }

    /** Los celulares del viaje y qué tan al día están. */
    fun familia(c: Credenciales): Resultado<Familia> = resultado(true, { pedir("/v1/trips/${c.viaje}/familia", null, c.token) }, esperado = 200) { o ->
        val celulares = (o!!["dispositivos"] as JsonArray).map { it.jsonObject }.map { d ->
            CelularDelViaje(
                texto(d["device_id"])!!, texto(d["member_id"])!!, texto(d["nombre"])!!, numero(d["ultimo_visto_en"]),
                numero(d["ultimo_seq_visto"])!!, numero(d["pendientes"])!!, numero(d["revocado_en"]) != null,
            )
        }
        Familia(celulares, numero(o["head_seq"])!!, numero(o["ahora"])!!)
    }

    /** Saca un celular del viaje (solo el organizador). Sin respuesta es incierto: pudo haber quedado hecho. */
    fun revocar(c: Credenciales, dispositivo: String): Resultado<Unit> =
        resultado(false, { pedir("/v1/trips/${c.viaje}/devices/$dispositivo/revoke", JsonObject(emptyMap()), c.token) }, esperado = 204) { }

    private fun numero(e: JsonElement?) = (e as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toLongOrNull()
}
