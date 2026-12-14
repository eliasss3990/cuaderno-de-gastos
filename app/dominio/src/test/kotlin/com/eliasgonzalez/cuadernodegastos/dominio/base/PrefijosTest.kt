package com.eliasgonzalez.cuadernodegastos.dominio.base

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class PrefijosTest {
    private val conformance = File(requireNotNull(System.getProperty("conformance.dir")))
    private val tabla = Json.parseToJsonElement(File(conformance, "monedas.json").readText()).jsonObject.getValue("prefijos")
        .jsonObject.mapValues { it.value.jsonPrimitive.content }

    @Test
    fun laTablaEsLaCompartidaConElServidor() = assertEquals(tabla, Prefijos.porCodigo)

    @Test
    fun mandaLaTablaSobreLoGuardadoQueQuedaDeRespaldo() {
        assertEquals("${tabla["BRL"]} 5,00", Dinero.formatear(500, Moneda("BRL", 2, "X")))
        assertEquals("US$ 5,00", Dinero.formatear(500, Moneda("USD", 2, "US$")))
    }

    @Test
    fun ningunaOtraFuenteEscribeUnPrefijoAMano() {
        val app = File(conformance.parentFile, "app")
        val literales = tabla.values.map { "\"$it\"" }
        val sueltos = listOf("android", "dominio", "red", "datos")
            .flatMap { File(app, "$it/src/main").walkTopDown().toList() }
            .filter { it.extension == "kt" && it.name != "Prefijos.kt" }
            .filter { f -> f.readText().let { texto -> literales.any { it in texto } } }
        assertEquals(emptyList<File>(), sueltos)
    }
}
