// El chat del asistente como estado puro: lo que hay escrito, la respuesta que está llegando y lo que falló. No habla con la
// red ni toca Android: la pantalla muestra este estado y cada cosa que pasa devuelve uno nuevo.
package com.eliasgonzalez.cuadernodegastos.dominio.asistente

enum class Rol { PERSONA, ASISTENTE }

/** Un mensaje guardado en el servidor. `orden` crece con el tiempo y sirve para pedir los anteriores. */
data class MensajeGuardado(val orden: Long, val idCliente: String, val rol: Rol, val texto: String, val enCurso: Boolean, val fallido: Boolean)

/** Por qué no se pudo; la pantalla lo dice con sus palabras. */
enum class FallaDelChat(val reintentable: Boolean) {
    SIN_RED(true),
    NO_DISPONIBLE(true),
    SATURADO(true),
    OCUPADO(true),
    CORTADA(true),
    INESPERADA(true),
    MUY_LARGO(false),
    NO_REINTENTABLE(false),
    /** El celular ya es de otra persona: lo tiene que liberar quien administra el servidor. */
    OTRA_PERSONA(false),
    DESHABILITADO(false),
    REVOCADO(false),
    APP_DESACTUALIZADA(false),
    ;

    companion object {
        /** De un código del servidor; lo que no se conoce es algo inesperado. */
        fun deCodigo(codigo: String?): FallaDelChat = when (codigo) {
            "asistente_no_disponible" -> NO_DISPONIBLE
            "asistente_saturado" -> SATURADO
            "asistente_ocupado" -> OCUPADO
            "contexto_excedido" -> MUY_LARGO
            "no_reintentable" -> NO_REINTENTABLE
            "persona_distinta" -> OTRA_PERSONA
            "asistente_deshabilitado" -> DESHABILITADO
            // decidir sobre lo que ya no espera: repetirlo no cambia nada
            "propuesta_no_existe", "propuesta_ya_decidida" -> NO_REINTENTABLE
            else -> INESPERADA
        }
    }
}

/** Lo que llega mientras se contesta. */
sealed interface EventoDelChat {
    data class Texto(val parte: String) : EventoDelChat

    data class Herramienta(val nombre: String) : EventoDelChat

    data class Fin(val orden: Long) : EventoDelChat

    /** Un cambio propuesto, para confirmar. */
    data class Propone(val propuesta: Propuesta) : EventoDelChat

    data class Error(val falla: FallaDelChat) : EventoDelChat
}

/** Qué se le muestra a la persona mientras el asistente consulta algo. */
enum class Actividad {
    REVISANDO_EL_VIAJE,
    BUSCANDO_GASTOS,
    SUMANDO,
    MIRANDO_EL_PRESUPUESTO,
    CALCULANDO_EL_EFECTIVO,
    MIRANDO_EL_MAPA,
    PREPARANDO_EL_CAMBIO,
    ;

    companion object {
        fun de(herramienta: String): Actividad = POR_HERRAMIENTA[herramienta] ?: REVISANDO_EL_VIAJE

        internal val POR_HERRAMIENTA: Map<String, Actividad> = buildMap {
            fun poner(actividad: Actividad, vararg nombres: String) = nombres.forEach { put(it, actividad) }
            poner(REVISANDO_EL_VIAJE, "listar_viajes", "plan_del_viaje", "integrantes", "categorias", "gastos_sin_completar", "posibles_duplicados")
            poner(BUSCANDO_GASTOS, "buscar_gastos", "leer_gastos", "detalle_gasto", "historial_gasto", "gastos_en_papelera")
            poner(SUMANDO, "total_gastado", "gastos_agrupados", "gasto_por_dia")
            poner(MIRANDO_EL_PRESUPUESTO, "uso_del_tope", "promedio_diario_sugerido", "ritmo_de_gasto", "hoy_contra_lo_previsto", "gastos_fijos")
            poner(CALCULANDO_EL_EFECTIVO, "saldo_de_efectivo", "movimientos_de_efectivo", "cotizaciones_de_cambios", "dias_de_efectivo_restantes")
            poner(MIRANDO_EL_MAPA, "recorrido_del_dia", "gastos_alrededor_de")
            poner(PREPARANDO_EL_CAMBIO, "proponer_gasto", "proponer_cambio_de_gasto", "proponer_borrar_gasto", "proponer_restaurar_gasto")
        }
    }
}

/** Una burbuja. `orden` es null mientras el servidor no la confirmó. */
data class Burbuja(val rol: Rol, val idCliente: String, val texto: String, val orden: Long? = null)

/** La pregunta que se está contestando o que quedó sin contestar. */
data class Pendiente(val idCliente: String, val texto: String)

data class Conversacion(
    val burbujas: List<Burbuja> = emptyList(),
    val pendiente: Pendiente? = null,
    val respondiendo: Boolean = false,
    val actividad: Actividad? = null,
    val falla: FallaDelChat? = null,
    /** El orden más viejo que se tiene, para pedir los anteriores; null si no hay más. */
    val anterioresDesde: Long? = null,
    /** Los cambios propuestos, cada uno bajo la respuesta de su mensaje. */
    val propuestas: List<Propuesta> = emptyList(),
) {
    val puedeEnviar: Boolean get() = !respondiendo

    /** La pregunta sin respuesta se puede volver a mandar con el mismo id: el servidor no la duplica. */
    val puedeReintentar: Boolean get() = !respondiendo && pendiente != null && falla?.reintentable == true

    /**
     * La primera página (o la que reemplaza lo que había): el servidor la da de lo más nuevo a lo más viejo. `respondiendo`
     * es que todavía está contestando, por ejemplo porque la app se cerró a mitad.
     */
    fun conHistorial(mensajes: List<MensajeGuardado>, respondiendo: Boolean, hayMas: Boolean, conPropuestas: List<Propuesta> = emptyList()): Conversacion {
        val ultimo = mensajes.maxByOrNull { it.orden }
        val pendienteDelServidor = ultimo?.takeIf { respondiendo || it.fallido }?.let { u ->
            mensajes.lastOrNull { it.idCliente == u.idCliente && it.rol == Rol.PERSONA }?.let { Pendiente(it.idCliente, it.texto) }
        }
        // lo más viejo ya traído no se pierde al volver a pedir la última página
        val desde = mensajes.minOfOrNull { it.orden }
        val viejas = if (desde == null) emptyList() else burbujas.filter { it.orden != null && it.orden < desde }
        return Conversacion(
            burbujas = viejas + aBurbujas(mensajes),
            propuestas = sumar(propuestas, conPropuestas),
            pendiente = pendienteDelServidor,
            respondiendo = respondiendo,
            falla = if (!respondiendo && pendienteDelServidor != null) FallaDelChat.CORTADA else null,
            anterioresDesde = when {
                viejas.isNotEmpty() -> anterioresDesde
                hayMas -> desde
                else -> null
            },
        )
    }

    /** Una página más vieja, que va arriba. */
    fun conAnteriores(mensajes: List<MensajeGuardado>, hayMas: Boolean, conPropuestas: List<Propuesta> = emptyList()): Conversacion {
        val nuevas = aBurbujas(mensajes.filter { m -> anterioresDesde == null || m.orden < anterioresDesde })
        return copy(propuestas = sumar(conPropuestas, propuestas), burbujas = nuevas + burbujas, anterioresDesde = if (hayMas) mensajes.minOfOrNull { it.orden } else null)
    }

    /** La persona manda algo; mientras se contesta no se puede mandar otra cosa. */
    fun enviar(texto: String, idCliente: String): Conversacion {
        val limpio = texto.trim()
        if (!puedeEnviar || limpio.isEmpty() || limpio.length > MAX_TEXTO) return this
        // un mensaje nuevo descarta lo que esperaba confirmación
        return copy(burbujas = burbujas + Burbuja(Rol.PERSONA, idCliente, limpio), pendiente = Pendiente(idCliente, limpio), respondiendo = true, actividad = null, falla = null, propuestas = descartadas())
    }

    private fun descartadas(salvo: String? = null): List<Propuesta> =
        propuestas.map { if (it.estado == EstadoDePropuesta.PENDIENTE && it.id != salvo) it.copy(estado = EstadoDePropuesta.DESCARTADA) else it }

    /** Se vuelve a mandar lo que quedó sin respuesta: lo que llegó a medias se descarta porque viene de nuevo entero. */
    fun reintentar(): Conversacion {
        val p = pendiente ?: return this
        if (!puedeReintentar) return this
        return copy(burbujas = burbujas.filterNot { it.idCliente == p.idCliente && it.rol == Rol.ASISTENTE }, respondiendo = true, actividad = null, falla = null)
    }

    fun alRecibir(evento: EventoDelChat): Conversacion {
        val p = pendiente
        if (!respondiendo || p == null) return this
        return when (evento) {
            is EventoDelChat.Texto -> {
                val ultima = burbujas.lastOrNull()
                val sigue = ultima != null && ultima.rol == Rol.ASISTENTE && ultima.idCliente == p.idCliente
                val con = if (sigue) burbujas.dropLast(1) + ultima!!.copy(texto = ultima.texto + evento.parte) else burbujas + Burbuja(Rol.ASISTENTE, p.idCliente, evento.parte)
                copy(burbujas = con, actividad = null)
            }
            is EventoDelChat.Herramienta -> copy(actividad = Actividad.de(evento.nombre))
            // de a una: la nueva reemplaza a la que esperaba, como en el servidor
            is EventoDelChat.Propone -> copy(propuestas = sumar(descartadas(salvo = evento.propuesta.id), listOf(evento.propuesta)))
            is EventoDelChat.Fin -> copy(respondiendo = false, pendiente = null, actividad = null, falla = null)
            is EventoDelChat.Error -> alFallar(evento.falla)
        }
    }

    /** No se pudo mandar o la respuesta se cortó; lo que llegó queda a la vista. */
    fun alFallar(falla: FallaDelChat): Conversacion = copy(respondiendo = false, actividad = null, falla = falla)

    /** Se está probando de nuevo: lo que falló antes ya no se muestra. */
    fun sinFalla(): Conversacion = copy(falla = null)

    fun conDecision(id: String, estado: EstadoDePropuesta): Conversacion = copy(propuestas = propuestas.map { if (it.id == id) it.copy(estado = estado) else it })

    /** «Empezar de nuevo». */
    fun vaciada(): Conversacion = Conversacion()

    companion object {
        const val MAX_TEXTO = 2000

        /** Las de `nuevas` reemplazan a las del mismo id. */
        private fun sumar(habia: List<Propuesta>, nuevas: List<Propuesta>): List<Propuesta> =
            (habia.associateBy { it.id } + nuevas.associateBy { it.id }).values.toList()

        /** En orden de tiempo, sin vacíos y juntando los trozos de una misma respuesta (antes y después de una consulta). */
        private fun aBurbujas(mensajes: List<MensajeGuardado>): List<Burbuja> {
            val salida = mutableListOf<Burbuja>()
            for (m in mensajes.sortedBy { it.orden }) {
                if (m.texto.isBlank()) continue
                val anterior = salida.lastOrNull()
                if (anterior != null && anterior.rol == Rol.ASISTENTE && m.rol == Rol.ASISTENTE && anterior.idCliente == m.idCliente) {
                    salida[salida.lastIndex] = anterior.copy(texto = anterior.texto + "\n\n" + m.texto, orden = m.orden)
                } else {
                    salida += Burbuja(m.rol, m.idCliente, m.texto, m.orden)
                }
            }
            return salida
        }
    }
}
