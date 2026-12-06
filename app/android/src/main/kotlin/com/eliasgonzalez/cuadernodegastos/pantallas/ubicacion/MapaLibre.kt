// El mapa (MapLibre con los mapas libres de OpenFreeMap, datos de OpenStreetMap; sin cuenta ni clave). Necesita internet.
package com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import org.maplibre.android.camera.CameraUpdateFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Coordenadas
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private const val ESTILO = "https://tiles.openfreemap.org/styles/liberty"

/** Lo que la pantalla puede preguntarle al mapa. */
class ControlDelMapa {
    internal var mover: ((Double) -> Unit)? = null
    internal var leer: (() -> Vista?)? = null

    /** Dónde está mirando en este instante (también a mitad de un desplazamiento). */
    fun vista(): Vista? = leer?.invoke()

    fun acercar() {
        mover?.invoke(1.0)
    }

    fun alejar() {
        mover?.invoke(-1.0)
    }
}

/** Si el mapa no apareció en este tiempo, se dice y se ofrece probar de nuevo. */
private const val ESPERA_DEL_MAPA_MS = 15_000L

@Composable
fun MapaLibre(
    /** Dónde abrir la primera vez. */
    inicio: Coordenadas?,
    /** Dónde se había quedado (al girar el celular). */
    anterior: Vista?,
    control: ControlDelMapa,
    alCambiar: (EstadoDelMapa) -> Unit,
    alQuedarEn: (Vista) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contexto = LocalContext.current
    val vista = remember {
        MapLibre.getInstance(contexto)
        MapView(contexto).apply {
            onCreate(null)
            var listo = false
            addOnDidFailLoadingMapListener { if (!listo) alCambiar(EstadoDelMapa.SIN_MAPA) }
            getMapAsync { mapa ->
                val punto = inicio ?: Eleccion.SIN_PUNTO
                val desde = anterior ?: Vista(punto.lat, punto.lon, if (inicio == null) 5.0 else 17.0)
                mapa.cameraPosition = CameraPosition.Builder().target(LatLng(desde.lat, desde.lon)).zoom(desde.zoom).build()
                // el crédito va escrito en la pantalla, siempre visible
                mapa.uiSettings.isLogoEnabled = false
                mapa.uiSettings.isAttributionEnabled = false
                fun avisar() {
                    val c = mapa.cameraPosition
                    c.target?.let { alQuedarEn(Vista(it.latitude, it.longitude, c.zoom)) }
                }
                mapa.addOnCameraIdleListener { avisar() }
                // tocar un punto lo lleva bajo el pin (para quien no se arregla arrastrando)
                mapa.addOnMapClickListener {
                    mapa.animateCamera(CameraUpdateFactory.newLatLng(it))
                    true
                }
                // girar o inclinar solo confunde al ubicar un punto
                mapa.uiSettings.isRotateGesturesEnabled = false
                mapa.uiSettings.isTiltGesturesEnabled = false
                mapa.setStyle(Style.Builder().fromUri(ESTILO)) {
                    listo = true
                    control.mover = { cuanto -> mapa.animateCamera(CameraUpdateFactory.zoomBy(cuanto)) }
                    control.leer = { mapa.cameraPosition.let { c -> c.target?.let { Vista(it.latitude, it.longitude, c.zoom) } } }
                    alCambiar(EstadoDelMapa.LISTO)
                    avisar()
                }
            }
        }
    }
    val duenio = LocalLifecycleOwner.current
    DisposableEffect(duenio) {
        val observador = LifecycleEventObserver { _, evento ->
            when (evento) {
                Lifecycle.Event.ON_START -> vista.onStart()
                Lifecycle.Event.ON_RESUME -> vista.onResume()
                Lifecycle.Event.ON_PAUSE -> vista.onPause()
                Lifecycle.Event.ON_STOP -> vista.onStop()
                else -> {}
            }
        }
        // al agregarlo recibe los eventos hasta el estado actual
        duenio.lifecycle.addObserver(observador)
        onDispose {
            duenio.lifecycle.removeObserver(observador)
            control.mover = null
            control.leer = null
            vista.onPause()
            vista.onStop()
            vista.onDestroy()
        }
    }
    LaunchedEffect(vista) {
        delay(ESPERA_DEL_MAPA_MS)
        if (control.mover == null) alCambiar(EstadoDelMapa.SIN_MAPA)
    }
    AndroidView({ vista }, modifier)
}
