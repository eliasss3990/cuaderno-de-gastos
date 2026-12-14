// La pestaña Viaje: qué viaje es y la familia, con cómo está el celular de cada uno. Quien organiza invita y,
// tocando a alguien, le saca el celular o lo vuelve a invitar.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import androidx.compose.foundation.layout.Spacer
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.TarjetaDestacada
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.annotation.DrawableRes
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import androidx.compose.runtime.getValue
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.HojaDeApp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ConPestanasDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FranjaDeCopia
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.colorDe
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IconoRedondo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.IndicadorDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.AvisoBreve
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDeViaje(
    val alIrA: (Int) -> Unit = {},
    val alInvitar: () -> Unit = {},
    val alVolverAInvitar: (String) -> Unit = {},
    val alSacar: (String) -> Unit = {},
    val alActualizar: () -> Unit = {},
    val alSalirDeLaCopia: () -> Unit = {},
    val alEditarPlan: () -> Unit = {},
    val alVerFijos: () -> Unit = {},
    val alVerCategorias: () -> Unit = {},
    val alVerAtajos: () -> Unit = {},
    val alVerAjustes: () -> Unit = {},
    val alVerEstado: () -> Unit = {},
)

@Composable
private fun colorDelTono(t: Tono) = when (t) {
    Tono.BIEN -> Tema.colores.bien
    Tono.PENDIENTE -> Tema.colores.aviso
    Tono.MAL -> Tema.colores.error
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViajePantalla(estado: ViajeEstado, acciones: AccionesDeViaje, sacado: Sacado = Sacado.NADA, soloLectura: Boolean = false, seSumo: String? = null) {
    var abierto by rememberSaveable { mutableStateOf<String?>(null) }
    var preguntar by rememberSaveable { mutableStateOf(false) }
    var sacadoDe by rememberSaveable { mutableStateOf("") }
    val organiza = estado.soyOrganizador && !soloLectura
    val listo = rememberCuerpoListo()
    ConPestanasDelViaje(3, acciones.alIrA, Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.pestana_viaje)) {
            if (!soloLectura && estado.sincronizacion.isNotEmpty()) IndicadorDeSincronizacion(estado.sincronizacion, estado.tono)
        }
        if (soloLectura) FranjaDeCopia(acciones.alSalirDeLaCopia)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(Tema.espacios.l),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            if (estado.noSePudoLeer) {
                Text(stringResource(R.string.no_se_pudo_leer), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            if (estado.cargando || !listo) Cargando()
            if (!estado.cargando && listo && !estado.noSePudoLeer) {
                TarjetaDelViaje(estado, soloLectura, acciones.alVerEstado, acciones.alEditarPlan)
                if (sacado != Sacado.NADA && !soloLectura) {
                    Text(
                        when (sacado) {
                            Sacado.SACANDO -> stringResource(R.string.viaje_sacando)
                            Sacado.HECHO -> stringResource(R.string.viaje_sacado, sacadoDe)
                            Sacado.SIN_CONEXION -> stringResource(R.string.viaje_sacar_sin_conexion)
                            Sacado.INCIERTO -> stringResource(R.string.viaje_sacar_incierto)
                            else -> stringResource(R.string.viaje_sacar_fallo)
                        },
                        style = Tema.texto.aviso, color = if (sacado == Sacado.HECHO || sacado == Sacado.SACANDO) Tema.colores.bien else Tema.colores.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Familia(estado, organiza, soloLectura, acciones.alInvitar) { preguntar = false; abierto = it }
                if (!soloLectura && estado.sinFamilia != SinFamilia.NADA && estado.sinFamilia != SinFamilia.PIDIENDO) {
                    val probando = estado.sinFamilia == SinFamilia.PROBANDO
                    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(
                            stringResource(if (estado.sinFamilia == SinFamilia.FALLO) R.string.viaje_fallo else R.string.viaje_sin_conexion),
                            style = Tema.texto.aviso, color = Tema.colores.aviso,
                        )
                        TextButton(acciones.alActualizar, Modifier.heightIn(min = 48.dp), enabled = !probando) {
                            Text(stringResource(if (probando) R.string.viaje_probando else R.string.probar_de_nuevo), color = if (probando) Tema.colores.apagado else Tema.colores.principal)
                        }
                    }
                }
                Tarjeta {
                    val porPagar = if (estado.fijosPorPagar > 0) pluralStringResource(R.plurals.viaje_por_pagar, estado.fijosPorPagar, estado.fijosPorPagar) else null
                    FilaDeSeccion(R.drawable.ic_fijos, stringResource(R.string.fijos_titulo), porPagar, acciones.alVerFijos)
                    HorizontalDivider(color = Tema.colores.linea)
                    FilaDeSeccion(R.drawable.ic_categorias, stringResource(R.string.categorias_titulo), pluralStringResource(R.plurals.viaje_categorias, estado.categorias, estado.categorias), acciones.alVerCategorias)
                    HorizontalDivider(color = Tema.colores.linea)
                    FilaDeSeccion(R.drawable.ic_atajos, stringResource(R.string.atajos_titulo), pluralStringResource(R.plurals.viaje_atajos, estado.atajos, estado.atajos), acciones.alVerAtajos)
                    HorizontalDivider(color = Tema.colores.linea)
                    FilaDeSeccion(R.drawable.ic_ajustes, stringResource(R.string.ajustes_titulo), stringResource(R.string.ajustes_fila_detalle), acciones.alVerAjustes)
                }
            }
        }
        seSumo?.let {
            Box(Modifier.fillMaxWidth().padding(horizontal = Tema.espacios.l, vertical = Tema.espacios.s).semantics { liveRegion = LiveRegionMode.Polite }) {
                AvisoBreve(if (it.isEmpty()) stringResource(R.string.viaje_se_sumo_alguien) else stringResource(R.string.viaje_se_sumo, it))
            }
        }
    }
    val elegido = estado.integrantes.firstOrNull { it.id == abierto }
    if (elegido != null && !soloLectura) {
        HojaDeApp(alCerrar = { abierto = null }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Tema.espacios.l),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tema.espacios.s),
            ) {
                IconoRedondo(elegido.emoji, colorDe(elegido.color), tamano = 72.dp)
                Text(elegido.apodo, style = Tema.texto.grande, color = Tema.colores.tinta, textAlign = TextAlign.Center)
                val c = elegido.celular
                Text(
                    c?.let { detalle(it) } ?: stringResource(if (elegido.sinCelular) R.string.viaje_sin_celular else R.string.viaje_no_se_sabe),
                    style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center,
                )
                if (c != null) Text(c.estado, style = Tema.texto.etiqueta, color = colorDelTono(c.tono))
                // con el propio celular no: sacarlo lo dejaría afuera
                if (organiza && !elegido.soyYo) {
                    if (elegido.sinCelular) {
                        // con los 4 ocupados, un código no le serviría
                        if (estado.lleno) {
                            Text(stringResource(R.string.viaje_lleno_para, elegido.apodo), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta, textAlign = TextAlign.Center)
                        } else {
                            BotonSecundario(stringResource(R.string.viaje_volver_a_invitar), { abierto = null; acciones.alVolverAInvitar(elegido.id) }, Modifier.fillMaxWidth())
                        }
                    }
                    if (c != null) {
                        BotonDePeligro(stringResource(R.string.viaje_sacar, elegido.apodo), { if (sacado != Sacado.SACANDO) preguntar = true }, Modifier.fillMaxWidth())
                        Text(explicacionDeSacar(elegido), style = Tema.texto.chico, color = Tema.colores.apagado, textAlign = TextAlign.Center)
                    }
                } else if (!estado.soyOrganizador) {
                    Text(stringResource(R.string.viaje_solo_organizador), style = Tema.texto.chico, color = Tema.colores.apagado, textAlign = TextAlign.Center)
                }
            }
        }
        if (preguntar && elegido.celular != null) {
            DialogoDeConfirmar(
                stringResource(R.string.viaje_sacar_titulo, elegido.apodo),
                listOfNotNull(
                    explicacionDeSacar(elegido),
                    elegido.celular.pendientes.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.viaje_sacar_pierde, it, it) },
                ).joinToString(" "),
                stringResource(R.string.cancelar), stringResource(R.string.viaje_sacar_si),
                alSeguir = { preguntar = false },
                alSalir = { preguntar = false; abierto = null; sacadoDe = elegido.apodo; acciones.alSacar(elegido.celular.dispositivo) },
            )
        }
    }
}

/** Qué pasa al sacarlo y cómo se lo suma de nuevo, que depende de si sigue a la vista. */
@Composable
private fun explicacionDeSacar(i: IntegranteEnPantalla): String {
    val base = stringResource(R.string.viaje_sacar_explica)
    // con cambios sin enviar no se puede afirmar que no haya cargado gastos
    val despues = when {
        i.conGastos -> R.string.viaje_sacar_vuelve
        (i.celular?.pendientes ?: 0) > 0 -> return base
        else -> R.string.viaje_sacar_se_va
    }
    return base + " " + stringResource(despues)
}

/** Qué viaje es, en qué está (tocando se empieza, se cierra o se reabre) y su plan. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaDelViaje(estado: ViajeEstado, soloLectura: Boolean, alVerEstado: () -> Unit, alEditarPlan: () -> Unit) {
    val claro = Tema.colores.superficie
    TarjetaDestacada {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.Center) {
            Row(Modifier.align(Alignment.CenterVertically).background(claro.copy(alpha = 0.18f), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("●", style = Tema.texto.etiqueta, color = claro, modifier = Modifier.padding(end = 4.dp).clearAndSetSemantics {})
                Text(estado.situacion, style = Tema.texto.etiqueta, color = claro)
            }
            if (!soloLectura) AccionClara(stringResource(R.string.viaje_estado_titulo), alVerEstado)
        }
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
            Text(estado.nombre, style = Tema.texto.grande, color = claro)
            Text(estado.fechas, style = Tema.texto.cuerpo, color = claro)
        }
        // edita justo lo de arriba; lo puede corregir cualquiera de la familia
        if (!soloLectura) AccionClara(stringResource(R.string.plan_editar), alEditarPlan)
    }
}

@Composable
private fun AccionClara(texto: String, alTocar: () -> Unit) =
    Box(Modifier.heightIn(min = 48.dp).clip(Tema.formas.chip).clickable(role = Role.Button, onClick = alTocar), contentAlignment = Alignment.CenterStart) {
        Row {
            Text(texto, style = Tema.texto.fuerte, color = Tema.colores.superficie)
            // la flecha es decorativa: el lector de pantalla no la lee
            Text(" ›", style = Tema.texto.fuerte, color = Tema.colores.superficie, modifier = Modifier.clearAndSetSemantics {})
        }
    }

private const val POR_FILA = 4

/** La familia en horizontal (con letra grande, en lista); los que ya no tienen celular van aparte. */
@Composable
private fun Familia(estado: ViajeEstado, organiza: Boolean, soloLectura: Boolean, alInvitar: () -> Unit, alTocar: (String) -> Unit) {
    // en la copia de un viaje del que ya no se es parte no se dice nada de los celulares
    val todos = if (soloLectura) estado.integrantes.map { it.copy(celular = null, sinCelular = false) } else estado.integrantes
    val sin = if (soloLectura) SinFamilia.NADA else estado.sinFamilia
    val (fuera, dentro) = todos.partition { it.sinCelular }
    val enLista = LocalDensity.current.fontScale >= 1.3f
    Tarjeta(titulo = stringResource(R.string.viaje_familia)) {
        if (enLista) {
            dentro.forEachIndexed { n, i ->
                FilaDeIntegrante(i, sin, if (soloLectura) null else ({ alTocar(i.id) }))
                if (n < dentro.lastIndex) HorizontalDivider(color = Tema.colores.linea)
            }
        } else {
            for (fila in dentro.chunked(POR_FILA)) {
                Row(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.xs), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
                    for (i in fila) Persona(i, sin, if (soloLectura) null else ({ alTocar(i.id) }), Modifier.weight(1f))
                    // una segunda fila incompleta mantiene las columnas de la primera
                    if (dentro.size > POR_FILA) repeat(POR_FILA - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (fuera.isNotEmpty()) {
            Text(stringResource(R.string.viaje_ya_no_estan), style = Tema.texto.etiqueta, color = Tema.colores.apagado, modifier = Modifier.padding(top = Tema.espacios.m).semantics { heading() })
            fuera.forEachIndexed { n, i ->
                FilaDeIntegrante(i, sin, if (soloLectura) null else ({ alTocar(i.id) }))
                if (n < fuera.lastIndex) HorizontalDivider(color = Tema.colores.linea)
            }
        }
        when {
            organiza && estado.lleno -> Text(stringResource(R.string.viaje_lleno), style = Tema.texto.chico, color = Tema.colores.apagado)
            organiza -> BotonSecundario(stringResource(R.string.viaje_invitar), alInvitar, Modifier.fillMaxWidth().padding(top = Tema.espacios.s))
            !soloLectura -> Text(stringResource(R.string.viaje_solo_organizador), style = Tema.texto.chico, color = Tema.colores.apagado)
        }
    }
}

@Composable
private fun Persona(i: IntegranteEnPantalla, sin: SinFamilia, alTocar: (() -> Unit)?, modifier: Modifier) {
    val c = i.celular
    val tono = c?.let { colorDelTono(it.tono) } ?: Tema.colores.linea
    Column(
        modifier.clip(Tema.formas.campo)
            .let { if (alTocar != null) it.clickable(role = Role.Button, onClick = alTocar) else it.semantics(mergeDescendants = true) {} }
            .padding(horizontal = 2.dp, vertical = Tema.espacios.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.border(3.dp, tono, CircleShape).padding(3.dp)) { IconoRedondo(i.emoji, colorDe(i.color), tamano = 50.dp) }
        Text(i.apodo, style = Tema.texto.fuerte, color = Tema.colores.tinta, textAlign = TextAlign.Center)
        if (i.organizador) Text(stringResource(R.string.viaje_organiza), style = Tema.texto.chico, color = Tema.colores.principal)
        if (c != null) {
            for (dato in listOf(c.nombre, c.visto).filter { it.isNotEmpty() }) Text(dato, style = Tema.texto.chico, color = Tema.colores.apagado, textAlign = TextAlign.Center)
            Text(c.estado, style = Tema.texto.etiqueta, color = colorDelTono(c.tono), textAlign = TextAlign.Center)
        } else if (sin == SinFamilia.SIN_CONEXION || sin == SinFamilia.FALLO) {
            Text(stringResource(R.string.viaje_no_se_sabe), style = Tema.texto.chico, color = Tema.colores.apagado, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun FilaDeIntegrante(i: IntegranteEnPantalla, sin: SinFamilia, alTocar: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .let { if (alTocar != null) it.clickable(role = Role.Button, onClick = alTocar) else it.semantics(mergeDescendants = true) {} }
            .padding(vertical = Tema.espacios.s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m),
    ) {
        IconoRedondo(i.emoji, colorDe(i.color))
        // el estado va debajo: al costado, con letra grande, apretaría el nombre
        Column(Modifier.weight(1f)) {
            Text(
                if (i.organizador) stringResource(R.string.viaje_nombre_organizador, i.apodo) else i.apodo,
                style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.Bold), color = Tema.colores.tinta,
            )
            val c = i.celular
            if (c != null) {
                Text(detalle(c), style = Tema.texto.chico, color = Tema.colores.apagado)
                Text(c.estado, style = Tema.texto.etiqueta, color = colorDelTono(c.tono))
            } else if (sin == SinFamilia.SIN_CONEXION || sin == SinFamilia.FALLO) {
                Text(stringResource(R.string.viaje_no_se_sabe), style = Tema.texto.chico, color = Tema.colores.apagado)
            }
        }
        if (alTocar != null) Box { Text("›", style = Tema.texto.grande, color = Tema.colores.apagado) }
    }
}

private fun detalle(c: CelularEnPantalla) = listOf(c.nombre, c.visto).filter { it.isNotEmpty() }.joinToString(" · ")

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno {
    ViajePantalla(
        ViajeEstado(
            cargando = false, nombre = "Brasil 2027", situacion = "En curso", fechas = "15 feb al 28 feb · día 4 de 14", soyOrganizador = true, sinFamilia = SinFamilia.NADA,
            integrantes = listOf(IntegranteEnPantalla("1", "Papá", "🦁", "#FFE2B8", true, true, CelularEnPantalla("d", "Poco X7", "este celular", "Al día", Tono.BIEN))),
        ),
        AccionesDeViaje(),
    )
}

/** Una entrada a otra pantalla del viaje, con un dato debajo. */
@Composable
private fun FilaDeSeccion(@DrawableRes icono: Int, nombre: String, dato: String?, alTocar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = alTocar).semantics(mergeDescendants = true) {}.padding(vertical = Tema.espacios.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icono), contentDescription = null, tint = Tema.colores.principal, modifier = Modifier.padding(end = Tema.espacios.m))
        Column(Modifier.weight(1f)) {
            Text(nombre, style = Tema.texto.fuerte, color = Tema.colores.tinta)
            dato?.let { Text(it, style = Tema.texto.aviso, color = Tema.colores.apagado) }
        }
        Text("›", style = Tema.texto.grande, color = Tema.colores.apagado, modifier = Modifier.clearAndSetSemantics {})
    }
}
