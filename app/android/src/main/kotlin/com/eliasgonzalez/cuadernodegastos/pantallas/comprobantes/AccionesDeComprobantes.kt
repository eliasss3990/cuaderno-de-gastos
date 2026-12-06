// Lo que hace la tarjeta de comprobantes, venga del detalle de un gasto o del formulario de un gasto fijo.
package com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes

import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobanteEnDetalle
import java.io.File

data class AccionesDeComprobantes(
    val alVer: (List<String>) -> Unit = {},
    val alAbrir: (String) -> Unit = {},
    val alQuitar: (String) -> Unit = {},
    val alAgregar: (android.net.Uri, File?) -> Unit = { _, _ -> },
    val alRomperseLaMiniatura: (String) -> Unit = {},
)

/** Lo que la pantalla de un gasto fijo necesita para mostrar sus comprobantes. */
data class ComprobantesEnPantalla(
    val lista: List<ComprobanteEnDetalle>,
    val trabajando: Boolean,
    val error: Int?,
    val acciones: AccionesDeComprobantes,
)
