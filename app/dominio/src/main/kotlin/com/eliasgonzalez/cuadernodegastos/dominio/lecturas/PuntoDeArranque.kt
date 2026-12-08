// Dónde abrir el mapa para elegir la ubicación de un gasto: donde ya está; si no, donde fue otro gasto del mismo lugar;
// si no, el gasto con ubicación más reciente del viaje.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

object PuntoDeArranque {
    /** Null si en el viaje no hay ninguna ubicación todavía. */
    fun para(lector: LectorDelViaje, gastoId: String): Coordenadas? {
        val gastos = lector.gastos().filter { !it.eliminado || it.id == gastoId }
        val gasto = gastos.firstOrNull { it.id == gastoId }
        val lugar = gasto?.lugar?.let(Lugares::normalizar)?.takeIf { it.isNotEmpty() }
        return gasto?.coordenadas
            ?: lugar?.let { l -> gastos.firstNotNullOfOrNull { g -> g.coordenadas?.takeIf { Lugares.normalizar(g.lugar.orEmpty()) == l } } }
            ?: gastos.firstNotNullOfOrNull { it.coordenadas }
    }

    /** Para un gasto fijo: donde ya está; si no, donde fue un gasto del mismo lugar; si no, la ubicación más reciente del viaje (de un gasto o de otro fijo). */
    fun paraFijo(lector: LectorDelViaje, fijoId: String): Coordenadas? {
        val fijos = lector.gastosFijos()
        val fijo = fijos.firstOrNull { it.id == fijoId }
        val gastos = lector.gastos().filter { !it.eliminado }
        val lugar = fijo?.lugar?.let(Lugares::normalizar)?.takeIf { it.isNotEmpty() }
        return fijo?.coordenadas
            ?: lugar?.let { l -> gastos.firstNotNullOfOrNull { g -> g.coordenadas?.takeIf { Lugares.normalizar(g.lugar.orEmpty()) == l } } }
            ?: gastos.firstNotNullOfOrNull { it.coordenadas }
            ?: fijos.firstNotNullOfOrNull { it.coordenadas }
    }
}
