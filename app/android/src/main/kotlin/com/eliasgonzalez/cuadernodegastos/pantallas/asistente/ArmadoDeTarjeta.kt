// La tarjeta de un cambio propuesto: los datos con los mismos nombres que la pantalla de cargar, y los mismos avisos.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.AplicarPropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Propuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.TipoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.AvisoDelTope
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Categoria
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Formatos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.METODOS_DE_PAGO
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** `antes` solo en una edición: se muestra «antes → después». */
data class FilaDeTarjeta(val rotulo: Int, val valor: String, val antes: String? = null)

data class TarjetaArmada(val titulo: Int, val filas: List<FilaDeTarjeta>, val avisos: List<Int> = emptyList())

object ArmadoDeTarjeta {
    private val ORDEN = listOf(
        "monto_minor" to R.string.gasto_monto,
        "categoria_id" to R.string.gasto_categoria,
        "metodo_pago" to R.string.gasto_pago,
        "lugar" to R.string.gasto_lugar,
        "dia_imputado" to R.string.gasto_dia,
        "concepto" to R.string.gasto_concepto,
        "alias_tarjeta" to R.string.gasto_alias,
        "nota" to R.string.gasto_nota,
    )

    private fun texto(o: JsonObject, campo: String): String? = (o[campo] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    fun armar(
        p: Propuesta,
        categorias: List<Categoria>,
        monedas: List<Moneda>,
        gastos: List<Gasto>,
        topes: Map<String, Long?>,
        ahoraMs: Long,
        /** El nombre del viaje del cambio si no es el que se está mirando. */
        otroViaje: String? = null,
        /** Quién cargó el gasto que se cambia. */
        quien: String? = null,
        hayUbicacion: Boolean = true,
    ): TarjetaArmada {
        fun valor(o: JsonObject, campo: String, moneda: String?): String? {
            val crudo = texto(o, campo) ?: return null
            return when (campo) {
                "monto_minor" -> {
                    val m = monedas.firstOrNull { it.codigo == moneda } ?: Moneda(moneda.orEmpty(), 0, moneda.orEmpty())
                    crudo.toLongOrNull()?.let { Dinero.formatear(it, m) } ?: crudo
                }
                "categoria_id" -> categorias.firstOrNull { it.id == crudo }?.nombre ?: crudo
                "metodo_pago" -> METODOS_DE_PAGO.firstOrNull { it.codigo == crudo }?.texto ?: crudo
                "dia_imputado" -> Formatos.fechaCorta(crudo)
                else -> crudo
            }
        }
        val monedaDeAntes = texto(p.antes, "moneda")
        val moneda = texto(p.datos, "moneda") ?: monedaDeAntes
        val viaje = listOfNotNull(otroViaje?.let { FilaDeTarjeta(R.string.asistente_viaje, it) })
        val autor = listOfNotNull(quien?.let { FilaDeTarjeta(R.string.asistente_quien, it) })
        return when (p.tipo) {
            TipoDePropuesta.CARGAR -> {
                val filas = viaje + ORDEN.mapNotNull { (campo, rotulo) -> valor(p.datos, campo, moneda)?.let { FilaDeTarjeta(rotulo, it) } } +
                    FilaDeTarjeta(R.string.asistente_ubicacion, if (p.sinUbicacion || !hayUbicacion) "no" else "si")
                TarjetaArmada(R.string.gasto_titulo, filas, avisosDe(p, gastos, topes, ahoraMs))
            }
            TipoDePropuesta.EDITAR -> {
                // primero de qué gasto se habla, después lo que cambia
                val cual = listOf("monto_minor", "lugar", "dia_imputado")
                    .filter { it !in p.datos }
                    .mapNotNull { campo -> valor(p.antes, campo, monedaDeAntes)?.let { FilaDeTarjeta(ORDEN.first { it.first == campo }.second, it) } }
                val cambios = ORDEN.filter { it.first in p.datos }.map { (campo, rotulo) ->
                    FilaDeTarjeta(rotulo, valor(p.datos, campo, moneda) ?: "—", valor(p.antes, campo, monedaDeAntes) ?: "—")
                }
                TarjetaArmada(R.string.gasto_titulo_editar, viaje + cual + autor + cambios, avisoDeTopeAlEditar(p, gastos, topes))
            }
            TipoDePropuesta.PAPELERA, TipoDePropuesta.RESTAURAR -> TarjetaArmada(
                if (p.tipo == TipoDePropuesta.PAPELERA) R.string.detalle_a_la_papelera else R.string.asistente_restaurar,
                viaje + ORDEN.mapNotNull { (campo, rotulo) -> valor(p.antes, campo, monedaDeAntes)?.let { FilaDeTarjeta(rotulo, it) } } + autor,
            )
        }
    }

    /** El mismo aviso de la pantalla: lo gastado sin contar el gasto que se está editando. */
    private fun avisoDeTopeAlEditar(p: Propuesta, gastos: List<Gasto>, topes: Map<String, Long?>): List<Int> {
        if (p.datos.keys.none { it == "monto_minor" || it == "moneda" }) return emptyList()
        val g = gastos.firstOrNull { it.id == p.gastoId } ?: return emptyList()
        val monto = texto(p.datos, "monto_minor")?.toLongOrNull() ?: g.montoMinor
        val moneda = texto(p.datos, "moneda") ?: g.moneda
        // ya guardado: no hay nada que avisar
        if (monto == g.montoMinor && moneda == g.moneda) return emptyList()
        val gastado = CargaDeGastos.gastadoPorMoneda(gastos.filter { it.id != g.id })[moneda] ?: 0
        return listOfNotNull(avisoDe(monto, gastado, topes[moneda]))
    }

    private fun avisoDe(monto: Long, gastado: Long, tope: Long?): Int? = when (CargaDeGastos.avisoDelTope(monto, gastado, tope)) {
        AvisoDelTope.PASA_CON_ESTE -> R.string.gasto_tope_con_este
        AvisoDelTope.YA_PASADO -> R.string.gasto_tope_ya_pasado
        AvisoDelTope.NINGUNO -> null
    }

    private fun avisosDe(p: Propuesta, gastos: List<Gasto>, topes: Map<String, Long?>, ahoraMs: Long): List<Int> {
        val b = AplicarPropuesta.borrador(p.datos, ahoraMs) ?: return emptyList()
        // ya guardado: no se compara consigo mismo
        if (gastos.any { it.id == p.gastoId }) return emptyList()
        val gastado = CargaDeGastos.gastadoPorMoneda(gastos)[b.moneda] ?: 0
        return listOfNotNull(
            R.string.asistente_parecido.takeIf { CargaDeGastos.posibleDuplicado(gastos, b.montoMinor, b.moneda, ahoraMs) != null },
            avisoDe(b.montoMinor, gastado, topes[b.moneda]),
        )
    }
}
