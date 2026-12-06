// Los comprobantes del gasto: sacar una foto, elegirla de la galería o traer un PDF. Hasta 3; se pueden quitar (y deshacer).
package com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.partes

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AltaDeAdjunto
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.AccionesDeCargarGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.CargarGastoEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.Comprobante
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.AvisoBreve
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Comprobantes(estado: CargarGastoEstado, acciones: AccionesDeCargarGasto) {
    val contexto = LocalContext.current
    var fotoEn by rememberSaveable { mutableStateOf<String?>(null) }
    var sinCamara by remember { mutableStateOf(false) }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? -> uri?.let { acciones.alElegirComprobante(it, null) } }
    val archivos = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let { acciones.alElegirComprobante(it, null) } }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saco ->
        val f = fotoEn?.let(::File)
        fotoEn = null
        if (f == null) return@rememberLauncherForActivityResult
        if (saco) acciones.alElegirComprobante(Uri.fromFile(f), f) else f.delete()
    }
    val lleno = estado.comprobantes.size >= AltaDeAdjunto.MAXIMO_POR_DUENO
    // mientras se guarda no se agrega ni se quita nada
    val puede = !lleno && !estado.enviando
    // un aviso de que se quitó uno, y se va solo
    // la clave incluye cuántos hay: un segundo quitado reinicia los 6 s
    LaunchedEffect(estado.comprobanteQuitado, estado.comprobantes.size) {
        if (estado.comprobanteQuitado) {
            delay(6_000)
            acciones.alVencerQuitar()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        Text(
            if (estado.comprobantes.isEmpty()) stringResource(R.string.comprobante_titulo) else stringResource(R.string.comprobante_titulo_con, estado.comprobantes.size, AltaDeAdjunto.MAXIMO_POR_DUENO),
            style = Tema.texto.etiqueta, color = Tema.colores.tinta,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            ChipDeAccion(stringResource(R.string.comprobante_foto), {
                val f = File(File(contexto.cacheDir, "fotos").apply { mkdirs() }, "foto-${System.nanoTime()}.jpg")
                // una foto a la vez: si quedó una a medias, esa carpeta se limpia al abrir la app
                fotoEn = f.absolutePath
                try {
                    camara.launch(FileProvider.getUriForFile(contexto, contexto.packageName + ".fotos", f))
                } catch (_: ActivityNotFoundException) {
                    fotoEn = null
                    sinCamara = true
                }
            }, habilitado = puede)
            ChipDeAccion(stringResource(R.string.comprobante_galeria), { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, habilitado = puede)
            ChipDeAccion(stringResource(R.string.comprobante_archivo), { archivos.launch(arrayOf("application/pdf", "image/*")) }, habilitado = puede)
        }
        // siempre se dice por qué los botones están apagados o qué se puede agregar
        Text(stringResource(if (lleno) R.string.comprobante_lleno else R.string.comprobante_ayuda), style = Tema.texto.aviso, color = Tema.colores.apagado)
        estado.comprobantes.forEachIndexed { i, c ->
            val n = estado.comprobantes.take(i + 1).count { it.esPdf == c.esPdf }
            Fila(c, if (c.esPdf) stringResource(R.string.comprobante_pdf_n, n) else stringResource(R.string.comprobante_foto_n, n), !estado.enviando) { acciones.alQuitarComprobante(c.id) }
        }
        if (estado.comprobanteQuitado) {
            AvisoBreve(stringResource(R.string.comprobante_quitado), accion = stringResource(R.string.comprobante_deshacer), alTocarAccion = acciones.alDeshacerQuitar)
        }
        val error = estado.errorDeComprobante ?: if (sinCamara) R.string.comprobante_sin_camara else null
        if (error != null) Text(stringResource(error), style = Tema.texto.aviso, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
private fun Fila(c: Comprobante, nombre: String, puedeQuitar: Boolean, alQuitar: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            val imagen = remember(c.miniatura) { c.miniatura?.let { android.graphics.BitmapFactory.decodeFile(it)?.asImageBitmap() } }
            when {
                c.preparando -> CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                imagen != null -> Image(imagen, null, Modifier.size(56.dp), contentScale = ContentScale.Crop)
                else -> Text("PDF", style = Tema.texto.fuerte, color = Tema.colores.apagado)
            }
        }
        Text(if (c.preparando) stringResource(R.string.comprobante_preparando) else nombre, style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
        val etiqueta = stringResource(R.string.comprobante_quitar_n, nombre)
        TextButton(alQuitar, Modifier.heightIn(min = 48.dp).semantics { contentDescription = etiqueta }, enabled = puedeQuitar) {
            Text(stringResource(R.string.comprobante_quitar), color = if (puedeQuitar) Tema.colores.error else Tema.colores.apagado)
        }
    }
}
