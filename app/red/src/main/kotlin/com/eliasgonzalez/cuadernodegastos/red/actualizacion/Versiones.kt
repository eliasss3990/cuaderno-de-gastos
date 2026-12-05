// Las versiones publicadas de la app: dónde están en GitHub y cuál es más nueva. Sin red: se prueba en la JVM.
package com.eliasgonzalez.cuadernodegastos.red.actualizacion

/** Una versión publicada y de dónde bajarla. `huella` es el archivo con el SHA-256 del instalador. */
data class VersionPublicada(val version: String, val instalador: String, val huella: String)

/** El instalador que sube el flujo de publicación, y su huella. */
const val NOMBRE_DEL_INSTALADOR = "cuaderno-de-gastos-release.apk"
const val NOMBRE_DE_LA_HUELLA = "$NOMBRE_DEL_INSTALADOR.sha256"

/** Las publicaciones de la app llevan la etiqueta app-vX.Y.Z (las del servidor, otra: no cuentan). */
private val ETIQUETA = Regex("""app-v(\d+(?:\.\d+){1,3})""")

/** La versión de una etiqueta de la app, o null si no lo es. */
fun versionDeLaEtiqueta(etiqueta: String): String? = ETIQUETA.matchEntire(etiqueta)?.groupValues?.get(1)

/** La etiqueta a la que redirige la página de "la última publicación". */
fun etiquetaDeLaRedireccion(destino: String?): String? =
    destino?.substringAfter("/releases/tag/", "")?.substringBefore('?')?.substringBefore('#')?.trimEnd('/')?.takeIf { it.isNotEmpty() }

fun publicada(repositorio: String, version: String): VersionPublicada {
    val carpeta = "${repositorio.trimEnd('/')}/releases/download/app-v$version"
    return VersionPublicada(version, "$carpeta/$NOMBRE_DEL_INSTALADOR", "$carpeta/$NOMBRE_DE_LA_HUELLA")
}

/** Compara número por número (0.10.0 es más nueva que 0.9.0). Lo que sigue a un "-" no cuenta. */
fun esMasNueva(remota: String, instalada: String): Boolean {
    fun numeros(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val r = numeros(remota)
    val i = numeros(instalada)
    for (n in 0 until maxOf(r.size, i.size)) {
        val diferencia = r.getOrElse(n) { 0 } - i.getOrElse(n) { 0 }
        if (diferencia != 0) return diferencia > 0
    }
    return false
}
