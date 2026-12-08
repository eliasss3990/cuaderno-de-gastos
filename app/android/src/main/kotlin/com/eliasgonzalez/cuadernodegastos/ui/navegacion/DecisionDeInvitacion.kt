// Qué hacer cuando llega un enlace de invitación, según la pantalla en la que está la persona. Sin Compose: se prueba sola.
package com.eliasgonzalez.cuadernodegastos.ui.navegacion

internal sealed interface DecisionDeInvitacion {
    /** Todavía no se sabe en qué pantalla está (la navegación recién arranca). */
    data object Esperar : DecisionDeInvitacion

    /** Hay algo sin guardar: se avisa y se espera a que salga de esa pantalla. */
    data object EsperarConAviso : DecisionDeInvitacion

    /** Unirse ya está abierta con ese mismo código: no se toca (un toque doble no borra lo que se escribió). */
    data object YaEstaAbierta : DecisionDeInvitacion

    /** Abrir unirse con el código; [reemplazandoUnirse]: ya había una abierta con otro código y se cambia. */
    data class Abrir(val reemplazandoUnirse: Boolean) : DecisionDeInvitacion
}

/** Pantallas con algo sin guardar (o que no se pueden saltear): un enlace de invitación espera a que se salga de ellas. */
private val RUTAS_QUE_ESPERAN_A_LA_INVITACION = setOf(
    Rutas.CARGAR_GASTO, Rutas.EDITAR, Rutas.NUEVO_VIAJE, Rutas.PLAN, Rutas.FIJO, Rutas.UBICACION, Rutas.UBICACION_FIJO, Rutas.ACTUALIZAR,
)

/**
 * [ruta]: la pantalla actual (null mientras arranca). [invitacion]: el código del enlace ("" si no servía). [codigoDeUnirse]: el código con el
 * que se abrió la pantalla de unirse actual, si es esa la pantalla actual.
 */
internal fun decidirInvitacion(ruta: String?, invitacion: String, codigoDeUnirse: String?): DecisionDeInvitacion = when {
    ruta == null -> DecisionDeInvitacion.Esperar
    ruta in RUTAS_QUE_ESPERAN_A_LA_INVITACION -> DecisionDeInvitacion.EsperarConAviso
    ruta == Rutas.UNIRSE && codigoDeUnirse.orEmpty() == invitacion -> DecisionDeInvitacion.YaEstaAbierta
    else -> DecisionDeInvitacion.Abrir(reemplazandoUnirse = ruta == Rutas.UNIRSE)
}
