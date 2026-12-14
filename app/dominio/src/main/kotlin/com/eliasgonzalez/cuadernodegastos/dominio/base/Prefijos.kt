// El prefijo de cada moneda, en un solo lugar (con `conformance/monedas.json` y `server/src/dominio/base/dinero.ts`).
package com.eliasgonzalez.cuadernodegastos.dominio.base

object Prefijos {
    val porCodigo: Map<String, String> = mapOf("PYG" to "₲", "BRL" to "R$")

    /** El de la tabla; para una moneda que no está, `respaldo` (lo guardado en el viaje). */
    fun de(codigo: String, respaldo: String = codigo): String = porCodigo[codigo] ?: respaldo
}

/** Lo que se muestra delante de un monto. */
val Moneda.prefijo: String get() = Prefijos.de(codigo, simbolo)
