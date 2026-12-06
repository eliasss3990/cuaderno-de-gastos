// Una lista que se reordena arrastrando desde el ícono de la izquierda de cada fila (solo desde ahí; el resto de la fila
// se toca para editar). Mientras se arrastra no se mezcla lo que llegue de otro celular, y cerca de los bordes la
// pantalla se desplaza sola. Con el lector de pantalla, con las acciones "Subir" y "Bajar".
package com.eliasgonzalez.cuadernodegastos.pantallas.categorias

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema

/** [ids] con el de [desde] puesto en [hasta]. */
fun mover(ids: List<String>, desde: Int, hasta: Int): List<String> =
    if (desde !in ids.indices || hasta !in ids.indices) ids else ids.toMutableList().apply { add(hasta, removeAt(desde)) }

/** [orden] con las que existen ahora ([vivas]): las que ya no están se van y cada nueva entra antes de la que le sigue. */
fun conLasDeAhora(orden: List<String>, vivas: List<String>): List<String> {
    val quedan = orden.filter { it in vivas }.toMutableList()
    for (i in vivas.indices.reversed()) {
        if (vivas[i] in quedan) continue
        val sigue = vivas.getOrNull(i + 1)?.let(quedan::indexOf) ?: -1
        quedan.add(if (sigue < 0) quedan.size else sigue, vivas[i])
    }
    return quedan
}

/** Si cambió el orden entre las que estaban al empezar y siguen: lo que llegó de otro celular no cuenta. */
fun seMovio(alEmpezar: List<String>, quedo: List<String>): Boolean = quedo.filter { it in alEmpezar } != alEmpezar.filter { it in quedo }

private class Arrastre {
    var cual by mutableStateOf<String?>(null)
    var corrimiento by mutableFloatStateOf(0f)
    var orden by mutableStateOf(emptyList<String>())
    var alEmpezar = emptyList<String>()

    /** Las que existen ahora: puede cambiar mientras se arrastra. */
    var vivas = emptyList<String>()

    /** Dónde está el dedo en la ventana, para desplazar cerca de los bordes. */
    var dedo = 0f
    var dedoAlEmpezar = 0f
    val altos = mutableMapOf<String, Int>()

    /** Corre la fila arrastrada y la cambia de lugar al cruzar la mitad de la vecina. */
    fun correr(cuanto: Float) {
        val id = cual ?: return
        corrimiento += cuanto
        // las que archivó otro se van y las que llegaron se pueden pasar
        if (vivas.isNotEmpty()) orden = conLasDeAhora(orden, vivas)
        var donde = orden.indexOf(id)
        while (donde >= 0 && corrimiento != 0f) {
            val paso = if (corrimiento > 0) 1 else -1
            val vecina = orden.getOrNull(donde + paso) ?: break
            val alto = altos[vecina] ?: break
            if (kotlin.math.abs(corrimiento) <= alto / 2f) break
            orden = mover(orden, donde, donde + paso)
            donde += paso
            corrimiento -= paso * alto
        }
    }
}

@Composable
fun ListaOrdenable(
    filas: List<CategoriaEnLista>,
    soloLectura: Boolean,
    /** Cambia cuando hay que volver al orden de [filas] (algo no se guardó). */
    reinicio: Int,
    alReordenar: (List<String>) -> Unit,
    desplazamiento: ScrollState,
    /** La zona visible de la pantalla (arriba y abajo, en la ventana). */
    zona: () -> Pair<Float, Float>,
    fila: @Composable (CategoriaEnLista, @Composable () -> Unit) -> Unit,
) {
    val reales = filas.map { it.id }
    val a = remember { Arrastre() }
    // sin arrastre en curso manda lo guardado; mientras se arrastra, nada lo pisa
    var mostrado by remember(reales, reinicio) { mutableStateOf<List<String>?>(null) }
    val orden = if (a.cual != null) conLasDeAhora(a.orden, reales) else mostrado ?: reales
    SideEffect { a.vivas = reales }
    val margen = with(LocalDensity.current) { 12.dp.toPx() }
    val velocidad = with(LocalDensity.current) { 600.dp.toPx() }
    val porId = filas.associateBy { it.id }
    val actual by rememberUpdatedState(orden)
    val avisar by rememberUpdatedState(alReordenar)
    val ponerMostrado by rememberUpdatedState { n: List<String> -> mostrado = n }
    LaunchedEffect(a.cual) {
        var antes = withFrameNanos { it }
        while (a.cual != null) {
            val ahora = withFrameNanos { it }
            val segundos = ((ahora - antes) / 1_000_000_000f).coerceAtMost(0.05f)
            antes = ahora
            val (arriba, abajo) = zona()
            if (abajo <= arriba) continue
            val borde = (abajo - arriba) * 0.1f
            // solo hacia donde se está llevando: tomar una fila ya junto al borde no desplaza al revés
            val paso = if (a.dedo < arriba + borde && a.dedo < a.dedoAlEmpezar - margen) -velocidad * segundos
            else if (a.dedo > abajo - borde && a.dedo > a.dedoAlEmpezar + margen) velocidad * segundos else 0f
            if (paso != 0f) a.correr(desplazamiento.scrollBy(paso))
        }
    }
    Column {
        orden.mapNotNull(porId::get).forEachIndexed { i, c ->
            // la fila se mueve entera (y su gesto sigue) al cambiar de lugar
            key(c.id) {
                val esta = a.cual == c.id
                Column(
                    Modifier.zIndex(if (esta) 1f else 0f).graphicsLayer { translationY = if (a.cual == c.id) a.corrimiento else 0f }
                        .onSizeChanged { a.altos[c.id] = it.height }
                        .background(if (esta) Tema.colores.principalSuave else Tema.colores.superficie),
                ) {
                    fila(c) {
                        if (!soloLectura && filas.size > 1) {
                            // si el agarre desaparece a mitad del arrastre (archivada o sin acceso), no queda nada tomado
                            DisposableEffect(Unit) { onDispose { if (a.cual == c.id) a.cual = null } }
                            val descripcion = stringResource(R.string.categoria_mover, c.nombre)
                            val subir = stringResource(R.string.categoria_subir)
                            val bajar = stringResource(R.string.categoria_bajar)
                            fun pasos(n: Int): Boolean {
                                val desde = actual.indexOf(c.id)
                                val nuevo = mover(actual, desde, desde + n)
                                if (nuevo == actual) return false
                                ponerMostrado(nuevo)
                                avisar(nuevo)
                                return true
                            }
                            var donde by remember { mutableStateOf<LayoutCoordinates?>(null) }
                            // 48 × 48 y separado de la fila: se acierta sin apuntar y no se toma al tocar la fila
                            Box(
                                Modifier.size(48.dp).onGloballyPositioned { donde = it }.semantics {
                                    contentDescription = descripcion
                                    customActions = listOfNotNull(
                                        CustomAccessibilityAction(subir) { pasos(-1) }.takeIf { i > 0 },
                                        CustomAccessibilityAction(bajar) { pasos(1) }.takeIf { i < orden.lastIndex },
                                    )
                                }.pointerInput(c.id) {
                                    detectDragGestures(
                                        onDragStart = { toque ->
                                            // un segundo dedo en otra fila no roba el arrastre
                                            if (a.cual == null) {
                                                a.orden = actual
                                                a.alEmpezar = actual
                                                a.corrimiento = 0f
                                                a.dedo = (donde?.takeIf { it.isAttached }?.positionInWindow()?.y ?: 0f) + toque.y
                                                a.dedoAlEmpezar = a.dedo
                                                a.cual = c.id
                                            }
                                        },
                                        onDrag = { cambio, cuanto ->
                                            if (a.cual == c.id) {
                                                cambio.consume()
                                                donde?.takeIf { it.isAttached }?.let { a.dedo = it.positionInWindow().y + cambio.position.y }
                                                a.correr(cuanto.y)
                                            }
                                        },
                                        onDragEnd = {
                                            if (a.cual == c.id) {
                                                val quedo = conLasDeAhora(a.orden, a.vivas)
                                                a.cual = null
                                                if (seMovio(a.alEmpezar, quedo)) {
                                                    ponerMostrado(quedo)
                                                    avisar(quedo)
                                                }
                                            }
                                        },
                                        onDragCancel = { if (a.cual == c.id) a.cual = null },
                                    )
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = null, tint = Tema.colores.apagado)
                            }
                        }
                    }
                    if (i < orden.lastIndex) HorizontalDivider(color = Tema.colores.linea)
                }
            }
        }
    }
}
