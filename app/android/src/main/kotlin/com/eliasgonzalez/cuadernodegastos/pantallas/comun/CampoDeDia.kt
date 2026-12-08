// El campo «día» (con «hoy» o «ayer» al lado) que abre el selector de fecha: lo comparten el gasto y el efectivo.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoParaElegir
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.ElegirFecha
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/**
 * [dia] y [hoy] son AAAA-MM-DD; [hasta] el último día que se puede elegir. [etiqueta], [pregunta] y [ayuda] dicen de qué es el día
 * (un gasto se «pagó», un movimiento de efectivo «pasó»).
 */
@Composable
fun CampoDeDia(dia: String, hoy: String, hasta: String?, etiqueta: String, pregunta: String, ayuda: String, alElegir: (String) -> Unit) {
    var eligiendo by rememberSaveable { mutableStateOf(false) }
    val ayer = runCatching { java.time.LocalDate.parse(hoy).minusDays(1).toString() }.getOrNull()
    val texto = Formatos.fechaLarga(dia) + when (dia) {
        hoy -> " " + stringResource(R.string.gasto_hoy_entre_parentesis)
        ayer -> " " + stringResource(R.string.gasto_ayer_entre_parentesis)
        else -> ""
    }
    // la ayuda pegada al día (es de ese campo, no del siguiente)
    Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
        CampoParaElegir(etiqueta, texto, { eligiendo = true }, icono = Icons.Outlined.DateRange)
        Text(ayuda, style = Tema.texto.chico.copy(fontSize = 14.sp), color = Tema.colores.apagado)
    }
    if (eligiendo) ElegirFecha(dia, stringResource(R.string.listo), null, { it?.let(alElegir) }, hasta = hasta, titulo = pregunta) { eligiendo = false }
}
