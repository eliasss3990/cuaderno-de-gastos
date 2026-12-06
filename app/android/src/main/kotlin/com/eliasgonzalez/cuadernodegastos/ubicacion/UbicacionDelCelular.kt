// Las posiciones del celular, con el proveedor de Google (combina GPS, redes y sensores; el GPS no necesita internet).
package com.eliasgonzalez.cuadernodegastos.ubicacion

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.LecturaDeUbicacion

val PERMISOS_DE_UBICACION = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

fun tienePermisoDeUbicacion(contexto: Context): Boolean =
    PERMISOS_DE_UBICACION.any { ContextCompat.checkSelfPermission(contexto, it) == PackageManager.PERMISSION_GRANTED }

// la aproximada (unos 2 km) nunca pasa el filtro de precisión: no vale la pena encender nada
private fun puedeSerExacta(contexto: Context) = ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

class UbicacionDelCelular(private val contexto: Context) : FuenteDeUbicacion {
    @SuppressLint("MissingPermission")
    override fun escuchar(alLeer: (LecturaDeUbicacion) -> Unit): (() -> Unit)? {
        if (!puedeSerExacta(contexto)) return null
        return runCatching {
            val cliente = LocationServices.getFusedLocationProviderClient(contexto)
            val oyente = object : LocationCallback() {
                override fun onLocationResult(r: LocationResult) {
                    for (p in r.locations) if (p.hasAccuracy()) alLeer(LecturaDeUbicacion(p.latitude, p.longitude, p.accuracy.toDouble(), p.elapsedRealtimeNanos / 1_000_000))
                }
            }
            val pedido = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L).setMinUpdateIntervalMillis(500L).build()
            cliente.requestLocationUpdates(pedido, oyente, Looper.getMainLooper())
            val cortar: () -> Unit = { cliente.removeLocationUpdates(oyente) }
            cortar
        }.getOrNull()
    }
}
