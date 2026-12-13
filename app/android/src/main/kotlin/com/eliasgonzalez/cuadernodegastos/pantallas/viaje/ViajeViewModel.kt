// La pestaña Viaje: lo del celular se vuelve a leer con cada cambio; cómo están los celulares se le pide al servidor.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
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
private const val MINIMO_A_LA_VISTA_MS = 600L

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
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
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
        val reintento = familia.value.second.let { it == SinFamilia.SIN_CONEXION || it == SinFamilia.FALLO || it == SinFamilia.PROBANDO }
        familia.value = familia.value.first to if (reintento) SinFamilia.PROBANDO else SinFamilia.PIDIENDO
        pedido = viewModelScope.launch {
            // que se note que probó, aunque la falla vuelva en el acto
            if (reintento) delay(MINIMO_A_LA_VISTA_MS)
            familia.value = when (val r = withContext(hilo) { runCatching { pedirFamilia() }.getOrNull() }) {
                is Resultado.Ok -> sinLosSacados(r.valor) to SinFamilia.NADA
                // lo último que se vio queda, con el aviso
                Resultado.SinConexion -> familia.value.first to SinFamilia.SIN_CONEXION
                else -> familia.value.first to SinFamilia.FALLO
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
                    familia.value = familia.value.first?.let(::sinLosSacados) to familia.value.second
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
