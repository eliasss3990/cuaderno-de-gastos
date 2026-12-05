// Lo que flota abajo de Hoy y de Gastos: el aviso y, debajo, el botón de cargar con la papelera a su izquierda.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonFlotante
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Lo que cada lista deja libre al final para que los botones no tapen el último gasto. */
@Composable
fun espacioBajoLosBotones(): Dp = if (LocalDensity.current.fontScale >= 1.3f) 136.dp else 96.dp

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
) {
    // el aviso va arriba de los botones, midan lo que midan (no los tapa); en pantallas anchas, junto a la lista
    Column(
        modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l).padding(bottom = Tema.espacios.l),
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
    ) {
        AvisoDeAbajo(aviso, alDeshacer, Modifier.fillMaxWidth())
        PapeleraYCargar(
            { BotonDePapelera(enPapelera, alAbrirPapelera) },
            { if (!soloLectura) BotonFlotante(stringResource(R.string.hoy_cargar), alCargarGasto) },
        )
    }
}

/** El de cargar centrado si no pisa la papelera; si no entra (letra grande, pantalla angosta), ocupa lo que queda. */
@Composable
private fun PapeleraYCargar(papelera: @Composable () -> Unit, cargar: @Composable () -> Unit) {
    Layout(contents = listOf(papelera, cargar), modifier = Modifier.fillMaxWidth()) { (unos, otros), limites ->
        val libre = limites.copy(minWidth = 0, minHeight = 0)
        val p = unos.first().measure(libre)
        val separacion = 4.dp.roundToPx()
        val ancho = limites.maxWidth
        val natural = otros.firstOrNull()?.maxIntrinsicWidth(limites.maxHeight) ?: 0
        val centrado = (ancho - natural) / 2 >= p.width + separacion
        // sin lugar (una medición con ancho cero, al girar) queda en cero, nunca negativo
        val resto = (ancho - p.width - separacion * 2).coerceAtLeast(0)
        val b = otros.firstOrNull()?.measure(if (centrado) libre else libre.copy(minWidth = resto, maxWidth = resto))
        val alto = maxOf(p.height, b?.height ?: 0)
        layout(ancho, alto) {
            p.placeRelative(0, (alto - p.height) / 2)
            b?.placeRelative(if (centrado) (ancho - b.width) / 2 else ancho - b.width, (alto - b.height) / 2)
        }
    }
}

/** El acceso a la papelera: un círculo chico, aparte de la acción principal, con cuántos gastos tiene. */
@Composable
private fun BotonDePapelera(cuantos: Int, alTocar: () -> Unit, modifier: Modifier = Modifier) {
    val descripcion = if (cuantos > 0) pluralStringResource(R.plurals.papelera_con_gastos, cuantos, cuantos) else stringResource(R.string.papelera_titulo)
    Box(modifier.size(60.dp)) {
        Box(
            Modifier.align(Alignment.Center).size(52.dp).shadow(4.dp, CircleShape).clip(CircleShape)
                .background(Tema.colores.superficie).border(1.dp, Tema.colores.bordeDeCampo, CircleShape)
                .clickable(role = Role.Button, onClick = alTocar).semantics { contentDescription = descripcion },
            contentAlignment = Alignment.Center,
        ) {
            // el emoji no crece con la letra
            Text("🗑", fontSize = with(LocalDensity.current) { 22.dp.toSp() }, modifier = Modifier.clearAndSetSemantics {})
        }
        if (cuantos > 0) {
            Box(
                Modifier.align(Alignment.TopEnd).heightIn(min = 20.dp).size(if (cuantos > 99) 28.dp else 20.dp).background(Tema.colores.principal, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (cuantos > 99) "99+" else cuantos.toString(), color = Tema.colores.superficie,
                    fontSize = with(LocalDensity.current) { 12.dp.toSp() }, modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}
