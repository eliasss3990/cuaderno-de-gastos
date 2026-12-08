// El historial de un gasto: quién cambió qué y cuándo, reconstruido de las operaciones que se guardaron (las propias y las bajadas).
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoOp
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

sealed interface CambioDeHistorial {
    data object Creado : CambioDeHistorial

    /** Un campo del gasto: [antes] es null si no tenía nada (o no se sabe); [despues] es null si se borró. */
    data class Campo(val campo: String, val antes: JsonElement?, val despues: JsonElement?, val moneda: String? = null) : CambioDeHistorial

    /** [PonerUbicacion] la tomó o la cambió (con la precisión si se conoce); [QuitarUbicacion] la sacó. */
    data class PonerUbicacion(val habiaOtra: Boolean, val precisionM: Double?) : CambioDeHistorial

    data object QuitarUbicacion : CambioDeHistorial

    data object Papelera : CambioDeHistorial

    data object Restaurado : CambioDeHistorial

    data object ComprobanteAgregado : CambioDeHistorial

    data object ComprobanteQuitado : CambioDeHistorial

    /** Alguien cambió algo pero el detalle ya no está (la operación se redactó). */
    data object SinDetalle : CambioDeHistorial
}

/** [sinEnviar]: el servidor rechazó este cambio (cuarentena); acá sigue aplicado, así que cuenta, pero se avisa. */
data class EntradaDeHistorial(val autor: Integrante?, val ms: Long, val cambio: CambioDeHistorial, val sinEnviar: Boolean = false)

data class HistorialDelGasto(
    val gasto: GastoDeHoy,
    val moneda: Moneda,
    /** Todas las del viaje (también las deshabilitadas): un monto se dice con la moneda que tenía en ese momento. */
    val monedas: Map<String, Moneda>,
    /** La zona horaria del viaje: las horas del historial se dicen en ella. */
    val zonaHoraria: String,
    /** Nombre con emoji de cada categoría (para decir «Comida» y no su id). */
    val categorias: Map<String, String>,
    /** Del más reciente al más viejo. */
    val entradas: List<EntradaDeHistorial>,
)

object Historial {
    private val CAMPOS = setOf("monto_minor", "moneda", "categoria_id", "cuando_ocurrio", "dia_imputado", "concepto", "lugar", "metodo_pago", "alias_tarjeta", "nota")

    /** Lo mismo aunque venga como null, JsonNull o un número escrito distinto (1 y 1.0). */
    private fun iguales(a: JsonElement?, b: JsonElement?): Boolean {
        val x = a.takeIf { it !is JsonNull }
        val y = b.takeIf { it !is JsonNull }
        if (x == null || y == null) return x == y
        val nx = (x as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        val ny = (y as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        return if (nx != null && ny != null) nx == ny else x == y
    }

    /** Null si el gasto no está en este celular. */
    fun armar(lector: LectorDelViaje, gastoId: String): HistorialDelGasto? {
        val g = lector.gastos().firstOrNull { it.id == gastoId } ?: return null
        val integrantes = lector.integrantes().associateBy { it.id }
        val categorias = lector.categorias().associateBy { it.id }
        val moneda = lector.monedas().firstOrNull { it.moneda.codigo == g.moneda }?.moneda ?: return null
        // en el orden en que valen (la marca), no en el que llegaron: así «antes» es lo que de verdad había
        // también lo rechazado (cuarentena): el motor lo dejó aplicado y la pantalla lo muestra, así que el «antes» de lo siguiente cuenta con eso
        val ops = lector.opsDelGasto(gastoId)
            .mapNotNull { o -> Reloj.parsear(o.op.hlc)?.let { o to it } }
            .sortedWith { a, b -> Reloj.comparar(a.second, b.second) }
        val estado = mutableMapOf<String, JsonElement>()
        val entradas = mutableListOf<EntradaDeHistorial>()
        for ((o, h) in ops) {
            val autor = o.autor?.let(integrantes::get)
            fun poner(c: CambioDeHistorial) = entradas.add(EntradaDeHistorial(autor, h.ms, c, sinEnviar = o.estado == EstadoOp.CUARENTENA))
            val p = o.op.payload
            when (o.op.tipo) {
                "expense.create" -> {
                    p?.let { estado.putAll(it) }
                    poner(CambioDeHistorial.Creado)
                }
                "expense.update" -> {
                    if (p == null) {
                        poner(CambioDeHistorial.SinDetalle)
                    } else {
                        // la moneda con la que se dice un monto: la que trae este cambio o, si no, la que había
                        val moneda = ((p["moneda"] ?: estado["moneda"]) as? JsonPrimitive)?.takeIf { it.isString }?.content
                        for ((k, v) in p) if (k in CAMPOS && !iguales(estado[k], v)) {
                            poner(CambioDeHistorial.Campo(k, estado[k], v.takeIf { it !is JsonNull }, moneda.takeIf { k == "monto_minor" }))
                        }
                        if ("lat" in p) {
                            val habia = estado["lat"].let { it != null && it !is JsonNull }
                            if (p["lat"] is JsonNull) {
                                if (habia) poner(CambioDeHistorial.QuitarUbicacion)
                            } else {
                                poner(CambioDeHistorial.PonerUbicacion(habia, (p["precision_m"] as? JsonPrimitive)?.doubleOrNull))
                            }
                        }
                        estado.putAll(p)
                    }
                }
                "expense.delete" -> poner(CambioDeHistorial.Papelera)
                "expense.restore" -> poner(CambioDeHistorial.Restaurado)
                "attachment.add" -> poner(CambioDeHistorial.ComprobanteAgregado)
                "attachment.remove" -> poner(CambioDeHistorial.ComprobanteQuitado)
            }
        }
        return HistorialDelGasto(
            gasto = GastoDeHoy(g, categorias[g.categoriaId], g.autor?.let(integrantes::get)),
            moneda = moneda,
            monedas = lector.monedas().associate { it.moneda.codigo to it.moneda },
            zonaHoraria = lector.viaje()?.zonaHoraria ?: "UTC",
            categorias = categorias.mapValues { (_, c) -> listOf(c.emoji, c.nombre).filter { it.isNotBlank() }.joinToString(" ") },
            entradas = entradas.reversed(),
        )
    }
}
