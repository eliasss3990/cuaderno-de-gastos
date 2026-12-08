package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.eliasgonzalez.cuadernodegastos.Enlaces
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El código de invitación contra los vectores compartidos con el servidor (`conformance/codigos.json`): si el alfabeto, el largo o la
 * normalización cambian de un lado, falla el otro.
 */
class CodigosConformanceTest {
    private val vectores = Json.parseToJsonElement(File(requireNotNull(System.getProperty("conformance.dir")), "codigos.json").readText()).jsonObject
    private val casos = vectores.getValue("normalizacion").jsonArray.map { it.jsonObject }.map { c ->
        c.getValue("entrada").jsonPrimitive.content to c.getValue("codigo").let { if (it is JsonNull) null else it.jsonPrimitive.content }
    }

    @Test
    fun elAlfabetoYElLargoSonLosDelServidor() {
        assertEquals(vectores.getValue("alfabeto").jsonPrimitive.content, ALFABETO)
        assertEquals(vectores.getValue("largo").jsonPrimitive.int, LARGO)
    }

    @Test
    fun normalizaComoLosVectores() {
        for ((entrada, codigo) in casos) assertEquals(entrada, codigo, normalizarCodigo(entrada))
    }

    @Test
    fun unEnlaceConUnCodigoEscritoDeCualquierFormaDaElMismoCodigo() {
        for ((entrada, codigo) in casos) {
            if (codigo != null) assertEquals(entrada, codigo, codigoDeInvitacion("${Enlaces.SERVIDOR}/unirse#$entrada"))
        }
    }
}
