// Cargar un movimiento de efectivo: ajustar el saldo, cambiar plata o retirar del cajero.
package com.eliasgonzalez.cuadernodegastos.pantallas.efectivo

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.opcionDeMoneda
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.BorradorDeMovimiento
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TipoDeMovimiento
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.ArmadoDeEfectivo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EfectivoViewModel(
    private val lector: () -> LectorDelViaje,
    /** La hora del movimiento: la de ahora, corregida con el reloj del servidor (bloquea). */
    private val ahoraMs: () -> Long,
    /** Registra todo o nada (bloquea); false si se rechazó. */
    private val guardar: (List<CambioDePlan>) -> Boolean,
    private val nuevoId: () -> String,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _hoja = MutableStateFlow<HojaDeMovimiento?>(null)
    val hoja: StateFlow<HojaDeMovimiento?> = _hoja

    private var monedas: Map<String, Moneda> = emptyMap()
    // el mismo id en cada intento: reintentar tras un fallo no carga dos veces el movimiento
    private var idDelMovimiento = ""

    /** Corrigiendo: cómo estaba el movimiento al abrir. */
    private var antes: BorradorDeMovimiento? = null
    private var abriendo = false

    // la zona del viaje y el momento con que se abrió el movimiento que se corrige (para conservar su hora al cambiarle el día)
    private var zona: java.time.ZoneId = java.time.ZoneId.of("UTC")
    private var cuandoAntes = 0L

    /** [monedaInicial]: la de la tarjeta desde la que se abrió, si fue desde una. */
    fun alAbrir(tipo: TipoDeHoja, monedaInicial: String? = null) {
        if (_hoja.value != null || abriendo) return
        antes = null
        abriendo = true
        viewModelScope.launch {
            val h = withContext(hilo) {
                runCatching {
                    val habilitadas = lector().monedas().filter { it.habilitada }
                    if (habilitadas.isEmpty()) return@runCatching null
                    monedas = habilitadas.associate { it.moneda.codigo to it.moneda }
                    zona = java.time.ZoneId.of(lector().viaje()?.zonaHoraria ?: "UTC")
                    val hoy = java.time.Instant.ofEpochMilli(ahoraMs()).atZone(zona).toLocalDate().toString()
                    val a = monedaInicial?.takeIf { it in monedas } ?: habilitadas.first().moneda.codigo
                    val b = habilitadas.map { it.moneda.codigo }.firstOrNull { it != a } ?: a
                    idDelMovimiento = nuevoId()
                    HojaDeMovimiento(tipo, habilitadas.map { opcionDeMoneda(it.moneda) }, a, monedaB = b, dia = hoy, hoy = hoy)
                }.getOrNull()
            }
            _hoja.value = h
            abriendo = false
        }
    }

    /** Tocar un movimiento de la lista: se abre con sus datos para corregirlo o borrarlo. */
    fun alAbrirMovimiento(id: String) {
        if (_hoja.value != null || abriendo) return
        abriendo = true
        viewModelScope.launch {
            val h = withContext(hilo) {
                runCatching {
                    val l = lector()
                    val m = l.movimientosDeEfectivo().firstOrNull { it.id == id } ?: return@runCatching null
                    val b = CargaDeEfectivo.como(m) ?: return@runCatching null
                    // las monedas del movimiento van aunque se hayan deshabilitado después (si no, no se vería cuál tiene)
                    val usadas = listOfNotNull(b.monedaA, b.monedaB)
                    val delPlan = l.monedas().filter { it.habilitada || it.moneda.codigo in usadas }
                    monedas = delPlan.associate { it.moneda.codigo to it.moneda }
                    if (usadas.any { it !in monedas }) return@runCatching null
                    fun texto(minor: Long, codigo: String) = Dinero.textoDeEntrada(minor, monedas.getValue(codigo))
                    antes = b
                    idDelMovimiento = id
                    zona = java.time.ZoneId.of(l.viaje()?.zonaHoraria ?: "UTC")
                    cuandoAntes = m.cuando
                    val dia = java.time.Instant.ofEpochMilli(m.cuando).atZone(zona).toLocalDate().toString()
                    val hoy = java.time.Instant.ofEpochMilli(ahoraMs()).atZone(zona).toLocalDate().toString()
                    val tipo = when (b.tipo) {
                        TipoDeMovimiento.AJUSTE -> TipoDeHoja.AJUSTAR
                        TipoDeMovimiento.RETIRO -> TipoDeHoja.RETIRO
                        TipoDeMovimiento.CAMBIO -> TipoDeHoja.CAMBIO
                    }
                    val montoA = texto(b.montoA, b.monedaA)
                    val montoB = b.monedaB?.let { texto(b.montoB!!, it) }.orEmpty()
                    val nota = b.nota.orEmpty()
                    // «Recibí» solo cuenta en un cambio; con una sola moneda en el plan no hay otra distinta (no es un error)
                    val otra = b.monedaB ?: delPlan.map { it.moneda.codigo }.firstOrNull { it != b.monedaA } ?: b.monedaA
                    HojaDeMovimiento(
                        tipo, delPlan.map { opcionDeMoneda(it.moneda) },
                        b.monedaA, montoA, otra, montoB, nota,
                        resumen = ArmadoDeEfectivo.fila(m, monedas, ahoraMs(), java.time.ZoneId.of(l.viaje()?.zonaHoraria ?: "UTC")).let { "${it.titulo} · ${it.detalle}" },
                        editando = id, inicial = listOf(b.monedaA, montoA, otra, montoB, nota.trim(), dia), dia = dia, hoy = hoy, diaInicial = dia,
                    )
                }.getOrNull()
            }
            _hoja.value = h
            abriendo = false
        }
    }

    private fun cambiar(f: (HojaDeMovimiento) -> HojaDeMovimiento) {
        val h = _hoja.value ?: return
        if (h.enviando) return
        _hoja.value = f(h).copy(error = null)
    }

    /** [campo] 0: la moneda de arriba; 1: la de «Recibí» en un cambio. En un cambio las dos nunca son iguales. */
    fun alElegirMoneda(campo: Int, codigo: String) = cambiar { h ->
        val nueva = monedas[codigo] ?: return@cambiar h
        if (campo == 0) {
            val b = if (h.tipo == TipoDeHoja.CAMBIO && h.monedaB == codigo) h.monedas.map { it.codigo }.first { it != codigo } else h.monedaB
            h.copy(monedaA = codigo, montoA = Dinero.enOtraMoneda(h.montoA, nueva).texto, monedaB = b, montoB = if (b != h.monedaB) "" else h.montoB)
        } else {
            val a = if (h.monedaA == codigo) h.monedas.map { it.codigo }.first { it != codigo } else h.monedaA
            h.copy(monedaB = codigo, montoB = Dinero.enOtraMoneda(h.montoB, nueva).texto, monedaA = a, montoA = if (a != h.monedaA) "" else h.montoA)
        }
    }

    fun alCambiarMonto(campo: Int, texto: String) = cambiar { h ->
        val m = monedas[if (campo == 0) h.monedaA else h.monedaB] ?: return@cambiar h
        val t = Dinero.formatearTecleado(if (campo == 0) h.montoA else h.montoB, texto, m)
        if (campo == 0) h.copy(montoA = t) else h.copy(montoB = t)
    }

    fun alElegirDia(dia: String) = cambiar { it.copy(dia = dia) }

    fun alCambiarNota(texto: String) = cambiar { it.copy(nota = texto.take(200)) }

    private fun monto(texto: String, codigo: String, permiteCero: Boolean): Long? {
        val m = monedas[codigo] ?: return null
        return Dinero.minorEscrito(texto, m, permiteCero)
    }

    /** Borrar el movimiento que se está corrigiendo: es definitivo (la hoja ya pidió confirmación). */
    fun alBorrar() {
        val h = _hoja.value ?: return
        val id = h.editando ?: return
        if (h.enviando) return
        _hoja.value = h.copy(enviando = true, error = null)
        viewModelScope.launch {
            val ok = withContext(hilo) { runCatching { guardar(CargaDeEfectivo.borrar(id)) }.getOrDefault(false) }
            _hoja.value = if (ok) null else h.copy(enviando = false, error = R.string.efectivo_no_se_guardo)
        }
    }

    fun alCerrar() {
        val h = _hoja.value ?: return
        if (h.enviando) return
        _hoja.value = if (h.hayCambios) h.copy(preguntar = true) else null
    }

    fun alSeguirEditando() {
        _hoja.value = _hoja.value?.copy(preguntar = false)
    }

    fun alDescartar() {
        if (_hoja.value?.enviando != true) _hoja.value = null
    }

    fun alGuardar() {
        val h = _hoja.value ?: return
        if (h.enviando) return
        val a = monto(h.montoA, h.monedaA, permiteCero = h.tipo == TipoDeHoja.AJUSTAR)
        val b = if (h.tipo == TipoDeHoja.CAMBIO) monto(h.montoB, h.monedaB, permiteCero = false) else 0L
        if (a == null || b == null || (h.tipo == TipoDeHoja.AJUSTAR && h.montoA.isEmpty())) {
            _hoja.value = h.copy(error = R.string.efectivo_falta_monto)
            return
        }
        if (h.tipo == TipoDeHoja.CAMBIO && h.monedaA == h.monedaB) {
            _hoja.value = h.copy(error = R.string.efectivo_monedas_iguales)
            return
        }
        _hoja.value = h.copy(enviando = true, error = null)
        viewModelScope.launch {
            // null: el movimiento ya no está (otro celular lo borró)
            val ok = withContext(hilo) {
                runCatching {
                    // corrigiendo: solo lo que cambió (la hora y el tipo no se tocan)
                    val previo = antes
                    if (h.editando != null && previo != null) {
                        // otro celular pudo borrarlo con la hoja abierta: una corrección sobre uno borrado se perdería sin aviso
                        if (lector().movimientosDeEfectivo().none { it.id == h.editando }) return@runCatching null
                        val despues = BorradorDeMovimiento(previo.tipo, h.monedaA, a, if (previo.tipo == TipoDeMovimiento.CAMBIO) h.monedaB else null, if (previo.tipo == TipoDeMovimiento.CAMBIO) b else null, h.nota)
                        // el día solo se toca si cambió: así una corrección de monto no mueve la hora del alta
                        val cuandoNuevo = if (h.dia != h.diaInicial) CargaDeEfectivo.cuandoEnDia(h.dia, cuandoAntes, zona, ahoraMs()) else null
                        val cambios = CargaDeEfectivo.edicion(h.editando, previo, despues, cuandoNuevo)
                        return@runCatching cambios.isEmpty() || guardar(cambios)
                    }
                    val cuando = CargaDeEfectivo.cuandoEnDia(h.dia, ahoraMs(), zona, ahoraMs())
                    val c = when (h.tipo) {
                        TipoDeHoja.AJUSTAR -> CargaDeEfectivo.ajuste(idDelMovimiento, h.monedaA, a, cuando, h.nota)
                        TipoDeHoja.RETIRO -> CargaDeEfectivo.retiro(idDelMovimiento, h.monedaA, a, cuando, h.nota)
                        TipoDeHoja.CAMBIO -> CargaDeEfectivo.cambio(idDelMovimiento, h.monedaA, a, h.monedaB, b, cuando, h.nota)
                    }
                    guardar(listOf(c))
                }.getOrDefault(false)
            }
            _hoja.value = when (ok) {
                true -> null
                null -> h.copy(enviando = false, error = R.string.efectivo_ya_no_esta)
                else -> h.copy(enviando = false, error = R.string.efectivo_no_se_guardo)
            }
        }
    }
}
