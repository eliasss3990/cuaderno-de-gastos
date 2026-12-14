// Los selectores de moneda y de forma de pago: los mismos chips, con los mismos textos, en todos los formularios.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.eliasgonzalez.cuadernodegastos.dominio.base.prefijo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.AccionDeTexto
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeOpcion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** Una moneda que se puede elegir, con el texto con que se muestra («₲ Guaraní»). */
data class OpcionDeMoneda(val codigo: String, val texto: String)

/** La moneda tal como se ofrece en todos los selectores. */
fun opcionDeMoneda(m: Moneda) = OpcionDeMoneda(m.codigo, "${m.prefijo} ${Formatos.nombreDeMoneda(m.codigo)}")

/** Elegir la moneda (no se muestra con una sola: no hay qué elegir). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectorDeMoneda(monedas: List<OpcionDeMoneda>, elegida: String, alElegir: (String) -> Unit, aLoAncho: Boolean = false) {
    if (monedas.size < 2) return
    if (aLoAncho) {
        // sobre el monto: chips iguales que se reparten todo el ancho
        Row(Modifier.fillMaxWidth().semantics { selectableGroup() }, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            for (m in monedas) ChipDeOpcion(m.texto, m.codigo == elegida, { alElegir(m.codigo) }, Modifier.weight(1f), llenar = true)
        }
    } else {
        FlowRow(Modifier.fillMaxWidth().semantics { selectableGroup() }, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            for (m in monedas) ChipDeOpcion(m.texto, m.codigo == elegida, { alElegir(m.codigo) })
        }
    }
}

/** Elegir cómo se pagó; tocar el elegido lo saca. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectorDePago(elegido: String?, alElegir: (String) -> Unit, plegado: Boolean = false) {
    var todas by rememberSaveable { mutableStateOf(false) }
    // plegado: los 4 más comunes a la vista y el resto tras «Otras formas» (el elegido se ve siempre)
    val ofrecidas = if (!plegado || todas) METODOS_DE_PAGO else METODOS_DE_PAGO.take(4) + METODOS_DE_PAGO.drop(4).filter { it.codigo == elegido }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        for (p in ofrecidas) ChipDeOpcion(p.texto, p.codigo == elegido, { alElegir(p.codigo) }, desmarcable = true)
        if (plegado && !todas) AccionDeTexto(stringResource(R.string.pago_otras_formas), Icons.Filled.KeyboardArrowDown) { todas = true }
    }
}
