// La aplicación: arma la sincronización una sola vez, la avisa cuando la app pasa a primer o segundo plano y deja
// programada la tarea periódica (con la app cerrada, como máximo cada 15 min y solo con red).
package com.eliasgonzalez.cuadernodegastos

import com.eliasgonzalez.cuadernodegastos.ubicacion.ServicioDeUbicacion
import com.eliasgonzalez.cuadernodegastos.ubicacion.RegistroDeUbicacion
import com.eliasgonzalez.cuadernodegastos.ubicacion.UbicacionDelCelular
import com.eliasgonzalez.cuadernodegastos.actualizacion.esDeEstaApp
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.ClienteDeActualizaciones
import com.eliasgonzalez.cuadernodegastos.actualizacion.Actualizador
import com.eliasgonzalez.cuadernodegastos.pantallas.invitar.CodigosVigentes
import com.eliasgonzalez.cuadernodegastos.viajes.ClavesEnPreferencias
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import kotlinx.coroutines.launch
import com.eliasgonzalez.cuadernodegastos.viajes.PlanesEnPreferencias
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import android.net.Network
import android.net.ConnectivityManager
import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.eliasgonzalez.cuadernodegastos.asistente.AsistenteDeLaApp
import com.eliasgonzalez.cuadernodegastos.base.BaseAndroid
import com.eliasgonzalez.cuadernodegastos.datos.Migraciones
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.TiemposDelCoordinador
import com.eliasgonzalez.cuadernodegastos.red.ClienteDeIdentidad
import com.eliasgonzalez.cuadernodegastos.sesion.CifradorKeystore
import com.eliasgonzalez.cuadernodegastos.sesion.Tokens
import com.eliasgonzalez.cuadernodegastos.sincronizacion.SacadosEnPreferencias
import com.eliasgonzalez.cuadernodegastos.sincronizacion.Sincronizacion
import com.eliasgonzalez.cuadernodegastos.sincronizacion.TrabajoPeriodico
import com.eliasgonzalez.cuadernodegastos.ajustes.AjustesDelCelular
import com.eliasgonzalez.cuadernodegastos.ajustes.hayRedSinTarifa
import com.eliasgonzalez.cuadernodegastos.viajes.PuertosDeLaApp
import com.eliasgonzalez.cuadernodegastos.viajes.ServicioDeViajes
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CuadernoApp : Application() {
    companion object {
        const val TAREA_PERIODICA = "sincronizacion-periodica"
        const val BASE = "cuaderno.db"
    }

    private val tokens: Tokens by lazy { Tokens(getSharedPreferences(Tokens.ARCHIVO, Context.MODE_PRIVATE), CifradorKeystore()) }

    /** El chat del asistente (bloquea: fuera del hilo principal). */
    val asistente: AsistenteDeLaApp by lazy {
        AsistenteDeLaApp(
            getSharedPreferences(AsistenteDeLaApp.ARCHIVO, Context.MODE_PRIVATE), tokens, { sincronizacion },
            BuildConfig.SERVIDOR, versionParaElServidor(BuildConfig.VERSION_NAME),
        )
    }

    /** Se arma en el primer uso (abre la base: nunca desde el hilo principal). */
    val sincronizacion: Sincronizacion by lazy {
        val db = SQLiteDatabase.openOrCreateDatabase(getDatabasePath(BASE).apply { parentFile?.mkdirs() }, null)
        val base = BaseAndroid(db).also { Migraciones.aplicar(it) }
        Sincronizacion(
            base,
            tokens,
            BuildConfig.SERVIDOR,
            versionParaElServidor(BuildConfig.VERSION_NAME),
            alCambiarEstado = { viaje, e ->
                if (BuildConfig.DEBUG) Log.i("CuadernoDev", "estado ${viaje.takeLast(4)}: $e")
                // con el viaje al día se completa el plan que no se pudo guardar al crearlo
                if (e == EstadoDeSincronizacion.AlDia) alcance.launch(Dispatchers.IO) { runCatching { viajes.aplicarPendiente(viaje) } }
            },
            // fuera de las copias de seguridad: un comprobante eliminado no puede volver desde la nube
            carpetaDeAdjuntos = java.io.File(noBackupFilesDir, "adjuntos"),
            tiempos = TiemposDelCoordinador(BuildConfig.CIERRE_EN_SEGUNDO_PLANO_MS, BuildConfig.CONSULTA_DE_RESPALDO_MS),
            subirSoloConWifi = { ajustes.soloWifi.value },
            hayWifi = { hayRedSinTarifa(this) },
            sacados = SacadosEnPreferencias(getSharedPreferences(SacadosEnPreferencias.ARCHIVO, Context.MODE_PRIVATE)),
        )
    }

    /** Lo que cada persona elige en su celular. */
    val ajustes: AjustesDelCelular by lazy { AjustesDelCelular(getSharedPreferences(AjustesDelCelular.ARCHIVO, Context.MODE_PRIVATE)) }

    /** Para lo que tiene que terminar y avisar aunque se salga de la pantalla. */
    val alcance: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Crear, unirse, invitar y la familia: lo que exige conexión (bloquea). */
    val identidad: ClienteDeIdentidad by lazy { ClienteDeIdentidad(BuildConfig.SERVIDOR, versionParaElServidor(BuildConfig.VERSION_NAME)) }

    val codigos = CodigosVigentes()

    /** La ubicación de los gastos nuevos (solo desde el hilo principal). */
    val ubicacion: RegistroDeUbicacion by lazy {
        RegistroDeUbicacion(
            UbicacionDelCelular(this), alcance, android.os.SystemClock::elapsedRealtime,
            { viaje, gasto, lectura -> sincronizacion.ubicar(viaje, gasto, lectura) },
            alQuedarEsperando = { ServicioDeUbicacion.arrancar(this) },
            habilitada = { ajustes.ubicacion.value },
        )
    }

    /** La actualización de la app; null en la de desarrollo (salvo que se compile para probarla). */
    val actualizador: Actualizador? by lazy {
        BuildConfig.ACTUALIZACIONES.takeIf { it.isNotEmpty() }?.let { repositorio ->
            val cliente = ClienteDeActualizaciones(repositorio)
            val carpeta = java.io.File(cacheDir, "actualizaciones")
            Actualizador(versionParaElServidor(BuildConfig.VERSION_NAME), cliente::ultima, { v, avance -> cliente.bajar(v, carpeta, avance) }, alcance, { esDeEstaApp(this, it) })
        }
    }

    /** Crear un viaje y unirse (bloquea: fuera del hilo principal). */
    val viajes: ServicioDeViajes by lazy {
        ServicioDeViajes(
            PuertosDeLaApp(identidad, sincronizacion),
            pendientes = PlanesEnPreferencias(getSharedPreferences(PlanesEnPreferencias.ARCHIVO, Context.MODE_PRIVATE)),
            claves = ClavesEnPreferencias(getSharedPreferences(ClavesEnPreferencias.ARCHIVO, Context.MODE_PRIVATE), CifradorKeystore()),
        )
    }

    override fun onCreate() {
        super.onCreate()
        // lo que quedó de fotos y comprobantes sin guardar (con más de una hora; una foto en curso no se toca): no se acumula
        alcance.launch(Dispatchers.IO) { for (n in listOf("fotos", "adjuntos-nuevos", "ver")) runCatching { java.io.File(cacheDir, n).listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 60 * 60_000L }?.forEach { it.deleteRecursively() } } }
        // el GPS acompaña a la app en pantalla
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = ubicacion.alVerse()

            override fun onStop(owner: LifecycleOwner) = ubicacion.alOcultarse()
        })
        ProcessLifecycleOwner.get().lifecycle.addObserver(EventosDeLaApp({
            sincronizacion.alPrimerPlano()
            alcance.launch { actualizador?.buscar() }
        }, { sincronizacion.alSegundoPlano() }))
        programarTareaPeriodica(this)
        // al volver la red (después de un corte), sincronizar ya: si no, se espera el próximo reintento, que puede ser de minutos;
        // al perderla, el indicador lo dice en el acto. Al pasar de Wi-Fi a datos llega enseguida la red nueva, que sincroniza
        // y lo vuelve a "Al día" (preguntar si queda otra red no sirve: en ese instante todavía figura la que se fue)
        getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(red: Network) = sincronizacion.alVolverLaRed()

                override fun onLost(red: Network) = sincronizacion.alPerderLaRed()
            },
        )
    }
}

/**
 * Pasa los cambios de primer y segundo plano a la sincronización fuera del hilo principal (el primer uso arma la base)
 * y en el mismo orden en que ocurrieron: abrir y cerrar rápido no puede dejar el canal abierto con la app cerrada.
 */
class EventosDeLaApp(private val alPrimerPlano: () -> Unit, private val alSegundoPlano: () -> Unit) : DefaultLifecycleObserver {
    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "eventos-de-la-app").apply { isDaemon = true } }

    override fun onStart(owner: LifecycleOwner) = hilo.execute(alPrimerPlano)

    override fun onStop(owner: LifecycleOwner) = hilo.execute(alSegundoPlano)
}

/** La versión que se le informa al servidor: sin el sufijo de desarrollo ("0.1.1-debug" → "0.1.1"), porque compara números. */
fun versionParaElServidor(nombre: String) = nombre.substringBefore('-')

/** Una sola tarea con nombre: si ya está programada, se deja como está. */
fun programarTareaPeriodica(context: Context) {
    val pedido = PeriodicWorkRequestBuilder<TrabajoPeriodico>(15, TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(CuadernoApp.TAREA_PERIODICA, ExistingPeriodicWorkPolicy.KEEP, pedido)
}
