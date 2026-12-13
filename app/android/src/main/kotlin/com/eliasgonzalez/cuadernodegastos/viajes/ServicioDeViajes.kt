// Crear un viaje (con su plan) y unirse a uno: lo que hacen las pantallas de bienvenida, nuevo viaje y unirse. Pide la
// conexión una sola vez: después del alta, baja el viaje y guarda el plan como operaciones propias (se suben solas).
package com.eliasgonzalez.cuadernodegastos.viajes

import com.eliasgonzalez.cuadernodegastos.red.Rechazo
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Ids
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado as ResultadoDelMotor
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.FinDelCiclo
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Sincronizador
import com.eliasgonzalez.cuadernodegastos.red.Credenciales
import com.eliasgonzalez.cuadernodegastos.red.MonedaNueva
import com.eliasgonzalez.cuadernodegastos.red.Perfil
import com.eliasgonzalez.cuadernodegastos.red.Resultado
import com.eliasgonzalez.cuadernodegastos.red.ViajeNuevo
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Lo que se carga en el plan de un viaje nuevo (pantallas de nuevo viaje, pasos 1 y 2). */
data class PlanNuevo(
    val nombre: String,
    val zonaHoraria: String,
    val monedas: List<MonedaNueva>,
    val fechaInicio: String? = null,
    val fechaFin: String? = null,
    /** Por código de moneda; las que no están (o son null) quedan sin tope. */
    val topes: Map<String, Long?> = emptyMap(),
    val efectivoInicial: Map<String, Long?> = emptyMap(),
    val objetivos: String? = null,
) {
    private fun zonaValida(z: String) = try {
        EstadoDelViaje.diaEn(0, z)
        true
    } catch (_: IllegalArgumentException) {
        false
    }

    // AAAA-MM-DD de un día que existe (se comparan como texto: tienen que venir así)
    private fun fechaValida(f: String) = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(f) && try {
        java.time.LocalDate.parse(f)
        true
    } catch (_: java.time.DateTimeException) {
        false
    }

    /** El primer problema del plan, para la pantalla (el campo y qué pasa), o null si está bien. */
    fun problema(): Pair<String, String>? {
        val codigos = monedas.map { it.codigo }
        return when {
            nombre.isBlank() -> "nombre" to "el viaje necesita un nombre"
            !zonaValida(zonaHoraria) -> "zona_horaria" to "la zona horaria no existe"
            listOfNotNull(fechaInicio, fechaFin).any { !fechaValida(it) } -> "fechas" to "una fecha no es válida"
            monedas.isEmpty() -> "monedas" to "el viaje necesita al menos una moneda"
            codigos.toSet().size != codigos.size -> "monedas" to "hay una moneda repetida"
            fechaInicio != null && fechaFin != null && fechaFin < fechaInicio -> "fecha_fin" to "termina antes de empezar"
            (topes.keys + efectivoInicial.keys).any { it !in codigos } -> "monedas" to "hay un monto de una moneda que no es del viaje"
            (topes.values + efectivoInicial.values).any { it != null && it < 0 } -> "montos" to "un monto no puede ser negativo"
            else -> null
        }
    }
}

/** Si quedó algo del plan sin guardar. */
enum class PlanSinGuardar { NO, PENDIENTE, RECHAZADO }

/** Cómo terminó crear o unirse. */
sealed interface AltaDeViaje {
    /**
     * Listo: el viaje está en el celular (y su plan, si se cargó). `alDia` es false si al unirse no se pudo bajar todavía
     * (llega con la próxima sincronización: la pantalla lo dice).
     */
    data class Lista(val viaje: String, val alDia: Boolean = true) : AltaDeViaje

    /**
     * El viaje quedó creado y vinculado, pero no se pudo bajar para guardar el plan (se cortó la conexión justo después):
     * el nombre, las fechas y las monedas ya están; el tope, el efectivo y los objetivos se vuelven a intentar con
     * [aplicarPendiente] cuando baje (queda anotado en el celular).
     */
    data class SinPlan(val viaje: String, val plan: PlanNuevo) : AltaDeViaje

    /** El plan tiene un problema: no se pidió nada al servidor. */
    data class PlanInvalido(val campo: String, val mensaje: String) : AltaDeViaje

    /** El código era de un viaje que ya está en este celular. */
    data class YaEstaba(val viaje: String) : AltaDeViaje

    /**
     * No se pudo; `motivo` dice por qué (para el mensaje de la pantalla). Con `Resultado.Incierto` el viaje (o el ingreso)
     * pudo haber quedado hecho: repetir el mismo pedido es seguro (lleva la misma clave).
     */
    data class Fallo(val motivo: Resultado<Nothing>) : AltaDeViaje
}

/** Lo que el servicio necesita de la app (en la app: el cliente de identidad y la sincronización). */
interface PuertosDeViajes {
    fun crear(viaje: ViajeNuevo, quien: Perfil, clave: String): Resultado<Credenciales>

    fun unirse(codigo: String, quien: Perfil, clave: String): Resultado<Credenciales>

    fun vincular(c: Credenciales)

    /** El viaje ya está vinculado en este celular (uno revocado no cuenta: se puede volver a unir). */
    fun vinculado(viaje: String): Boolean

    /** Con qué dispositivo está guardado el viaje, si está. */
    fun dispositivo(viaje: String): String?

    /** El alta del viaje ya bajó: recién ahí se puede registrar su plan. */
    fun bajado(viaje: String): Boolean

    /** El campo ya tiene un valor (alguien lo cargó). */
    fun tieneValor(viaje: String, entidad: String, id: String, campo: String): Boolean

    fun sincronizar(viaje: String): FinDelCiclo

    fun registrar(viaje: String, op: (Sincronizador) -> Operacion): ResultadoDelMotor
}

class ServicioDeViajes(
    private val puertos: PuertosDeViajes,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val pendientes: PlanesPendientes = PlanesEnMemoria(),
    private val claves: ClavesDeAlta = ClavesEnMemoria(),
    /** Cómo se espera entre intentos de bajar (en las pruebas, sin esperar de verdad). */
    private val esperar: (Long) -> Unit = { Thread.sleep(it) },
) {
    companion object {
        /** Cuántas veces se intenta bajar el viaje recién creado antes de seguir sin el plan. */
        const val INTENTOS_DE_BAJAR = 3

        /** La espera más larga entre intentos: la persona está mirando la pantalla. */
        const val ESPERA_MAXIMA_MS = 3_000L

        /** Las esperas antes de repetir un alta sin respuesta (con la misma clave). */
        val ESPERAS_DEL_ALTA_MS = listOf(1_000L, 3_000L)
    }

    /** Bloquea (red y base): llamar fuera del hilo principal. */
    fun crear(plan: PlanNuevo, quien: Perfil): AltaDeViaje {
        plan.problema()?.let { (campo, mensaje) -> return AltaDeViaje.PlanInvalido(campo, mensaje) }
        val viaje = ViajeNuevo(plan.nombre, plan.zonaHoraria, plan.monedas, plan.fechaInicio, plan.fechaFin)
        val pedido = "crear $viaje $quien"
        // la clave se toma antes de esperar el turno: dos toques del mismo pedido usan la misma
        val primera = claves.para(pedido)
        val c = synchronized(altas) {
            val alta = conClave(pedido, primera) { puertos.crear(viaje, quien, it) }
            val c = (alta as? Resultado.Ok)?.valor ?: return AltaDeViaje.Fallo(falla(alta))
            // ya vinculado: otro toque llegó primero, o la app murió antes de olvidar la clave
            if (!puertos.vinculado(c.viaje)) puertos.vincular(c)
            // recién con el vínculo guardado: si fallara, la misma clave vuelve a traer las credenciales
            claves.olvidar(pedido)
            c
        }
        // el viaje ya está creado y vinculado: si falla guardar el plan se entra igual (reintentar crearía otro viaje)
        return try {
            guardarPlan(c.viaje, plan)
        } catch (_: Exception) {
            AltaDeViaje.SinPlan(c.viaje, plan)
        }
    }

    /** Guarda el tope, el efectivo y los objetivos de un viaje ya vinculado (también para reintentar tras SinPlan). */
    fun guardarPlan(viaje: String, plan: PlanNuevo): AltaDeViaje {
        plan.problema()?.let { (campo, mensaje) -> return AltaDeViaje.PlanInvalido(campo, mensaje) }
        // el plan se guarda sobre el viaje bajado: sin él, las monedas todavía no existen en el celular
        val resto = PlanPendiente(
            topes = plan.topes.mapNotNull { (m, v) -> v?.let { m to it } }.toMap(),
            efectivoInicial = plan.efectivoInicial.mapNotNull { (m, v) -> v?.let { m to it } }.toMap(),
            objetivos = plan.objetivos?.takeIf { it.isNotBlank() },
        )
        // se anota antes de intentar: si la app se cierra en el medio, no se pierde
        if (!resto.vacio) pendientes.guardar(viaje, resto)
        if (!bajar(viaje)) return AltaDeViaje.SinPlan(viaje, plan)
        aplicarPendiente(viaje)
        // lo guardado se sube solo (el registro avisa a la sincronización)
        return AltaDeViaje.Lista(viaje)
    }

    /** Si quedó plan sin guardar de este viaje, o algo que no se pudo guardar. */
    fun planSinGuardar(viaje: String): PlanSinGuardar {
        val p = pendientes.leer(viaje) ?: return PlanSinGuardar.NO
        return if (p.rechazado) PlanSinGuardar.RECHAZADO else PlanSinGuardar.PENDIENTE
    }

    /** La persona ya vio que algo no se guardó. */
    fun descartarPlan(viaje: String) = pendientes.borrar(viaje)

    /**
     * Registra lo del plan que había quedado sin guardar, si el viaje ya bajó. Cada parte por separado: lo que alguien
     * cargó mientras tanto no se pisa, y un rechazo no arrastra al resto. Bloquea.
     */
    @Synchronized
    fun aplicarPendiente(viaje: String) {
        val plan = pendientes.leer(viaje) ?: return
        if (plan.vacio || !puertos.vinculado(viaje) || !puertos.bajado(viaje)) return
        var rechazado = plan.rechazado
        for (m in (plan.topes.keys + plan.efectivoInicial.keys)) {
            val campos = buildMap {
                plan.topes[m]?.let { put("tope_minor", JsonPrimitive(it)) }
                plan.efectivoInicial[m]?.let { put("efectivo_inicial_minor", JsonPrimitive(it)) }
            }.filterKeys { !puertos.tieneValor(viaje, "trip_currency", m, it) }
            if (campos.isNotEmpty() && !registrar(viaje, "currency.update", "trip_currency", m, campos)) rechazado = true
        }
        plan.objetivos?.takeIf { !puertos.tieneValor(viaje, "trip", viaje, "objetivos") }?.let {
            if (!registrar(viaje, "trip.update", "trip", viaje, mapOf("objetivos" to JsonPrimitive(it)))) rechazado = true
        }
        if (rechazado) pendientes.guardar(viaje, PlanPendiente(emptyMap(), emptyMap(), null, rechazado = true)) else pendientes.borrar(viaje)
    }

    /** Bloquea (red y base): llamar fuera del hilo principal. */
    fun unirse(codigo: String, quien: Perfil): AltaDeViaje {
        // como lo lee el servidor (sin espacios ni guiones): escrito de otra forma sigue siendo el mismo pedido
        val normalizado = codigo.replace(Regex("[\\s\\u2010-\\u2015\\u2212-]"), "").uppercase()
        val pedido = "unirse $normalizado $quien"
        val primera = claves.para(pedido)
        val c = synchronized(altas) {
            val alta = conClave(pedido, primera) { puertos.unirse(normalizado, quien, it) }
            val c = (alta as? Resultado.Ok)?.valor ?: return AltaDeViaje.Fallo(falla(alta))
            // el mismo alta repetida: ya está guardada. Otro dispositivo en un viaje que ya se tenía es un acceso nuevo
            if (puertos.vinculado(c.viaje) && puertos.dispositivo(c.viaje) == c.dispositivo) {
                claves.olvidar(pedido)
                return AltaDeViaje.YaEstaba(c.viaje)
            }
            // si había un plan sin guardar de una vinculación anterior, no se aplica sobre lo que haya ahora
            pendientes.borrar(c.viaje)
            puertos.vincular(c)
            claves.olvidar(pedido)
            c
        }
        // si no se puede bajar ahora (o falla), el viaje llega con la próxima sincronización: ya está unido
        return AltaDeViaje.Lista(c.viaje, alDia = runCatching { bajar(c.viaje) }.getOrDefault(false))
    }

    /** De a un alta por vez. */
    private val altas = Any()

    /**
     * Pide un alta con la clave de ese pedido. Sin respuesta se repite solo, con la misma clave (el servidor no la hace
     * dos veces); si igual no llega, la clave queda para cuando la persona vuelva a tocar.
     */
    private fun conClave(pedido: String, primera: String, pedir: (String) -> Resultado<Credenciales>): Resultado<Credenciales> {
        var clave = primera
        var renovada = false
        var intento = 0
        while (true) {
            val r = pedir(clave)
            val motivo = (r as? Resultado.Rechazado)?.motivo
            when {
                r == Resultado.Incierto && intento < ESPERAS_DEL_ALTA_MS.size -> esperar(ESPERAS_DEL_ALTA_MS[intento++])
                // una clave que el servidor ya no acepta (venció): se prueba una vez con otra
                motivo == Rechazo.CLAVE_REUTILIZADA && !renovada -> {
                    claves.olvidar(pedido)
                    clave = claves.para(pedido)
                    renovada = true
                }
                else -> {
                    // rechazado por lo pedido: no quedó nada hecho
                    if (motivo == Rechazo.CODIGO_INVALIDO || motivo == Rechazo.VIAJE_COMPLETO || motivo == Rechazo.DATOS_INVALIDOS) claves.olvidar(pedido)
                    // revocado el celular de esa alta: no se pide otra sola (sería otro viaje); el próximo toque ya es
                    // un pedido nuevo. Un 401 sin explicación (algo en el camino) no dice nada de la clave
                    val rechazo = r as? Resultado.Rechazado
                    if (rechazo?.motivo == Rechazo.REVOCADO && rechazo.mensaje != null) claves.olvidar(pedido)
                    return r
                }
            }
        }
    }

    private fun bajar(viaje: String): Boolean {
        repeat(INTENTOS_DE_BAJAR) { intento ->
            when (val fin = puertos.sincronizar(viaje)) {
                FinDelCiclo.AlDia -> return true
                // lo que pide el ciclo, sin pasar el tope; después del último intento no se espera
                is FinDelCiclo.Reintentar -> if (intento < INTENTOS_DE_BAJAR - 1) esperar(minOf(fin.enMs, ESPERA_MAXIMA_MS))
                // revocado, app vieja o un rechazo: reintentar no lo arregla
                else -> return false
            }
        }
        return false
    }

    /** False: el viaje no lo acepta (por ejemplo, ya terminó) y reintentar no lo arregla. */
    private fun registrar(viaje: String, tipo: String, entidad: String, id: String, campos: Map<String, JsonElement>): Boolean {
        val r = puertos.registrar(viaje) { sinc -> Operacion(Ids.nuevo(ahora()), tipo, entidad, id, sinc.nuevaMarca(), JsonObject(campos), 1) }
        return r !is ResultadoDelMotor.Rechazada
    }

    private fun falla(r: Resultado<Credenciales>): Resultado<Nothing> = when (r) {
        is Resultado.Ok -> error("no es una falla")
        is Resultado.Rechazado -> r
        Resultado.SinConexion -> Resultado.SinConexion
        Resultado.Incierto -> Resultado.Incierto
        Resultado.AppDesactualizada -> Resultado.AppDesactualizada
    }
}
