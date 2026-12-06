// La lista de categorías y la hoja para crear o editar una. Se guarda contra lo que se vio al abrir la hoja.
package com.eliasgonzalez.cuadernodegastos.pantallas.categorias

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.BorradorDeCategoria
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeCategorias
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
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

class CategoriasViewModel(
    private val lector: () -> LectorDelViaje,
    cambios: Flow<Long>,
    /** Registra todo o nada (bloquea); false si se rechazó. */
    private val guardar: (List<CambioDePlan>) -> Boolean,
    private val nuevoId: () -> String,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val hoja = MutableStateFlow<HojaDeCategoria?>(null)
    private val mensaje = MutableStateFlow<Int?>(null)
    private var antes: BorradorDeCategoria? = null
    // el mismo id en cada intento de una nueva
    private var idDeLaNueva = ""

    private val lista = cambios.map { runCatching(::leer).getOrElse { CategoriasEstado(cargando = false, noSePudoLeer = true) } }.flowOn(hilo)

    private val fallosDeOrden = MutableStateFlow(0)

    val estado: StateFlow<CategoriasEstado> = combine(lista, hoja, mensaje, fallosDeOrden) { l, h, m, f -> l.copy(hoja = h, mensaje = m, fallosDeOrden = f) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CategoriasEstado())

    private fun leer(): CategoriasEstado {
        val l = lector()
        val usos = (l.gastos().filter { !it.eliminado }.map { it.categoriaId } + l.gastosFijos().mapNotNull { it.categoriaId }).groupingBy { it }.eachCount()
        val todas = l.categorias()
        fun fila(c: com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Categoria) = CategoriaEnLista(c.id, c.nombre, c.emoji, c.color, usos[c.id] ?: 0, c.id == CargaDeGastos.OTRO)
        return CategoriasEstado(cargando = false, activas = todas.filter { !it.archivada }.map(::fila), archivadas = todas.filter { it.archivada }.map(::fila))
    }

    fun alNueva() {
        antes = null
        idDeLaNueva = nuevoId()
        mensaje.value = null
        // arranca con lo que todavía no usa ninguna, para que no salgan dos iguales sin querer
        val usadas = estado.value.activas
        val emoji = EMOJIS_DE_CATEGORIA.firstOrNull { e -> usadas.none { it.emoji == e } } ?: EMOJIS_DE_CATEGORIA.first()
        val color = COLORES_DE_CATEGORIA.firstOrNull { c -> usadas.none { it.color == c } } ?: COLORES_DE_CATEGORIA.first()
        hoja.value = HojaDeCategoria(null, "", emoji, color)
    }

    fun alAbrir(id: String) {
        val c = estado.value.activas.firstOrNull { it.id == id } ?: return
        antes = BorradorDeCategoria(c.nombre, c.emoji, c.color)
        mensaje.value = null
        hoja.value = HojaDeCategoria(c.id, c.nombre, c.emoji, c.color, c.esOtro, nombreGuardado = c.nombre)
    }

    private fun cambiar(f: (HojaDeCategoria) -> HojaDeCategoria) {
        val h = hoja.value ?: return
        if (h.enviando) return
        val nueva = f(h).copy(error = null)
        val base = antes
        val cambio = if (base == null) nueva.nombre.isNotBlank() else BorradorDeCategoria(nueva.nombre.trim(), nueva.emoji, nueva.color) != base
        hoja.value = nueva.copy(hayCambios = cambio)
    }

    fun alCambiarNombre(v: String) = cambiar { it.copy(nombre = v) }

    fun alElegirEmoji(v: String) = cambiar { it.copy(emoji = v) }

    fun alElegirColor(v: String) = cambiar { it.copy(color = v) }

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
        if (h.nombre.isBlank()) {
            hoja.value = h.copy(error = R.string.categoria_falta_nombre)
            return
        }
        val borrador = BorradorDeCategoria(h.nombre, h.emoji, h.color)
        val previo = antes
        enviar(h) {
            // solo si cambia el nombre: dos que ya quedaron repetidas (creadas sin conexión) se pueden seguir editando
            val cambiaElNombre = previo == null || previo.nombre.trim() != h.nombre.trim()
            if (cambiaElNombre && CargaDeCategorias.repetida(lector().categorias(), h.nombre, h.id ?: idDeLaNueva)) return@enviar R.string.categoria_repetida
            val cambios = if (previo == null) CargaDeCategorias.alta(idDeLaNueva, borrador) else CargaDeCategorias.edicion(h.id!!, previo, borrador)
            if (cambios.isEmpty() || guardar(cambios)) null else R.string.categoria_no_se_guardo
        }
    }

    fun alArchivar() {
        val h = hoja.value ?: return
        val id = h.id ?: return
        if (h.enviando || h.esOtro) return
        enviar(h) {
            if (!guardar(CargaDeCategorias.archivar(id, true))) return@enviar R.string.categoria_no_se_guardo
            mensaje.value = R.string.categoria_archivada
            null
        }
    }

    // lo último pedido mientras se guarda: no se pierde ningún movimiento
    private var pedido: List<String>? = null
    private var ordenando = false

    /** El orden de antes del último cambio, para poder deshacerlo. */
    private var ordenAnterior: List<String>? = null

    /** Se movió una categoría: [ids] es la lista como quedó. */
    fun alReordenar(ids: List<String>) = ordenar(ids, ofrecerDeshacer = true)

    /** Sube (-1) o baja (1) una categoría desde su hoja. */
    fun alMover(id: String, pasos: Int) {
        val ids = (pedido ?: estado.value.activas.map { it.id })
        val desde = ids.indexOf(id)
        val nuevo = mover(ids, desde, desde + pasos)
        if (nuevo != ids) alReordenar(nuevo)
    }

    fun alDeshacerOrden() {
        val previo = ordenAnterior ?: return
        ordenAnterior = null
        ordenar(previo, ofrecerDeshacer = false)
    }

    private fun ordenar(ids: List<String>, ofrecerDeshacer: Boolean) {
        pedido = ids
        if (ordenando) return
        ordenando = true
        // varios movimientos seguidos se deshacen juntos: vale el orden de antes del primero
        if (ofrecerDeshacer && (mensaje.value != R.string.categoria_orden_cambiado || ordenAnterior == null)) ordenAnterior = estado.value.activas.map { it.id }
        mensaje.value = null
        viewModelScope.launch {
            var cambio = false
            var bien = true
            while (bien) {
                val quiero = pedido ?: break
                val r = withContext(hilo) {
                    runCatching {
                        val cambios = CargaDeCategorias.reordenar(lector().categorias(), quiero)
                        if (cambios.isEmpty()) false else if (guardar(cambios)) true else null
                    }.getOrNull()
                }
                if (r == null) bien = false else cambio = cambio || r
                if (pedido === quiero) pedido = null
            }
            pedido = null
            if (!bien) {
                fallosDeOrden.value++
                mensaje.value = R.string.categoria_no_se_guardo
            } else if (cambio) {
                mensaje.value = if (ofrecerDeshacer) R.string.categoria_orden_cambiado else R.string.categoria_orden_deshecho
            }
            ordenando = false
        }
    }

    fun alVencerElAviso() {
        mensaje.value = null
    }

    fun alRecuperar(id: String) {
        mensaje.value = null
        viewModelScope.launch {
            mensaje.value = withContext(hilo) {
                runCatching {
                    val todas = lector().categorias()
                    val nombre = todas.first { it.id == id }.nombre
                    when {
                        // archivar, crear otra igual y recuperar dejaría dos con el mismo nombre
                        CargaDeCategorias.repetida(todas, nombre, id) -> R.string.categoria_recuperar_repetida
                        guardar(CargaDeCategorias.archivar(id, false)) -> R.string.categoria_recuperada
                        else -> R.string.categoria_no_se_guardo
                    }
                }.getOrElse { R.string.categoria_no_se_guardo }
            }
        }
    }

    /** [hacer] devuelve el problema, o null si quedó (la hoja se cierra). */
    private fun enviar(h: HojaDeCategoria, hacer: () -> Int?) {
        hoja.value = h.copy(enviando = true, error = null)
        viewModelScope.launch {
            val problema = withContext(hilo) { runCatching(hacer).getOrElse { R.string.categoria_no_se_guardo } }
            hoja.value = if (problema == null) null else h.copy(enviando = false, error = problema)
        }
    }
}
