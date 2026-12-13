// Arma la pestaña Viaje con lo del celular (viaje e integrantes) y lo que dice el servidor de cada celular.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.PlanDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Presupuesto
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.red.CelularDelViaje
import com.eliasgonzalez.cuadernodegastos.red.Familia
import com.eliasgonzalez.cuadernodegastos.pantallas.revocado.haceCuanto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
import java.time.LocalDate

object ArmadoDeViaje {
    private val meses = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    /** Más de un día sin aparecer ya llama la atención. */
    const val SIN_VER_MS = 24 * 60 * 60 * 1000L

    private fun fecha(f: String) = LocalDate.parse(f).let { "${it.dayOfMonth} ${meses[it.monthValue - 1]}" }

    fun situacion(v: Viaje, ahoraMs: Long): String =
        when (EstadoDelViaje.estado(PlanDelViaje(v.estadoManual, v.fechaInicio, v.fechaFin, v.zonaHoraria), ahoraMs)) {
            EstadoViaje.PLANIFICADO -> "Por empezar"
            EstadoViaje.EN_CURSO -> "En curso"
            EstadoViaje.CERRADO -> "Cerrado"
        }

    fun fechas(v: Viaje, ahoraMs: Long): String {
        val inicio = v.fechaInicio ?: return "Sin fecha de salida"
        val rango = v.fechaFin?.let { "${fecha(inicio)} al ${fecha(it)}" } ?: "Desde el ${fecha(inicio)}"
        val dias = Presupuesto.diasDelViaje(v) ?: return rango
        val hoy = EstadoDelViaje.diaEn(ahoraMs, v.zonaHoraria)
        val numero = EstadoDelViaje.diasContandoAmbos(inicio, hoy)
        return if (numero in 1..dias) "$rango · día $numero de $dias" else "$rango · $dias ${if (dias == 1L) "día" else "días"}"
    }

    /** [misPendientes]: lo que este celular sabe que no envió (más fresco que lo que recuerda el servidor). */
    fun celular(c: CelularDelViaje, f: Familia, soyYo: Boolean, misPendientes: Int = 0): CelularEnPantalla {
        val visto = c.ultimoVistoEn
        val pendientes = if (soyYo) misPendientes.toLong() else c.pendientes
        // no se dice si le falta bajar: cada celular informa lo que tenía antes de recibir la respuesta
        val (estado, tono) = when {
            pendientes > 0 -> "$pendientes sin enviar" to Tono.PENDIENTE
            soyYo -> "Al día" to Tono.BIEN
            visto == null -> "Todavía no se conectó" to Tono.PENDIENTE
            f.ahora - visto > SIN_VER_MS -> "Hace más de un día que no se conecta" to Tono.MAL
            // de los demás solo se sabe lo que informaron la última vez
            else -> "Al día la última vez" to Tono.BIEN
        }
        val cuando = when {
            soyYo -> "este celular"
            visto == null -> ""
            else -> haceCuanto(visto, f.ahora)
        }
        return CelularEnPantalla(c.dispositivo, c.nombre, cuando, estado, tono, pendientes.toInt())
    }

    private fun propio(pendientes: Int) = CelularEnPantalla(
        "", "Este celular", "",
        if (pendientes > 0) "$pendientes sin enviar" else "Sin cambios por enviar", if (pendientes > 0) Tono.PENDIENTE else Tono.BIEN, pendientes,
    )

    /** Los que ya no tienen celular van al final; los que además no cargaron nada no se muestran. */
    fun integrantes(todos: List<Integrante>, familia: Familia?, yo: String?, misPendientes: Int = 0, autores: Set<String> = emptySet()): List<IntegranteEnPantalla> =
        todos.sortedWith(compareByDescending<Integrante> { it.esOrganizador }.thenBy { it.apodo.lowercase() }).map { i ->
            val suyo = familia?.celulares?.firstOrNull { it.integrante == i.id && !it.revocado }
            val soyYo = i.id == yo
            val celular = suyo?.let { celular(it, familia, soyYo, misPendientes) }
                // sin el servidor, de este celular igual se sabe
                ?: if (soyYo) propio(misPendientes) else null
            IntegranteEnPantalla(i.id, i.apodo, i.emoji, i.color, i.esOrganizador, soyYo, celular, // hace falta ver que lo sacaron: uno recién sumado todavía no está en la familia que se pidió antes
                sinCelular = suyo == null && !soyYo && familia?.celulares?.any { it.integrante == i.id && it.revocado } == true, conGastos = i.id in autores)
        }.filterNot { it.sinCelular && !it.conGastos && !it.organizador }.sortedBy { it.sinCelular }
}
