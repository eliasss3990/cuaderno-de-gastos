package com.eliasgonzalez.cuadernodegastos.dominio.asistente

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Gasto
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class AplicarPropuestaTest {
    private fun json(vararg pares: Pair<String, Any?>) = JsonObject(
        pares.associate { (k, v) -> k to when (v) { null -> JsonNull; is Number -> JsonPrimitive(v); else -> JsonPrimitive(v.toString()) } },
    )

    private val gasto = Gasto("g1", 500, "PYG", "otro", 1000, "2027-02-16", null, "Bar", null, null, null, false, "ana", false)
    private val antes = json("monto_minor" to 500, "moneda" to "PYG", "categoria_id" to "otro", "dia_imputado" to "2027-02-16", "concepto" to null, "lugar" to "Bar", "metodo_pago" to null, "alias_tarjeta" to null, "nota" to null)

    private fun propuesta(tipo: TipoDePropuesta, datos: JsonObject = json(), gastoId: String = "g1", antes: JsonObject = this.antes) =
        Propuesta("p1", tipo, EstadoDePropuesta.PENDIENTE, "m1", "v", gastoId, datos, antes, false)

    private fun aplicar(p: Propuesta, vararg gastos: Gasto) = AplicarPropuesta.de(p, gastos.toList(), 9000, "marca")

    private fun registro(a: Aplicacion) = (a as Aplicacion.Registrar).operacion

    @Test
    fun cargarArmaElAltaConElIdDeLaPropuestaYNoDuplica() {
        val p = propuesta(TipoDePropuesta.CARGAR, json("monto_minor" to 700, "moneda" to "PYG", "categoria_id" to "otro", "dia_imputado" to "2027-02-16", "lugar" to "Do Porto", "nota" to null), "nuevo", json())
        val op = registro(aplicar(p, gasto))
        assertEquals(listOf("p1", "expense.create", "nuevo"), listOf(op.opId, op.tipo, op.entidadId))
        assertEquals("9000", op.payload["cuando_ocurrio"]!!.jsonPrimitive.content)
        assertEquals(setOf("monto_minor", "moneda", "categoria_id", "cuando_ocurrio", "dia_imputado", "lugar"), op.payload.keys)
        assertEquals(Aplicacion.YaHecho, aplicar(p, gasto.copy(id = "nuevo")))
        assertEquals(Aplicacion.CambioEntretanto, aplicar(propuesta(TipoDePropuesta.CARGAR, json("moneda" to "PYG"), "otro-id", json())))
    }

    @Test
    fun editarMandaSoloLoQueCambiaYNoPisaLoQueCambioOtro() {
        val p = propuesta(TipoDePropuesta.EDITAR, json("monto_minor" to 700))
        val op = registro(aplicar(p, gasto))
        assertEquals("expense.update", op.tipo)
        // monto y moneda viajan juntos
        assertEquals(setOf("monto_minor", "moneda"), op.payload.keys)
        // otro cambió el lugar: no molesta; otro cambió el monto: no se aplica
        assertEquals(setOf("monto_minor", "moneda"), registro(aplicar(p, gasto.copy(lugar = "Otro bar"))).payload.keys)
        assertEquals(Aplicacion.CambioEntretanto, aplicar(p, gasto.copy(montoMinor = 600)))
        assertEquals(Aplicacion.YaHecho, aplicar(p, gasto.copy(montoMinor = 700)))
        assertEquals(Aplicacion.CambioEntretanto, aplicar(p, gasto.copy(eliminado = true)))
        assertEquals(Aplicacion.CambioEntretanto, aplicar(p))
    }

    @Test
    fun siCambioLaMonedaNoSeAplicaElMontoPropuesto() {
        assertEquals(Aplicacion.CambioEntretanto, aplicar(propuesta(TipoDePropuesta.EDITAR, json("monto_minor" to 700)), gasto.copy(moneda = "BRL")))
    }

    @Test
    fun unAliasQueYaNoCorrespondeNoSeDaPorGuardado() {
        val p = propuesta(TipoDePropuesta.EDITAR, json("alias_tarjeta" to "Visa"))
        assertEquals(Aplicacion.CambioEntretanto, aplicar(p, gasto.copy(metodoPago = "efectivo")))
    }

    @Test
    fun editarPuedeBorrarUnTexto() {
        val op = registro(aplicar(propuesta(TipoDePropuesta.EDITAR, json("lugar" to null)), gasto))
        assertEquals(JsonNull, op.payload["lugar"])
    }

    @Test
    fun papeleraYRestaurar() {
        val p = propuesta(TipoDePropuesta.PAPELERA)
        assertEquals("expense.delete", registro(aplicar(p, gasto)).tipo)
        assertEquals(Aplicacion.YaHecho, aplicar(p, gasto.copy(eliminado = true)))
        assertEquals(Aplicacion.CambioEntretanto, aplicar(p, gasto.copy(montoMinor = 1)))
        val r = propuesta(TipoDePropuesta.RESTAURAR)
        assertEquals("expense.restore", registro(aplicar(r, gasto.copy(eliminado = true))).tipo)
        assertEquals(Aplicacion.YaHecho, aplicar(r, gasto))
        assertEquals(Aplicacion.CambioEntretanto, aplicar(r))
    }
}
