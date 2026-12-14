// Los selectores de moneda y de forma de pago: los mismos chips, con los mismos textos, en todos los formularios.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.eliasgonzalez.cuadernodegastos.dominio.base.prefijo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.eliasgonzalez.cuadernodegastos.R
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

/** Las formas de pago; tocar la elegida la desmarca. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectorDePago(elegido: String?, alElegir: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        for (p in METODOS_DE_PAGO) ChipDeOpcion(p.texto, p.codigo == elegido, { alElegir(p.codigo) }, desmarcable = true)
    }
}
