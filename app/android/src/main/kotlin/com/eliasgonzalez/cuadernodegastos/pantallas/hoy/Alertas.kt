// La tarjeta de aviso del tope en Hoy; tocarla abre Plata.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun TarjetaDeAlerta(a: AlertaEnPantalla, alVer: () -> Unit) {
    val tono = if (a.grave) Tema.colores.escalaSuperada else Tema.colores.aviso
    Column(
        Modifier.fillMaxWidth().padding(top = Tema.espacios.s)
            .background(if (a.grave) Tema.colores.superadoSuave else Tema.colores.avisoSuave, Tema.formas.campo)
            .clip(Tema.formas.campo)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.alerta_ver), onClick = alVer)
            .heightIn(min = 48.dp).padding(Tema.espacios.m),
    ) {
        Text(a.titulo, style = Tema.texto.fuerte, color = tono)
        Text(a.detalle, style = Tema.texto.cuerpo, color = Tema.colores.tinta)
        Text(stringResource(R.string.alerta_ver) + " ›", style = Tema.texto.etiqueta, color = Tema.colores.principal)
    }
}
