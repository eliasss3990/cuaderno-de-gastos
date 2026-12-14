// Los viajes del celular, cada uno con su estado, y cuál abrir al arrancar.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.base.PlanDelViaje

data class ViajeEnLista(
    val viaje: Viaje,
    val estado: EstadoViaje,
    val personas: Int,
    /** Gastos vivos (sin la papelera). */
    val gastos: Int,
    /** Lo gastado por moneda, en orden de código. */
    val totales: Map<String, Long>,
    val monedas: Map<String, Moneda>,
)

object ListaDeViajes {
    /** Un viaje con su estado a esta hora; null si todavía no bajó su alta. */
    fun de(lector: LectorDelViaje, ahoraMs: Long): ViajeEnLista? {
        val v = lector.viaje() ?: return null
        val vivos = lector.gastos().filter { !it.eliminado }
        return ViajeEnLista(
            viaje = v,
            estado = EstadoDelViaje.estado(PlanDelViaje(v.estadoManual, v.fechaInicio, v.fechaFin, v.zonaHoraria), ahoraMs),
            personas = lector.integrantes().count { !it.yaNoEsta },
            gastos = vivos.size,
            totales = vivos.groupBy { it.moneda }.toSortedMap().mapValues { (_, g) -> g.sumOf { it.montoMinor } },
            monedas = lector.monedas().associate { it.moneda.codigo to it.moneda },
        )
    }

    /** Los abiertos primero (en curso, después planificados por fecha) y los cerrados del más reciente al más viejo. */
    fun ordenar(viajes: List<ViajeEnLista>): List<ViajeEnLista> = viajes.sortedWith(
        compareBy<ViajeEnLista> { if (it.estado == EstadoViaje.CERRADO) 1 else 0 }
            .thenBy { if (it.estado == EstadoViaje.EN_CURSO) 0 else 1 }
            .thenComparator { a, b ->
                if (a.estado == EstadoViaje.PLANIFICADO) compareValues(a.viaje.fechaInicio ?: "9", b.viaje.fechaInicio ?: "9")
                else compareValues(b.viaje.fechaInicio ?: b.viaje.id, a.viaje.fechaInicio ?: a.viaje.id)
            }
            .thenBy { it.viaje.id },
    )

    /**
     * Con qué viaje abrir: el último que se eligió si todavía está; si no, el en curso más reciente, el planificado más
     * próximo o el último cerrado. Null sin viajes.
     */
    fun elegir(viajes: List<ViajeEnLista>, ultimoElegido: String?): String? =
        viajes.firstOrNull { it.viaje.id == ultimoElegido }?.viaje?.id ?: ordenar(viajes).firstOrNull()?.viaje?.id
}
