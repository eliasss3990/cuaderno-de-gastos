// Un cambio que el asistente propone y la persona confirma. Acá se convierte en la misma operación que arman las pantallas,
// comprobando que el gasto siga como estaba cuando se propuso.
package com.eliasgonzalez.cuadernodegastos.dominio.asistente

import com.eliasgonzalez.cuadernodegastos.dominio.gastos.BorradorDeGasto
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

enum class TipoDePropuesta { CARGAR, EDITAR, PAPELERA, RESTAURAR }

enum class EstadoDePropuesta { PENDIENTE, CONFIRMADA, CANCELADA, DESCARTADA }

/** `datos` y `antes` usan los nombres con los que se guarda un gasto; en una edición `datos` trae solo lo que cambia. */
data class Propuesta(
    val id: String,
    val tipo: TipoDePropuesta,
    val estado: EstadoDePropuesta,
    val idCliente: String,
    val viajeId: String,
    val gastoId: String,
    val datos: JsonObject,
    val antes: JsonObject,
    val sinUbicacion: Boolean,
)

sealed interface Aplicacion {
    /** Lo que hay que registrar. */
    data class Registrar(val operacion: Operacion) : Aplicacion

    /** Ya está así (se había confirmado y no llegó a avisarse): no se registra nada. */
    data object YaHecho : Aplicacion

    /** El gasto cambió o ya no está desde que se propuso: no se aplica. */
    data object CambioEntretanto : Aplicacion
}

object AplicarPropuesta {
    private fun texto(o: JsonObject, campo: String): String? = (o[campo] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    private fun numero(o: JsonObject, campo: String): Long? = (o[campo] as? JsonPrimitive)?.longOrNull

    /** Los datos de un gasto como van en la propuesta, para comparar. */
    private fun campos(g: Gasto): Map<String, String?> = mapOf(
        "monto_minor" to g.montoMinor.toString(),
        "moneda" to g.moneda,
        "categoria_id" to g.categoriaId,
        "dia_imputado" to g.diaImputado,
        "concepto" to g.concepto,
        "lugar" to g.lugar,
        "metodo_pago" to g.metodoPago,
        "alias_tarjeta" to g.aliasTarjeta,
        "nota" to g.nota,
    )

    /** El borrador de un gasto nuevo, o null si a la propuesta le falta algo obligatorio. */
    fun borrador(datos: JsonObject, cuandoOcurrio: Long): BorradorDeGasto? = BorradorDeGasto(
        montoMinor = numero(datos, "monto_minor") ?: return null,
        moneda = texto(datos, "moneda") ?: return null,
        categoriaId = texto(datos, "categoria_id") ?: CargaDeGastos.OTRO,
        cuandoOcurrio = cuandoOcurrio,
        diaImputado = texto(datos, "dia_imputado") ?: return null,
        concepto = texto(datos, "concepto"),
        lugar = texto(datos, "lugar"),
        metodoPago = texto(datos, "metodo_pago"),
        aliasTarjeta = texto(datos, "alias_tarjeta"),
        nota = texto(datos, "nota"),
    )

    /** `gastos`: todos los del viaje, también los de la papelera. El id de la propuesta es el de la operación: repetir no duplica. */
    fun de(p: Propuesta, gastos: List<Gasto>, ahoraMs: Long, marca: String): Aplicacion {
        val g = gastos.firstOrNull { it.id == p.gastoId }
        return when (p.tipo) {
            TipoDePropuesta.CARGAR -> when {
                g != null -> Aplicacion.YaHecho
                else -> borrador(p.datos, ahoraMs)?.let { Aplicacion.Registrar(CargaDeGastos.alta(it, p.id, p.gastoId, marca)) } ?: Aplicacion.CambioEntretanto
            }
            TipoDePropuesta.EDITAR -> editar(p, g, marca)
            TipoDePropuesta.PAPELERA -> when {
                g == null -> Aplicacion.CambioEntretanto
                g.eliminado -> Aplicacion.YaHecho
                !sigueIgual(p, g, p.antes.keys) -> Aplicacion.CambioEntretanto
                else -> Aplicacion.Registrar(CargaDeGastos.aLaPapelera(p.gastoId, p.id, marca))
            }
            TipoDePropuesta.RESTAURAR -> when {
                g == null -> Aplicacion.CambioEntretanto
                !g.eliminado -> Aplicacion.YaHecho
                else -> Aplicacion.Registrar(CargaDeGastos.restaurar(p.gastoId, p.id, marca))
            }
        }
    }

    private fun sigueIgual(p: Propuesta, g: Gasto, cuales: Set<String>): Boolean {
        val actual = campos(g)
        return cuales.all { actual[it] == texto(p.antes, it) }
    }

    private fun editar(p: Propuesta, g: Gasto?, marca: String): Aplicacion {
        if (g == null || g.eliminado) return Aplicacion.CambioEntretanto
        val actual = campos(g)
        if (p.datos.keys.all { actual[it] == texto(p.datos, it) }) return Aplicacion.YaHecho
        // el número sin su moneda no dice nada: si cambia uno, los dos tienen que seguir iguales
        val plata = setOf("monto_minor", "moneda")
        val comparados = if (p.datos.keys.any { it in plata }) p.datos.keys + plata else p.datos.keys
        if (!sigueIgual(p, g, comparados)) return Aplicacion.CambioEntretanto
        fun cambia(campo: String) = campo in p.datos
        val b = BorradorDeGasto(
            montoMinor = if (cambia("monto_minor")) numero(p.datos, "monto_minor") ?: return Aplicacion.CambioEntretanto else g.montoMinor,
            moneda = if (cambia("moneda")) texto(p.datos, "moneda") ?: return Aplicacion.CambioEntretanto else g.moneda,
            categoriaId = if (cambia("categoria_id")) texto(p.datos, "categoria_id") ?: CargaDeGastos.OTRO else g.categoriaId,
            cuandoOcurrio = g.cuandoOcurrio,
            diaImputado = if (cambia("dia_imputado")) texto(p.datos, "dia_imputado") ?: g.diaImputado else g.diaImputado,
            concepto = if (cambia("concepto")) texto(p.datos, "concepto") else g.concepto,
            lugar = if (cambia("lugar")) texto(p.datos, "lugar") else g.lugar,
            metodoPago = if (cambia("metodo_pago")) texto(p.datos, "metodo_pago") else g.metodoPago,
            aliasTarjeta = if (cambia("alias_tarjeta")) texto(p.datos, "alias_tarjeta") else g.aliasTarjeta,
            nota = if (cambia("nota")) texto(p.datos, "nota") else g.nota,
        )
        // sin nada que registrar y sin estar hecho (un alias de tarjeta sobre algo que ahora es efectivo): no se guardó
        return CargaDeGastos.edicion(g, b, p.id, marca)?.let { Aplicacion.Registrar(it) } ?: Aplicacion.CambioEntretanto
    }
}
