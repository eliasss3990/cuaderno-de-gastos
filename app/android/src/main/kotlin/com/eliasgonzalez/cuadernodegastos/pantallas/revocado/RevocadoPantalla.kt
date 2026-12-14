// Este celular ya no tiene acceso al viaje: se explica, y se puede mirar la copia o unirse con un código nuevo.
package com.eliasgonzalez.cuadernodegastos.pantallas.revocado

import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Insignia
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonPrincipal
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.BotonSecundario
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import com.eliasgonzalez.cuadernodegastos.ui.tema.TemaCuaderno

data class RevocadoEstado(
    val viaje: String,
    val gastos: Int,
    /** "hace 2 días"; null si nunca llegó a sincronizar. */
    val ultimaSync: String?,
    val sinSubir: Int,
    /** False: no lo dijo el servidor, es que el acceso guardado no se puede leer. */
    val porElServidor: Boolean = true,
)

/** Qué se puede hacer con un viaje en este celular. */
sealed interface Acceso {
    data object SinSaber : Acceso

    data object Vinculado : Acceso

    data class Revocado(val estado: RevocadoEstado) : Acceso
}

/** Hace cuánto fue, en palabras. */
fun haceCuanto(entonces: Long, ahora: Long): String {
    val minutos = maxOf(0, ahora - entonces) / 60_000
    return when {
        minutos < 1 -> "recién"
        minutos < 60 -> "hace $minutos min"
        minutos < 48 * 60 -> "hace ${minutos / 60} h"
        else -> "hace ${minutos / (24 * 60)} días"
    }
}

@Composable
fun RevocadoPantalla(estado: RevocadoEstado, alVerCopia: () -> Unit, alUnirse: () -> Unit, alProbarDeNuevo: () -> Unit = {}) {
    var confirmando by rememberSaveable { mutableStateOf(false) }
    // revocado antes de que el viaje llegara a bajar: no hay copia que mirar
    val sinCopia = estado.viaje.isEmpty()
    // con poco alto (horizontal) todo se desplaza junto: botones fijos se comerían la pantalla
    val bajo = LocalConfiguration.current.screenHeightDp < 480
    @Composable
    fun Botones() {
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(Tema.espacios.l),
                verticalArrangement = Arrangement.spacedBy(Tema.espacios.s), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!sinCopia) BotonPrincipal(stringResource(R.string.revocado_ver_copia), alVerCopia, Modifier.fillMaxWidth())
                if (!estado.porElServidor) BotonSecundario(stringResource(R.string.probar_de_nuevo), alProbarDeNuevo, Modifier.fillMaxWidth())
                val unirse: () -> Unit = { if (estado.sinSubir > 0) confirmando = true else alUnirse() }
                if (sinCopia) {
                    BotonPrincipal(stringResource(R.string.revocado_unirme), unirse, Modifier.fillMaxWidth())
                } else {
                    BotonSecundario(stringResource(R.string.revocado_unirme), unirse, Modifier.fillMaxWidth())
                }
                if (estado.porElServidor) Text(stringResource(R.string.revocado_pie), style = Tema.texto.chico, color = Tema.colores.apagado, textAlign = TextAlign.Center)
            }
    }
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).systemBarsPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(Tema.espacios.l),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tema.espacios.m),
        ) {
            Insignia("🔒", Modifier.padding(top = if (bajo) 0.dp else 48.dp))
            Text(stringResource(if (estado.porElServidor) R.string.revocado_titulo else R.string.revocado_titulo_sin_token), style = Tema.texto.grande.copy(fontSize = 24.sp), color = Tema.colores.tinta, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            Text(stringResource(
                    when {
                        !estado.porElServidor -> R.string.revocado_sin_token
                        sinCopia -> R.string.revocado_sin_copia
                        else -> R.string.revocado_texto
                    },
                ), style = Tema.texto.cuerpo, color = Tema.colores.apagado, textAlign = TextAlign.Center)
            if (!sinCopia) Tarjeta {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Tema.espacios.m).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m),
                ) {
                    Text("🧳", fontSize = 28.sp, modifier = Modifier.clearAndSetSemantics {})
                    // la etiqueta va debajo: al lado, con letra grande, apretaría el nombre
                    Column(Modifier.weight(1f)) {
                        Text(estado.viaje, style = Tema.texto.cuerpo.copy(fontWeight = FontWeight.Bold), color = Tema.colores.tinta)
                        val guardados = pluralStringResource(R.plurals.revocado_gastos, estado.gastos, estado.gastos)
                        val sync = estado.ultimaSync?.let { stringResource(R.string.revocado_ultima_sync, it) }
                        Text(listOfNotNull(guardados, sync).joinToString(" · "), style = Tema.texto.chico, color = Tema.colores.apagado)
                        Text(
                            stringResource(R.string.revocado_solo_lectura), style = Tema.texto.etiqueta, color = Tema.colores.etiqueta,
                            modifier = Modifier.padding(top = Tema.espacios.xs).background(Tema.colores.linea, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (bajo) Botones()
        }
        if (!bajo) Botones()
    }
    if (confirmando) {
        DialogoDeConfirmar(
            stringResource(R.string.revocado_perder_titulo), pluralStringResource(R.plurals.revocado_perder_texto, estado.sinSubir, estado.sinSubir),
            stringResource(R.string.cancelar), stringResource(R.string.revocado_perder_si),
            alSeguir = { confirmando = false }, alSalir = { confirmando = false; alUnirse() },
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun Vista() = TemaCuaderno { RevocadoPantalla(RevocadoEstado("Brasil 2027", 26, "hace 2 días", 0), {}, {}) }
