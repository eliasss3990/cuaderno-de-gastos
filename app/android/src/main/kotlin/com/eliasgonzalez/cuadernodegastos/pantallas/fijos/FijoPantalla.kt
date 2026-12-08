// El formulario de un gasto fijo: monto por unidad × cantidad, si ya se pagó y cómo.
package com.eliasgonzalez.cuadernodegastos.pantallas.fijos

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeBorrar
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.SelectorDePago
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.SelectorDeMoneda
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.TarjetaDeComprobantes
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.METODOS_DE_PAGO
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.TarjetaDeUbicacion
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.UbicacionEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeOpcion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeFijo(
    val alCerrar: () -> Unit = {},
    val alCambiarNombre: (String) -> Unit = {},
    val alElegirMoneda: (String) -> Unit = {},
    val alCambiarMonto: (String) -> Unit = {},
    val alCambiarCantidad: (String) -> Unit = {},
    val alUsarLosDias: () -> Unit = {},
    val alCambiarUnidad: (String) -> Unit = {},
    val alElegirEstado: (Boolean) -> Unit = {},
    val alElegirMetodo: (String) -> Unit = {},
    val alCambiarAlias: (String) -> Unit = {},
    val alCambiarLugar: (String) -> Unit = {},
    val alCambiarNota: (String) -> Unit = {},
    val alElegirCategoria: (String) -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alBorrar: () -> Unit = {},
    val alVerEnElMapa: (String) -> Unit = {},
    val alCambiarUbicacion: () -> Unit = {},
    val alQuitarUbicacion: () -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FijoPantalla(e: FijoEstado, acciones: AccionesDeFijo, comprobantes: ComprobantesEnPantalla? = null, ubicacion: UbicacionEnPantalla? = null, ubicacionLeida: Boolean = true, cerrado: Boolean = false) {
    var saliendo by rememberSaveable { mutableStateOf(false) }
    var borrando by rememberSaveable { mutableStateOf(false) }
    // mientras guarda no se sale; con cambios sin guardar se pregunta
    val cerrar = { if (e.enviando) Unit else if (e.hayCambios) saliendo = true else acciones.alCerrar() }
    BackHandler(onBack = cerrar)
    if (saliendo) {
        DialogoDeConfirmar(
            stringResource(R.string.plan_salir_titulo), stringResource(R.string.fijo_salir_texto), stringResource(R.string.plan_seguir), stringResource(R.string.plan_salir),
            alSeguir = { saliendo = false }, alSalir = { saliendo = false; acciones.alCerrar() },
        )
    }
    if (borrando) {
        DialogoDeBorrar(stringResource(R.string.fijo_borrar_titulo, e.nombre), null, alConservar = { borrando = false }, alBorrar = { borrando = false; acciones.alBorrar() })
    }
    // un comprobante que se está subiendo o quitando: no se guarda ni se borra todavía (el alta llegaría con el dueño ya borrado)
    val ocupadoConUnComprobante = comprobantes?.trabajando == true
    val desplazamiento = rememberScrollState()
    // un error de arriba no puede quedar fuera de la vista
    LaunchedEffect(e.errores) { if (e.errores.isNotEmpty()) desplazamiento.animateScrollTo(0) }
    val focoDelMonto = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding().imePadding()) {
        BarraSuperior(stringResource(if (cerrado && e.editando) R.string.fijo_ver else if (e.editando) R.string.fijo_editar else R.string.fijo_nuevo), icono = IconoDeBarra.CERRAR, alTocarIcono = cerrar)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(desplazamiento).wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            val error = @Composable { campo: String -> e.errores[campo]?.let { stringResource(it) } }
            if (e.leyendo) Cargando()
            if (cerrado && e.editando && !e.leyendo) {
                // con el viaje cerrado no se guarda nada: se ven los datos, los comprobantes y la ubicación, sin acciones
                Text(stringResource(R.string.fijos_cerrado), style = Tema.texto.aviso, color = Tema.colores.tintaDelAviso)
                Tarjeta {
                    Text(e.nombre, style = Tema.texto.grande, color = Tema.colores.tinta)
                    e.total?.let { Text(it, style = Tema.texto.cuerpo, color = Tema.colores.tinta) }
                    Text(listOf(e.cantidad, e.unidad).filter { it.isNotBlank() }.joinToString(" × ").let { stringResource(R.string.fijo_cantidad) + ": " + it }, style = Tema.texto.aviso, color = Tema.colores.apagado)
                    Text(stringResource(if (e.pagado) R.string.fijo_pagado else R.string.fijo_pendiente_de_pago), style = Tema.texto.aviso, color = Tema.colores.apagado)
                    listOfNotNull(METODOS_DE_PAGO.firstOrNull { it.codigo == e.metodo }?.texto, e.alias.takeIf { it.isNotBlank() }, e.lugar.takeIf { it.isNotBlank() }, e.nota.takeIf { it.isNotBlank() })
                        .forEach { Text(it, style = Tema.texto.aviso, color = Tema.colores.apagado) }
                }
            } else if (!e.leyendo) {
                CampoDeTexto(stringResource(R.string.fijo_nombre), e.nombre, acciones.alCambiarNombre, error = error("nombre"), largoMaximo = MAXIMO_NOMBRE, mayusculas = true, accion = ImeAction.Next, alSiguiente = { focoDelMonto.requestFocus() })
                if (e.categorias.isNotEmpty()) {
                    Text(stringResource(R.string.fijo_categoria), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                        for (c in e.categorias) ChipDeOpcion(c.nombre, c.id == e.categoria, { acciones.alElegirCategoria(c.id) }, emoji = c.emoji, desmarcable = true)
                    }
                }
                SelectorDeMoneda(e.monedas, e.moneda, acciones.alElegirMoneda)
                CampoDeTexto(
                    stringResource(R.string.fijo_monto), e.monto, acciones.alCambiarMonto, error = error("monto"), accion = ImeAction.Next, pedidoDeFoco = focoDelMonto,
                    prefijo = { Text("${e.simbolo} ", style = Tema.texto.valorDeCampo, color = Tema.colores.apagado) },
                    teclado = if (e.decimales == 0) KeyboardType.Number else KeyboardType.Decimal,
                )
                if (e.sinCentavos) Text(stringResource(R.string.fijo_sin_centavos), style = Tema.texto.aviso, color = Tema.colores.aviso, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                CampoDeTexto(stringResource(R.string.fijo_cantidad), e.cantidad, acciones.alCambiarCantidad, ayuda = stringResource(R.string.fijo_cantidad_ayuda), error = error("cantidad"), teclado = KeyboardType.Number, accion = ImeAction.Next)
                sugerencia(e)?.let { (n, unidad) ->
                    TextButton(acciones.alUsarLosDias, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.fijo_usar_dias, n, unidad), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                }
                CampoDeTexto(stringResource(R.string.fijo_unidad), e.unidad, acciones.alCambiarUnidad, largoMaximo = MAXIMO_CORTO, ayuda = stringResource(R.string.fijo_unidad_ayuda), accion = ImeAction.Done)
                e.total?.let {
                    Tarjeta(fondo = Tema.colores.principalSuave, borde = Tema.colores.principal) {
                        Text(stringResource(R.string.fijo_total), style = Tema.texto.aviso, color = Tema.colores.tintaDelAviso)
                        Text(it, style = Tema.texto.grande, color = Tema.colores.tintaDelAviso)
                    }
                }
                FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                    ChipDeOpcion(stringResource(R.string.fijo_pendiente_de_pago), !e.pagado, { acciones.alElegirEstado(false) })
                    ChipDeOpcion(stringResource(R.string.fijo_pagado), e.pagado, { acciones.alElegirEstado(true) })
                }
                Text(stringResource(R.string.fijo_como), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
                SelectorDePago(e.metodo, acciones.alElegirMetodo)
                if (e.metodo == "CREDITO" || e.metodo == "DEBITO") CampoDeTexto(stringResource(R.string.fijo_alias), e.alias, acciones.alCambiarAlias, largoMaximo = MAXIMO_CORTO, accion = ImeAction.Next)
                CampoDeTexto(stringResource(R.string.fijo_lugar), e.lugar, acciones.alCambiarLugar, largoMaximo = MAXIMO_CORTO, mayusculas = true, accion = ImeAction.Next)
                CampoDeTexto(stringResource(R.string.gasto_nota), e.nota, acciones.alCambiarNota, largoMaximo = MAXIMO_NOTA, unaLinea = false, lineasMinimas = 2)
            }
            // los comprobantes ya van al servidor al agregarlos o quitarlos: no esperan a «Guardar»; a un fijo nuevo se agregan después
            if (!e.leyendo && e.editando && comprobantes != null) {
                TarjetaDeComprobantes(comprobantes.lista, !e.enviando && !e.borrando && !cerrado, comprobantes.trabajando, comprobantes.error, comprobantes.acciones)
            }
            // la ubicación se elige en el mapa y se guarda al instante (como los comprobantes); a un fijo nuevo se le pone después
            // hasta leer la ubicación no se dibuja la tarjeta: un fijo que sí la tiene no pasa por «Sin ubicación»
            if (!e.leyendo && e.editando && ubicacionLeida) {
                TarjetaDeUbicacion(ubicacion, !e.enviando && !e.borrando && !cerrado, acciones.alVerEnElMapa, acciones.alCambiarUbicacion, acciones.alQuitarUbicacion)
            }
            e.mensaje?.let { Text(stringResource(it), style = Tema.texto.aviso, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (!e.leyendo && !(cerrado && e.editando)) {
                val guardando = if (e.listo && !e.borrando) EstadoDeAccion.HECHA else if (e.enviando && !e.borrando) EstadoDeAccion.EN_CURSO else EstadoDeAccion.LISTA
                BotonPrincipal(stringResource(R.string.fijo_guardar), acciones.alGuardar, Modifier.fillMaxWidth(), habilitado = !e.borrando && !ocupadoConUnComprobante && (!e.editando || e.hayCambios), accion = guardando, textoEnCurso = stringResource(R.string.plan_guardando))
                if (e.editando) {
                    BotonDePeligro(
                        stringResource(R.string.fijo_borrar_este), { if (!e.enviando && !ocupadoConUnComprobante) borrando = true }, Modifier.fillMaxWidth().padding(top = Tema.espacios.l),
                        accion = if (e.borrando) EstadoDeAccion.EN_CURSO else EstadoDeAccion.LISTA, textoEnCurso = stringResource(R.string.fijo_borrando),
                    )
                }
                Spacer(Modifier.height(Tema.espacios.l))
            }
        }
    }
}
