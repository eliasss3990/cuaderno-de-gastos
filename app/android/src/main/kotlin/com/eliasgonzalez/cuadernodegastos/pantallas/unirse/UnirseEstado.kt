// Lo que muestra la pantalla de unirse: lo cargado, si está esperando la respuesta y qué decir.
package com.eliasgonzalez.cuadernodegastos.pantallas.unirse

import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion

data class UnirseEstado(
    val codigo: String = "",
    val apodo: String = "",
    val emoji: Int = 0,
    val enviando: Boolean = false,
    /** Los errores de cada campo ("codigo", "apodo"): recurso del mensaje. */
    val errores: Map<String, Int> = emptyMap(),
    /** Un aviso general (sin conexión, viaje completo…), o null. */
    val mensaje: Int? = null,
    /** El viaje al que entrar cuando quedó listo (la pantalla navega). */
    val entrarA: String? = null,
    /** Se abrió desde un enlace de invitación: se avisa que se una solo si lo mandó alguien conocido. */
    val llegoPorEnlace: Boolean = false,
    /** El enlace no traía un código que sirva. */
    val enlaceMalo: Boolean = false,
) {
    /** Unirse: en curso mientras se envía, hecha al entrar al viaje (hasta que la pantalla se va). */
    val accion: EstadoDeAccion get() = when {
        entrarA != null -> EstadoDeAccion.HECHA
        enviando -> EstadoDeAccion.EN_CURSO
        else -> EstadoDeAccion.LISTA
    }

    /** Si ya cargó algo que se perdería al salir. */
    val cargoAlgo: Boolean get() = codigo.isNotBlank() || apodo.isNotBlank()
}
