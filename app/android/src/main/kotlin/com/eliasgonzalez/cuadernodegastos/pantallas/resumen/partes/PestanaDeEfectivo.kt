// La pestaña Efectivo del Resumen: una tarjeta por moneda con su saldo y la lista de movimientos.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.eliasgonzalez.cuadernodegastos.pantallas.efectivo.TipoDeHoja
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.EfectivoEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.FilaDeMovimiento
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.TarjetaDeEfectivo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

fun LazyListScope.pestanaDeEfectivo(e: EfectivoEnPantalla, alAbrir: (TipoDeHoja, String?) -> Unit = { _, _ -> }, puedeCargar: Boolean = true, alAbrirMovimiento: (String) -> Unit = {}) {
    if (e.tarjetas.isEmpty()) {
        item(key = "sin-monedas") { Texto(stringResource(R.string.efectivo_sin_monedas)) }
        return
    }
    for (t in e.tarjetas) item(key = "efectivo:${t.codigo}") { TarjetaDeSaldo(t, if (puedeCargar) ({ alAbrir(TipoDeHoja.AJUSTAR, t.codigo) }) else null) }
    if (puedeCargar) item(key = "botones") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            BotonSecundario(stringResource(R.string.efectivo_cambie_plata), { alAbrir(TipoDeHoja.CAMBIO, null) }, Modifier.weight(1f))
            BotonSecundario(stringResource(R.string.efectivo_saque_cajero), { alAbrir(TipoDeHoja.RETIRO, null) }, Modifier.weight(1f))
        }
    }
    item(key = "movimientos-titulo") {
        Text(stringResource(R.string.efectivo_movimientos), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.semantics { heading() }.padding(top = Tema.espacios.s))
    }
    if (e.movimientos.isEmpty()) {
        item(key = "sin-movimientos") { Texto(stringResource(R.string.efectivo_sin_movimientos)) }
    } else {
        item(key = "movimientos") {
            Tarjeta {
                Column {
                    e.movimientos.forEachIndexed { i, f ->
                        if (i > 0) HorizontalDivider(color = Tema.colores.linea)
                        Movimiento(f, if (puedeCargar) ({ alAbrirMovimiento(f.id) }) else null)
                    }
                }
            }
        }
    }
}

@Composable
private fun Texto(t: String) {
    Text(t, style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = Tema.espacios.m, start = Tema.espacios.l, end = Tema.espacios.l))
}

@Composable
private fun TarjetaDeSaldo(t: TarjetaDeEfectivo, alAjustar: (() -> Unit)?) {
    Tarjeta {
        Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs), modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
            Text(t.titulo, style = Tema.texto.cuerpo, color = Tema.colores.apagado)
            // un saldo negativo se avisa en rojo: seguramente falta anotar un cambio, un retiro o un ajuste
            Text(t.saldo, style = Tema.texto.monto.copy(fontSize = Tema.texto.monto.fontSize * 1.6f), color = if (t.negativo) Tema.colores.error else Tema.colores.tinta, softWrap = false)
            Text(t.detalle, style = Tema.texto.aviso, color = Tema.colores.apagado)
            if (t.negativo) Text(stringResource(R.string.efectivo_negativo), style = Tema.texto.aviso, color = Tema.colores.error)
        }
        val descripcion = stringResource(R.string.efectivo_ajustar_de, t.titulo)
        alAjustar?.let { TextButton(it, Modifier.heightIn(min = 48.dp).semantics { contentDescription = descripcion }) { Text(stringResource(R.string.efectivo_ajustar), style = Tema.texto.fuerte, color = Tema.colores.principal) } }
    }
}

@Composable
private fun Movimiento(f: FilaDeMovimiento, alTocar: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).let { if (alTocar != null) it.clickable(role = Role.Button, onClickLabel = stringResource(R.string.efectivo_corregir), onClick = alTocar) else it }.padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
        Text(f.emoji, style = Tema.texto.grande, modifier = Modifier.clearAndSetSemantics {})
        Column(Modifier.weight(1f)) {
            Text(f.titulo, style = Tema.texto.fuerte, color = Tema.colores.tinta)
            Text(f.detalle, style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
        Text(f.cuando, style = Tema.texto.aviso, color = Tema.colores.apagado)
    }
}
