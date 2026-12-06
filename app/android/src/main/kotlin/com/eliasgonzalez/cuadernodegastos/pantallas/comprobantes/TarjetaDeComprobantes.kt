// Los comprobantes de un gasto o de un gasto fijo: miniaturas para tocar y abrir, quitar y agregar.
package com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobanteEnDetalle
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AltaDeAdjunto
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ElegirComprobante
import com.eliasgonzalez.cuadernodegastos.ui.componentes.dialogos.DialogoDeConfirmar
import com.eliasgonzalez.cuadernodegastos.ui.componentes.tarjetas.Tarjeta
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaDeComprobantes(comprobantes: List<ComprobanteEnDetalle>, editable: Boolean, trabajando: Boolean, error: Int?, acciones: AccionesDeComprobantes) {
    var quitando by rememberSaveable { mutableStateOf<String?>(null) }
    var sinCamara by remember { mutableStateOf(false) }
    // las miniaturas que faltan se bajan al mirar
    val ids = comprobantes.filter { it.miniatura == null && !it.esPdf && it.tieneMiniatura && !it.fallo }.map { it.id }
    LaunchedEffect(ids) { if (ids.isNotEmpty()) acciones.alVer(ids) }
    Tarjeta {
        Text(stringResource(R.string.detalle_comprobantes), style = Tema.texto.cuerpo, color = Tema.colores.etiqueta)
        Text(stringResource(if (comprobantes.isEmpty()) R.string.detalle_sin_comprobantes else R.string.detalle_toca_para_ver), style = Tema.texto.aviso, color = Tema.colores.apagado)
        comprobantes.forEachIndexed { i, c ->
            val n = comprobantes.take(i + 1).count { it.esPdf == c.esPdf }
            val nombre = if (c.esPdf) stringResource(R.string.comprobante_pdf_n, n) else stringResource(R.string.comprobante_foto_n, n)
            val abrir = stringResource(R.string.comprobante_abrir_n, nombre)
            val cargando = stringResource(R.string.comprobante_cargando)
            Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m)) {
                Row(
                    Modifier.weight(1f).heightIn(min = 72.dp).clickable(role = Role.Button, onClickLabel = abrir, enabled = !trabajando) { acciones.alAbrir(c.id) }.semantics(mergeDescendants = true) { contentDescription = abrir },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tema.espacios.m),
                ) {
                    Box(Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        val imagen = remember(c.miniatura) { c.miniatura?.let { android.graphics.BitmapFactory.decodeFile(it)?.asImageBitmap() } }
                        // una miniatura que no se puede leer: ícono (el comprobante igual se abre)
                        LaunchedEffect(c.miniatura, imagen) { if (c.miniatura != null && imagen == null) acciones.alRomperseLaMiniatura(c.id) }
                        when {
                            imagen != null -> Image(imagen, null, Modifier.size(64.dp), contentScale = ContentScale.Crop)
                            c.esPdf -> Text("PDF", style = Tema.texto.fuerte, color = Tema.colores.apagado)
                            c.fallo || !c.tieneMiniatura || c.miniatura != null -> Text("🖼", style = Tema.texto.grande)
                            else -> CircularProgressIndicator(Modifier.size(24.dp).semantics { contentDescription = cargando }, strokeWidth = 2.dp)
                        }
                    }
                    Text(nombre, style = Tema.texto.cuerpo, color = Tema.colores.tinta, modifier = Modifier.weight(1f))
                    Text("›", style = Tema.texto.grande, color = Tema.colores.apagado, modifier = Modifier.clearAndSetSemantics {})
                }
                if (editable) {
                    val etiqueta = stringResource(R.string.comprobante_quitar_n, nombre)
                    TextButton({ quitando = c.id }, Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).semantics { contentDescription = etiqueta }, enabled = !trabajando) {
                        Text(stringResource(if (c.esPdf) R.string.comprobante_quitar_pdf else R.string.comprobante_quitar_foto), color = if (trabajando) Tema.colores.apagado else Tema.colores.error)
                    }
                }
            }
        }
        val trabajandoConElComprobante = stringResource(R.string.comprobante_trabajando)
        if (trabajando) CircularProgressIndicator(Modifier.size(24.dp).semantics { contentDescription = trabajandoConElComprobante }, strokeWidth = 2.dp)
        if (editable) {
            Spacer(Modifier.height(Tema.espacios.s))
            val lleno = comprobantes.size >= AltaDeAdjunto.MAXIMO_POR_DUENO
            ElegirComprobante(!lleno && !trabajando, acciones.alAgregar) { sinCamara = true }
            if (lleno) Text(stringResource(R.string.comprobante_lleno), style = Tema.texto.aviso, color = Tema.colores.apagado)
        }
        val mensaje = error ?: if (sinCamara) R.string.comprobante_sin_camara else null
        if (mensaje != null) Text(stringResource(mensaje), style = Tema.texto.aviso, color = Tema.colores.error, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
    }
    // si otro celular lo quitó mientras se pensaba, el diálogo ya no tiene a qué referirse
    if (quitando != null && comprobantes.none { it.id == quitando }) quitando = null
    quitando?.let { id ->
        val c = comprobantes.firstOrNull { it.id == id }
        val nombre = c?.let { x -> val n = comprobantes.take(comprobantes.indexOf(x) + 1).count { it.esPdf == x.esPdf }; if (x.esPdf) stringResource(R.string.comprobante_pdf_n, n) else stringResource(R.string.comprobante_foto_n, n) }.orEmpty()
        DialogoDeConfirmar(
            stringResource(R.string.comprobante_quitar_titulo_n, nombre), stringResource(R.string.comprobante_quitar_texto),
            seguir = stringResource(R.string.comprobante_conservar), salir = stringResource(if (c?.esPdf == true) R.string.comprobante_quitar_pdf else R.string.comprobante_quitar_foto),
            alSeguir = { quitando = null },
            alSalir = {
                quitando = null
                acciones.alQuitar(id)
            },
        )
    }
}
