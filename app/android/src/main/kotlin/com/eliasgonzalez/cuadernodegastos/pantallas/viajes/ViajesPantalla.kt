// La hoja para elegir viaje y la pantalla con todos los viajes (los cerrados, de solo lectura).
package com.eliasgonzalez.cuadernodegastos.pantallas.viajes

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.EstadoVacio
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Cargando
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.rememberCuerpoListo
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.HojaDeApp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeViajes(
    val alVolver: () -> Unit = {},
    val alElegir: (String) -> Unit = {},
    val alVerAnteriores: () -> Unit = {},
    val alCrear: () -> Unit = {},
    val alUnirse: () -> Unit = {},
)

@Composable
private fun textoDelEstado(e: EstadoViaje) = stringResource(when (e) {
    EstadoViaje.EN_CURSO -> R.string.viaje_estado_en_curso
    EstadoViaje.PLANIFICADO -> R.string.viaje_estado_planificado
    EstadoViaje.CERRADO -> R.string.viaje_estado_cerrado
})

@Composable
private fun TarjetaDeViaje(v: ViajeEnPantalla, conTotal: Boolean, alTocar: () -> Unit) {
    val forma = Tema.formas.tarjeta
    val actualTexto = stringResource(R.string.viajes_actual)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).background(if (v.actual) Tema.colores.principalSuave else Tema.colores.superficie, forma)
            .border(2.dp, if (v.actual) Tema.colores.principal else Tema.colores.linea, forma)
            .clickable(role = Role.Button, onClick = alTocar).padding(Tema.espacios.m).semantics(mergeDescendants = true) { if (v.actual) stateDescription = actualTexto },
        verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
            Text("🧳", style = Tema.texto.cuerpo, modifier = Modifier.clearAndSetSemantics {})
            Text(v.nombre, style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
            Text(textoDelEstado(v.estado), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta)
            if (v.actual) Text("✓", style = Tema.texto.fuerte, color = Tema.colores.principal, modifier = Modifier.clearAndSetSemantics {})
        }
        Text(v.detalle + if (conTotal) " · " + pluralStringResource(R.plurals.viajes_gastos, v.gastos, v.gastos) else "", style = Tema.texto.aviso, color = Tema.colores.apagado)
        if (conTotal && v.total != null) Text(v.total, style = Tema.texto.monto, color = Tema.colores.tinta)
    }
}

/** Las dos formas de sumar otro viaje: crearlo o unirse al de otra persona con su código. */
@Composable
private fun BotonesParaSumarViaje(acciones: AccionesDeViajes) {
    BotonSecundario(stringResource(R.string.viajes_crear), acciones.alCrear)
    BotonSecundario(stringResource(R.string.unirme_con_codigo), acciones.alUnirse)
}

/** La hoja de Hoy: los viajes, «Viajes anteriores» y crear uno. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorDeViaje(viajes: List<ViajeEnPantalla>, acciones: AccionesDeViajes, alCerrar: () -> Unit) {
    HojaDeApp(alCerrar = alCerrar) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Tema.espacios.l), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
            Text(stringResource(R.string.viajes_tus_viajes), style = Tema.texto.tituloDeBarra, color = Tema.colores.tinta)
            // los cerrados están en «Viajes anteriores» (salvo el que se está viendo)
            for (v in viajes.filter { it.estado != EstadoViaje.CERRADO || it.actual }) TarjetaDeViaje(v, conTotal = false) { acciones.alElegir(v.id) }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = acciones.alVerAnteriores).padding(Tema.espacios.s),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m),
            ) {
                Text("🗓️", style = Tema.texto.cuerpo, modifier = Modifier.clearAndSetSemantics {})
                Text(stringResource(R.string.viajes_anteriores), style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
                Text("›", style = Tema.texto.grande, color = Tema.colores.apagado, modifier = Modifier.clearAndSetSemantics {})
            }
            BotonesParaSumarViaje(acciones)
        }
    }
}

@Composable
fun ViajesPantalla(viajes: List<ViajeEnPantalla>, cargando: Boolean, acciones: AccionesDeViajes) {
    val listo = rememberCuerpoListo()
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.viajes_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            if (cargando || !listo) Cargando()
            if (!cargando && listo && viajes.isEmpty()) EstadoVacio("🧳", stringResource(R.string.viajes_vacio))
            for (v in viajes.filter { it.estado != EstadoViaje.CERRADO }) TarjetaDeViaje(v, conTotal = false) { acciones.alElegir(v.id) }
            val cerrados = viajes.filter { it.estado == EstadoViaje.CERRADO }
            if (cerrados.isNotEmpty()) {
                Text(stringResource(R.string.viajes_cerrados), style = Tema.texto.rotulo, color = Tema.colores.apagado, modifier = Modifier.padding(top = Tema.espacios.s))
                for (v in cerrados) TarjetaDeViaje(v, conTotal = true) { acciones.alElegir(v.id) }
            }
            BotonesParaSumarViaje(acciones)
        }
    }
}
