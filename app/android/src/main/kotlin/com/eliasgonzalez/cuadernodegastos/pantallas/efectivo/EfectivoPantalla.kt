// La hoja para cargar un movimiento de efectivo: ajustar el saldo, cambiar plata o retirar del cajero.
package com.eliasgonzalez.cuadernodegastos.pantallas.efectivo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeOpcion
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeEfectivo(
    val alAbrir: (TipoDeHoja, String?) -> Unit = { _, _ -> },
    val alElegirMoneda: (Int, String) -> Unit = { _, _ -> },
    val alCambiarMonto: (Int, String) -> Unit = { _, _ -> },
    val alCambiarNota: (String) -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alBorrar: () -> Unit = {},
    val alAbrirMovimiento: (String) -> Unit = {},
    val alCerrar: () -> Unit = {},
    val alSeguirEditando: () -> Unit = {},
    val alDescartar: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HojaDeEfectivo(h: HojaDeMovimiento, acciones: AccionesDeEfectivo) {
    var borrando by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val actual by rememberUpdatedState(h)
    val toques by rememberUpdatedState(acciones)
    // mientras guarda o con algo escrito no se deja ocultar: con algo escrito se pregunta
    val puedeOcultarse = remember {
        { v: SheetValue -> if (v != SheetValue.Hidden || !(actual.enviando || actual.hayCambios)) true else { toques.alCerrar(); false } }
    }
    ModalBottomSheet(
        onDismissRequest = acciones.alCerrar, containerColor = Tema.colores.superficie,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = puedeOcultarse),
    ) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(Tema.espacios.l), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
            val (titulo, etiquetaA, boton, explica) = when (h.tipo) {
                TipoDeHoja.AJUSTAR -> listOf(R.string.efectivo_ajustar_titulo, R.string.efectivo_ahora_tengo, R.string.efectivo_ajustar_guardar, R.string.efectivo_ajustar_explica)
                TipoDeHoja.RETIRO -> listOf(R.string.efectivo_retiro_titulo, R.string.efectivo_recibi, R.string.efectivo_retiro_guardar, R.string.efectivo_retiro_explica)
                TipoDeHoja.CAMBIO -> listOf(R.string.efectivo_cambio_titulo, R.string.efectivo_entregue, R.string.efectivo_cambio_guardar, R.string.efectivo_cambio_explica)
            }
            Text(stringResource(titulo), style = Tema.texto.tituloDeBarra, color = Tema.colores.tinta)
            Campo(0, stringResource(etiquetaA), h.monedaA, h.montoA, h, acciones)
            if (h.tipo == TipoDeHoja.CAMBIO) Campo(1, stringResource(R.string.efectivo_recibi), h.monedaB, h.montoB, h, acciones)
            // corrigiendo, la hora es la del alta y no se toca
            if (h.editando == null) Text(stringResource(R.string.efectivo_cuando_ahora), style = Tema.texto.aviso, color = Tema.colores.apagado)
            CampoDeTexto(stringResource(R.string.efectivo_nota), h.nota, acciones.alCambiarNota, accion = ImeAction.Done, largoMaximo = 200)
            Text(stringResource(explica), style = Tema.texto.aviso, color = Tema.colores.apagado)
            h.error?.let { Text(stringResource(it), style = Tema.texto.error, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            BotonPrincipal(stringResource(if (h.editando != null) R.string.efectivo_guardar_cambios else boton), acciones.alGuardar, Modifier.fillMaxWidth(), accion = if (h.enviando) EstadoDeAccion.EN_CURSO else EstadoDeAccion.LISTA, textoEnCurso = stringResource(R.string.plan_guardando))
            if (h.editando != null) BotonDePeligro(stringResource(R.string.efectivo_borrar), { if (!h.enviando) borrando = true }, Modifier.fillMaxWidth())
        }
    }
    // los diálogos van afuera de la hoja: adentro se dibujan de borde a borde, distintos a los de las demás pantallas
    if (borrando) {
        DialogoDeConfirmar(
            stringResource(R.string.efectivo_borrar_titulo), stringResource(R.string.efectivo_borrar_texto, h.resumen), stringResource(R.string.efectivo_conservar), stringResource(R.string.efectivo_borrar_si),
            alSeguir = { borrando = false }, alSalir = { borrando = false; acciones.alBorrar() },
        )
    }
    if (h.preguntar) {
        DialogoDeConfirmar(
            stringResource(R.string.plan_salir_titulo), stringResource(R.string.efectivo_salir_texto), stringResource(R.string.plan_seguir), stringResource(R.string.plan_salir),
            alSeguir = acciones.alSeguirEditando, alSalir = acciones.alDescartar,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Campo(indice: Int, etiqueta: String, moneda: String, monto: String, h: HojaDeMovimiento, acciones: AccionesDeEfectivo) {
    Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
        if (h.monedas.size > 1) {
            FlowRow(Modifier.fillMaxWidth().semantics { selectableGroup() }, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                for (m in h.monedas) ChipDeOpcion(m.texto, m.codigo == moneda, { acciones.alElegirMoneda(indice, m.codigo) })
            }
        }
        CampoDeTexto(etiqueta, monto, { acciones.alCambiarMonto(indice, it) }, teclado = KeyboardType.Decimal, accion = ImeAction.Next)
    }
}
