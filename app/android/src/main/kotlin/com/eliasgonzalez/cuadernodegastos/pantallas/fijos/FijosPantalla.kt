// La lista de gastos fijos: el total por moneda (pagado y pendiente) y cada uno con su cuenta.
package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.MarcaDeEnvio
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.colorDe
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.AvisoBreve
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonFlotante
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Aviso
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun FijosPantalla(estado: FijosEstado, alVolver: () -> Unit, alNuevo: () -> Unit, alAbrir: (String) -> Unit, soloLectura: Boolean = false, alPagar: (String) -> Unit = {}, alDeshacer: () -> Unit = {}, cerrado: Boolean = false) {
    val listo = rememberCuerpoListo()
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.fijos_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = alVolver)
        // con el viaje cerrado los fijos se pueden ver pero no cambiar
        if (cerrado) Text(stringResource(R.string.fijos_cerrado), style = Tema.texto.aviso, color = Tema.colores.tintaDelAviso, modifier = Modifier.fillMaxWidth().background(Tema.colores.principalSuave).padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.s))
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            if (estado.noSePudoLeer) Text(stringResource(R.string.fijo_no_se_pudo_abrir), style = Tema.texto.cuerpo, color = Tema.colores.apagado)
            if (estado.cargando || !listo) Cargando()
            if (!estado.cargando && listo && !estado.noSePudoLeer) {
                if (estado.fijos.isEmpty()) {
                    Text(stringResource(R.string.fijos_vacio), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp))
                } else {
                    Tarjeta(titulo = stringResource(R.string.fijos_total)) {
                        estado.totales.forEachIndexed { i, t ->
                            Column(Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else Tema.espacios.m).semantics(mergeDescendants = true) {}) {
                                Text(t.total, style = Tema.texto.grande, color = Tema.colores.tinta)
                                Text(stringResource(R.string.fijos_pagado, t.pagado), style = Tema.texto.aviso, color = Tema.colores.apagado)
                                t.pendiente?.let { Text(stringResource(R.string.fijos_pendiente, it), style = Tema.texto.aviso, color = Tema.colores.tinta) }
                            }
                        }
                    }
                    Aviso(null, { Text(stringResource(R.string.fijos_explica), style = Tema.texto.aviso, color = Tema.colores.tintaDelAviso) })
                    Tarjeta {
                        estado.fijos.forEachIndexed { i, f ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .let { if (soloLectura) it else it.clickable(role = Role.Button) { alAbrir(f.id) } }
                                    .semantics(mergeDescendants = true) {}.padding(Tema.espacios.s),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                              IconoRedondo(f.emoji, colorDe(f.fondo))
                              Column(Modifier.weight(1f).padding(start = Tema.espacios.m)) {
                                Text(f.nombre, style = Tema.texto.fuerte, color = Tema.colores.tinta)
                                Text(f.total, style = Tema.texto.monto, color = Tema.colores.tinta)
                                Text(stringResource(if (f.pagado) R.string.fijo_pagado else R.string.fijo_pendiente), style = Tema.texto.etiqueta, color = if (f.pagado) Tema.colores.bien else Tema.colores.aviso)
                                Text(f.cuenta, style = Tema.texto.aviso, color = Tema.colores.apagado)
                                f.detalle?.let { Text(it, style = Tema.texto.aviso, color = Tema.colores.apagado) }
                                MarcaDeEnvio(f.pendiente, f.rechazado)
                              }
                              // se puede tocar para editar
                              if (!soloLectura) Text("›", style = Tema.texto.grande, color = Tema.colores.apagado, modifier = Modifier.clearAndSetSemantics {})
                            }
                            // aparte de la fila: pagar es un toque, sin abrir el formulario
                            if (!soloLectura && !cerrado && !f.pagado) {
                                val descripcion = stringResource(R.string.fijo_marcar_pagado_de, f.nombre)
                                TextButton({ alPagar(f.id) }, Modifier.heightIn(min = 48.dp).semantics { contentDescription = descripcion }) {
                                    Text(stringResource(R.string.fijo_marcar_pagado), style = Tema.texto.fuerte, color = Tema.colores.principal)
                                }
                            }
                            if (i < estado.fijos.lastIndex) HorizontalDivider(color = Tema.colores.linea)
                        }
                    }
                }
            }
        }
        estado.aviso?.let { a ->
            Box(Modifier.fillMaxWidth().padding(horizontal = Tema.espacios.l)) {
                AvisoBreve(stringResource(a.texto, a.nombre), accion = if (a.seDeshace) stringResource(R.string.hoy_deshacer) else null, alTocarAccion = alDeshacer, salioMal = a.texto == R.string.fijo_no_se_pudo_marcar || a.texto == R.string.fijo_ya_no_esta)
            }
        }
        if (!soloLectura && !cerrado && !estado.cargando && !estado.noSePudoLeer) {
            Column(Modifier.fillMaxWidth().padding(Tema.espacios.l), horizontalAlignment = Alignment.CenterHorizontally) {
                BotonFlotante(stringResource(R.string.fijos_nuevo), alNuevo)
            }
        }
    }
}
