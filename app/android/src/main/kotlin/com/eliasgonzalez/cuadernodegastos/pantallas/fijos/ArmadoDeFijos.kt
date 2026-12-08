// Arma los textos de la lista de gastos fijos.
package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Categoria
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoFijo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MonedaDelPlan
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy

object ArmadoDeFijos {
    fun armar(fijos: List<GastoFijo>, monedas: List<MonedaDelPlan>, categorias: List<Categoria> = emptyList()): FijosEstado {
        val porId = categorias.associateBy { it.id }
        val porCodigo = monedas.associate { it.moneda.codigo to it.moneda }
        fun f(v: Long, codigo: String) = porCodigo[codigo]?.takeIf { v <= Dinero.MAX_MONTO_MINOR }?.let { Dinero.formatear(v, it) } ?: "$codigo $v"
        return FijosEstado(
            cargando = false,
            totales = fijos.groupBy { it.moneda }.toSortedMap().map { (codigo, g) ->
                val total = g.sumOf { it.totalMinor }
                val pagado = g.filter { it.pagadoEn != null }.sumOf { it.totalMinor }
                TotalDeFijos(ArmadoDeHoy.plural(codigo), f(total, codigo), f(pagado, codigo), (total - pagado).takeIf { it > 0 }?.let { f(it, codigo) })
            },
            fijos = fijos.map { x ->
                val c = x.categoriaId?.let(porId::get)
                FijoEnLista(
                    c?.emoji ?: "📌", c?.color ?: "#EEE8D8", x.id, x.nombre, f(x.totalMinor, x.moneda), x.pagadoEn != null,
                    "${f(x.montoUnitarioMinor, x.moneda)} × ${x.cantidad}" + x.unidad?.let { " $it" }.orEmpty(),
                    listOfNotNull(ArmadoDeHoy.metodoDePago(x.metodoPago), x.aliasTarjeta, x.lugar).joinToString(" · ").ifEmpty { null },
                    pendiente = x.sinConfirmar, rechazado = x.enCuarentena,
                )
            },
        )
    }
}
