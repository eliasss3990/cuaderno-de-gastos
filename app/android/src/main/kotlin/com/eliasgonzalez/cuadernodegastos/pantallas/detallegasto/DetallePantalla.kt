// El detalle de un gasto: el monto, qué fue y sus datos; desde acá se edita o se manda a la papelera.
package com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto

import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.AccionesDeComprobantes
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.TarjetaDeComprobantes
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.colorDe
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.AvisoBreve
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDeDetalle(
    val alVolver: () -> Unit = {},
    val alEditar: () -> Unit = {},
    val alDuplicar: () -> Unit = {},
    val alVerHistorial: () -> Unit = {},
    val alEnviarAPapelera: () -> Unit = {},
    val alRestaurar: () -> Unit = {},
    val alVerEnElMapa: (String) -> Unit = {},
    val alCambiarUbicacion: () -> Unit = {},
    val alQuitarUbicacion: () -> Unit = {},
    val alVerComprobantes: (List<String>) -> Unit = {},
    val alAbrirComprobante: (String) -> Unit = {},
    val alQuitarComprobante: (String) -> Unit = {},
    val alAgregarComprobante: (android.net.Uri, java.io.File?) -> Unit = { _, _ -> },
    val alDescartarErrorDeComprobante: () -> Unit = {},
    val alRomperseLaMiniatura: (String) -> Unit = {},
    val alGuardarComoAtajo: (String) -> Unit = {},
)

@Composable
fun DetallePantalla(estado: DetalleEstado, acciones: AccionesDeDetalle, accion: EstadoDeAccion = EstadoDeAccion.LISTA, fallo: FalloDeDetalle? = null, aviso: String? = null, soloLectura: Boolean = false, errorDeComprobante: Int? = null, trabajando: Boolean = false, mensajeDeAtajo: Int? = null, sePuedeDuplicar: Boolean = true) {
    // mientras se manda a la papelera o se restaura no se edita (y el botón de la acción queda "…ando")
    val enviando = accion.ocupada
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.detalle_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        if (estado.noSePudoLeer) {
            Text(
                stringResource(R.string.no_se_pudo_leer), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
            return@Column
        }
        if (estado.noExiste) {
            Text(
                stringResource(R.string.detalle_no_existe), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
            return@Column
        }
        if (estado.cargando) return@Column
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            // el monto y qué fue, leídos juntos
            Column(Modifier.fillMaxWidth().padding(top = Tema.espacios.s).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                IconoRedondo(estado.emoji, colorDe(estado.fondo), tamano = 72.dp)
                // un monto largo achica la letra para entrar en un renglón (como al cargarlo)
                BasicText(
                    estado.monto, maxLines = 1, softWrap = false, modifier = Modifier.fillMaxWidth().padding(top = Tema.espacios.s),
                    style = TextStyle(fontWeight = FontWeight.Bold, color = Tema.colores.tinta, textAlign = TextAlign.Center),
                    autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 34.sp),
                )
                // con letra grande, cada parte en su renglón (sin un "·" colgando al final)
                if (estado.subtitulo.isNotEmpty()) {
                    val partes = if (LocalDensity.current.fontScale >= 1.3f) estado.subtitulo.split("\u00A0· ") else listOf(estado.subtitulo)
                    for (p in partes) Text(p, style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
                }
                if (estado.pendiente) Text(stringResource(if (soloLectura) R.string.copia_no_subido else R.string.detalle_sin_enviar), style = Tema.texto.etiqueta, color = Tema.colores.aviso, modifier = Modifier.padding(top = Tema.espacios.xs))
            }
            if (estado.enPapelera) {
                Text(stringResource(R.string.detalle_en_papelera), style = Tema.texto.cuerpo, color = Tema.colores.error, textAlign = TextAlign.Center)
            }
            if (estado.enPapelera && fallo == FalloDeDetalle.RESTAURAR) {
                Text(stringResource(R.string.detalle_no_se_pudo_restaurar), style = Tema.texto.aviso, color = Tema.colores.error, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
            }
            Tarjeta {
                // con letra grande la etiqueta va arriba y el valor debajo (lado a lado se parte en zigzag)
                val apilar = LocalDensity.current.fontScale >= 1.3f
                estado.datos.forEachIndexed { i, d ->
                    // un valor largo (que iría en dos renglones alineado a la derecha) también va debajo de su etiqueta
                    if (apilar || d.valor.length > 28) {
                        Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {}) {
                            Text(d.etiqueta, style = Tema.texto.cuerpo, color = Tema.colores.etiqueta)
                            Text(d.valor, style = Tema.texto.cuerpo, color = Tema.colores.tinta)
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {},
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m),
                        ) {
                            Text(d.etiqueta, style = Tema.texto.cuerpo, color = Tema.colores.etiqueta)
                            Text(d.valor, style = Tema.texto.cuerpo, color = Tema.colores.tinta, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        }
                    }
                    if (i < estado.datos.lastIndex || estado.nota != null) HorizontalDivider(color = Tema.colores.linea)
                }
                // la nota puede ser larga: la etiqueta arriba y el texto debajo, a todo el ancho
                estado.nota?.let {
                    Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s).semantics(mergeDescendants = true) {}) {
                        Text(stringResource(R.string.gasto_nota), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta, modifier = Modifier.padding(bottom = Tema.espacios.xs))
                        Text(it, style = Tema.texto.cuerpo, color = Tema.colores.tinta)
                    }
                }
            }
            // en la papelera o en una copia solo se mira
            val editable = !estado.enPapelera && !soloLectura
            if (estado.ubicacion != null || editable) TarjetaDeUbicacion(estado.ubicacion, editable && !enviando, acciones)
            // los comprobantes los ve cualquiera; agregar y quitar, solo quien puede editar
            if (estado.comprobantes.isNotEmpty() || editable) TarjetaDeComprobantes(
                estado.comprobantes, editable && !enviando, trabajando, errorDeComprobante,
                AccionesDeComprobantes(acciones.alVerComprobantes, acciones.alAbrirComprobante, acciones.alQuitarComprobante, acciones.alAgregarComprobante, acciones.alRomperseLaMiniatura),
            )
            // un gasto que se repite: un toque desde Hoy lo registra de nuevo
            if (editable && !enviando) TarjetaDeAtajo(estado.nombreDeAtajo, mensajeDeAtajo, acciones.alGuardarComoAtajo)
            // la papelera, lejos de la acción de abajo (así un toque de más no la manda)
            if (!estado.enPapelera && !soloLectura) {
                if (fallo == FalloDeDetalle.PAPELERA) {
                    Text(
                        stringResource(R.string.detalle_no_se_pudo), style = Tema.texto.aviso, color = Tema.colores.error,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                BotonDePeligro(
                    stringResource(R.string.detalle_a_la_papelera), acciones.alEnviarAPapelera, Modifier.fillMaxWidth().padding(top = Tema.espacios.l),
                    accion = accion, textoEnCurso = stringResource(R.string.detalle_enviando),
                )
            }
            Spacer(Modifier.height(Tema.espacios.l))
        }
        // en la papelera, lo único que se hace es restaurarlo (no se edita)
        if (estado.enPapelera && !soloLectura) {
            Column(Modifier.padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.s)) {
                BotonPrincipal(stringResource(R.string.detalle_restaurar), acciones.alRestaurar, Modifier.fillMaxWidth(), accion = accion, textoEnCurso = stringResource(R.string.detalle_restaurando))
            }
        }
        // abajo, la acción frecuente: editar (mientras se manda a la papelera no se edita: el gasto se va)
        if (!estado.enPapelera && !soloLectura) {
            Column(Modifier.padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.s), verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                // el mismo movimiento que el aviso de abajo de Hoy y Gastos
                var ultimo by remember { mutableStateOf("") }
                if (aviso != null) ultimo = aviso
                androidx.compose.animation.AnimatedVisibility(aviso != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                    Box(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) { AvisoBreve(ultimo) }
                }
                BotonPrincipal(stringResource(R.string.detalle_editar_boton), { if (!enviando) acciones.alEditar() }, Modifier.fillMaxWidth(), habilitado = !enviando)
                // con el viaje cerrado no se carga nada nuevo
                if (sePuedeDuplicar && !enviando) BotonSecundario(stringResource(R.string.detalle_duplicar_boton), acciones.alDuplicar, Modifier.fillMaxWidth())
                // quién cambió qué y cuándo: se puede ver siempre, también en un viaje cerrado
                if (!enviando) BotonSecundario(stringResource(R.string.historial_ver), acciones.alVerHistorial, Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaDeUbicacion(u: UbicacionEnPantalla?, editable: Boolean, acciones: AccionesDeDetalle) {
    var quitando by rememberSaveable { mutableStateOf(false) }
    Tarjeta {
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
            Text(stringResource(R.string.detalle_ubicacion), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta)
            val detalle = if (u == null) stringResource(R.string.ubicacion_sin) else u.detalle ?: stringResource(R.string.ubicacion_a_mano)
            Text(detalle, style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.l)) {
            if (u != null) BotonDeTexto(stringResource(R.string.lugares_mapa)) { acciones.alVerEnElMapa(u.enElMapa) }
            if (editable) BotonDeTexto(stringResource(if (u == null) R.string.ubicacion_agregar else R.string.ubicacion_cambiar), acciones.alCambiarUbicacion)
            if (editable && u != null) BotonDeTexto(stringResource(R.string.ubicacion_quitar)) { quitando = true }
        }
    }
    if (quitando) {
        DialogoDeConfirmar(
            stringResource(R.string.ubicacion_quitar_titulo), stringResource(R.string.ubicacion_quitar_texto),
            seguir = stringResource(R.string.confirmar_conservar), salir = stringResource(R.string.ubicacion_quitar),
            alSeguir = { quitando = false },
            alSalir = {
                quitando = false
                acciones.alQuitarUbicacion()
            },
        )
    }
}

@Composable
private fun BotonDeTexto(texto: String, alTocar: () -> Unit) {
    TextButton(alTocar, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(end = Tema.espacios.s)) {
        Text(texto, style = Tema.texto.fuerte, color = Tema.colores.principal)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno {
    DetallePantalla(
        DetalleEstado(
            cargando = false, emoji = "🍽️", fondo = "#FDE3D3", monto = "R$ 137,50", subtitulo = "Almuerzo en familia · Comida",
            datos = listOf(DatoDelGasto("Quién", "🦁 Papá"), DatoDelGasto("Cuándo", "Jue 18 feb · 13:48"), DatoDelGasto("Lugar", "Restaurante Do Porto"), DatoDelGasto("Pago", "Crédito · Visa de Papá")),
        ),
        AccionesDeDetalle(),
    )
}
