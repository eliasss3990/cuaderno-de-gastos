// Los archivos de los adjuntos por HTTP: PUT y GET de /v1/trips/{viaje}/attachments/{id} (y /thumb). Los bytes pasan en
// streaming (nada de cargar 10 MB en memoria). Nunca escribe el token en ningún lado.
package com.eliasgonzalez.cuadernodegastos.red

import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.ResultadoDeArchivo
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.ServidorDeArchivos
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI

class ClienteDeArchivos(
    private val base: String,
    private val viaje: String,
    private val token: () -> String,
    private val versionDeLaApp: String,
    private val esperaMaximaMs: Int = 60_000,
) : ServidorDeArchivos {
    private fun conexion(id: String, miniatura: Boolean, metodo: String): HttpURLConnection {
        // la ruta se arma solo con UUID: nada de lo que viene de afuera puede salirse de ella
        require(UUID.matches(id) && UUID.matches(viaje)) { "id inválido" }
        val ruta = "/v1/trips/$viaje/attachments/$id" + if (miniatura) "/thumb" else ""
        val c = URI.create(base.trimEnd('/') + ruta).toURL().openConnection() as HttpURLConnection
        c.requestMethod = metodo
        c.instanceFollowRedirects = false
        c.connectTimeout = esperaMaximaMs
        c.readTimeout = esperaMaximaMs
        c.setRequestProperty("Authorization", "Bearer ${token()}")
        c.setRequestProperty("X-App-Version", versionDeLaApp)
        return c
    }

    /** Qué hace el ciclo con cada estado que no es éxito. */
    private fun falla(estado: Int, c: HttpURLConnection): ResultadoDeArchivo = when (estado) {
        401 -> ResultadoDeArchivo.Revocado
        // ocupado, demasiados pedidos o una falla suya: se reintenta con espera (la que pida el servidor)
        408, 429, in 500..599 -> ResultadoDeArchivo.Reintentar(c.getHeaderField("Retry-After")?.trim()?.toLongOrNull()?.takeIf { it >= 0 }?.times(1000)?.coerceAtMost(QUINCE_MINUTOS_MS))
        // app vieja: reintentar cada tanto, hasta que se actualice
        426 -> ResultadoDeArchivo.Reintentar(QUINCE_MINUTOS_MS)
        // 400, 403, 404, 413, 415, 426…: reintentarlo no lo arregla
        else -> ResultadoDeArchivo.Rechazado
    }

    private companion object {
        const val QUINCE_MINUTOS_MS = 15 * 60_000L
        val UUID = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    }

    override fun subir(id: String, archivo: File, mime: String, miniatura: Boolean): ResultadoDeArchivo {
        val c = try {
            conexion(id, miniatura, "PUT")
        } catch (_: IOException) {
            return ResultadoDeArchivo.Reintentar()
        }
        try {
            c.doOutput = true
            c.setRequestProperty("Content-Type", mime)
            c.setFixedLengthStreamingMode(archivo.length())
            archivo.inputStream().use { entrada -> c.outputStream.use { entrada.copyTo(it) } }
            val estado = c.responseCode
            return if (estado in 200..299) ResultadoDeArchivo.Listo else falla(estado, c)
        } catch (_: IOException) {
            return ResultadoDeArchivo.Reintentar()
        } finally {
            c.disconnect()
        }
    }

    override fun bajar(id: String, miniatura: Boolean, destino: OutputStream): ResultadoDeArchivo {
        val c = try {
            conexion(id, miniatura, "GET")
        } catch (_: IOException) {
            return ResultadoDeArchivo.Reintentar()
        }
        try {
            val estado = c.responseCode
            if (estado !in 200..299) return falla(estado, c)
            c.inputStream.use { it.copyTo(destino) }
            return ResultadoDeArchivo.Listo
        } catch (_: IOException) {
            return ResultadoDeArchivo.Reintentar()
        } finally {
            c.disconnect()
        }
    }
}
