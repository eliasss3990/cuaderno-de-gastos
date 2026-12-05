// Lo que muestran la lista de gastos fijos y el formulario de uno.
package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

data class TotalDeFijos(val plural: String, val total: String, val pagado: String, val pendiente: String?)

data class FijoEnLista(val id: String, val nombre: String, val total: String, val pagado: Boolean, /** "R$ 280,00 × 10 noches". */ val cuenta: String, /** "Crédito · Foz". */ val detalle: String?)

data class FijosEstado(val cargando: Boolean = true, val noSePudoLeer: Boolean = false, val totales: List<TotalDeFijos> = emptyList(), val fijos: List<FijoEnLista> = emptyList())

data class MonedaDeFijo(val codigo: String, val texto: String)

data class FijoEstado(
    /** Todavía no se leyó el viaje (o no se pudo): sin formulario. */
    val leyendo: Boolean = true,
    val editando: Boolean = false,
    val nombre: String = "",
    val monedas: List<MonedaDeFijo> = emptyList(),
    val moneda: String = "",
    val monto: String = "",
    val decimales: Int = 0,
    /** Vacía vale 1. */
    val cantidad: String = "",
    val unidad: String = "",
    val pagado: Boolean = false,
    val metodo: String? = null,
    val alias: String = "",
    val lugar: String = "",
    val nota: String = "",
    val total: String? = null,
    /** Los días del viaje, si tiene las dos fechas: se sugieren como cantidad. */
    val diasDelViaje: Long? = null,
    val hayCambios: Boolean = false,
    val enviando: Boolean = false,
    val borrando: Boolean = false,
    /** Se quitaron los centavos al pasar a una moneda sin decimales. */
    val sinCentavos: Boolean = false,
    val simbolo: String = "",
    /** Ya se guardó o borró: la pantalla se va. */
    val listo: Boolean = false,
    val mensaje: Int? = null,
    val errores: Map<String, Int> = emptyMap(),
)
