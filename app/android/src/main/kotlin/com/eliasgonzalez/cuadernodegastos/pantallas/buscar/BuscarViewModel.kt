// La búsqueda: se vuelve a calcular cuando cambia lo escrito o llega un cambio del viaje.
package com.eliasgonzalez.cuadernodegastos.pantallas.buscar

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.METODOS_DE_PAGO
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.opcionDeMoneda
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Busqueda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.CriteriosDeBusqueda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ListaDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.ArmadoDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.ZoneId

class BuscarViewModel(
    /** El lector del viaje (bloquea: se usa en `hilo`). */
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    /** Con qué texto arranca (por ejemplo, el lugar desde el que se llegó). */
    textoInicial: String = "",
) : ViewModel() {
    private val _criterios = MutableStateFlow(CriteriosDeBusqueda(texto = textoInicial))

    /** Lo escrito y elegido, al instante: el campo no espera a que termine la búsqueda (si no, al teclear rápido perdería letras). */
    val criterios: StateFlow<CriteriosDeBusqueda> = _criterios

    val estado: StateFlow<BuscarEstado> = combine(cambios, _criterios) { _, c -> c }
        .mapLatest { c -> runCatching { armar(c) }.getOrElse { BuscarEstado(cargando = false, noSePudoLeer = true, criterios = c) } }
        .flowOn(hilo)
        .stateIn(viewModelScope, SharingStarted.Eagerly, BuscarEstado(criterios = _criterios.value))

    private fun armar(c: CriteriosDeBusqueda): BuscarEstado {
        val l = lector()
        val viaje = l.viaje() ?: return BuscarEstado(cargando = false, criterios = c)
        val todos = ListaDeGastos.vivos(l) ?: emptyList()
        val monedas = l.monedas().associate { it.moneda.codigo to it.moneda }
        val r = Busqueda.buscar(todos, c)
        val zona = ZoneId.of(viaje.zonaHoraria)
        return BuscarEstado(
            cargando = false,
            criterios = c,
            categorias = l.categorias().filter { !it.archivada || it.id in c.categorias || todos.any { g -> g.gasto.categoriaId == it.id } }.map { OpcionDeBusqueda(it.id, it.nombre, it.emoji) },
            integrantes = l.integrantesALaVista().map { OpcionDeBusqueda(it.id, it.apodo, it.emoji) },
            monedas = monedas.values.map { opcionDeMoneda(it).let { o -> OpcionDeBusqueda(o.codigo, o.texto) } },
            pagos = METODOS_DE_PAGO.map { OpcionDeBusqueda(it.codigo, it.texto) },
            diaLeido = c.dia?.let(ArmadoDeGastos::tituloDelDia),
            encontrados = r.gastos.map { ArmadoDeHoy.filaDe(it, monedas, zona) },
            total = r.totales.takeIf { it.isNotEmpty() }?.map { (codigo, minor) -> monedas[codigo]?.let { m -> Dinero.formatear(minor, m) } ?: "$codigo $minor" }?.joinToString(" · "),
        )
    }

    fun alCambiarTexto(t: String) = _criterios.update { it.copy(texto = t) }

    fun alTocarCategoria(id: String) = _criterios.update { it.copy(categorias = it.categorias.alternar(id)) }

    fun alTocarIntegrante(id: String) = _criterios.update { it.copy(autores = it.autores.alternar(id)) }

    /** Tocar la elegida la saca. */
    fun alTocarMoneda(codigo: String) = _criterios.update { it.copy(moneda = if (it.moneda == codigo) null else codigo) }

    fun alTocarPago(codigo: String) = _criterios.update { it.copy(pago = if (it.pago == codigo) null else codigo) }

    fun alElegirDia(dia: String?) = _criterios.update { it.copy(dia = dia) }

    fun alLimpiar() = _criterios.update { CriteriosDeBusqueda() }

    private fun Set<String>.alternar(id: String) = if (id in this) this - id else this + id
}
