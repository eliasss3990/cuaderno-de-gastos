// Cargar o editar un gasto fijo. Se guarda contra lo que se vio al abrir, todo o nada.
package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesDelDueno
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Categoria
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.base.ResultadoParseo
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.BorradorDeFijo
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeFijos
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Presupuesto
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Formatos
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val MAXIMO_NOMBRE = 100
internal const val MAXIMO_CORTO = 200
internal const val MAXIMO_NOTA = 2000

/** La cantidad que se ofrece desde las fechas del viaje, con su unidad; null si no hay. */
fun sugerencia(e: FijoEstado): Pair<Long, String>? {
    val dias = e.diasDelViaje ?: return null
    val noches = e.unidad.trim().equals("noches", ignoreCase = true)
    val n = if (noches) dias - 1 else dias
    if (n < 1 || n.toString() == e.cantidad) return null
    return n to if (noches) e.unidad else e.unidad.ifBlank { "días" }
}

class FijoViewModel(
    /** El lector del viaje (bloquea). */
    private val lector: () -> LectorDelViaje,
    /** La hora del viaje (bloquea). */
    private val ahoraMs: () -> Long,
    /** Registra todo o nada (bloquea); false si se rechazó. */
    private val guardar: (List<CambioDePlan>) -> Boolean,
    private val nuevoId: () -> String,
    /** El que se edita, o null para uno nuevo. */
    private val editar: String? = null,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    /** Arma lo de los comprobantes de este gasto fijo (solo al editar); null: la pantalla no los ofrece. */
    crearComprobantes: ((kotlinx.coroutines.CoroutineScope) -> ComprobantesDelDueno)? = null,
) : ViewModel() {
    /** Los comprobantes del gasto fijo que se edita (a un fijo nuevo se agregan después de guardarlo). */
    val comprobantes: ComprobantesDelDueno? = if (editar != null) crearComprobantes?.invoke(viewModelScope) else null

    override fun onCleared() {
        comprobantes?.alSalir()
    }

    private val _estado = MutableStateFlow(FijoEstado(editando = editar != null))
    val estado: StateFlow<FijoEstado> = _estado

    private var monedas: List<Moneda> = emptyList()
    private var categoriasLeidas: List<Categoria> = emptyList()
    private var antes: BorradorDeFijo? = null
    private var alAbrir: FijoEstado? = null
    // el mismo id en cada intento: reintentar no crea otro
    private val id by lazy { editar ?: nuevoId() }

    init {
        viewModelScope.launch {
            val leido = withContext(hilo) {
                runCatching {
                    val l = lector()
                    val viaje = l.viaje() ?: return@runCatching null
                    categoriasLeidas = l.categorias()
                    Triple(viaje, l.monedas(), l.gastosFijos().firstOrNull { it.id == editar })
                }.getOrNull()
            }
            val fijo = leido?.third
            if (leido == null || (editar != null && fijo == null)) {
                _estado.value = _estado.value.copy(mensaje = if (leido == null) R.string.fijo_no_se_pudo_abrir else R.string.fijo_ya_no_esta)
                return@launch
            }
            val (viaje, delPlan) = leido
            monedas = delPlan.filter { it.habilitada || it.moneda.codigo == fijo?.moneda }.map { it.moneda }
            val codigo = fijo?.moneda ?: monedas.firstOrNull()?.codigo.orEmpty()
            val moneda = monedas.firstOrNull { it.codigo == codigo }
            antes = fijo?.let(CargaDeFijos::como)
            val inicial = calcular(
                FijoEstado(
                    leyendo = false, editando = editar != null, nombre = fijo?.nombre.orEmpty(),
                    monedas = monedas.map { MonedaDeFijo(it.codigo, "${it.simbolo} ${Formatos.nombreDeMoneda(it.codigo)}") }, moneda = codigo,
                    monto = if (fijo != null && moneda != null) Dinero.formatearNumero(fijo.montoUnitarioMinor, moneda.decimales) else "",
                    cantidad = fijo?.cantidad?.toString().orEmpty(), unidad = fijo?.unidad.orEmpty(), pagado = fijo?.pagadoEn != null,
                    metodo = fijo?.metodoPago, alias = fijo?.aliasTarjeta.orEmpty(), lugar = fijo?.lugar.orEmpty(), nota = fijo?.nota.orEmpty(),
                    categorias = categoriasLeidas.filter { !it.archivada || it.id == fijo?.categoriaId }.map { CategoriaDeFijo(it.id, it.nombre, it.emoji) },
                    categoria = fijo?.categoriaId,
                    diasDelViaje = Presupuesto.diasDelViaje(viaje)?.takeIf { it in 1..CargaDeFijos.CANTIDAD_MAXIMA },
                ),
            )
            alAbrir = inicial
            _estado.value = inicial
        }
    }

    private fun monedaDe(codigo: String) = monedas.firstOrNull { it.codigo == codigo }

    private fun unitario(e: FijoEstado): Long? =
        monedaDe(e.moneda)?.let { (Dinero.parsear(e.monto.trimEnd(','), it) as? ResultadoParseo.Ok)?.minor }

    private fun cuantos(e: FijoEstado): Long? = if (e.cantidad.isBlank()) 1 else e.cantidad.toLongOrNull()

    private fun calcular(e: FijoEstado): FijoEstado {
        val m = monedaDe(e.moneda)
        val u = unitario(e)
        val c = cuantos(e)
        val total = if (m != null && u != null && c != null && CargaDeFijos.totalValido(u, c)) Dinero.formatear(u * c, m) else null
        return e.copy(total = total, decimales = m?.decimales ?: 0, simbolo = m?.simbolo.orEmpty())
    }

    private fun cambiar(f: (FijoEstado) -> FijoEstado) {
        if (_estado.value.enviando || _estado.value.leyendo) return
        val nuevo = calcular(f(_estado.value.copy(sinCentavos = false)).copy(mensaje = null, errores = emptyMap()))
        val base = alAbrir
        _estado.value = nuevo.copy(hayCambios = base != null && campos(nuevo) != campos(base))
    }

    private fun campos(e: FijoEstado) = listOf(e.nombre.trim(), e.moneda, unitario(e), cuantos(e), e.unidad.trim(), e.pagado, e.metodo, e.alias.trim(), e.lugar.trim(), e.nota.trim(), e.categoria)

    fun alCambiarNombre(v: String) = cambiar { it.copy(nombre = v) }

    fun alElegirMoneda(c: String) = cambiar { e ->
        val m = monedaDe(c) ?: return@cambiar e
        // a una moneda sin decimales se corta en la coma: juntar los dígitos multiplicaría el monto
        val centavos = m.decimales == 0 && ',' in e.monto && e.monto.substringAfter(',').any { it != '0' }
        val monto = if (m.decimales == 0) e.monto.substringBefore(',') else e.monto
        e.copy(moneda = c, monto = Dinero.formatearEntrada(monto, m), sinCentavos = centavos)
    }

    fun alCambiarMonto(v: String) = cambiar { e -> e.copy(monto = monedaDe(e.moneda)?.let { Dinero.formatearEntrada(v, it) } ?: v) }

    fun alCambiarCantidad(v: String) = cambiar { it.copy(cantidad = v.filter(Char::isDigit).take(6)) }


    /** Con "noches" como unidad se sugiere una menos que los días. */
    fun alUsarLosDias() = cambiar { e -> sugerencia(e)?.let { (n, unidad) -> e.copy(cantidad = n.toString(), unidad = unidad) } ?: e }

    fun alCambiarUnidad(v: String) = cambiar { it.copy(unidad = v) }

    /** Tocar la elegida la quita. */
    fun alElegirCategoria(id: String) = cambiar { it.copy(categoria = id.takeIf { x -> x != it.categoria }) }

    fun alElegirEstado(pagado: Boolean) = cambiar { it.copy(pagado = pagado) }

    fun alElegirMetodo(m: String) = cambiar { it.copy(metodo = m.takeIf { x -> x != it.metodo }) }

    fun alCambiarAlias(v: String) = cambiar { it.copy(alias = v) }

    fun alCambiarLugar(v: String) = cambiar { it.copy(lugar = v) }

    fun alCambiarNota(v: String) = cambiar { it.copy(nota = v) }

    fun alGuardar() {
        val e = _estado.value
        if (e.enviando || e.leyendo || e.listo) return
        val u = unitario(e)
        val c = cuantos(e)
        val errores = buildMap {
            if (e.nombre.isBlank()) put("nombre", R.string.fijo_falta_nombre)
            if (u == null || u <= 0) put("monto", R.string.gasto_monto_falta)
            if (c == null || c < 1) put("cantidad", R.string.fijo_falta_cantidad)
            else if (c > CargaDeFijos.CANTIDAD_MAXIMA) put("cantidad", R.string.fijo_cantidad_grande)
            else if (u != null && !CargaDeFijos.totalValido(u, c)) put("cantidad", R.string.fijo_total_grande)
        }
        if (errores.isNotEmpty()) {
            _estado.value = e.copy(errores = errores)
            return
        }
        val borrador = BorradorDeFijo(e.nombre, e.moneda, u!!, c!!, e.unidad, e.metodo, e.alias, e.lugar, e.nota, e.pagado, e.categoria)
        enviar {
            val previo = antes
            val cambios = if (previo == null) CargaDeFijos.alta(id, borrador, ahoraMs()) else CargaDeFijos.edicion(id, previo, borrador, ahoraMs())
            cambios.isEmpty() || guardar(cambios)
        }
    }

    fun alBorrar() {
        val e = _estado.value
        if (editar == null || e.enviando || e.leyendo || e.listo) return
        _estado.value = e.copy(borrando = true)
        enviar { guardar(CargaDeFijos.borrado(id)) }
    }

    private fun enviar(hacer: () -> Boolean) {
        _estado.value = _estado.value.copy(enviando = true, mensaje = null, errores = emptyMap())
        viewModelScope.launch {
            val bien = withContext(hilo) { runCatching(hacer).getOrDefault(false) }
            // guardado, queda "en curso" hasta que la pantalla se va
            _estado.value = _estado.value.copy(enviando = bien, listo = bien, borrando = bien && _estado.value.borrando, mensaje = if (bien) null else R.string.fijo_no_se_guardo)
        }
    }
}
