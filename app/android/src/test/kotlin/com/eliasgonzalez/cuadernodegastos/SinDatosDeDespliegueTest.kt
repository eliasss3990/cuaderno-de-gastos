package com.eliasgonzalez.cuadernodegastos

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Ninguna fuente de la app (de ningún módulo) lleva el dominio del servidor ni el usuario de GitHub escritos: salen de gradle.properties,
 * que es su única fuente (por eso es lo único que no se mira).
 */
class SinDatosDeDespliegueTest {
    /** La carpeta `app/` (la de los módulos), vista desde donde corre la prueba (el módulo android). */
    private val app: File = listOf(File(".."), File(".")).map { it.absoluteFile.normalize() }.first { File(it, "gradle.properties").isFile }

    @Test
    fun ningunaFuenteRecursoNiScriptDeGradleLlevaElDominioNiElUsuarioDeGithub() {
        val prohibidos = listOf(Regex("eliasg\\.uk", RegexOption.IGNORE_CASE), Regex("eliasss\\d*", RegexOption.IGNORE_CASE), Regex("github\\.com/", RegexOption.IGNORE_CASE))
        val encontrados = app.walkTopDown()
            .onEnter { it.name != "build" && it.name != ".gradle" && it.name != "test" && it.name != "androidTest" }
            .filter { it.isFile && it.name != "gradle.properties" && (it.extension in setOf("kt", "kts", "xml", "pro") ) }
            .flatMap { archivo -> prohibidos.filter { it.containsMatchIn(archivo.readText()) }.map { "${archivo.relativeTo(app)}: $it" } }
            .toList()
        assertEquals(emptyList<String>(), encontrados)
    }
}
