// Mantiene la toma de ubicación si se sale de la app con un gasto recién confirmado esperando la suya (30 segundos como
// mucho). Android exige que sea un servicio a la vista, con su notificación; se detiene solo.
package com.eliasgonzalez.cuadernodegastos.ubicacion

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.eliasgonzalez.cuadernodegastos.CuadernoApp
import com.eliasgonzalez.cuadernodegastos.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ServicioDeUbicacion : Service() {
    private var espera: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as CuadernoApp
        val avisos = getSystemService(NotificationManager::class.java)
        avisos.createNotificationChannel(NotificationChannel(CANAL, getString(R.string.ubicacion_canal), NotificationManager.IMPORTANCE_LOW))
        val aviso = NotificationCompat.Builder(this, CANAL).setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.ubicacion_tomando)).setOngoing(true).build()
        // sin poder pasar a primer plano (permiso retirado, por ejemplo) no hay nada que sostener
        if (runCatching { ServiceCompat.startForeground(this, 1, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) }.isFailure) {
            stopSelf()
            return START_NOT_STICKY
        }
        espera?.cancel()
        espera = app.alcance.launch {
            app.ubicacion.esperando.first { it == 0 }
            ServiceCompat.stopForeground(this@ServicioDeUbicacion, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        espera?.cancel()
    }

    companion object {
        private const val CANAL = "ubicacion"

        fun arrancar(contexto: Context) {
            runCatching { ContextCompat.startForegroundService(contexto, Intent(contexto, ServicioDeUbicacion::class.java)) }
        }
    }
}
