// Deja listo un comprobante elegido por la persona: las imágenes se re-codifican (así se pierden los metadatos EXIF, con la
// ubicación incluida), se achican y se les hace una miniatura; los PDF se copian tal cual. Todo corre fuera del hilo principal.
package com.eliasgonzalez.cuadernodegastos.adjuntos

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AdjuntoPreparado
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AltaDeAdjunto
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Un comprobante listo: sus archivos están en [carpeta] con el nombre del id. */
class Preparado(val datos: AdjuntoPreparado, val archivo: File, val miniatura: File?)

sealed interface ResultadoDePreparar {
    data class Listo(val preparado: Preparado) : ResultadoDePreparar

    /** Pasa de 5 MB (imagen) o 10 MB (PDF) aun después de achicarla. */
    data object DemasiadoGrande : ResultadoDePreparar

    /** Solo se aceptan fotos (JPEG, PNG, WebP) y PDF. */
    data object TipoNoPermitido : ResultadoDePreparar

    data object NoSePudoLeer : ResultadoDePreparar
}

class PreparadorDeAdjuntos(private val contenido: ContentResolver, private val carpeta: File) {
    fun preparar(uri: Uri, id: String, tipo: String? = contenido.getType(uri)): ResultadoDePreparar = try {
        carpeta.mkdirs()
        when {
            tipo == "application/pdf" -> pdf(uri, id)
            // una foto: cualquier formato que el celular sepa leer (HEIC de varios Samsung, GIF…); si no, no es una imagen
            // sin tipo conocido se mira el contenido: una foto de la cámara no siempre lo declara
            tipo == null || tipo == "application/octet-stream" || tipo.startsWith("image/") -> imagen(uri, id)
            else -> ResultadoDePreparar.TipoNoPermitido
        }
    } catch (_: IOException) {
        limpiar(id)
        ResultadoDePreparar.NoSePudoLeer
    } catch (_: SecurityException) {
        limpiar(id)
        ResultadoDePreparar.NoSePudoLeer
    } catch (_: OutOfMemoryError) {
        limpiar(id)
        ResultadoDePreparar.NoSePudoLeer
    }

    /** Lo que pudo quedar a medias de este id. */
    private fun limpiar(id: String) {
        for (n in listOf("$id.jpg", "$id.thumb.jpg", "$id.pdf")) File(carpeta, n).delete()
    }

    private fun huella(f: File): String {
        val h = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(16 * 1024); while (true) { val n = i.read(b); if (n < 0) break; h.update(b, 0, n) } }
        return h.digest().joinToString("") { "%02x".format(it) }
    }

    private fun pdf(uri: Uri, id: String): ResultadoDePreparar {
        val destino = File(carpeta, "$id.pdf")
        var total = 0L
        contenido.openInputStream(uri)?.use { i ->
            destino.outputStream().use { o ->
                val b = ByteArray(16 * 1024)
                while (true) {
                    val n = i.read(b)
                    if (n < 0) break
                    total += n
                    if (total > AltaDeAdjunto.MAX_BYTES_PDF) {
                        destino.delete()
                        return ResultadoDePreparar.DemasiadoGrande
                    }
                    o.write(b, 0, n)
                }
            }
        } ?: return ResultadoDePreparar.NoSePudoLeer
        if (total == 0L || !destino.inputStream().use { i -> ByteArray(5).also { i.read(it) }.toString(Charsets.ISO_8859_1) == "%PDF-" }) {
            destino.delete()
            return ResultadoDePreparar.TipoNoPermitido
        }
        return ResultadoDePreparar.Listo(Preparado(AdjuntoPreparado("application/pdf", total, huella(destino), false), destino, null))
    }

    private fun imagen(uri: Uri, id: String): ResultadoDePreparar {
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // con inJustDecodeBounds el resultado es siempre null: lo que importa son las medidas
        (contenido.openInputStream(uri) ?: return ResultadoDePreparar.NoSePudoLeer).use { BitmapFactory.decodeStream(it, null, medidas) }
        if (medidas.outWidth <= 0 || medidas.outHeight <= 0) return ResultadoDePreparar.TipoNoPermitido
        var muestra = 1
        // la imagen se lee ya achicada: nunca entera (una foto de 100 MP no entra en memoria)
        while (maxOf(medidas.outWidth, medidas.outHeight) / (muestra * 2) >= LADO_MAXIMO) muestra *= 2
        val opciones = BitmapFactory.Options().apply { inSampleSize = muestra }
        val leida = contenido.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) } ?: return ResultadoDePreparar.NoSePudoLeer
        val derecha = girada(leida, orientacion(uri))
        // un PNG con transparencia pasa a JPEG: sobre fondo blanco, no negro
        val grande = sobreBlanco(achicada(derecha, LADO_MAXIMO))
        val archivo = File(carpeta, "$id.jpg")
        // la calidad baja de a poco si todavía no entra en el máximo
        var calidad = 82
        do {
            archivo.outputStream().use { grande.compress(Bitmap.CompressFormat.JPEG, calidad, it) }
            calidad -= 12
        } while (archivo.length() > AltaDeAdjunto.MAX_BYTES_IMAGEN && calidad >= 40)
        if (archivo.length() > AltaDeAdjunto.MAX_BYTES_IMAGEN) {
            archivo.delete()
            return ResultadoDePreparar.DemasiadoGrande
        }
        val chica = achicada(grande, LADO_MINIATURA)
        val miniatura = File(carpeta, "$id.thumb.jpg")
        miniatura.outputStream().use { chica.compress(Bitmap.CompressFormat.JPEG, 70, it) }
        return ResultadoDePreparar.Listo(Preparado(AdjuntoPreparado("image/jpeg", archivo.length(), huella(archivo), true), archivo, miniatura))
    }

    private fun orientacion(uri: Uri): Int = runCatching {
        contenido.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

    private fun girada(b: Bitmap, orientacion: Int): Bitmap {
        val m = Matrix()
        when (orientacion) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            else -> return b
        }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    private fun sobreBlanco(b: Bitmap): Bitmap {
        if (!b.hasAlpha()) return b
        val plano = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(plano).apply {
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(b, 0f, 0f, null)
        }
        return plano
    }

    private fun achicada(b: Bitmap, lado: Int): Bitmap {
        val mayor = maxOf(b.width, b.height)
        if (mayor <= lado) return b
        val k = lado.toFloat() / mayor
        return Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)
    }

    companion object {
        const val LADO_MAXIMO = 1600
        const val LADO_MINIATURA = 256
    }
}
