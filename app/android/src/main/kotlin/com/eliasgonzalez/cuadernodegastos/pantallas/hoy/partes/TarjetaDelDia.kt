// Las tres tarjetas de arriba de Hoy: lo gastado hoy, lo que queda para hoy y lo que queda del viaje.
package com.eliasgonzalez.cuadernodegastos.pantallas.hoy.partes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Nivel
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.HoyEstado
import com.eliasgonzalez.cuadernodegastos.ui.componentes.barras.BarraDeProgreso
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Carrusel
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.TarjetaDestacada
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@Composable
fun TarjetasDeHoy(estado: HoyEstado, alTocar: (() -> Unit)? = null) {
    val descripcion = stringResource(R.string.resumen_dia_ver)
    // tocar cualquiera abre el resumen del día (no hay notificaciones: se abre a mano)
    fun abrir(m: Modifier) = if (alTocar == null) m else m.clip(FormaDeTarjeta).clickable(onClickLabel = descripcion, role = Role.Button, onClick = alTocar)
    Carrusel(
        listOfNotNull<@Composable (Modifier) -> Unit>(
            { m -> TarjetaDestacada(abrir(m)) { LoDeHoy(estado) } },
            if (estado.totales.any { it.queda != null }) ({ m -> TarjetaDestacada(abrir(m)) { LoQueQuedaHoy(estado) } }) else null,
            if (estado.delViaje.isNotEmpty()) ({ m -> TarjetaDestacada(abrir(m)) { LoQueQuedaDelViaje(estado) } }) else null,
        ),
    )
}

private val FormaDeTarjeta = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)

@Composable
private fun suave() = Tema.colores.superficie.copy(alpha = 0.86f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Cabecera(titulo: String, dia: String?) {
    // con letra grande el día pasa abajo en vez de apretar el título
    FlowRow(Modifier.fillMaxWidth().padding(bottom = Tema.espacios.xs), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(titulo, style = Tema.texto.etiqueta, color = suave())
        dia?.let { Text("${it.replaceFirstChar(Char::uppercase)} ›", style = Tema.texto.etiqueta, color = suave()) }
    }
}

@Composable
private fun Monto(texto: String, tamano: Int = 36) =
    Text(texto.replace(' ', '\u00A0'), style = Tema.texto.grande.copy(fontSize = tamano.sp, lineHeight = (tamano * 1.15).sp), color = Tema.colores.superficie)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.LoDeHoy(estado: HoyEstado) {
    Cabecera(estado.fecha, estado.dia)
    estado.totales.forEach { Monto(it.monto) }
    Spacer(Modifier.height(Tema.espacios.s))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(if (estado.cuantosGastos == 1) "1 gasto" else "${estado.cuantosGastos} gastos", style = Tema.texto.aviso, color = Tema.colores.superficie)
        estado.categoriaPrincipal?.let { Text("Más: $it", style = Tema.texto.aviso, color = Tema.colores.superficie) }
    }
    val exceso = estado.excesoDeHoy
    if (exceso != null) {
        Text(exceso, style = Tema.texto.etiqueta.copy(fontWeight = FontWeight.Bold), color = Tema.colores.superficie,
            modifier = Modifier.padding(top = Tema.espacios.s).fillMaxWidth().background(Tema.colores.escalaSuperada, Tema.formas.chip).padding(horizontal = 10.dp, vertical = 6.dp))
    } else {
        estado.ayer?.let { Text("Ayer: $it", style = Tema.texto.aviso, color = suave(), modifier = Modifier.padding(top = Tema.espacios.s)) }
    }
}

// sobre el fondo oscuro la escala va en tonos claros, para que se distinga
private fun colorClaro(nivel: Nivel, porcentaje: Long): Color = when (nivel) {
    Nivel.BIEN -> if (porcentaje < 60) Color(0xFF8FE3B0) else Color(0xFFFFD35C)
    Nivel.CERCA -> Color(0xFFFF9B85)
    Nivel.SUPERADO -> Color(0xFFC79BF2)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Renglon(monto: String, nota: String, porcentaje: Long, nivel: Nivel) {
    Spacer(Modifier.height(Tema.espacios.m))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Monto(monto, 28)
        Text(nota, style = Tema.texto.etiqueta, color = suave(), modifier = Modifier.align(Alignment.Bottom))
    }
    Spacer(Modifier.height(6.dp))
    BarraDeProgreso(porcentaje / 100f, colorClaro(nivel, porcentaje), pista = Tema.colores.superficie.copy(alpha = 0.2f))
}

@Composable
private fun ColumnScope.LoQueQuedaHoy(estado: HoyEstado) {
    Cabecera(if (estado.totales.any { it.pasado }) "Hoy se pasaron" else "Hoy pueden gastar", estado.dia)
    for (t in estado.totales) {
        val queda = t.queda ?: continue
        val porcentaje = t.porcentaje ?: 0
        Renglon(queda, if (t.pasado) "de más" else "usaste $porcentaje %", porcentaje, t.nivel ?: Nivel.BIEN)
        t.previsto?.let { Text(it, style = Tema.texto.chico, color = suave(), modifier = Modifier.padding(top = Tema.espacios.xs)) }
    }
}

@Composable
private fun ColumnScope.LoQueQuedaDelViaje(estado: HoyEstado) {
    Cabecera(if (estado.delViaje.any { it.pasado }) "Del viaje se pasaron" else "Del viaje quedan", estado.dia)
    for (q in estado.delViaje) Renglon(q.queda, if (q.pasado) "de más, ${q.de}" else q.de, q.porcentaje, q.nivel)
    estado.alcanza?.let {
        Text(if (it) "A este ritmo les alcanza" else "A este ritmo no les alcanza", style = Tema.texto.aviso, color = suave(), modifier = Modifier.padding(top = Tema.espacios.m))
    }
}
