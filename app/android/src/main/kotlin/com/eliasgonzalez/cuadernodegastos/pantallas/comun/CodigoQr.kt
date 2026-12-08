// El código de invitación en QR: qué lleva adentro, cómo se lee y cómo se dibuja.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

private const val ENLACE = "https://cuaderno.eliasg.uk/unirse#"
private const val ENLACE_VIEJO = "cuaderno:"
private const val ALFABETO = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
private const val LARGO = 8

// cada forma con la que puede llegar un código: el enlace, el botón de la página y el QR de las versiones anteriores
private val FORMAS_DEL_ENLACE = listOf(ENLACE, "https://cuaderno.eliasg.uk/unirse/#", "cuaderno://unirse#", "cuaderno://unirse/#")

/** El enlace de una invitación (lo que lleva el QR y lo que se comparte). El código va en el fragmento (#): el navegador no lo manda al servidor. */
fun enlaceDeInvitacion(codigo: String) = ENLACE + codigo

/** Lo que va dentro del QR. */
fun textoDelQr(codigo: String) = enlaceDeInvitacion(codigo)

/** Como `normalizarCodigo` del servidor: sin espacios ni guiones, solo ASCII, en mayúsculas, del largo y del alfabeto de un código; si no, null. */
internal fun normalizarCodigo(texto: String): String? {
    val sinSeparadores = texto.filterNot { it.isWhitespace() || it == '-' || it in '\u2010'..'\u2015' || it == '\u2212' }
    if (sinSeparadores.any { it.code > 0x7f }) return null
    val limpio = sinSeparadores.uppercase()
    return limpio.takeIf { it.length == LARGO && it.all { c -> c in ALFABETO } }
}

/** Lo que un chat o un navegador codificó en el fragmento (%2D, %20); un % mal escrito se deja como está. */
private fun decodificar(fragmento: String): String =
    runCatching { java.net.URLDecoder.decode(fragmento.replace("+", "%2B"), "UTF-8") }.getOrDefault(fragmento)

/** El código de invitación de un QR o de un enlace, o null si es de otra cosa (o el código no tiene forma de código). */
fun codigoDeInvitacion(leido: String): String? {
    val texto = leido.trim()
    // del fragmento se toma lo que parece un código y se corta en lo primero que no lo es (un «.» o un «&x=1» que agregó un chat)
    FORMAS_DEL_ENLACE.firstOrNull { texto.startsWith(it, ignoreCase = true) }?.let { forma ->
        val tramo = decodificar(texto.substring(forma.length)).takeWhile { it.isLetterOrDigit() || it == '-' || it.isWhitespace() }
        return normalizarCodigo(tramo) ?: normalizarCodigo(tramo.takeWhile { !it.isWhitespace() })
    }
    return texto.takeIf { it.startsWith(ENLACE_VIEJO, ignoreCase = true) }?.substring(ENLACE_VIEJO.length)?.let(::normalizarCodigo)
}

/**
 * Lo que trae un intent de la app: el código de la invitación, "" si es un enlace de invitación sin un código que sirva, o null si no
 * es una invitación. Un intent que viene del historial de recientes (se repite el de la primera vez) no cuenta.
 */
fun invitacionDeUnIntent(accion: String?, datos: String?, desdeElHistorial: Boolean): String? {
    if (accion != "android.intent.action.VIEW" || desdeElHistorial || datos == null) return null
    return codigoDeInvitacion(datos) ?: if (esEnlaceDeInvitacion(datos)) "" else null
}

/** ¿Es un enlace de invitación (aunque su código no sirva)? Abre la pantalla de unirse. */
fun esEnlaceDeInvitacion(leido: String): Boolean = leido.trim().let { texto -> FORMAS_DEL_ENLACE.any { texto.startsWith(it.dropLast(1), ignoreCase = true) } }

/** "K7M49XQ2" como se lee en voz alta: "K7M4-9XQ2". */
fun codigoParaLeer(codigo: String) = codigo.chunked(4).joinToString("-")

/** Siempre negro sobre blanco (es lo que leen las cámaras), con el margen que pide el formato. */
@Composable
fun CodigoQr(codigo: String, descripcion: String, modifier: Modifier = Modifier) {
    val celdas = remember(codigo) { QRCodeWriter().encode(textoDelQr(codigo), BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 4)) }
    Canvas(modifier.aspectRatio(1f).background(Color.White).semantics { contentDescription = descripcion }) {
        val lado = size.width / celdas.width
        for (y in 0 until celdas.height) {
            for (x in 0 until celdas.width) {
                // un pelo más grande: sin rayas entre celdas
                if (celdas.get(x, y)) drawRect(Color.Black, Offset(x * lado, y * lado), Size(lado + 0.5f, lado + 0.5f))
            }
        }
    }
}
