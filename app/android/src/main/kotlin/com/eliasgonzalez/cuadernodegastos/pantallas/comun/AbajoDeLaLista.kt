// Lo que flota abajo de Hoy y de Gastos: el aviso y, debajo, el botón de cargar con la papelera a su izquierda y el
// asistente a su derecha.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonFlotante
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.CirculoFlotante
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Lo que cada lista deja libre al final para que los botones no tapen el último gasto. */
@Composable
fun espacioBajoLosBotones(): Dp = if (LocalDensity.current.fontScale >= 1.3f) 200.dp else 96.dp

@Composable
fun AbajoDeLaLista(
    aviso: AvisoDeGastos?,
    alDeshacer: () -> Unit,
    enPapelera: Int,
    alAbrirPapelera: () -> Unit,
    alCargarGasto: () -> Unit,
    modifier: Modifier = Modifier,
    /** Copia de un viaje revocado: queda la papelera para mirar, sin cargar. */
    soloLectura: Boolean = false,
    /** Null: no hay asistente (apagado en el servidor, o copia de un viaje). */
    alAbrirAsistente: (() -> Unit)? = null,
) {
    // el aviso va arriba de los botones, midan lo que midan (no los tapa); en pantallas anchas, junto a la lista
    Column(
        modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l).padding(bottom = Tema.espacios.l),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
    ) {
        AvisoDeAbajo(aviso, alDeshacer, Modifier.fillMaxWidth())
        FilaDeFlotantes(
            { BotonDePapelera(enPapelera, alAbrirPapelera) },
            { if (!soloLectura) BotonFlotante(stringResource(R.string.hoy_cargar), alCargarGasto) },
            { if (!soloLectura && alAbrirAsistente != null) CirculoFlotante("✨", stringResource(R.string.asistente_titulo), alAbrirAsistente) },
        )
    }
}

/**
 * La papelera a la izquierda, el asistente a la derecha y el de cargar centrado si no pisa ninguno de los dos lugares (se
 * reserva el de la derecha aunque no esté, para que no salte cuando aparece). Si no entra (letra grande, pantalla
 * angosta), ocupa lo que queda; sin asistente, hasta el borde.
 */
@Composable
private fun FilaDeFlotantes(papelera: @Composable () -> Unit, cargar: @Composable () -> Unit, asistente: @Composable () -> Unit) {
    Layout(contents = listOf(papelera, cargar, asistente), modifier = Modifier.fillMaxWidth()) { (unos, otros, derecha), limites ->
        val libre = limites.copy(minWidth = 0, minHeight = 0)
        val p = unos.first().measure(libre)
        val a = derecha.firstOrNull()?.measure(libre)
        val separacion = 4.dp.roundToPx()
        val ancho = limites.maxWidth
        val natural = otros.firstOrNull()?.maxIntrinsicWidth(limites.maxHeight) ?: 0
        val centrado = (ancho - natural) / 2 >= p.width + separacion
        val ocupadoADerecha = a?.let { it.width + separacion } ?: 0
        // sin lugar (una medición con ancho cero, al girar) queda en cero, nunca negativo
        val resto = (ancho - p.width - separacion * 2 - ocupadoADerecha).coerceAtLeast(0)
        // con el asistente y sin lugar para «Cargar gasto» en una línea, los redondos suben y el de cargar usa todo el ancho
        if (a != null && !centrado && natural > resto && otros.isNotEmpty()) {
            val grande = otros.first().measure(libre.copy(minWidth = ancho, maxWidth = ancho))
            val arriba = maxOf(p.height, a.height)
            return@Layout layout(ancho, arriba + separacion + grande.height) {
                p.placeRelative(0, 0)
                a.placeRelative(ancho - a.width, 0)
                grande.placeRelative(0, arriba + separacion)
            }
        }
        val b = otros.firstOrNull()?.measure(if (centrado) libre else libre.copy(minWidth = resto, maxWidth = resto))
        val alto = maxOf(p.height, b?.height ?: 0, a?.height ?: 0)
        layout(ancho, alto) {
            p.placeRelative(0, (alto - p.height) / 2)
            b?.placeRelative(if (centrado) (ancho - b.width) / 2 else ancho - b.width - ocupadoADerecha, (alto - b.height) / 2)
            a?.placeRelative(ancho - a.width, (alto - a.height) / 2)
        }
    }
}

/** El acceso a la papelera, con cuántos gastos tiene. */
@Composable
private fun BotonDePapelera(cuantos: Int, alTocar: () -> Unit) {
    val descripcion = if (cuantos > 0) pluralStringResource(R.plurals.papelera_con_gastos, cuantos, cuantos) else stringResource(R.string.papelera_titulo)
    CirculoFlotante("🗑", descripcion, alTocar, cuantos)
}
