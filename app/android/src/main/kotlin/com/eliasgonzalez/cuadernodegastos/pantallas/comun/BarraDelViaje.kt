// La barra de abajo de las pantallas de un viaje: la misma en todas.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraInferior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.Pestana

/** [activa] y lo que recibe [alIrA] son la posición: 0 Hoy, 1 Gastos, 2 Resumen, 3 Viaje. */
@Composable
fun BarraDelViaje(activa: Int, alIrA: (Int) -> Unit) = BarraInferior(
    listOf(
        "🏠" to R.string.pestana_hoy, "📒" to R.string.pestana_gastos,
        "📊" to R.string.pestana_resumen, "🧳" to R.string.pestana_viaje,
    ).mapIndexed { i, (icono, texto) -> Pestana(icono, stringResource(texto), i == activa) { alIrA(i) } },
)
