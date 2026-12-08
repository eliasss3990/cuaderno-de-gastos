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
import com.eliasgonzalez.cuadernodegastos.BuildConfig
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

// El nombre de la invitación en la ruta del servidor (/unirse) y en el esquema de la app (cuaderno://unirse): es parte del protocolo, no del despliegue.
private const val RUTA_DE_INVITACION = "unirse"

// El formato del QR de las versiones anteriores (cuaderno:CODIGO): quedó congelado en esas versiones, por eso no sigue al esquema configurable.
private const val ENLACE_VIEJO = "cuaderno:"

// El alfabeto y el largo de un código son los del servidor (credenciales.ts): no se configuran, y una prueba los compara con
// conformance/codigos.json para que las dos copias no se separen.
internal const val ALFABETO = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
internal const val LARGO = 8

/**
 * Cada forma con la que puede llegar un código: el enlace del [servidor] (con y sin barra final) y el del [esquema] propio de la app, que
 * es el del botón de la página. Todo termina en «#»: lo que sigue es el código.
 */
internal fun formasDelEnlace(servidor: String, esquema: String): List<String> {
    val base = servidor.trimEnd('/')
    return listOf("$base/$RUTA_DE_INVITACION#", "$base/$RUTA_DE_INVITACION/#", "$esquema://$RUTA_DE_INVITACION#", "$esquema://$RUTA_DE_INVITACION/#")
}

// el servidor y el esquema salen de gradle.properties (BuildConfig): nada de esto está escrito a mano acá
private val FORMAS_DEL_ENLACE = formasDelEnlace(BuildConfig.SERVIDOR, BuildConfig.ESQUEMA_DE_INVITACION)

// la primera forma es la que se arma y se comparte (https://<servidor>/unirse#): las demás solo se leen
private val ENLACE_DE_INVITACION = FORMAS_DEL_ENLACE.first()

/** El enlace de una invitación (lo que lleva el QR y lo que se comparte). El código va en el fragmento (#): el navegador no lo manda al servidor. */
fun enlaceDeInvitacion(codigo: String) = ENLACE_DE_INVITACION + codigo

/** Lo que va dentro del QR. */
fun textoDelQr(codigo: String) = enlaceDeInvitacion(codigo)

/** Los espacios que cuenta `\s` de JavaScript, que es lo que usan el servidor y la página (el `isWhitespace` de Kotlin no es el mismo conjunto). */
private fun esEspacio(c: Char) = c in "\t\n\u000b\u000c\r \u00a0\u1680\u2028\u2029\u202f\u205f\u3000\ufeff" || c in '\u2000'..'\u200a'

/** Lo que separa los grupos de un código: espacios y guiones (el común, los Unicode y el signo menos). */
private fun esSeparador(c: Char) = esEspacio(c) || c == '-' || c in '\u2010'..'\u2015' || c == '\u2212'

/** Como `normalizarCodigo` del servidor: sin espacios ni guiones, solo ASCII, en mayúsculas, del largo y del alfabeto de un código; si no, null. */
internal fun normalizarCodigo(texto: String): String? {
    val sinSeparadores = texto.filterNot(::esSeparador)
    if (sinSeparadores.any { it.code > 0x7f }) return null
    val limpio = sinSeparadores.uppercase()
    return limpio.takeIf { it.length == LARGO && it.all { c -> c in ALFABETO } }
}

/** Lo que un chat o un navegador codificó en el fragmento (%2D, %20); un % mal escrito se deja como está. */
private fun decodificar(fragmento: String): String =
    runCatching { java.net.URLDecoder.decode(fragmento.replace("+", "%2B"), "UTF-8") }.getOrDefault(fragmento)

/** El código de invitación de un QR o de un enlace, o null si es de otra cosa (o el código no tiene forma de código). */
fun codigoDeInvitacion(leido: String): String? {
    val texto = leido.trim(::esEspacio)
    // del fragmento se toma lo que parece un código y se corta en lo primero que no lo es (un «.» o un «&x=1» que agregó un chat)
    FORMAS_DEL_ENLACE.firstOrNull { texto.startsWith(it, ignoreCase = true) }?.let { forma ->
        val tramo = decodificar(texto.substring(forma.length)).takeWhile { it.isLetterOrDigit() || esSeparador(it) }
        // si el tramo entero no es un código, se prueba cortando en lo primero que no es un separador común (una raya larga y un texto detrás) y en el primer espacio
        return normalizarCodigo(tramo) ?: normalizarCodigo(tramo.takeWhile { it.isLetterOrDigit() || it == '-' || esEspacio(it) }) ?: normalizarCodigo(tramo.takeWhile { !esEspacio(it) })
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
fun esEnlaceDeInvitacion(leido: String): Boolean = leido.trim(::esEspacio).let { texto -> FORMAS_DEL_ENLACE.any { texto.startsWith(it.dropLast(1), ignoreCase = true) } }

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
