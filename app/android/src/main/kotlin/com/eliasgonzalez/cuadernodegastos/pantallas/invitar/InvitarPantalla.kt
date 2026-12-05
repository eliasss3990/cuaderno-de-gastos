// El código para sumar un celular: en QR para escanear, en grande para dictar, y para compartir.
package com.eliasgonzalez.cuadernodegastos.pantallas.invitar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.CodigoQr
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.codigoParaLeer
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraSuperior
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.IconoDeBarra
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class AccionesDeInvitar(
    val alVolver: () -> Unit = {},
    val alCompartir: (String) -> Unit = {},
    val alPedirOtro: () -> Unit = {},
    val alReintentar: () -> Unit = {},
)

@Composable
fun InvitarPantalla(estado: InvitarEstado, acciones: AccionesDeInvitar) {
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        BarraSuperior(stringResource(if (!estado.esReemplazo && estado.reemplazaA == null) R.string.invitar_titulo else R.string.invitar_reemplazo_titulo), icono = IconoDeBarra.VOLVER, alTocarIcono = acciones.alVolver)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(Tema.espacios.l),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            estado.reemplazaA?.let { Text(stringResource(R.string.invitar_reemplazo_explica, it), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta) }
            // un código vencido no se muestra ni se comparte
            val codigo = estado.codigo?.takeUnless { estado.vencido }
            if (estado.vencido) Text(stringResource(R.string.invitar_vencido), style = Tema.texto.aviso, color = Tema.colores.aviso, textAlign = TextAlign.Center)
            if (codigo != null) {
                Tarjeta {
                    Column(Modifier.fillMaxWidth().padding(vertical = Tema.espacios.s), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tema.espacios.s)) {
                        Text(stringResource(R.string.invitar_explica), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
                        CodigoQr(codigo, stringResource(R.string.invitar_qr), Modifier.widthIn(max = 260.dp).fillMaxWidth())
                        // en un renglón aunque la letra sea grande: partido se dicta mal
                        BasicText(
                            codigoParaLeer(codigo), maxLines = 1, softWrap = false, modifier = Modifier.fillMaxWidth(),
                            style = TextStyle(fontWeight = FontWeight.Bold, color = Tema.colores.principal, textAlign = TextAlign.Center, letterSpacing = 3.sp),
                            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 36.sp),
                        )
                        Text(stringResource(R.string.invitar_un_uso, estado.vence), style = Tema.texto.chico, color = Tema.colores.apagado, textAlign = TextAlign.Center)
                    }
                }
                BotonPrincipal(stringResource(R.string.invitar_compartir), { acciones.alCompartir(codigo) }, Modifier.fillMaxWidth())
            }
            if (estado.pidiendo) CircularProgressIndicator(color = Tema.colores.principal)
            estado.fallo?.let {
                Text(
                    stringResource(
                        when (it) {
                            FalloAlInvitar.SIN_CONEXION -> R.string.invitar_sin_conexion
                            FalloAlInvitar.DEMASIADAS -> R.string.invitar_demasiadas
                            FalloAlInvitar.SOLO_ORGANIZADOR -> R.string.viaje_solo_organizador
                            FalloAlInvitar.APP_VIEJA -> R.string.alta_app_desactualizada
                            FalloAlInvitar.OTRO -> R.string.invitar_fallo
                        },
                    ),
                    style = Tema.texto.aviso, color = Tema.colores.error, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (!estado.pidiendo) {
                val reintentar = estado.codigo == null
                BotonSecundario(stringResource(if (reintentar) R.string.probar_de_nuevo else R.string.invitar_otro), if (reintentar) acciones.alReintentar else acciones.alPedirOtro, Modifier.fillMaxWidth())
            }
            if (!estado.esReemplazo && estado.reemplazaA == null) Text(stringResource(R.string.invitar_maximo), style = Tema.texto.chico, color = Tema.colores.apagado)
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno { InvitarPantalla(InvitarEstado(pidiendo = false, codigo = "K7M49XQ2", vence = "vence en 23 h 58 min"), AccionesDeInvitar()) }
