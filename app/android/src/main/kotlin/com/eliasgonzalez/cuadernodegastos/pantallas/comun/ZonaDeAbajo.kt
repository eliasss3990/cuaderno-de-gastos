// Lo común de las pantallas con lista (Hoy y Gastos): la papelera y el asistente arriba, y abajo el aviso con la
// zona fija del botón principal.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BotonDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** La papelera (con cuántos tiene) y, si hay asistente, su acceso. */
@Composable
fun BotonesDeLista(enPapelera: Int, alAbrirPapelera: () -> Unit, alAbrirAsistente: (() -> Unit)?) {
    val descripcion = if (enPapelera > 0) pluralStringResource(R.plurals.papelera_con_gastos, enPapelera, enPapelera) else stringResource(R.string.papelera_titulo)
    BotonDeBarra(R.drawable.ic_papelera, descripcion, alAbrirPapelera, enPapelera)
    if (alAbrirAsistente != null) BotonDeBarra(R.drawable.ic_asistente, stringResource(R.string.asistente_titulo), alAbrirAsistente)
}

/** `zona` null: solo el aviso (en una copia no hay nada que cargar). */
@Composable
fun ZonaDeAbajo(aviso: AvisoDeGastos?, alDeshacer: () -> Unit, zona: (@Composable ColumnScope.() -> Unit)?) {
    val ancho = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp)
    AvisoDeAbajo(aviso, alDeshacer, ancho.padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.xs))
    if (zona == null) return
    Column(
        Modifier.fillMaxWidth().background(Tema.colores.superficie, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).then(ancho)
            .padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.m),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
        content = zona,
    )
}
