// Pregunta cuál es la última versión publicada, y baja su instalador comprobando la huella. Bloquea.
package com.eliasgonzalez.cuadernodegastos.red.actualizacion

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

enum class FalloDeActualizacion {
    SIN_CONEXION,

    /** GitHub contestó algo que no sirve, o no hay una publicación de la app. */
    SIN_PUBLICACION,

    /** Lo bajado no coincide con su huella, o llegó cortado: no se instala. */
    ARCHIVO_DANADO,

    /** Llegó entero pero no es una versión de esta app firmada igual: reintentar no lo arregla. */
    NO_ES_ESTA_APP,

    /** No se pudo escribir en el celular (sin lugar, por ejemplo). */
    NO_SE_PUDO_GUARDAR,
}

sealed interface Busqueda {
    data class Ultima(val version: VersionPublicada) : Busqueda

    data class Fallo(val motivo: FalloDeActualizacion) : Busqueda
}

sealed interface Descarga {
    data class Lista(val instalador: File) : Descarga

    data class Fallo(val motivo: FalloDeActualizacion) : Descarga
}

/** `repositorio` es la página del repositorio en GitHub. */
class ClienteDeActualizaciones(private val repositorio: String, private val esperaMs: Int = 15_000) {
    private companion object {
        /** Un instalador no pesa más que esto: más es otra cosa. */
        const val TOPE_DEL_INSTALADOR = 200L * 1024 * 1024
        const val TOPE_DE_LA_HUELLA = 1024
    }

    private fun abrir(url: String, seguir: Boolean = true) = (URI.create(url).toURL().openConnection() as HttpURLConnection).apply {
        connectTimeout = esperaMs
        readTimeout = esperaMs
        instanceFollowRedirects = seguir
    }

    /**
     * Por la página web y no por la API: la API anónima tiene un cupo por red pública que se agota solo (varios celulares
     * detrás de la misma conexión).
     */
    fun ultima(): Busqueda {
        val c = try {
            abrir("${repositorio.trimEnd('/')}/releases/latest", seguir = false)
        } catch (_: IOException) {
            return Busqueda.Fallo(FalloDeActualizacion.SIN_CONEXION)
        }
        return try {
            val estado = c.responseCode
            val version = if (estado in 300..399) etiquetaDeLaRedireccion(c.getHeaderField("Location"))?.let(::versionDeLaEtiqueta) else null
            if (version == null) Busqueda.Fallo(FalloDeActualizacion.SIN_PUBLICACION) else Busqueda.Ultima(publicada(repositorio, version))
        } catch (_: IOException) {
            Busqueda.Fallo(FalloDeActualizacion.SIN_CONEXION)
        } finally {
            c.disconnect()
        }
    }

    private fun huellaEsperada(url: String): String? {
        val c = abrir(url)
        return try {
            if (c.responseCode != 200) return null
            val texto = c.inputStream.use { entrada -> String(entrada.readNBytesCompat(TOPE_DE_LA_HUELLA), Charsets.UTF_8) }
            // formato de sha256sum: la huella y, quizás, el nombre del archivo
            texto.trim().substringBefore(' ').lowercase().takeIf { it.matches(Regex("[0-9a-f]{64}")) }
        } finally {
            c.disconnect()
        }
    }

    private fun java.io.InputStream.readNBytesCompat(tope: Int): ByteArray {
        val salida = java.io.ByteArrayOutputStream()
        val bloque = ByteArray(256)
        while (salida.size() < tope) {
            val n = read(bloque)
            if (n < 0) break
            salida.write(bloque, 0, n)
        }
        return salida.toByteArray()
    }

    private fun huellaDe(archivo: File): String {
        val d = MessageDigest.getInstance("SHA-256")
        archivo.inputStream().use { entrada ->
            val bloque = ByteArray(64 * 1024)
            while (true) {
                val n = entrada.read(bloque)
                if (n < 0) break
                d.update(bloque, 0, n)
            }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Baja el instalador a `carpeta`. Solo queda con su nombre final si llegó entero y su huella coincide; uno ya bajado
     * y correcto no se vuelve a bajar. `alAvanzar` recibe el porcentaje (si se sabe el tamaño).
     */
    fun bajar(v: VersionPublicada, carpeta: File, alAvanzar: (Int) -> Unit = {}): Descarga {
        val destino = File(carpeta, "cuaderno-${v.version}.apk")
        val parte = File(carpeta, "${destino.name}.parte")
        return try {
            val esperada = huellaEsperada(v.huella) ?: return Descarga.Fallo(FalloDeActualizacion.SIN_PUBLICACION)
            if (destino.isFile && huellaDe(destino) == esperada) return Descarga.Lista(destino)
            if (!carpeta.isDirectory && !carpeta.mkdirs()) return Descarga.Fallo(FalloDeActualizacion.NO_SE_PUDO_GUARDAR)
            // lo de versiones anteriores no se acumula
            carpeta.listFiles()?.forEach { it.delete() }
            val c = abrir(v.instalador)
            try {
                if (c.responseCode != 200) return Descarga.Fallo(FalloDeActualizacion.SIN_PUBLICACION)
                val total = c.getHeaderField("Content-Length")?.toLongOrNull()
                var recibido = 0L
                val salida = try {
                    parte.outputStream()
                } catch (_: IOException) {
                    return Descarga.Fallo(FalloDeActualizacion.NO_SE_PUDO_GUARDAR)
                }
                salida.use { s ->
                    c.inputStream.use { entrada ->
                        val bloque = ByteArray(64 * 1024)
                        var anterior = -1
                        while (true) {
                            val n = entrada.read(bloque)
                            if (n < 0) break
                            recibido += n
                            if (recibido > TOPE_DEL_INSTALADOR) return Descarga.Fallo(FalloDeActualizacion.ARCHIVO_DANADO)
                            try {
                                s.write(bloque, 0, n)
                            } catch (_: IOException) {
                                return Descarga.Fallo(FalloDeActualizacion.NO_SE_PUDO_GUARDAR)
                            }
                            if (total != null && total > 0) {
                                val pct = (recibido * 100 / total).toInt().coerceIn(0, 100)
                                if (pct != anterior) alAvanzar(pct).also { anterior = pct }
                            }
                        }
                    }
                }
                if (total != null && recibido != total) return Descarga.Fallo(FalloDeActualizacion.ARCHIVO_DANADO)
            } finally {
                c.disconnect()
            }
            if (huellaDe(parte) != esperada) return Descarga.Fallo(FalloDeActualizacion.ARCHIVO_DANADO)
            if (!parte.renameTo(destino)) return Descarga.Fallo(FalloDeActualizacion.NO_SE_PUDO_GUARDAR)
            Descarga.Lista(destino)
        } catch (_: IOException) {
            Descarga.Fallo(FalloDeActualizacion.SIN_CONEXION)
        } finally {
            parte.delete()
        }
    }
}
