// Lo que dibuja la pestaña Viaje, ya con textos decididos.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono

/** Cómo está el celular de un integrante. */
data class CelularEnPantalla(val dispositivo: String, val nombre: String, val visto: String, val estado: String, val tono: Tono, val pendientes: Int = 0)

data class IntegranteEnPantalla(
    val id: String,
    val apodo: String,
    val emoji: String,
    val color: String,
    val organizador: Boolean,
    val soyYo: Boolean,
    /** null: no se sabe todavía, o no tiene (ver [sinCelular]). El propio siempre tiene algo para decir. */
    val celular: CelularEnPantalla?,
    /** El servidor contestó que le sacaron el celular y no tiene otro activo. */
    val sinCelular: Boolean = false,
    /** Cargó al menos un gasto (cuenta los de la papelera): sacado, sigue a la vista. */
    val conGastos: Boolean = false,
)

/** Por qué no se ve cómo están los celulares. */
enum class SinFamilia { NADA, PIDIENDO, PROBANDO, SIN_CONEXION, FALLO }

data class ViajeEstado(
    val cargando: Boolean = true,
    val noSePudoLeer: Boolean = false,
    val nombre: String = "",
    val situacion: String = "",
    val fechas: String = "",
    val integrantes: List<IntegranteEnPantalla> = emptyList(),
    /** Solo quien organiza invita y saca. */
    val soyOrganizador: Boolean = false,
    /** Ya están los 4: para sumar otro hay que sacar uno. */
    val lleno: Boolean = false,
    val sinFamilia: SinFamilia = SinFamilia.PIDIENDO,
    val sincronizacion: String = "",
    val tono: Tono = Tono.BIEN,
    val fijosPorPagar: Int = 0,
    val categorias: Int = 0,
    val atajos: Int = 0,
)
