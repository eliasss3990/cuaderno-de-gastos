package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodigoQrTest {
    @Test
    fun loQueSeDibujaSeLeeYDaElCodigo() {
        val lado = 200
        val celdas = QRCodeWriter().encode(textoDelQr("K7M49XQ2"), BarcodeFormat.QR_CODE, lado, lado)
        val puntos = IntArray(lado * lado) { if (celdas.get(it % lado, it / lado)) 0x000000 else 0xFFFFFF }
        val leido = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(lado, lado, puntos)))).text
        assertEquals("K7M49XQ2", codigoDelQr(leido))
    }

    @Test
    fun unQrDeOtraCosaNoEsUnaInvitacion() {
        for (otro in listOf("https://ejemplo.com", "K7M49XQ2", "cuaderno:", "cuaderno:corto", "cuaderno:K7M4-9XQ2", "")) assertNull(otro, codigoDelQr(otro))
        assertEquals("K7M49XQ2", codigoDelQr(" cuaderno:k7m49xq2 "))
        assertEquals("K7M4-9XQ2", codigoParaLeer("K7M49XQ2"))
    }
}
