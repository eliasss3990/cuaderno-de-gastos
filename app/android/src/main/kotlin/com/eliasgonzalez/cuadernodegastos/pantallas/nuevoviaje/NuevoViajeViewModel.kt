// El nuevo viaje: junta los dos pasos, calcula lo que se muestra (aviso de inicio, días, promedio sugerido) y crea el
// viaje con el servicio, fuera del hilo principal.
package com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje

import com.eliasgonzalez.cuadernodegastos.dominio.base.Prefijos
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoFijo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.MonedaEditada
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.PlanEditable
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.EdicionDelPlan
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MonedaDelPlan
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Presupuesto
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Formatos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Perfiles
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.mensajeDeFalla
import com.eliasgonzalez.cuadernodegastos.red.MonedaNueva
import com.eliasgonzalez.cuadernodegastos.red.Perfil
import com.eliasgonzalez.cuadernodegastos.viajes.AltaDeViaje
import com.eliasgonzalez.cuadernodegastos.viajes.PlanNuevo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Las monedas que se ofrecen al crear un viaje (las del viaje a Brasil, elegidas de entrada). */
val MONEDAS_DE_ENTRADA = listOf(Moneda("PYG", 0, Prefijos.de("PYG")), Moneda("BRL", 2, Prefijos.de("BRL")))

/** El plan como está, con lo ya gastado (cuenta para el promedio) y la hora del viaje. */
data class PlanLeido(val viaje: Viaje, val monedas: List<MonedaDelPlan>, val gastos: List<Gasto> = emptyList(), val fijos: List<GastoFijo> = emptyList(), val ahoraMs: Long)

/** Para editar el plan de un viaje (las dos bloquean). */
interface EdicionDePlan {
    /** Null si no se puede leer. */
    fun leer(): PlanLeido?

    /** Registra lo que cambió, todo o nada; false si no se pudo. [cierra]: con las fechas nuevas queda terminado. */
    fun guardar(viaje: String, antes: PlanEditable, despues: PlanEditable, cierra: Boolean): Boolean
}

class NuevoViajeViewModel(
    private val crear: (PlanNuevo, Perfil) -> AltaDeViaje,
    private val nombreDelCelular: String,
    zonaDelCelular: String,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    private val edicion: EdicionDePlan? = null,
) : ViewModel() {
    // editando: el viaje y su plan como estaban al abrir
    private var leido: Pair<String, PlanEditable>? = null
    private var alAbrir: NuevoViajeEstado? = null
    private var original: PlanLeido? = null

    private val _estado = MutableStateFlow(
        calcular(NuevoViajeEstado(zona = zonaDelCelular, monedas = MONEDAS_DE_ENTRADA.map { MonedaElegible(it, Formatos.nombreDeMoneda(it.codigo), true) })),
    )
    val estado: StateFlow<NuevoViajeEstado> = _estado

    init {
        if (edicion != null) leerElPlan(edicion)
    }

    private fun leerElPlan(e: EdicionDePlan) {
        _estado.value = _estado.value.copy(editando = true, leyendo = true)
        viewModelScope.launch {
            val r = withContext(hilo) { runCatching { e.leer() }.getOrNull() }
            if (r == null) {
                // sin plan leído no se muestra el formulario: guardar uno vacío lo pisaría
                _estado.value = _estado.value.copy(mensaje = R.string.plan_no_se_pudo_abrir)
                return@launch
            }
            val viaje = r.viaje
            val monedas = r.monedas
            original = r
            val plan = EdicionDelPlan.de(viaje, monedas)
            leido = viaje.id to plan
            val del = monedas.map { it.moneda.codigo }
            val todas = monedas.map { MonedaElegible(it.moneda, Formatos.nombreDeMoneda(it.moneda.codigo), it.habilitada) } +
                MONEDAS_DE_ENTRADA.filter { it.codigo !in del }.map { MonedaElegible(it, Formatos.nombreDeMoneda(it.codigo), false) }
            fun escritos(monto: (MonedaDelPlan) -> Long?) = monedas.mapNotNull { m -> monto(m)?.let { m.moneda.codigo to Dinero.textoDeEntrada(it, m.moneda) } }.toMap()
            val inicial = calcular(
                NuevoViajeEstado(
                    editando = true, nombre = viaje.nombre, zona = viaje.zonaHoraria, fechaInicio = viaje.fechaInicio, fechaFin = viaje.fechaFin,
                    sinFechaFin = viaje.fechaInicio != null && viaje.fechaFin == null, monedas = todas,
                    topes = escritos { it.topeMinor }, efectivo = escritos { it.efectivoInicialMinor }, objetivos = viaje.objetivos.orEmpty(),
                    conGastos = r.gastos.filter { !it.eliminado }.map { it.moneda }.toSet() + r.fijos.map { it.moneda },
                ),
            )
            alAbrir = inicial
            _estado.value = inicial
        }
    }

    private fun planDe(e: NuevoViajeEstado): PlanEditable {
        val topes = montos(e.topes, e)
        val efectivo = montos(e.efectivo, e)
        val previas = leido?.second?.monedas?.associateBy { it.moneda.codigo }.orEmpty()
        return PlanEditable(
            e.nombre.trim(), e.fechaInicio, e.fechaFin, e.objetivos.trim().ifEmpty { null },
            e.monedas.filter { it.elegida || it.moneda.codigo in previas }.map { m ->
                val c = m.moneda.codigo
                // la que se saca conserva lo que tenía
                if (m.elegida) MonedaEditada(m.moneda, true, topes[c], efectivo[c]) else previas.getValue(c).copy(habilitada = false)
            },
        )
    }

    private fun guardarCambios(e: EdicionDePlan) {
        val actual = _estado.value
        val (viaje, antes) = leido ?: return
        if (actual.enviando) return
        val errores = errores(actual)
        if (errores.isNotEmpty()) {
            _estado.value = actual.copy(errores = errores)
            return
        }
        _estado.value = actual.copy(enviando = true, mensaje = null)
        viewModelScope.launch {
            val bien = withContext(hilo) { runCatching { e.guardar(viaje, antes, planDe(actual), actual.cierra) }.getOrDefault(false) }
            if (bien) entrar(viaje) else _estado.value = _estado.value.copy(enviando = false, mensaje = R.string.plan_no_se_guardo)
        }
    }

    private fun errores(e: NuevoViajeEstado): Map<String, Int> = buildMap {
        if (e.nombre.isBlank()) put("nombre", R.string.nuevo_falta_nombre)
        if (e.fechaInicio != null && e.fechaFin != null && e.fechaFin < e.fechaInicio) put("fecha_fin", R.string.nuevo_fechas_al_reves)
        if (e.monedas.none { it.elegida }) put("monedas", R.string.nuevo_falta_moneda)
        if (!e.editando && e.apodo.isBlank()) put("apodo", R.string.nuevo_falta_apodo)
        // un monto a medio escribir no es "sin monto": guardarlo borraría el que había
        if (e.editando && (e.topes.values + e.efectivo.values).any { it.isNotBlank() && it.trimEnd(',').isNotEmpty() && !seLee(e, it) }) put("monedas", R.string.plan_monto_mal)
    }

    private fun cambiar(f: (NuevoViajeEstado) -> NuevoViajeEstado) {
        val antes = _estado.value
        val despues = f(antes)
        // un error se va cuando se toca su campo; los demás siguen a la vista hasta que se arreglen
        val errores = antes.errores.filterKeys { campo -> valorDe(antes, campo) == valorDe(despues, campo) }
        val calculado = calcular(despues.copy(mensaje = null, problema = null, errores = errores))
        val base = alAbrir
        _estado.value = if (base == null) calculado else calculado.copy(hayCambios = planDe(calculado) != planDe(base))
    }

    private fun valorDe(e: NuevoViajeEstado, campo: String): Any? = when (campo) {
        "nombre" -> e.nombre
        "monedas" -> e.monedas
        "apodo" -> e.apodo
        "fecha_fin" -> e.fechaInicio to e.fechaFin
        else -> null
    }

    fun alCambiarNombre(n: String) = cambiar { it.copy(nombre = n) }

    fun alElegirInicio(f: String?) = cambiar { it.copy(fechaInicio = f) }

    fun alElegirFin(f: String?) = cambiar { it.copy(fechaFin = f, sinFechaFin = false) }

    fun alCambiarSinFin() = cambiar { it.copy(sinFechaFin = !it.sinFechaFin, fechaFin = if (!it.sinFechaFin) null else it.fechaFin) }

    fun alCambiarMoneda(codigo: String) {
        val e = _estado.value
        // sacar una moneda con gastos los dejaría sin sumar ni leerse bien
        val estabaPuesta = original?.monedas?.any { it.moneda.codigo == codigo && it.habilitada } == true
        if (e.editando && estabaPuesta && codigo in e.conGastos && e.monedas.any { it.moneda.codigo == codigo && it.elegida }) {
            _estado.value = e.copy(errores = e.errores + ("monedas" to R.string.plan_moneda_con_gastos))
        } else {
            alternarMoneda(codigo)
        }
    }

    private fun alternarMoneda(codigo: String) = cambiar { e -> e.copy(monedas = e.monedas.map { if (it.moneda.codigo == codigo) it.copy(elegida = !it.elegida) else it }) }

    fun alCambiarApodo(a: String) = cambiar { it.copy(apodo = a) }

    fun alElegirEmoji(i: Int) = cambiar { it.copy(emoji = i) }

    fun alCambiarTope(codigo: String, texto: String) = cambiar { e -> e.copy(topes = e.topes + (codigo to Dinero.formatearTecleado(e.topes[codigo].orEmpty(), texto, monedaDe(e, codigo)))) }

    fun alCambiarEfectivo(codigo: String, texto: String) = cambiar { e -> e.copy(efectivo = e.efectivo + (codigo to Dinero.formatearTecleado(e.efectivo[codigo].orEmpty(), texto, monedaDe(e, codigo)))) }

    fun alCambiarObjetivos(o: String) = cambiar { it.copy(objetivos = o) }

    private fun seLee(e: NuevoViajeEstado, texto: String) = e.monedas.any { Dinero.minorEscrito(texto, it.moneda, permiteCero = true) != null }

    private fun monedaDe(e: NuevoViajeEstado, codigo: String) = e.monedas.first { it.moneda.codigo == codigo }.moneda

    /** Del paso 1 al 2, si lo obligatorio está. */
    fun alSeguir() {
        val e = _estado.value
        // todos los que faltan a la vez, cada uno en su campo (no de a uno)
        val errores = errores(e)
        _estado.value = if (errores.isNotEmpty()) e.copy(errores = errores) else e.copy(paso = 2, errores = emptyMap())
    }

    /** Del paso 2 al 1 (o, en el 1, nada: la pantalla cierra). Devuelve si se quedó en la pantalla. */
    fun alVolver(): Boolean {
        if (_estado.value.paso == 1) return false
        _estado.value = _estado.value.copy(paso = 1)
        return true
    }

    private fun montos(textos: Map<String, String>, e: NuevoViajeEstado): Map<String, Long?> =
        e.monedas.filter { it.elegida }.associate { m ->
            m.moneda.codigo to Dinero.minorEscrito(textos[m.moneda.codigo].orEmpty(), m.moneda, permiteCero = true)
        }

    fun alGuardar() {
        if (edicion != null) return guardarCambios(edicion)
        val e = _estado.value
        if (e.enviando) return
        val elegidas = e.monedas.filter { it.elegida }.map { it.moneda }
        val plan = PlanNuevo(
            nombre = e.nombre.trim(),
            zonaHoraria = e.zona,
            monedas = elegidas.map { MonedaNueva(it.codigo, it.decimales, it.simbolo) },
            fechaInicio = e.fechaInicio,
            fechaFin = e.fechaFin,
            topes = montos(e.topes, e),
            efectivoInicial = montos(e.efectivo, e),
            objetivos = e.objetivos.trim().ifEmpty { null },
        )
        val emoji = Perfiles.emojis[e.emoji]
        val perfil = Perfil(nombreDelCelular, e.apodo.trim(), Perfiles.colores[e.emoji % Perfiles.colores.size], emoji.emoji)
        _estado.value = e.copy(enviando = true, mensaje = null, problema = null)
        viewModelScope.launch {
            val r = try {
                withContext(hilo) { crear(plan, perfil) }
            } catch (x: kotlinx.coroutines.CancellationException) {
                throw x
            } catch (_: Exception) {
                // guardar en el celular falló: se dice, sin cerrar la app (repetir el pedido recupera la misma alta)
                _estado.value = _estado.value.copy(enviando = false, mensaje = R.string.alta_no_se_guardo)
                return@launch
            }
            when (r) {
                is AltaDeViaje.Lista -> entrar(r.viaje)
                // el viaje existe: se entra igual y el plan se completa desde el viaje
                is AltaDeViaje.SinPlan -> {
                    _estado.value = _estado.value.copy(enviando = false, mensaje = R.string.nuevo_sin_plan)
                    entrar(r.viaje)
                }
                is AltaDeViaje.PlanInvalido -> _estado.value = _estado.value.copy(enviando = false, problema = r.mensaje)
                is AltaDeViaje.Fallo -> _estado.value = _estado.value.copy(enviando = false, mensaje = mensajeDeFalla(r.motivo))
                is AltaDeViaje.YaEstaba -> entrar(r.viaje)
            }
        }
    }

    // la pantalla navega al ver `entrarA` (el ViewModel no guarda nada de la navegación: sobrevive a las rotaciones)
    private fun entrar(viaje: String) {
        _estado.value = _estado.value.copy(entrarA = viaje)
    }

    /** Lo que se deriva de lo cargado: cuándo arranca, la ciudad del horario, los días y el promedio sugerido. */
    private fun calcular(e: NuevoViajeEstado): NuevoViajeEstado {
        val leido = original
        // editando, la hora ya vino con la lectura (preguntarla de nuevo bloquea)
        val ahora = leido?.ahoraMs ?: ahoraMs()
        val hoy = runCatching { com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje.diaEn(ahora, e.zona) }.getOrNull()
        val arranque = when {
            e.fechaInicio == null -> Arranque.SIN_SALIDA
            hoy == null || e.fechaInicio > hoy -> Arranque.FALTA
            e.fechaInicio == hoy -> Arranque.HOY
            else -> Arranque.YA_ARRANCO
        }
        val fin = e.fechaFin
        val viaje = Viaje("nuevo", e.nombre, e.zona, e.fechaInicio, fin, null, null)
        val dias = Presupuesto.diasDelViaje(viaje)?.takeIf { it > 0 }
        val topes = montos(e.topes, e)
        val promedios = if (dias == null) emptyList() else e.monedas.filter { it.elegida }.mapNotNull { m ->
            val tope = topes[m.moneda.codigo] ?: return@mapNotNull null
            val p = Presupuesto.calcular(viaje, MonedaDelPlan(m.moneda, true, tope, null), leido?.gastos.orEmpty(), leido?.fijos.orEmpty(), e.fechaInicio ?: return@mapNotNull null)
            fun n(v: Long) = Dinero.formatearNumero(v, m.moneda.decimales)
            val restas = listOf("fijos" to p.fijosMinor, "antes de salir" to p.preparacionMinor).filter { it.second > 0 }.joinToString("") { " − ${it.first} ${n(it.second)}" }
            val cuenta = if (restas.isEmpty()) "${n(tope)} ÷ $dias" else "(${n(tope)}$restas) ÷ $dias"
            val promedio = p.promedioDiarioMinor
            if (promedio == null && restas.isEmpty()) return@mapNotNull null
            PromedioSugerido(m.moneda, promedio?.let { Dinero.formatear(it, m.moneda) } ?: "El tope no alcanza", cuenta)
        }
        // con algo puesto a mano, solo cambiar las fechas lo borra: sin cambiarlas no se cierra nada
        val aMano = leido?.viaje?.estadoManual != null
        val cambianFechas = leido != null && (e.fechaInicio != leido.viaje.fechaInicio || fin != leido.viaje.fechaFin)
        val terminaba = !aMano && leido?.viaje?.fechaFin?.let { f -> hoy != null && f < hoy } == true
        val cierra = leido != null && fin != null && hoy != null && fin < hoy && !terminaba && (!aMano || cambianFechas)
        return e.copy(cierra = cierra, arranque = arranque, salidaParaLeer = e.fechaInicio?.let(Formatos::fechaLarga).orEmpty(), ciudad = Formatos.ciudad(e.zona), dias = dias, promedios = promedios)
    }
}
