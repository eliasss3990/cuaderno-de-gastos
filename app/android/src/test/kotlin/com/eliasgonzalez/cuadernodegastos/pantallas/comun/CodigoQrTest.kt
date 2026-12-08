package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodigoQrTest {
    @Test
    fun loQueSeDibujaSeLeeYDaElCodigo() {
        val lado = 200
        val celdas = QRCodeWriter().encode(textoDelQr("K7M49XQ2"), BarcodeFormat.QR_CODE, lado, lado)
        val puntos = IntArray(lado * lado) { if (celdas.get(it % lado, it / lado)) 0x000000 else 0xFFFFFF }
        val leido = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(lado, lado, puntos)))).text
        assertEquals("K7M49XQ2", codigoDeInvitacion(leido))
    }

    @Test
    fun elQrLlevaElEnlaceDeLaInvitacionConElCodigoEnElFragmento() {
        assertEquals("https://cuaderno.eliasg.uk/unirse#K7M49XQ2", textoDelQr("K7M49XQ2"))
        assertEquals(textoDelQr("K7M49XQ2"), enlaceDeInvitacion("K7M49XQ2"))
    }

    @Test
    fun seLeeElCodigoDeTodasLasFormasQuePuedenLlegar() {
        val formas = listOf(
            "https://cuaderno.eliasg.uk/unirse#K7M49XQ2", // el enlace y el QR nuevo
            "https://cuaderno.eliasg.uk/unirse/#K7M49XQ2", // con la barra final que agregan algunos chats
            "HTTPS://Cuaderno.Eliasg.UK/unirse#K7M49XQ2",
            "cuaderno://unirse#K7M49XQ2", // el botón «Abrir en la app» de la página
            "cuaderno://unirse/#k7m4-9xq2",
            "https://cuaderno.eliasg.uk/unirse#K7M4%209XQ2".replace("%20", " "),
            "cuaderno:K7M49XQ2", // el QR de las versiones anteriores
            " cuaderno:k7m49xq2 ",
        )
        for (forma in formas) assertEquals(forma, "K7M49XQ2", codigoDeInvitacion(forma))
    }

    @Test
    fun unQrOUnEnlaceDeOtraCosaNoEsUnaInvitacion() {
        val otros = listOf(
            "https://ejemplo.com",
            "https://ejemplo.com/unirse#K7M49XQ2", // otro dominio
            "https://cuaderno.eliasg.uk/otra#K7M49XQ2", // otra ruta
            "https://cuaderno.eliasg.uk/unirse.js#K7M49XQ2", // el script de la página, no la invitación
            "http://cuaderno.eliasg.uk/unirse#K7M49XQ2", // sin https
            "K7M49XQ2", // el código suelto, sin enlace
            "cuaderno:",
            "cuaderno:corto",
            "cuaderno://otra#K7M49XQ2",
            "https://cuaderno.eliasg.uk/unirse#K7M49XQ0", // 0, 1, I, L y O no están en el alfabeto de los códigos
            "https://cuaderno.eliasg.uk/unirse#K7M49XQ22", // largo de más
            "https://cuaderno.eliasg.uk/unirse#K7M49XQß", // ASCII solamente
            "https://cuaderno.eliasg.uk/unirse#",
            "",
        )
        for (otro in otros) assertNull(otro, codigoDeInvitacion(otro))
        assertEquals("K7M4-9XQ2", codigoParaLeer("K7M49XQ2"))
    }

    @Test
    fun unEnlaceDeInvitacionConCodigoMalo_abreIgualLaPantallaDeUnirse() {
        assertTrue(esEnlaceDeInvitacion("https://cuaderno.eliasg.uk/unirse#K7M49XQ0"))
        assertTrue(esEnlaceDeInvitacion("cuaderno://unirse"))
        assertTrue(esEnlaceDeInvitacion("https://cuaderno.eliasg.uk/unirse#K7M49XQ2"))
        assertFalse(esEnlaceDeInvitacion("https://ejemplo.com/unirse#K7M49XQ2"))
        assertFalse(esEnlaceDeInvitacion("cuaderno:K7M49XQ2"))
        assertFalse(esEnlaceDeInvitacion(""))
    }

    @Test
    fun deUnEnlaceSeTomaElCodigoYSeCortaEnLoQueYaNoLoEs() {
        // lo que un chat o una barra de direcciones puede agregar detrás del enlace
        for (cola in listOf("", ".", ",", ")", "&utm_source=x", "?x=1", "\n", " gracias", "!")) {
            val enlace = "https://cuaderno.eliasg.uk/unirse#K7M49XQ2$cola"
            assertEquals(enlace, "K7M49XQ2", codigoDeInvitacion(enlace))
        }
        // pero un código de más o con una letra que no es de código sigue sin servir
        assertNull(codigoDeInvitacion("https://cuaderno.eliasg.uk/unirse#K7M49XQ29."))
        assertNull(codigoDeInvitacion("https://cuaderno.eliasg.uk/unirse#K7M49XQ0."))
    }

    @Test
    fun unFragmentoCodificadoPorUnChatSeLeeComoLoLeeLaPagina() {
        for (fragmento in listOf("K7M4%2D9XQ2", "K7M4%209XQ2", "k7m4-9xq2", "K7M49XQ2%2E", "K7M49XQ2%")) {
            val enlace = "https://cuaderno.eliasg.uk/unirse#$fragmento"
            assertEquals(enlace, "K7M49XQ2", codigoDeInvitacion(enlace))
        }
        // un % mal escrito dentro del código no lo arregla
        assertNull(codigoDeInvitacion("https://cuaderno.eliasg.uk/unirse#K7M%ZZ9XQ2"))
    }

    @Test
    fun soloUnIntentDeVerConUnEnlaceDeInvitacionLlevaALaPantallaDeUnirse() {
        val bueno = "https://cuaderno.eliasg.uk/unirse#K7M49XQ2"
        val ver = "android.intent.action.VIEW"
        assertEquals("K7M49XQ2", invitacionDeUnIntent(ver, bueno, desdeElHistorial = false))
        assertEquals("K7M49XQ2", invitacionDeUnIntent(ver, "cuaderno://unirse#K7M49XQ2", desdeElHistorial = false))
        // un enlace de invitación sin código que sirva: abre unirse igual (con "")
        assertEquals("", invitacionDeUnIntent(ver, "https://cuaderno.eliasg.uk/unirse#K7M49XQ0", desdeElHistorial = false))
        assertEquals("", invitacionDeUnIntent(ver, "cuaderno://unirse", desdeElHistorial = false))
        // reabrir desde recientes repite el intent de la primera vez: no se vuelve a atender
        assertNull(invitacionDeUnIntent(ver, bueno, desdeElHistorial = true))
        // lo que no es una invitación
        assertNull(invitacionDeUnIntent("android.intent.action.MAIN", bueno, desdeElHistorial = false))
        assertNull(invitacionDeUnIntent(null, bueno, desdeElHistorial = false))
        assertNull(invitacionDeUnIntent(ver, null, desdeElHistorial = false))
        assertNull(invitacionDeUnIntent(ver, "https://ejemplo.com/unirse#K7M49XQ2", desdeElHistorial = false))
        assertNull(invitacionDeUnIntent(ver, "content://cosa/otra", desdeElHistorial = false))
        assertNull(invitacionDeUnIntent(ver, "", desdeElHistorial = false))
    }
}
