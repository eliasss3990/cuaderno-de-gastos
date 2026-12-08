package com.eliasgonzalez.cuadernodegastos

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.codigoDeInvitacion
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.codigoParaLeer
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.enlaceDeInvitacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Qué enlaces abre la app según su manifiesto, y que el mensaje que se comparte lleve el enlace. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EnlacesDeInvitacionTest {
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    private fun abren(url: String): List<String> {
        val ver = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        return contexto.packageManager.queryIntentActivities(ver, 0).map { it.activityInfo.name.substringAfterLast('.') }
    }

    @Test
    fun losEnlacesDeInvitacionAbrenLaApp() {
        for (url in listOf(
            "https://cuaderno.eliasg.uk/unirse#K7M49XQ2",
            "https://cuaderno.eliasg.uk/unirse/#K7M49XQ2",
            "https://cuaderno.eliasg.uk/unirse",
            "cuaderno://unirse#K7M49XQ2",
        )) assertEquals(url, listOf("MainActivity"), abren(url))
    }

    @Test
    fun loQueNoEsUnaInvitacionNoAbreLaApp() {
        for (url in listOf(
            "https://cuaderno.eliasg.uk/unirse.js",
            "https://cuaderno.eliasg.uk/healthz",
            "https://cuaderno.eliasg.uk/v1/trips",
            "https://ejemplo.com/unirse#K7M49XQ2",
            "http://cuaderno.eliasg.uk/unirse#K7M49XQ2",
            "cuaderno://otra",
        )) assertEquals(url, emptyList<String>(), abren(url))
    }

    @Test
    fun elMensajeQueSeComparteLlevaElEnlaceYElCodigoParaEscribir() {
        val enlace = enlaceDeInvitacion("K7M49XQ2")
        val texto = contexto.getString(R.string.invitar_mensaje, "Brasil 2027", codigoParaLeer("K7M49XQ2"), "mañana 10:00", enlace)
        assertTrue(texto, texto.contains("https://cuaderno.eliasg.uk/unirse#K7M49XQ2"))
        assertTrue(texto, texto.contains("K7M4-9XQ2"))
        // el enlace que se comparte vuelve a dar el mismo código
        assertEquals("K7M49XQ2", codigoDeInvitacion(enlace))
    }
}
