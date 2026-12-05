// La lista de lugares: cuánto se gastó en cada uno, abrirlo en el mapa y ver sus gastos ahí mismo.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen.partes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.FilaDeGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.LugarEnPantalla
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

private const val GASTOS_A_LA_VISTA = 10

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaDeLugar(l: LugarEnPantalla, abierto: Boolean, todos: Boolean, alVerTodos: () -> Unit, alAbrirOCerrar: () -> Unit, alAbrirMapa: (String) -> Unit, alAbrirGasto: (String) -> Unit) {
    // un lugar muy usado no dibuja cientos de filas de una vez
    Tarjeta {
        // el nombre y sus montos se leen juntos
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }) {
            Text(l.nombre, style = Tema.texto.fuerte, color = Tema.colores.tinta)
            Text(l.cuantos, style = Tema.texto.aviso, color = Tema.colores.apagado)
            for (m in l.montos) Text(m.replace(' ', '\u00A0'), style = Tema.texto.monto, color = Tema.colores.tinta)
        }
        val verOcultar = stringResource(if (abierto) R.string.lugares_ocultar else R.string.lugares_ver)
        val verOcultarDe = stringResource(if (abierto) R.string.lugares_ocultar_de else R.string.lugares_ver_de, l.nombre)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tema.espacios.l)) {
            val enElMapa = stringResource(R.string.lugares_mapa_de, l.nombre)
            Boton(stringResource(R.string.lugares_mapa), enElMapa) { alAbrirMapa(l.enElMapa) }
            Boton(verOcultar, verOcultarDe, alAbrirOCerrar)
        }
        if (abierto) {
            val aLaVista = if (todos) l.gastos else l.gastos.take(GASTOS_A_LA_VISTA)
            aLaVista.forEachIndexed { i, g -> FilaDeGasto(g, ultima = i == aLaVista.lastIndex) { alAbrirGasto(g.id) } }
            if (aLaVista.size < l.gastos.size) Boton(stringResource(R.string.lugares_ver_todos, l.gastos.size), null, alVerTodos)
            // con una lista larga, cerrar queda también donde se termina de leer
            if (aLaVista.size > 5) Boton(verOcultar, verOcultarDe, alAbrirOCerrar)
        }
    }
}

/** Un botón de texto alineado con el contenido de la tarjeta; [leido] es lo que dice el lector de pantalla. */
@Composable
private fun Boton(texto: String, leido: String?, alTocar: () -> Unit) {
    TextButton(
        alTocar, Modifier.heightIn(min = 48.dp).semantics { if (leido != null) contentDescription = leido },
        contentPadding = PaddingValues(end = Tema.espacios.s),
    ) { Text(texto, style = Tema.texto.fuerte, color = Tema.colores.principal) }
}
