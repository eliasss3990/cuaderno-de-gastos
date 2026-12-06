// Lo que muestran la lista de categorías y la hoja de una.
package com.eliasgonzalez.cuadernodegastos.pantallas.categorias

/** Los emojis y colores que se ofrecen. */
val EMOJIS_DE_CATEGORIA = listOf("🍽️", "⛽", "🛣️", "🛒", "🎟️", "🛍️", "🛏️", "🚗", "💊", "🎁", "☕", "🍦", "🏖️", "📱", "🧺", "📦")
val COLORES_DE_CATEGORIA = listOf("#FDE3D3", "#E1E9F7", "#E9E3F4", "#E0F0E1", "#FFF0CC", "#F8DFEC", "#EEE8D8")

data class CategoriaEnLista(val id: String, val nombre: String, val emoji: String, val color: String, val gastos: Int, val esOtro: Boolean)

data class HojaDeCategoria(
    /** null: una nueva. */
    val id: String?,
    val nombre: String,
    val emoji: String,
    val color: String,
    val esOtro: Boolean = false,
    val enviando: Boolean = false,
    val hayCambios: Boolean = false,
    /** Se quiso cerrar con cambios sin guardar. */
    val preguntar: Boolean = false,
    /** Cómo se llama hoy la que se edita (lo escrito puede ser otra cosa). */
    val nombreGuardado: String = "",
    /** Recurso del problema, o null. */
    val error: Int? = null,
)

data class CategoriasEstado(
    val cargando: Boolean = true,
    val noSePudoLeer: Boolean = false,
    val activas: List<CategoriaEnLista> = emptyList(),
    val archivadas: List<CategoriaEnLista> = emptyList(),
    val hoja: HojaDeCategoria? = null,
    /** Algo que no se pudo guardar fuera de la hoja. */
    val mensaje: Int? = null,
    /** Sube cuando un reordenamiento no se pudo guardar: la lista vuelve al orden real. */
    val fallosDeOrden: Int = 0,
)
