// Los adjuntos (comprobantes) en el celular: qué se sabe de cada uno y dónde está su archivo. Una sola caché: nada de
// la caché HTTP. Los archivos son una copia: si falta, se vuelve a bajar.
package com.eliasgonzalez.cuadernodegastos.dominio.adjuntos

import java.io.File
import java.io.OutputStream

enum class EstadoAdjunto {
    /** Hecho en este celular, el archivo todavía no está en el servidor. */
    PENDIENTE_SUBIDA,

    /** En el servidor y sin copia en este celular (se baja al abrirlo). */
    SUBIDO,

    /** En el servidor y con copia acá. */
    DESCARGADO,

    /** El servidor no lo acepta o no se pudo bajar bien: no se reintenta solo. */
    ERROR,
}

data class AdjuntoLocal(
    val id: String,
    val mime: String,
    val bytes: Long,
    val sha256: String,
    val estado: EstadoAdjunto,
    val tieneMiniatura: Boolean,
    val intentos: Int = 0,
    val proximoIntentoEn: Long? = null,
    val ultimoAccesoEn: Long? = null,
) {
    /** La extensión la fija el tipo, nunca un nombre. */
    val extension: String get() = when (mime) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "pdf"
    }
}

/** Lo que el celular guarda de los adjuntos de un viaje. */
interface RegistroDeAdjuntos {
    fun guardar(a: AdjuntoLocal)

    fun leer(id: String): AdjuntoLocal?

    fun enEstado(estado: EstadoAdjunto): List<AdjuntoLocal>

    fun todos(): List<AdjuntoLocal>

    fun borrar(id: String)
}

class RegistroDeAdjuntosEnMemoria : RegistroDeAdjuntos {
    private val filas = linkedMapOf<String, AdjuntoLocal>()

    override fun guardar(a: AdjuntoLocal) {
        filas[a.id] = a
    }

    override fun leer(id: String) = filas[id]

    override fun enEstado(estado: EstadoAdjunto) = filas.values.filter { it.estado == estado }

    override fun todos() = filas.values.toList()

    override fun borrar(id: String) {
        filas.remove(id)
    }
}

/** Cómo salió un pedido de archivo al servidor. */
sealed interface ResultadoDeArchivo {
    data object Listo : ResultadoDeArchivo

    /** Sin red, ocupado o con falla suya: volver a intentar (`enMs` si el servidor lo pidió). */
    data class Reintentar(val enMs: Long? = null) : ResultadoDeArchivo

    /** El servidor no lo acepta (o no existe): reintentar no lo arregla. */
    data object Rechazado : ResultadoDeArchivo

    /** Este celular ya no puede pedir nada. */
    data object Revocado : ResultadoDeArchivo
}

/** El servidor de archivos, visto desde el celular (en la app lo implementa el cliente HTTP). */
interface ServidorDeArchivos {
    fun subir(id: String, archivo: File, mime: String, miniatura: Boolean): ResultadoDeArchivo

    /** Escribe los bytes en `destino` (el que llama verifica lo que recibió). */
    fun bajar(id: String, miniatura: Boolean, destino: OutputStream): ResultadoDeArchivo
}
