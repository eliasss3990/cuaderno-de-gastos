// Deja la lámina como imagen en la caché y abre el menú de compartir de Android.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

object CompartirLamina {
    /** Guarda la imagen (bloquea) y devuelve su archivo; las anteriores se borran. Null si no se pudo escribir. */
    fun guardar(contexto: Context, imagen: Bitmap, numero: Int): File? = try {
        val carpeta = File(contexto.cacheDir, "resumen").apply { mkdirs() }
        carpeta.listFiles()?.forEach { it.delete() }
        File(carpeta, "resumen-final-$numero.png").also { f -> f.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    } catch (_: IOException) {
        null
    }

    fun intencion(contexto: Context, archivo: File, titulo: String): Intent {
        val uri = FileProvider.getUriForFile(contexto, contexto.packageName + ".fotos", archivo)
        val enviar = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(enviar, titulo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
