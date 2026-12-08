// La raíz de la interfaz: el tema y la navegación. El viaje con el que abrir se lee fuera del hilo principal.
package com.eliasgonzalez.cuadernodegastos.ui

import com.eliasgonzalez.cuadernodegastos.ui.navegacion.leerAcceso
import com.eliasgonzalez.cuadernodegastos.pantallas.revocado.Acceso
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.LocalModoSerio
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.eliasgonzalez.cuadernodegastos.CuadernoApp
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.viajeParaAbrir
import com.eliasgonzalez.cuadernodegastos.ui.navegacion.Navegacion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Con qué viaje abrir (null: ninguno, va a la bienvenida). */
private class Inicio(val viaje: String?, val acceso: Acceso?)

/** `invitacion`: se abrió con un enlace de invitación ("" si su código no sirve), hasta que la navegación lo atiende. */
@Composable
fun CuadernoDeGastos(invitacion: String? = null, alAtenderInvitacion: () -> Unit = {}) = TemaCuaderno {
    val app = LocalContext.current.applicationContext as CuadernoApp
    // abrir la base puede tardar (migraciones): mientras tanto, solo el fondo
    val inicio by produceState<Inicio?>(null) { value = withContext(Dispatchers.IO) {
        // el último que se eligió; si no, el en curso, el planificado más próximo o el último cerrado
        val viaje = viajeParaAbrir(app)
        // con qué se puede hacer ya sabido, la primera pantalla sale bien de entrada
        Inicio(viaje, viaje?.let { runCatching { leerAcceso(app, it) }.getOrNull() })
    } }
    val listo = inicio
    val serio by app.ajustes.modoSerio.collectAsState()
    if (listo == null) {
        Box(Modifier.fillMaxSize().background(Tema.colores.fondo))
    } else {
        // el modo serio llega a todos los textos con gracia
        CompositionLocalProvider(LocalModoSerio provides serio) { Navegacion(listo.viaje, accesoInicial = listo.acceso, invitacion = invitacion, alAtenderInvitacion = alAtenderInvitacion) }
    }
}
