// Los ajustes de este celular: ubicación, comprobantes, sincronización y versión.
package com.eliasgonzalez.cuadernodegastos.pantallas.ajustes

import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

data class AjustesEstado(
    val ubicacion: Boolean = true,
    /** El sistema dio permiso de ubicación a la app. */
    val permisoDeUbicacion: Boolean = false,
    val soloWifi: Boolean = false,
    val modoSerio: Boolean = false,
    val vibrar: Boolean = true,
    val version: String = "",
    /** Esta versión sabe buscar actualizaciones (la de desarrollo, no). */
    val sabeActualizar: Boolean = false,
    /** Lo que ocupan los comprobantes que ya están en el servidor y también en este celular (bytes). */
    val espacioLiberable: Long = 0,
)

data class AccionesDeAjustes(
    val alVolver: () -> Unit = {},
    val alCambiarUbicacion: (Boolean) -> Unit = {},
    val alCambiarSoloWifi: (Boolean) -> Unit = {},
    val alCambiarModoSerio: (Boolean) -> Unit = {},
    val alCambiarVibrar: (Boolean) -> Unit = {},
    val alAbrirAjustesDelSistema: () -> Unit = {},
    val alSincronizarAhora: () -> Unit = {},
    val alBuscarActualizacion: () -> Unit = {},
    val alLiberarEspacio: () -> Unit = {},
)

@Composable
fun AjustesPantalla(estado: AjustesEstado, acciones: AccionesDeAjustes, soloLectura: Boolean = false, miPerfil: MiPerfilEstado = MiPerfilEstado(), accionesDePerfil: AccionesDeMiPerfil = AccionesDeMiPerfil()) {
    miPerfil.hoja?.let { HojaDeMiPerfil(it, accionesDePerfil) }
    var pedido by rememberSaveable { mutableStateOf(false) }
    // el aviso dura un rato: no queda diciendo «se sincroniza» para siempre
    androidx.compose.runtime.LaunchedEffect(pedido) { if (pedido) { kotlinx.coroutines.delay(4_000); pedido = false } }
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(R.string.ajustes_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(horizontal = Tema.espacios.l),
            verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            // arriba del todo no: lo que se cambia más seguido son los interruptores
            Tarjeta(titulo = stringResource(R.string.ajustes_en_este_celular)) {
                Column {
                    Fila(
                        stringResource(R.string.ajustes_ubicacion), estado.ubicacion, acciones.alCambiarUbicacion,
                        when {
                            !estado.ubicacion -> stringResource(R.string.ajustes_ubicacion_apagada)
                            estado.permisoDeUbicacion -> stringResource(R.string.ajustes_ubicacion_permiso)
                            else -> stringResource(R.string.ajustes_ubicacion_sin_permiso)
                        },
                    )
                    if (estado.ubicacion && !estado.permisoDeUbicacion) {
                        TextButton(acciones.alAbrirAjustesDelSistema, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ajustes_abrir_del_sistema), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                    }
                    HorizontalDivider(color = Tema.colores.linea)
                    Fila(stringResource(R.string.ajustes_solo_wifi), estado.soloWifi, acciones.alCambiarSoloWifi, stringResource(R.string.ajustes_solo_wifi_detalle))
                    HorizontalDivider(color = Tema.colores.linea)
                    Fila(stringResource(R.string.ajustes_modo_serio), estado.modoSerio, acciones.alCambiarModoSerio, stringResource(R.string.ajustes_modo_serio_detalle))
                    HorizontalDivider(color = Tema.colores.linea)
                    Fila(stringResource(R.string.ajustes_vibrar), estado.vibrar, acciones.alCambiarVibrar, stringResource(if (estado.modoSerio) R.string.ajustes_vibrar_apagada_por_serio else R.string.ajustes_vibrar_detalle))
                }
            }
            if (!soloLectura) miPerfil.perfil?.let { TarjetaMiPerfil(it, accionesDePerfil.alAbrir) }
            if (!soloLectura) Tarjeta(titulo = stringResource(R.string.ajustes_sincronizacion)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.ajustes_sincronizar), style = Tema.texto.fuerte, color = Tema.colores.tinta)
                        if (pedido) Text(stringResource(R.string.ajustes_sincronizando), style = Tema.texto.aviso, color = Tema.colores.apagado)
                    }
                    TextButton({ pedido = true; acciones.alSincronizarAhora() }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ajustes_sincronizar_boton), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                }
            }
            if (!soloLectura && estado.espacioLiberable > 0) TarjetaDeEspacio(estado.espacioLiberable, acciones.alLiberarEspacio)
            Tarjeta(titulo = stringResource(R.string.ajustes_acerca_de)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ajustes_version, estado.version), style = Tema.texto.fuerte, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
                    if (estado.sabeActualizar) TextButton(acciones.alBuscarActualizacion, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ajustes_buscar_actualizacion), style = Tema.texto.fuerte, color = Tema.colores.principal) }
                }
            }
        }
    }
}

/** Un interruptor con su explicación: toda la fila se toca y se anuncia como interruptor. */
@Composable
private fun Fila(titulo: String, activo: Boolean, alCambiar: (Boolean) -> Unit, detalle: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).toggleable(activo, role = Role.Switch, onValueChange = alCambiar).padding(vertical = Tema.espacios.s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Tema.texto.fuerte, color = Tema.colores.tinta)
            Text(detalle, style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
        // el toque lo recibe la fila entera
        Switch(
            activo, null,
            colors = SwitchDefaults.colors(checkedTrackColor = Tema.colores.principal, checkedThumbColor = Tema.colores.superficie, uncheckedTrackColor = Tema.colores.linea, uncheckedThumbColor = Tema.colores.superficie, uncheckedBorderColor = Tema.colores.linea),
        )
    }
}

/** Los comprobantes que ya están en el servidor ocupan lugar en este celular: se pueden borrar de acá y se bajan de nuevo al abrirlos. */
@Composable
private fun TarjetaDeEspacio(bytes: Long, alLiberar: () -> Unit) {
    var confirmando by rememberSaveable { mutableStateOf(false) }
    val tamano = android.text.format.Formatter.formatShortFileSize(androidx.compose.ui.platform.LocalContext.current, bytes)
    Tarjeta(titulo = stringResource(R.string.ajustes_espacio)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.ajustes_espacio_ocupan, tamano), style = Tema.texto.fuerte, color = Tema.colores.tinta)
                Text(stringResource(R.string.ajustes_espacio_detalle), style = Tema.texto.aviso, color = Tema.colores.apagado)
            }
            TextButton({ confirmando = true }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ajustes_espacio_boton), style = Tema.texto.fuerte, color = Tema.colores.principal) }
        }
    }
    if (confirmando) {
        DialogoDeConfirmar(
            stringResource(R.string.ajustes_espacio_titulo), stringResource(R.string.ajustes_espacio_texto, tamano),
            stringResource(R.string.confirmar_conservar), stringResource(R.string.ajustes_espacio_boton),
            alSeguir = { confirmando = false }, alSalir = { confirmando = false; alLiberar() },
        )
    }
}
