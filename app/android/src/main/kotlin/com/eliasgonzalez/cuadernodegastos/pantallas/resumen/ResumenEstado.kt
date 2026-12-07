// Lo que muestra la pantalla Resumen, ya con sus textos.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Espera

/** Un renglón del desglose: qué y cuánto. */
data class Parte(val nombre: String, val monto: String)

/** El total del viaje en una moneda, contra su tope si lo tiene. */
data class TopeEnPantalla(
    val codigo: String,
    /** "Reales". */
    val plural: String,
    val total: String,
    /** Sin gastos ni tope: alcanza con un renglón. */
    val vacia: Boolean,
    /** "de ₲ 10.000.000"; null sin tope. */
    val tope: String?,
    val porcentaje: Long?,
    val nivel: Nivel?,
    /** "Se pasaron por ₲ 5.000" o "Quedan ₲ 5.000"; null sin tope. */
    val resto: String?,
    /** Solo lo que tiene algo, y solo si no es todo "durante el viaje". */
    val partes: List<Parte>,
    /** "Incluye ₲ 2.000 de gastos fijos que faltan pagar". */
    val faltaPagar: String?,
    /** "Si siguen así, terminan en ₲ 9.000.000 (dentro del tope)". */
    val ritmo: String?,
)

/** Una fila con su barra: [parte] es cuánto ocupa del total (0 a 1). */
data class FilaConBarra(val emoji: String, val nombre: String, val monto: String, val parte: Float, val porciento: String)

data class FilaDeDia(
    /** "Hoy" o "Jue 18 feb". */
    val rotulo: String,
    val monto: String,
    /** Largo de la barra contra el día más caro (0 a 1). */
    val parte: Float,
    val nivel: Nivel,
    val porcentaje: Long,
    /** "Dentro de lo previsto", "85 % de lo previsto" o "⛔ Se pasaron por …"; null sin previsto. */
    val contra: String?,
)

data class DetalleEnPantalla(
    val codigo: String,
    /** "R$ Reales". */
    val nombre: String,
    /** "Reales". */
    val plural: String,
    val categorias: List<FilaConBarra>,
    val integrantes: List<FilaConBarra>,
    /** Todos, del más nuevo al más viejo. */
    val dias: List<FilaDeDia>,
    val diaMasCaro: String?,
    val promedio: String?,
    val previsto: String?,
    /** "Días dentro de lo previsto: 3 de 4". */
    val dentro: String?,
    /** Si no hay nada que mostrar en esta moneda, qué decir en vez de las tarjetas. */
    val vacio: String? = null,
    /** Si los días llegan hasta hoy (viaje en curso). */
    val incluyeHoy: Boolean = true,
)

/** Lo pagado de una forma: solo las monedas que tienen algo (código y monto). */
data class PagoEnPantalla(val nombre: String, val montos: List<Pair<String, String>>)

/** [falta] null: está todo pagado. */
data class FijoEnPantalla(val plural: String, val total: String, val pagado: String, val falta: String?)

data class ResumenEstado(
    val cargando: Boolean = true,
    val descargando: Boolean = false,
    val espera: Espera = Espera.BAJANDO,
    val noSePudoLeer: Boolean = false,
    val topes: List<TopeEnPantalla> = emptyList(),
    val detalles: List<DetalleEnPantalla> = emptyList(),
    val pagos: List<PagoEnPantalla> = emptyList(),
    val fijos: List<FijoEnPantalla> = emptyList(),
    /** La moneda que se muestra si nadie eligió. */
    val monedaInicial: String? = null,
    val lugares: List<LugarEnPantalla> = emptyList(),
    val efectivo: EfectivoEnPantalla = EfectivoEnPantalla(),
)

/** Una tarjeta por moneda: el saldo grande y de dónde sale. */
data class TarjetaDeEfectivo(
    val codigo: String,
    /** "Efectivo en guaraníes". */
    val titulo: String,
    val saldo: String,
    val negativo: Boolean,
    val detalle: String,
)

/** Un movimiento de la lista (cambio, retiro o ajuste a mano). */
data class FilaDeMovimiento(val id: String, val emoji: String, val titulo: String, val detalle: String, val cuando: String)

data class EfectivoEnPantalla(val tarjetas: List<TarjetaDeEfectivo> = emptyList(), val movimientos: List<FilaDeMovimiento> = emptyList())

data class LugarEnPantalla(
    val clave: String,
    val nombre: String,
    /** "2 gastos". */
    val cuantos: String,
    /** Uno por moneda. */
    val montos: List<String>,
    /** Qué se le pide al mapa: las coordenadas si hay, o el nombre. */
    val enElMapa: String,
    val gastos: List<GastoEnPantalla>,
)
