// Lo común de las pantallas con lista (Hoy y Gastos): la papelera y el asistente arriba, y abajo el aviso con la
// zona fija del botón principal.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IndicadorDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Box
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

/** La barra de Hoy y Gastos. Con letra grande el indicador va en su propia línea: al lado no entran título y botones. */
@Composable
fun ColumnScope.BarraDeLista(
    titulo: String,
    sincronizacion: String,
    tono: Tono,
    alTocarTitulo: (() -> Unit)? = null,
    descripcionDelTitulo: String? = null,
    botones: @Composable () -> Unit,
) {
    val letraGrande = LocalDensity.current.fontScale >= 1.3f
    BarraSuperior(titulo, alTocarTitulo = alTocarTitulo, descripcionDelTitulo = descripcionDelTitulo) {
        if (!letraGrande && sincronizacion.isNotEmpty()) IndicadorDeSincronizacion(sincronizacion, tono)
        botones()
    }
    if (letraGrande && sincronizacion.isNotEmpty()) Box(Modifier.padding(horizontal = Tema.espacios.l)) { IndicadorDeSincronizacion(sincronizacion, tono) }
}

/** Las filas de gastos de una lista perezosa, formando una tarjeta. */
fun LazyListScope.filasEnTarjeta(gastos: List<GastoEnPantalla>, alAbrir: (String) -> Unit, elegido: String? = null, animar: Boolean = false) {
    itemsIndexed(gastos, key = { _, g -> g.id }) { i, g ->
        val ultima = i == gastos.lastIndex
        // al irse o volver de la papelera la fila se anima sin fundidos: la que se va desaparece y las de abajo suben
        val movimiento = if (animar) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null) else Modifier
        Column(movimiento.parteDeTarjeta(i == 0, ultima)) { FilaDeGasto(g, ultima = ultima, elegida = g.id == elegido, alTocar = { alAbrir(g.id) }) }
    }
}
