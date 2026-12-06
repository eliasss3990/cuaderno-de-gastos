// La hoja del estado del viaje: planificado, en curso o cerrado, el motivo y lo que se puede hacer.
package com.eliasgonzalez.cuadernodegastos.pantallas.viaje.estado

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.NuevoFin
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonDePeligro
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.ChipDeOpcion
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AccionesDeEstado(
    val alEmpezar: () -> Unit = {},
    val alCerrar: () -> Unit = {},
    val alVolverAlAutomatico: () -> Unit = {},
    val alReabrir: () -> Unit = {},
    val alElegirFin: (NuevoFin) -> Unit = {},
    val alCambiarFechas: () -> Unit = {},
    val alSalir: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaDeEstado(estado: EstadoEnHoja, acciones: AccionesDeEstado) {
    ModalBottomSheet(onDismissRequest = acciones.alSalir, containerColor = Tema.colores.superficie, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        ContenidoDelEstado(estado, acciones)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContenidoDelEstado(estado: EstadoEnHoja, acciones: AccionesDeEstado) {
    var preguntar by rememberSaveable { mutableStateOf(false) }
    // lo que se confirma es cerrar, sea con el botón o volviendo a las fechas
    var volviendo by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Tema.espacios.l), verticalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
        if (estado.cargando) return@Column
        val cerrado = estado.estado == EstadoViaje.CERRADO
        Text(
            stringResource(
                when (estado.estado) {
                    EstadoViaje.PLANIFICADO -> R.string.estado_planificado
                    EstadoViaje.EN_CURSO -> R.string.estado_en_curso
                    EstadoViaje.CERRADO -> R.string.estado_cerrado
                },
            ),
            style = Tema.texto.grande, color = Tema.colores.tinta, modifier = Modifier.semantics { heading() },
        )
        Text(
            when (estado.motivo) {
                Motivo.EMPIEZA_SOLO -> stringResource(R.string.estado_empieza_solo, estado.fecha)
                Motivo.SIN_SALIDA -> stringResource(R.string.estado_sin_salida)
                Motivo.SE_CIERRA_SOLO -> stringResource(R.string.estado_se_cierra_solo, estado.fecha)
                Motivo.SIN_FIN -> stringResource(R.string.estado_sin_fin)
                Motivo.EMPEZADO_A_MANO -> stringResource(R.string.estado_empezado_a_mano)
                Motivo.CERRADO_A_MANO -> stringResource(R.string.estado_cerrado_a_mano)
                Motivo.TERMINO -> stringResource(R.string.estado_termino, estado.fecha)
            },
            style = Tema.texto.cuerpo, color = Tema.colores.apagado,
        )
        if (estado.pideFin) {
            Text(stringResource(R.string.estado_nueva_fecha), style = Tema.texto.etiqueta, color = Tema.colores.apagado)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                for (f in NuevoFin.entries) {
                    val nombre = when (f) {
                        NuevoFin.TRES_DIAS -> R.string.estado_tres_dias
                        NuevoFin.UNA_SEMANA -> R.string.estado_una_semana
                        NuevoFin.SIN_FECHA -> R.string.estado_sin_fecha_de_fin
                    }
                    ChipDeOpcion(stringResource(nombre), estado.fin == f, { acciones.alElegirFin(f) })
                }
            }
            Text(
                if (estado.nuevaFecha.isEmpty()) stringResource(R.string.estado_quedaria_sin_fin) else stringResource(R.string.estado_quedaria, estado.nuevaFecha),
                style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (estado.fallo) Text(stringResource(R.string.estado_no_se_guardo), style = Tema.texto.aviso, color = Tema.colores.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
        if (cerrado) BotonPrincipal(stringResource(R.string.estado_reabrir), { if (!estado.guardando) acciones.alReabrir() }, Modifier.fillMaxWidth())
        if (estado.estado == EstadoViaje.PLANIFICADO) BotonPrincipal(stringResource(R.string.estado_empezar), { if (!estado.guardando) acciones.alEmpezar() }, Modifier.fillMaxWidth())
        BotonSecundario(stringResource(R.string.estado_cambiar_fechas), acciones.alCambiarFechas, Modifier.fillMaxWidth())
        if (estado.aMano && !cerrado) {
            val cierra = estado.enAutomatico == EstadoViaje.CERRADO
            Column(verticalArrangement = Arrangement.spacedBy(Tema.espacios.xs)) {
                BotonSecundario(stringResource(R.string.estado_automatico), { if (!estado.guardando) { if (cierra) { volviendo = true; preguntar = true } else acciones.alVolverAlAutomatico() } }, Modifier.fillMaxWidth())
                // se dice antes qué va a pasar
                Text(
                    stringResource(
                        when (estado.enAutomatico) {
                            EstadoViaje.CERRADO -> R.string.estado_quedaria_cerrado
                            EstadoViaje.PLANIFICADO -> R.string.estado_quedaria_sin_empezar
                            else -> R.string.estado_quedaria_en_curso
                        },
                    ),
                    style = Tema.texto.aviso, color = Tema.colores.apagado,
                )
            }
        }
        if (estado.estado == EstadoViaje.EN_CURSO) BotonDePeligro(stringResource(R.string.estado_cerrar), { if (!estado.guardando) { volviendo = false; preguntar = true } }, Modifier.fillMaxWidth())
        if (cerrado) BotonSecundario(stringResource(R.string.estado_solo_lectura), acciones.alSalir, Modifier.fillMaxWidth())
    }
    if (preguntar) {
        DialogoDeConfirmar(
            stringResource(R.string.estado_cerrar_titulo), stringResource(R.string.estado_cerrar_texto), stringResource(R.string.plan_seguir_abierto), stringResource(R.string.estado_cerrar_si),
            { preguntar = false }, { preguntar = false; if (volviendo) acciones.alVolverAlAutomatico() else acciones.alCerrar() },
        )
    }
}
