// Arma lo que se ve de cada viaje en el selector y en la lista de viajes.
package com.eliasgonzalez.cuadernodegastos.pantallas.viajes

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ViajeEnLista
import java.time.LocalDate

data class ViajeEnPantalla(
    val id: String,
    val nombre: String,
    val estado: EstadoViaje,
    /** "15 al 28 feb · 4 personas". */
    val detalle: String,
    /** Lo gastado ("₲ 2.140.000 · R$ 50,00"), o null si no hay gastos. */
    val total: String?,
    val gastos: Int,
    val actual: Boolean,
)

object ArmadoDeViajes {
    private val meses = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    /** "15 al 28 feb", "28 feb al 3 mar" o "Sin fechas". */
    fun periodo(inicio: String?, fin: String?): String {
        val a = inicio?.let(LocalDate::parse)
        val b = fin?.let(LocalDate::parse)
        return when {
            a == null && b == null -> "Sin fechas"
            a == null -> "Hasta el ${b!!.dayOfMonth} ${meses[b.monthValue - 1]}"
            b == null -> "Desde el ${a.dayOfMonth} ${meses[a.monthValue - 1]}"
            a.year == b.year && a.monthValue == b.monthValue -> "${a.dayOfMonth} al ${b.dayOfMonth} ${meses[b.monthValue - 1]}"
            else -> "${a.dayOfMonth} ${meses[a.monthValue - 1]} al ${b.dayOfMonth} ${meses[b.monthValue - 1]}"
        }
    }

    fun armar(v: ViajeEnLista, actual: Boolean): ViajeEnPantalla = ViajeEnPantalla(
        id = v.viaje.id,
        nombre = v.viaje.nombre,
        estado = v.estado,
        detalle = periodo(v.viaje.fechaInicio, v.viaje.fechaFin) + " · " + (if (v.personas == 1) "1 persona" else "${v.personas} personas"),
        total = v.totales.takeIf { it.isNotEmpty() }?.map { (codigo, minor) -> v.monedas[codigo]?.let { m -> Dinero.formatear(minor, m) } ?: "$codigo $minor" }?.joinToString(" · "),
        gastos = v.gastos,
        actual = actual,
    )
}
