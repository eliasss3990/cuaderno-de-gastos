// Cuándo se puede usar el punto del centro, para no guardar uno que nadie eligió.
package com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Coordenadas

/** Dónde está mirando el mapa. */
data class Vista(val lat: Double, val lon: Double, val zoom: Double)

object Eleccion {
    /** Más lejos que esto no se distingue una cuadra. */
    const val ZOOM_MINIMO = 15.0

    // sobre un punto prestado, menos de unos diez metros es el temblor de un pellizco, no una elección
    private const val PRESTADO = 0.0001

    // sobre el punto propio del gasto, una corrección fina (el local de al lado) sí cuenta: alrededor de un metro
    private const val PROPIO = 0.00001

    /** Sin ninguna ubicación en el viaje: la región, para acercarse a mano. */
    val SIN_PUNTO = Coordenadas(-25.5, -54.6)

    /** [de] es el punto en que se abrió el mapa (null: el de la región). */
    fun movido(v: Vista, de: Coordenadas?, delGasto: Boolean): Boolean {
        val desde = de ?: SIN_PUNTO
        val minimo = if (delGasto) PROPIO else PRESTADO
        return kotlin.math.abs(v.lat - desde.lat) > minimo || kotlin.math.abs(v.lon - desde.lon) > minimo
    }

    /** Falta acercarse, falta mover (un gasto sin ubicación abre en un punto prestado), o ya se puede. */
    fun falta(v: Vista?, inicio: Coordenadas?, delGasto: Boolean): Falta? = when {
        v == null || v.zoom < ZOOM_MINIMO -> Falta.ACERCAR
        !delGasto && !movido(v, inicio, false) -> Falta.MOVER
        else -> null
    }
}

enum class Falta { ACERCAR, MOVER }
