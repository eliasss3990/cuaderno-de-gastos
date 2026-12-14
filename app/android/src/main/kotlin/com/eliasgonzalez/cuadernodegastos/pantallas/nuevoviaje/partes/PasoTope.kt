// Paso 2 del nuevo viaje: el tope por moneda (con el promedio diario que sugiere), el efectivo inicial y los objetivos.
package com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.partes

import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.HorizontalDivider
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.TarjetaDestacada
import com.eliasgonzalez.cuadernodegastos.dominio.base.prefijo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.AccionesDeNuevoViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.MonedaElegible
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.NuevoViajeEstado
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

private val tamanoDelPromedio = 22.sp

@Composable
fun PasoTope(estado: NuevoViajeEstado, acciones: AccionesDeNuevoViaje) {
    val elegidas = estado.monedas.filter { it.elegida }
    Tarjeta(titulo = stringResource(R.string.nuevo_tope_titulo)) {
        Text(stringResource(R.string.nuevo_tope_incluye) + " " + stringResource(if (estado.editando) R.string.plan_tope_opcional else R.string.nuevo_opcional), style = Tema.texto.cuerpo.copy(fontSize = 14.sp), color = Tema.colores.apagado, modifier = Modifier.padding(bottom = Tema.espacios.s))
        Montos(elegidas, estado.topes, acciones.alCambiarTope)
    }
    if (estado.promedios.isNotEmpty()) {
        TarjetaDestacada {
            val claro = Tema.colores.superficie
            Text(stringResource(R.string.nuevo_promedio_titulo, estado.dias ?: 0), style = Tema.texto.etiqueta, color = claro, modifier = Modifier.semantics { heading() })
            estado.promedios.forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider(Modifier.padding(top = Tema.espacios.s), color = claro.copy(alpha = 0.3f))
                Column(Modifier.fillMaxWidth().padding(top = Tema.espacios.s), horizontalAlignment = Alignment.End) {
                    Text(p.monto, style = Tema.texto.grande.copy(fontSize = tamanoDelPromedio), color = claro)
                    Text(p.cuenta, style = Tema.texto.chico, color = claro)
                }
            }
        }
    }
    Tarjeta(titulo = stringResource(if (estado.editando) R.string.plan_efectivo_titulo else R.string.nuevo_efectivo_titulo)) {
        Montos(elegidas, estado.efectivo, acciones.alCambiarEfectivo)
    }
    CampoDeTexto(stringResource(R.string.nuevo_objetivos), estado.objetivos, acciones.alCambiarObjetivos, unaLinea = false, lineasMinimas = 3)
}

/** Un campo por moneda, rotulado con su nombre y con el símbolo delante; sin decimales, el teclado es solo de números. */
@Composable
private fun Montos(monedas: List<MonedaElegible>, valores: Map<String, String>, alCambiar: (String, String) -> Unit) {
    // con letra grande un monto largo no entra en media pantalla: uno debajo del otro
    val apilar = LocalDensity.current.fontScale >= 1.3f
    val campo = @Composable { m: MonedaElegible, donde: Modifier ->
            CampoDeTexto(
                m.nombre, valores[m.moneda.codigo].orEmpty(), { alCambiar(m.moneda.codigo, it) }, donde,
                teclado = if (m.moneda.decimales == 0) KeyboardType.Number else KeyboardType.Decimal,
                prefijo = { Text("${m.moneda.prefijo} ", style = Tema.texto.valorDeCampo, color = Tema.colores.apagado) },
                accion = ImeAction.Next,
            )
    }
    if (apilar) {
        Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) { for (m in monedas) campo(m, Modifier.fillMaxWidth()) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) { for (m in monedas) campo(m, Modifier.weight(1f)) }
    }
}
