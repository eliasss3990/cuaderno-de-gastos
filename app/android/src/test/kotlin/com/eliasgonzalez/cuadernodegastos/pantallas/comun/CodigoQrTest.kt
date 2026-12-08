package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.eliasgonzalez.cuadernodegastos.Enlaces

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
        assertEquals("${Enlaces.SERVIDOR}/unirse#K7M49XQ2", textoDelQr("K7M49XQ2"))
        assertEquals(textoDelQr("K7M49XQ2"), enlaceDeInvitacion("K7M49XQ2"))
    }

    @Test
    fun seLeeElCodigoDeTodasLasFormasQuePuedenLlegar() {
        val formas = listOf(
            "${Enlaces.SERVIDOR}/unirse#K7M49XQ2", // el enlace y el QR nuevo
            "${Enlaces.SERVIDOR}/unirse/#K7M49XQ2", // con la barra final que agregan algunos chats
            "${Enlaces.SERVIDOR.uppercase()}/unirse#K7M49XQ2",
            "${Enlaces.ESQUEMA}://unirse#K7M49XQ2", // el botón «Abrir en la app» de la página
            "${Enlaces.ESQUEMA}://unirse/#k7m4-9xq2",
            "${Enlaces.SERVIDOR}/unirse#K7M4%209XQ2".replace("%20", " "),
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
            "${Enlaces.SERVIDOR}/otra#K7M49XQ2", // otra ruta
            "${Enlaces.SERVIDOR}/unirse.js#K7M49XQ2", // el script de la página, no la invitación
            "${Enlaces.SERVIDOR_CON_OTRO_ESQUEMA}/unirse#K7M49XQ2", // sin https
            "K7M49XQ2", // el código suelto, sin enlace
            "cuaderno:",
            "cuaderno:corto",
            "${Enlaces.ESQUEMA}://otra#K7M49XQ2",
            "${Enlaces.SERVIDOR}/unirse#K7M49XQ0", // 0, 1, I, L y O no están en el alfabeto de los códigos
            "${Enlaces.SERVIDOR}/unirse#K7M49XQ22", // largo de más
            "${Enlaces.SERVIDOR}/unirse#K7M49XQß", // ASCII solamente
            "${Enlaces.SERVIDOR}/unirse#",
            "",
        )
        for (otro in otros) assertNull(otro, codigoDeInvitacion(otro))
        assertEquals("K7M4-9XQ2", codigoParaLeer("K7M49XQ2"))
    }

    @Test
    fun unEnlaceDeInvitacionConCodigoMalo_abreIgualLaPantallaDeUnirse() {
        assertTrue(esEnlaceDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M49XQ0"))
        assertTrue(esEnlaceDeInvitacion("${Enlaces.ESQUEMA}://unirse"))
        assertTrue(esEnlaceDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M49XQ2"))
        assertFalse(esEnlaceDeInvitacion("https://ejemplo.com/unirse#K7M49XQ2"))
        assertFalse(esEnlaceDeInvitacion("cuaderno:K7M49XQ2"))
        assertFalse(esEnlaceDeInvitacion(""))
    }

    @Test
    fun deUnEnlaceSeTomaElCodigoYSeCortaEnLoQueYaNoLoEs() {
        // lo que un chat o una barra de direcciones puede agregar detrás del enlace
        for (cola in listOf("", ".", ",", ")", "&utm_source=x", "?x=1", "\n", " gracias", "!")) {
            val enlace = "${Enlaces.SERVIDOR}/unirse#K7M49XQ2$cola"
            assertEquals(enlace, "K7M49XQ2", codigoDeInvitacion(enlace))
        }
        // pero un código de más o con una letra que no es de código sigue sin servir
        assertNull(codigoDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M49XQ29."))
        assertNull(codigoDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M49XQ0."))
    }

    @Test
    fun unFragmentoCodificadoPorUnChatSeLeeComoLoLeeLaPagina() {
        for (fragmento in listOf("K7M4%2D9XQ2", "K7M4%209XQ2", "k7m4-9xq2", "K7M49XQ2%2E", "K7M49XQ2%")) {
            val enlace = "${Enlaces.SERVIDOR}/unirse#$fragmento"
            assertEquals(enlace, "K7M49XQ2", codigoDeInvitacion(enlace))
        }
        // un % mal escrito dentro del código no lo arregla
        assertNull(codigoDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M%ZZ9XQ2"))
    }

    @Test
    fun soloUnIntentDeVerConUnEnlaceDeInvitacionLlevaALaPantallaDeUnirse() {
        val bueno = "${Enlaces.SERVIDOR}/unirse#K7M49XQ2"
        val ver = "android.intent.action.VIEW"
        assertEquals("K7M49XQ2", invitacionDeUnIntent(ver, bueno, desdeElHistorial = false))
        assertEquals("K7M49XQ2", invitacionDeUnIntent(ver, "${Enlaces.ESQUEMA}://unirse#K7M49XQ2", desdeElHistorial = false))
        // un enlace de invitación sin código que sirva: abre unirse igual (con "")
        assertEquals("", invitacionDeUnIntent(ver, "${Enlaces.SERVIDOR}/unirse#K7M49XQ0", desdeElHistorial = false))
        assertEquals("", invitacionDeUnIntent(ver, "${Enlaces.ESQUEMA}://unirse", desdeElHistorial = false))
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

    @Test
    fun lasFormasDelEnlaceSeArmanConElServidorYElEsquemaQueSeLesDa() {
        assertEquals(
            listOf("https://x.org/unirse#", "https://x.org/unirse/#", "app://unirse#", "app://unirse/#"),
            formasDelEnlace("https://x.org", "app"),
        )
        // una barra final del servidor no duplica la barra; un puerto y otro esquema se respetan
        assertEquals("http://10.0.2.2:8094/unirse#", formasDelEnlace("http://10.0.2.2:8094/", "cuadernolocal").first())
        assertEquals("cuadernolocal://unirse#", formasDelEnlace("http://10.0.2.2:8094", "cuadernolocal")[2])
    }

    @Test
    fun unaMarcaDeOrdenDeBytesAlPrincipioNoImpideReconocerElEnlace() {
        assertEquals("K7M49XQ2", codigoDeInvitacion("\uFEFF${Enlaces.SERVIDOR}/unirse#K7M49XQ2"))
        assertEquals("K7M49XQ2", invitacionDeUnIntent("android.intent.action.VIEW", "\u00A0${Enlaces.SERVIDOR}/unirse#K7M49XQ2\u00A0", desdeElHistorial = false))
    }

    @Test
    fun unaRayaLargaYUnTextoDetrasDelCodigoNoLoEstropean() {
        for (cola in listOf("\u2014gracias", "\u2013x", "\u2212ok")) assertEquals(cola, "K7M49XQ2", codigoDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M49XQ2$cola"))
        assertEquals("K7M49XQ2", codigoDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M49XQ2 gracias"))
        // un dígito pegado al código (sin separador) sigue sin servir
        assertNull(codigoDeInvitacion("${Enlaces.SERVIDOR}/unirse#K7M49XQ29\u2014gracias"))
    }
}
