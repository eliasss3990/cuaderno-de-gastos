// La única actividad: arranca la interfaz y nada más (pantallas, navegación y tema viven en `ui/` y `pantallas/`).
package com.eliasgonzalez.cuadernodegastos

import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.invitacionDeUnIntent
import com.eliasgonzalez.cuadernodegastos.ui.CuadernoDeGastos

private const val INVITACION = "invitacion"

class MainActivity : ComponentActivity() {
    // el enlace de invitación con el que se abrió la app, hasta que la navegación lo atiende ("" si su código no sirve)
    private val invitacion = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val claras = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = claras, navigationBarStyle = claras)
        // recreada (giro, proceso): manda lo que quedó pendiente, para no perder un enlace ni repetir uno ya atendido
        invitacion.value = if (savedInstanceState != null) savedInstanceState.getString(INVITACION) else invitacionDe(intent)
        setContent { CuadernoDeGastos(invitacion = invitacion.value, alAtenderInvitacion = { invitacion.value = null }) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        invitacion.value?.let { outState.putString(INVITACION, it) }
    }

    // con la app ya abierta, un enlace llega acá (la actividad es singleTask)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        invitacionDe(intent)?.let { invitacion.value = it }
    }

    private fun invitacionDe(intent: Intent) =
        invitacionDeUnIntent(intent.action, intent.dataString, desdeElHistorial = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0)
}
