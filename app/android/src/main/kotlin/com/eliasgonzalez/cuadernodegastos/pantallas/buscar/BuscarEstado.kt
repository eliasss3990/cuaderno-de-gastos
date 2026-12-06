// Lo que muestra la pantalla de búsqueda: los filtros que se ofrecen, lo elegido y lo encontrado.
package com.eliasgonzalez.cuadernodegastos.pantallas.buscar

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.CriteriosDeBusqueda
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla

data class OpcionDeBusqueda(val id: String, val texto: String, val emoji: String? = null)

data class BuscarEstado(
    val cargando: Boolean = true,
    val noSePudoLeer: Boolean = false,
    val criterios: CriteriosDeBusqueda = CriteriosDeBusqueda(),
    val categorias: List<OpcionDeBusqueda> = emptyList(),
    val integrantes: List<OpcionDeBusqueda> = emptyList(),
    val monedas: List<OpcionDeBusqueda> = emptyList(),
    val pagos: List<OpcionDeBusqueda> = emptyList(),
    /** El día elegido, ya leído ("JUEVES 18 FEB"), o null. */
    val diaLeido: String? = null,
    val encontrados: List<GastoEnPantalla> = emptyList(),
    /** Lo encontrado por moneda ("R$ 340,00 · ₲ 5.000"), o null sin resultados. */
    val total: String? = null,
)
