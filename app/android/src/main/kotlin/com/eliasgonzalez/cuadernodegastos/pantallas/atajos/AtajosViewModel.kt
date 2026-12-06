// La lista de atajos y la hoja para editar uno. Se guarda contra lo que se vio al abrir la hoja.
package com.eliasgonzalez.cuadernodegastos.pantallas.atajos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.base.ResultadoParseo
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.BorradorDeAtajo
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeAtajos
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.METODOS_DE_PAGO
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

class AtajosViewModel(
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    /** Registra todo o nada (bloquea); false si se rechazó. */
    private val guardar: (List<CambioDePlan>) -> Boolean,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val hoja = MutableStateFlow<HojaDeAtajo?>(null)
    private val mensaje = MutableStateFlow<Int?>(null)
    private var antes: BorradorDeAtajo? = null
    private var monedas: List<Moneda> = emptyList()

    private val lista = cambios.map { runCatching(::leer).getOrElse { AtajosEstado(cargando = false, noSePudoLeer = true) } }.flowOn(hilo)

    val estado: StateFlow<AtajosEstado> = combine(lista, hoja, mensaje) { l, h, m -> l.copy(hoja = h, mensaje = m) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AtajosEstado())

    private fun leer(): AtajosEstado {
        val l = lector()
        val categorias = l.categorias().associateBy { it.id }
        val delPlan = l.monedas().associateBy { it.moneda.codigo }
        val filas = l.atajos().map { a ->
            val c = categorias[a.categoriaId]
            val moneda = delPlan[a.moneda]?.moneda
            AtajoEnLista(
                a.id, a.nombre, listOfNotNull(METODOS_DE_PAGO.firstOrNull { it.codigo == a.metodoPago }?.texto, c?.nombre).joinToString(" · "),
                moneda?.let { Dinero.formatear(a.montoMinor, it).replace(' ', '\u00a0') } ?: "${a.moneda} ${a.montoMinor}", c?.emoji ?: "📦", c?.color ?: "#EEE8D8",
            )
        }
        return AtajosEstado(cargando = false, atajos = filas)
    }

    fun alAbrir(id: String) {
        mensaje.value = null
        viewModelScope.launch {
            val h = withContext(hilo) {
                runCatching {
                    val l = lector()
                    val a = l.atajos().firstOrNull { it.id == id } ?: return@runCatching null
                    val delPlan = l.monedas().filter { it.habilitada || it.moneda.codigo == a.moneda }.map { it.moneda }
                    monedas = delPlan
                    val m = delPlan.firstOrNull { it.codigo == a.moneda }
                    // normalizado como el borrador: un lugar guardado vacío o un nombre con espacios no cuentan como cambio
                    antes = CargaDeAtajos.como(a).let { it.copy(nombre = it.nombre.trim(), lugar = it.lugar?.trim()?.takeIf { t -> t.isNotEmpty() }) }
                    HojaDeAtajo(
                        id, a.nombre, a.moneda, m?.let { Dinero.formatearNumero(a.montoMinor, it.decimales) }.orEmpty(), a.categoriaId, a.metodoPago, a.lugar.orEmpty(),
                        monedas = delPlan.map { it.codigo },
                        categorias = l.categorias().filter { !it.archivada || it.id == a.categoriaId }.map { OpcionDeCategoria(it.id, it.nombre, it.emoji) },
                    )
                }.getOrNull()
            }
            hoja.value = h
            if (h == null) mensaje.value = R.string.atajo_ya_no_esta
        }
    }

    private fun borrador(h: HojaDeAtajo): BorradorDeAtajo? {
        val m = monedas.firstOrNull { it.codigo == h.moneda } ?: return null
        val monto = (Dinero.parsear(h.monto, m) as? ResultadoParseo.Ok)?.minor?.takeIf { it > 0 } ?: return null
        return BorradorDeAtajo(h.nombre.trim(), monto, h.moneda, h.categoria, h.metodo, h.lugar.trim().takeIf { it.isNotEmpty() })
    }

    private fun cambiar(f: (HojaDeAtajo) -> HojaDeAtajo) {
        val h = hoja.value ?: return
        if (h.enviando) return
        val nueva = f(h).copy(error = null)
        // sin monto válido todavía: hay cambios si lo escrito difiere de lo guardado en algo
        val b = borrador(nueva)
        val cambio = antes?.let { previo -> b == null || b != previo } ?: false
        hoja.value = nueva.copy(hayCambios = cambio)
    }

    fun alCambiarNombre(v: String) = cambiar { it.copy(nombre = v) }

    fun alElegirMoneda(codigo: String) = cambiar { h ->
        val nueva = monedas.firstOrNull { it.codigo == codigo } ?: return@cambiar h
        // sin decimales, lo que va después de la coma se descarta
        val texto = if (nueva.decimales == 0) h.monto.substringBefore(',') else h.monto
        h.copy(moneda = codigo, monto = Dinero.formatearEntrada(texto, nueva))
    }

    fun alCambiarMonto(v: String) = cambiar { h -> h.copy(monto = monedas.firstOrNull { it.codigo == h.moneda }?.let { Dinero.formatearEntrada(v, it) } ?: v) }

    fun alElegirCategoria(id: String) = cambiar { it.copy(categoria = id) }

    /** Tocar el elegido lo deja sin método. */
    fun alElegirMetodo(codigo: String) = cambiar { it.copy(metodo = if (it.metodo == codigo) null else codigo) }

    fun alCambiarLugar(v: String) = cambiar { it.copy(lugar = v) }

    /** Con cambios sin guardar no se cierra: se pregunta. */
    fun alCerrarHoja() {
        val h = hoja.value ?: return
        if (h.enviando) return
        hoja.value = if (h.hayCambios) h.copy(preguntar = true) else null
    }

    fun alSeguirEditando() {
        hoja.value = hoja.value?.copy(preguntar = false)
    }

    fun alDescartar() {
        if (hoja.value?.enviando != true) hoja.value = null
    }

    fun alGuardar() {
        val h = hoja.value ?: return
        if (h.enviando) return
        if (h.nombre.isBlank()) return void(h.copy(error = R.string.atajo_falta_nombre))
        val b = borrador(h) ?: return void(h.copy(error = R.string.atajo_falta_monto))
        val previo = antes ?: return
        enviar(h) {
            // otro celular lo pudo borrar con la hoja abierta: guardar sobre uno borrado se perdería sin aviso
            if (lector().atajos().none { it.id == h.id }) return@enviar R.string.atajo_ya_no_esta
            val cambios = CargaDeAtajos.edicion(h.id, previo, b)
            if (cambios.isEmpty() || guardar(cambios)) null else R.string.atajo_no_se_guardo
        }
    }

    private fun void(h: HojaDeAtajo) {
        hoja.value = h
    }

    fun alBorrar() {
        val h = hoja.value ?: return
        if (h.enviando) return
        enviar(h) {
            if (guardar(CargaDeAtajos.borrar(h.id))) {
                mensaje.value = R.string.atajo_borrado
                null
            } else {
                R.string.atajo_no_se_guardo
            }
        }
    }

    /** Sube (-1) o baja (1) un atajo; el orden se guarda en el acto. */
    fun alMover(id: String, pasos: Int) {
        viewModelScope.launch {
            val problema = withContext(hilo) {
                runCatching {
                    val atajos = lector().atajos()
                    val ids = atajos.map { it.id }
                    val desde = ids.indexOf(id)
                    val hasta = desde + pasos
                    if (desde < 0 || hasta !in ids.indices) return@runCatching null
                    val nuevo = ids.toMutableList().apply { add(hasta, removeAt(desde)) }
                    if (guardar(CargaDeAtajos.reordenar(atajos, nuevo))) null else R.string.atajo_no_se_guardo
                }.getOrElse { R.string.atajo_no_se_guardo }
            }
            // con la hoja abierta el aviso de la lista no se ve: el problema va en la hoja
            val abierta = hoja.value
            if (problema != null && abierta != null) hoja.value = abierta.copy(error = problema) else mensaje.value = problema
        }
    }

    fun alVencerElAviso() {
        mensaje.value = null
    }

    /** [hacer] devuelve el problema, o null si quedó (la hoja se cierra). */
    private fun enviar(h: HojaDeAtajo, hacer: () -> Int?) {
        hoja.value = h.copy(enviando = true, error = null)
        viewModelScope.launch {
            val problema = withContext(hilo) { runCatching(hacer).getOrElse { R.string.atajo_no_se_guardo } }
            hoja.value = if (problema == null) null else h.copy(enviando = false, error = problema)
        }
    }
}
