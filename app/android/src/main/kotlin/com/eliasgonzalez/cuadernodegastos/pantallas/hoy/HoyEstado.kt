// Lo que dibuja Hoy, ya con textos y colores decididos (la pantalla no calcula nada).
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Espera
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono

/** Lo gastado hoy en una moneda y, si hay promedio, cómo va contra lo previsto. */
data class TotalEnPantalla(
    val nombre: String,
    val codigo: String,
    val monto: String,
    val previsto: String?,
    val porcentaje: Long?,
    val nivel: Nivel?,
)

/** Una línea del plan antes de salir. */
data class RenglonDelPlan(val nombre: String, val monto: String)

data class PlanEnPantalla(val codigo: String, val renglones: List<RenglonDelPlan>, val comprometido: String, val porcentaje: Long?, val nivel: Nivel?)

data class AntesEnPantalla(val faltan: String, val empieza: String, val plan: List<PlanEnPantalla>, val preparacion: List<GastoEnPantalla>)

/** Un atajo en Hoy: el texto del botón y su ícono. */
data class AtajoEnPantalla(val id: String, val nombre: String, val monto: String, val emoji: String)

/** [grave]: ya se pasaron. */
data class AlertaEnPantalla(val titulo: String, val detalle: String, val grave: Boolean)

data class HoyEstado(
    val cargando: Boolean = true,
    val titulo: String = "",
    val fecha: String = "",
    val dia: String? = null,
    val totales: List<TotalEnPantalla> = emptyList(),
    val gastos: List<GastoEnPantalla> = emptyList(),
    val sincronizacion: String = "",
    val tono: Tono = Tono.BIEN,
    val enPapelera: Int = 0,
    /** El viaje está en el celular pero todavía no bajó. */
    val descargando: Boolean = false,
    val noSePudoLeer: Boolean = false,
    /** El tope, el efectivo y los objetivos todavía no se guardaron. */
    val planPendiente: Boolean = false,
    /** Algo del plan no se pudo guardar nunca. */
    val planRechazado: Boolean = false,
    val espera: Espera = Espera.BAJANDO,
    /** Antes de salir se muestra esto en lugar del total del día. */
    val antes: AntesEnPantalla? = null,
    val alertas: List<AlertaEnPantalla> = emptyList(),
    val atajos: List<AtajoEnPantalla> = emptyList(),
)
