// Los destinos de la app. Cada pantalla nueva suma su ruta acá y su entrada en el grafo.
package com.eliasgonzalez.cuadernodegastos.ui.navegacion

object Rutas {
    const val BIENVENIDA = "bienvenida"
    const val NUEVO_VIAJE = "nuevo-viaje"
    const val UNIRSE = "unirse?codigo={codigo}&malo={malo}"
    const val HOY = "hoy/{viaje}"
    const val CARGAR_GASTO = "gasto/{viaje}?duplica={duplica}"
    const val GASTOS = "gastos/{viaje}"
    const val DETALLE = "detalle/{viaje}/{gasto}"
    const val EDITAR = "editar/{viaje}/{gasto}"
    const val PAPELERA = "papelera/{viaje}"
    const val ASISTENTE = "asistente/{viaje}"
    const val VIAJE = "viaje/{viaje}"
    const val RESUMEN = "resumen/{viaje}"
    const val PLAN = "plan/{viaje}"
    const val FIJOS = "fijos/{viaje}"
    const val CATEGORIAS = "categorias/{viaje}"
    const val BUSCAR = "buscar/{viaje}"
    const val VIAJES = "viajes"
    const val RESUMEN_FINAL = "resumen-final/{viaje}"
    const val RESUMEN_DEL_DIA = "resumen-del-dia/{viaje}"
    const val HISTORIAL = "historial/{viaje}/{gasto}"
    const val AJUSTES = "ajustes/{viaje}"
    const val ATAJOS = "atajos/{viaje}"
    const val FIJO = "fijo/{viaje}?id={id}"
    const val UBICACION = "ubicacion/{viaje}/{gasto}"
    const val UBICACION_FIJO = "ubicacion-fijo/{viaje}/{fijo}"
    const val ACTUALIZAR = "actualizar"
    const val INVITAR = "invitar/{viaje}?reemplaza={reemplaza}"

    fun hoy(viaje: String) = "hoy/$viaje"

    /** Unirse a un viaje; con [codigo] llega escrito (de un enlace de invitación), con [enlaceMalo] el enlace no traía un código que sirva. */
    fun unirse(codigo: String? = null, enlaceMalo: Boolean = false) =
        "unirse" + listOfNotNull(codigo?.let { "codigo=$it" }, if (enlaceMalo) "malo=1" else null).joinToString("&", prefix = "?").takeIf { it != "?" }.orEmpty()

    fun cargarGasto(viaje: String, duplica: String? = null) = "gasto/$viaje" + (duplica?.let { "?duplica=$it" } ?: "")

    fun gastos(viaje: String) = "gastos/$viaje"

    fun papelera(viaje: String) = "papelera/$viaje"

    fun asistente(viaje: String) = "asistente/$viaje"

    fun viaje(viaje: String) = "viaje/$viaje"

    fun resumen(viaje: String) = "resumen/$viaje"

    fun plan(viaje: String) = "plan/$viaje"

    fun fijos(viaje: String) = "fijos/$viaje"

    fun categorias(viaje: String) = "categorias/$viaje"

    fun buscar(viaje: String) = "buscar/$viaje"

    fun resumenFinal(viaje: String) = "resumen-final/$viaje"

    fun resumenDelDia(viaje: String) = "resumen-del-dia/$viaje"

    fun historial(viaje: String, gasto: String) = "historial/$viaje/$gasto"

    fun ajustes(viaje: String) = "ajustes/$viaje"

    fun atajos(viaje: String) = "atajos/$viaje"

    fun fijo(viaje: String, id: String? = null) = "fijo/$viaje" + (id?.let { "?id=$it" } ?: "")

    fun ubicacion(viaje: String, gasto: String) = "ubicacion/$viaje/$gasto"

    fun ubicacionDeFijo(viaje: String, fijo: String) = "ubicacion-fijo/$viaje/$fijo"

    fun invitar(viaje: String, reemplaza: String? = null) = "invitar/$viaje" + (reemplaza?.let { "?reemplaza=$it" } ?: "")

    fun detalle(viaje: String, gasto: String) = "detalle/$viaje/$gasto"

    fun editar(viaje: String, gasto: String) = "editar/$viaje/$gasto"
}
