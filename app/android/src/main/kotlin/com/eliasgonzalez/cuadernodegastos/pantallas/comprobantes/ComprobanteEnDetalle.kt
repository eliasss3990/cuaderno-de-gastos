// Un comprobante tal como lo muestra una pantalla (el detalle de un gasto o el formulario de un gasto fijo).
package com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes

/** Un comprobante del gasto; [miniatura] es el archivo de la miniatura si ya está en el celular. */
/** [fallo]: la miniatura no se pudo bajar o leer (se muestra un ícono; igual se puede abrir). */
data class ComprobanteEnDetalle(val id: String, val esPdf: Boolean, val mime: String = "image/jpeg", val tieneMiniatura: Boolean = true, val miniatura: String? = null, val fallo: Boolean = false)
