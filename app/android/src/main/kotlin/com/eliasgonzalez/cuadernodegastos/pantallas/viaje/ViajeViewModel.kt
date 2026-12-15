// La pestaña Viaje: lo del celular se vuelve a leer con cada cambio; cómo están los celulares se le pide al servidor.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import com.eliasgonzalez.cuadernodegastos.red.Familia
import com.eliasgonzalez.cuadernodegastos.red.Resultado
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cómo salió sacar un celular. */
enum class Sacado { NADA, SACANDO, HECHO, SIN_CONEXION, INCIERTO, FALLO }

private const val MAXIMO_DE_CELULARES = 4

/** Lo que se espera al servidor antes de mostrar lo guardado. */
private const val ESPERA_DE_LA_FAMILIA_MS = 7_000L

class ViajeViewModel(
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    /** El integrante de este celular (bloquea). */
    private val yo: () -> String?,
    private val pendientes: () -> Int,
    cambios: Flow<Long>,
    sinc: Flow<EstadoDeSincronizacion?>,
    /** Pide los celulares al servidor (bloquea); null: este celular ya no puede pedirlo. */
    private val pedirFamilia: () -> Resultado<Familia>?,
    private val revocar: (String) -> Resultado<Unit>?,
    private val guardada: FamiliaGuardada = FamiliaEnMemoria(),
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val esperaMs: Long = ESPERA_DE_LA_FAMILIA_MS,
) : ViewModel() {
    private val familia = MutableStateFlow<Pair<Familia?, SinFamilia>>(null to SinFamilia.PIDIENDO)

    private val _sacado = MutableStateFlow(Sacado.NADA)
    val sacado: StateFlow<Sacado> = _sacado

    val estado: StateFlow<ViajeEstado> = combine(cambios, sinc, familia) { _, e, (f, sin) -> Triple(e, f, sin) }
        .map { (e, f, sin) -> armar(e, f, sin) }
        .flowOn(hilo)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ViajeEstado())

    init {
        actualizar()
    }

    private fun armar(e: EstadoDeSincronizacion?, f: Familia?, sin: SinFamilia): ViajeEstado = runCatching {
        val l = lector()
        val v = l.viaje() ?: return ViajeEstado()
        val mio = yo()
        val integrantes = l.integrantes()
        val (texto, tono) = ArmadoDeHoy.indicador(e, pendientes())
        ViajeEstado(
            cargando = false, nombre = v.nombre, situacion = ArmadoDeViaje.situacion(v, ahoraMs()), fechas = ArmadoDeViaje.fechas(v, ahoraMs()),
            integrantes = ArmadoDeViaje.integrantes(integrantes, f, mio, pendientes(), l.gastos().mapNotNull { it.autor }.toSet()),
            lleno = (f?.celulares?.count { !it.revocado } ?: 0) >= MAXIMO_DE_CELULARES,
            soyOrganizador = integrantes.any { it.id == mio && it.esOrganizador },
            sinFamilia = sin, sincronizacion = texto, tono = tono,
            fijosPorPagar = l.gastosFijos().count { it.pagadoEn == null },
            categorias = l.categorias().count { !it.archivada },
            atajos = l.atajos().size,
        )
    }.getOrElse { ViajeEstado(cargando = false, noSePudoLeer = true) }

    private var pedido: Job? = null

    /** Los que se sacaron desde acá: no reaparecen aunque no se pueda volver a preguntar. */
    private val sacados = mutableSetOf<String>()

    private fun sinLosSacados(f: Familia) = f.copy(celulares = f.celulares.map { if (it.dispositivo in sacados) it.copy(revocado = true) else it })

    /** Vuelve a preguntarle al servidor cómo están los celulares. */
    fun actualizar() {
        // un pedido anterior que llegue tarde no puede pisar a este
        pedido?.cancel()
        familia.value = familia.value.first to SinFamilia.PIDIENDO
        pedido = viewModelScope.launch {
            // va suelto: el pedido bloquea y no se puede cortar, así que se deja de esperarlo
            val respuesta = viewModelScope.async(hilo) { runCatching { pedirFamilia() }.getOrNull() }
            familia.value = when (val r = withTimeoutOrNull(esperaMs) { respuesta.await() }) {
                is Resultado.Ok -> sinLosSacados(r.valor).also(guardada::guardar) to SinFamilia.NADA
                // sin respuesta vale lo último que dijo el servidor, con los tiempos contados desde ahora
                else -> (familia.value.first ?: guardada.leer()?.copy(ahora = ahoraMs())?.let(::sinLosSacados)) to
                    if (r == Resultado.SinConexion) SinFamilia.SIN_CONEXION else SinFamilia.FALLO
            }
        }
    }

    fun alSacar(dispositivo: String) {
        if (_sacado.value == Sacado.SACANDO) return
        _sacado.value = Sacado.SACANDO
        viewModelScope.launch {
            _sacado.value = when (withContext(hilo) { runCatching { revocar(dispositivo) }.getOrNull() }) {
                is Resultado.Ok -> {
                    sacados += dispositivo
                    familia.value = familia.value.first?.let(::sinLosSacados)?.also(guardada::guardar) to familia.value.second
                    Sacado.HECHO
                }
                Resultado.SinConexion -> Sacado.SIN_CONEXION
                Resultado.Incierto -> Sacado.INCIERTO
                else -> Sacado.FALLO
            }
            actualizar()
        }
    }

    fun alVerSacado() {
        // uno en camino no se olvida: se podría lanzar otro encima
        if (_sacado.value != Sacado.SACANDO) _sacado.value = Sacado.NADA
    }
}
