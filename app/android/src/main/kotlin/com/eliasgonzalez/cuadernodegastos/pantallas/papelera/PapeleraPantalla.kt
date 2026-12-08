// La papelera: lo borrado a mano, de todos; cada gasto se restaura o se elimina para siempre, y se puede vaciar.
package com.eliasgonzalez.cuadernodegastos.pantallas.papelera

import androidx.compose.foundation.lazy.rememberLazyListState
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.itemCargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.LocalSoloLectura
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.sinCorte
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IndicadorDeSincronizacion
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.LaunchedEffect
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ConPestanasDelViaje
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeAbajo
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FilaDeGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.GastoEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDePapelera(
    val alVolver: () -> Unit = {},
    val alAbrirGasto: (String) -> Unit = {},
    val alRestaurar: (String) -> Unit = {},
    val alEliminar: (String) -> Unit = {},
    val alVaciar: (List<String>) -> Unit = {},
    val alDeshacer: () -> Unit = {},
    val alIrA: (Int) -> Unit = {},
)

/** Lo que se está confirmando: el id de un gasto, o [VACIAR]. */
private const val VACIAR = "*"

/** Desde el borde de la lista hasta el texto de una fila (el ícono y su separación). */
private val sangria = 54.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PapeleraPantalla(
    estado: PapeleraEstado,
    acciones: AccionesDePapelera,
    enCurso: Set<String> = emptySet(),
    vaciando: EstadoDeAccion = EstadoDeAccion.LISTA,
    aviso: AvisoDeGastos? = null,
    /** La pestaña desde la que se entró (0 Hoy, 1 Gastos). */
    desde: Int = 1,
    soloLectura: Boolean = false,
) = CompositionLocalProvider(LocalSoloLectura provides soloLectura) {
    var confirmando by rememberSaveable { mutableStateOf<String?>(null) }
    // lo que había al pedir vaciar: se elimina eso, no lo que llegue mientras se decide
    var aVaciar by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val presentes = estado.gastos.map { it.fila.id }.toSet()
    // si lo que se confirmaba ya no está, se cierra de verdad (que no reaparezca si vuelve)
    LaunchedEffect(presentes, estado.cargando) {
        val p = confirmando ?: return@LaunchedEffect
        if (!estado.cargando && (if (p == VACIAR) aVaciar.none { it in presentes } else p !in presentes)) confirmando = null
    }
    ConPestanasDelViaje(desde, acciones.alIrA, Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        // con letra grande en pantalla angosta el indicador va debajo: al lado, el título se corta
        val ancho = LocalConfiguration.current.screenWidthDp
        val letra = LocalDensity.current.fontScale
        val indicadorDebajo = (ancho < 600 && letra >= 1.3f) || (ancho < 360 && letra >= 1.15f)
        BarraSuperior(stringResource(R.string.papelera_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver) {
            if (!indicadorDebajo && !soloLectura) IndicadorDeSincronizacion(estado.sincronizacion, estado.tono)
        }
        if (indicadorDebajo && !soloLectura) {
            Box(Modifier.fillMaxWidth().padding(horizontal = Tema.espacios.l).padding(bottom = Tema.espacios.xs), contentAlignment = Alignment.CenterEnd) {
                IndicadorDeSincronizacion(estado.sincronizacion, estado.tono)
            }
        }
        val listo = rememberCuerpoListo()
        val desplazamiento = rememberLazyListState()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (estado.cargando || !listo) Cargando() else LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l), state = desplazamiento) {
                if (estado.noSePudoLeer) {
                    item { Vacio(stringResource(R.string.no_se_pudo_leer)) }
                } else if (!estado.cargando && estado.gastos.isEmpty()) {
                    item { Vacio(stringResource(R.string.papelera_vacia)) }
                } else if (!estado.cargando) {
                    item { Text(stringResource(if (soloLectura) R.string.copia_papelera else R.string.papelera_explica), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta, modifier = Modifier.padding(bottom = Tema.espacios.s)) }
                    items(estado.gastos, key = { it.fila.id }) { g ->
                        val ocupado = g.fila.id in enCurso || vaciando.ocupada
                        Column(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null).fillMaxWidth()) {
                            FilaDeGasto(g.fila, ultima = true) { acciones.alAbrirGasto(g.fila.id) }
                            // alineado con el texto de la fila
                            g.borradoPor?.let { Text(stringResource(R.string.papelera_borrado_por, it), style = Tema.texto.chico, color = Tema.colores.apagado, modifier = Modifier.padding(start = sangria)) }
                            if (!soloLectura) FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m), modifier = Modifier.padding(vertical = Tema.espacios.xs)) {
                                ChipDeAccion(stringResource(R.string.detalle_restaurar), { acciones.alRestaurar(g.fila.id) }, habilitado = !ocupado)
                                TextButton(onClick = { confirmando = g.fila.id }, enabled = !ocupado, contentPadding = PaddingValues(horizontal = Tema.espacios.xs), modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.papelera_eliminar), style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.SemiBold), color = if (ocupado) Tema.colores.apagado else Tema.colores.error)
                                }
                            }
                            HorizontalDivider(color = Tema.colores.linea)
                        }
                    }
                    item { Spacer(Modifier.height(Tema.espacios.l)) }
                }
            }
        }
        // debajo de la lista, no encima: no tapa ningún gasto, mida lo que mida
        AvisoDeAbajo(aviso, acciones.alDeshacer, Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = Tema.espacios.l).padding(top = Tema.espacios.s))
        // fijo abajo, donde en Hoy y Gastos está el botón de cargar (mismo alto y misma distancia al borde)
        val hayQueVaciar = !soloLectura && !estado.cargando && estado.gastos.isNotEmpty()
        // sin ese botón, el aviso necesita su propio margen hasta la barra
        if (!hayQueVaciar && aviso != null) Spacer(Modifier.height(Tema.espacios.l))
        if (hayQueVaciar) {
            BotonDePeligro(
                stringResource(R.string.papelera_vaciar), { aVaciar = estado.gastos.map { it.fila.id }; confirmando = VACIAR },
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = Tema.espacios.l)
                    .padding(top = Tema.espacios.s, bottom = Tema.espacios.l).heightIn(min = 60.dp),
                accion = vaciando, textoEnCurso = stringResource(R.string.papelera_vaciando),
            )
        }
    }
    // en la copia no queda ningún diálogo de borrar abierto
    val pedido = confirmando.takeUnless { soloLectura }
    // si lo que se confirmaba ya no está (otro celular lo restauró o lo eliminó), el diálogo se va solo
    val gasto = estado.gastos.firstOrNull { it.fila.id == pedido }
    val vaciables = aVaciar.filter { it in presentes }
    if (pedido == VACIAR && vaciables.isNotEmpty()) {
        DialogoDeConfirmar(
            stringResource(R.string.papelera_vaciar_titulo), pluralStringResource(R.plurals.papelera_vaciar_texto, vaciables.size, vaciables.size),
            stringResource(R.string.cancelar), stringResource(R.string.papelera_vaciar_si),
            alSeguir = { confirmando = null }, alSalir = { confirmando = null; acciones.alVaciar(vaciables) },
        )
    } else if (gasto != null) {
        DialogoDeConfirmar(
            stringResource(R.string.papelera_eliminar_titulo), stringResource(R.string.papelera_eliminar_texto, gasto.fila.titulo, gasto.fila.monto.sinCorte()),
            stringResource(R.string.cancelar), stringResource(R.string.papelera_eliminar),
            alSeguir = { confirmando = null }, alSalir = { confirmando = null; acciones.alEliminar(gasto.fila.id) },
        )
    }
}

@Composable
private fun Vacio(texto: String) =
    Text(texto, style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno {
    PapeleraPantalla(
        PapeleraEstado(cargando = false, gastos = listOf(BorradoEnPantalla(GastoEnPantalla("1", "🍽️", "#FDE3D3", "Helado", null, "🐢 Nico · Mié 17 feb", "R$ 8,00", "BRL", false), "🦁 Papá"))),
        AccionesDePapelera(),
    )
}
