package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LugaresTest {
    private val marca = "0000000000064-0000-018f3a6e-0000-7000-8000-00000000000a"
    private val a = AlmacenMemoria()

    private fun gasto(id: String, cuando: Int, lugar: String?, monto: Long = 10, moneda: String = "PYG", extra: Map<String, Any> = emptyMap()) {
        a.crearEntidad("expense", id)
        val campos = mapOf("monto_minor" to monto, "moneda" to moneda, "categoria_id" to "x", "cuando_ocurrio" to cuando, "dia_imputado" to "2027-01-05") + extra + (lugar?.let { mapOf("lugar" to it) } ?: emptyMap())
        for ((k, v) in campos) a.escribirCampo("expense", id, k, if (v is String) JsonPrimitive(v) else JsonPrimitive(v as Number), marca)
    }

    private fun lugares() = Lugares.armar(LectorDelViaje(a))

    @Test
    fun esElMismoLugarSinMirarMayusculasTildesNiEspaciosYSeMuestraElUltimo() {
        gasto("a", 1, "super ñandu", 100)
        gasto("b", 2, "  Súper   Ñandú ", 200, "BRL")
        gasto("c", 3, "SUPER ÑANDÚ", 50)
        val l = lugares().single()
        assertEquals(Triple("SUPER ÑANDÚ", 3, mapOf("BRL" to 200L, "PYG" to 150L)), Triple(l.nombre, l.visitas, l.totales))
        assertEquals(listOf("c", "b", "a"), l.gastos.map { it.gasto.id })
    }

    @Test
    fun sinLugarOEnLaPapeleraNoCuentaYVanPrimeroLosMasVisitados() {
        gasto("a", 9, "Nuevo")
        gasto("b", 1, "Viejo")
        gasto("c", 2, "Dos")
        gasto("d", 3, "Dos")
        gasto("e", 4, "Borrado", extra = mapOf("eliminado" to 1))
        gasto("f", 5, "   ")
        gasto("g", 6, null)
        assertEquals(listOf("Dos", "Nuevo", "Viejo"), lugares().map { it.nombre })
    }

    @Test
    fun lasCoordenadasSonLasDelGastoMasRecienteQueLasTengaYValidas() {
        gasto("a", 1, "P", extra = mapOf("lat" to -25.5, "lon" to -54.5))
        gasto("b", 2, "P")
        assertEquals(Coordenadas(-25.5, -54.5), lugares().single().coordenadas)
        gasto("c", 3, "Q", extra = mapOf("lat" to 200.0, "lon" to 1.0))
        assertNull(lugares().first { it.nombre == "Q" }.coordenadas)
    }
}
