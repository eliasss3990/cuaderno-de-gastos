// Los tres botones para traer un comprobante: sacar una foto, elegirla de la galería o traer un PDF. Los usan Cargar gasto y
// el detalle del gasto.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import java.io.File

/** [alElegir]: el comprobante elegido y, si lo dejó la cámara, su archivo temporal (para borrarlo). [sinCamara]: no hay cámara en este celular. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElegirComprobante(habilitado: Boolean, alElegir: (Uri, File?) -> Unit, sinCamara: () -> Unit = {}) {
    val contexto = LocalContext.current
    var fotoEn by rememberSaveable { mutableStateOf<String?>(null) }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? -> uri?.let { alElegir(it, null) } }
    val archivos = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let { alElegir(it, null) } }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saco ->
        val f = fotoEn?.let(::File)
        fotoEn = null
        if (f == null) return@rememberLauncherForActivityResult
        if (saco) alElegir(Uri.fromFile(f), f) else f.delete()
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        ChipDeAccion(stringResource(R.string.comprobante_foto), {
            val f = File(File(contexto.cacheDir, "fotos").apply { mkdirs() }, "foto-${System.nanoTime()}.jpg")
            // una foto a la vez: si quedó una a medias, esa carpeta se limpia al abrir la app
            fotoEn = f.absolutePath
            try {
                camara.launch(FileProvider.getUriForFile(contexto, contexto.packageName + ".fotos", f))
            } catch (_: ActivityNotFoundException) {
                fotoEn = null
                sinCamara()
            }
        }, habilitado = habilitado)
        ChipDeAccion(stringResource(R.string.comprobante_galeria), { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, habilitado = habilitado)
        ChipDeAccion(stringResource(R.string.comprobante_archivo), { archivos.launch(arrayOf("application/pdf", "image/*")) }, habilitado = habilitado)
    }
}
