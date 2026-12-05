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

private const val PREFIJO = "cuaderno:"

/** Lo que va dentro del QR. */
fun textoDelQr(codigo: String) = PREFIJO + codigo

/** El código de invitación de un QR leído, o null si el QR es de otra cosa. */
fun codigoDelQr(leido: String): String? =
    leido.trim().takeIf { it.startsWith(PREFIJO) }?.removePrefix(PREFIJO)?.uppercase()?.takeIf { it.matches(Regex("[A-Z0-9]{8}")) }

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
