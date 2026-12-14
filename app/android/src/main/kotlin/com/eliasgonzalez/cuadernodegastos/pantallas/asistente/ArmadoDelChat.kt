// Une el chat con la app: de dónde sale cada cosa que necesita.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

import kotlinx.coroutines.launch
import android.content.pm.PackageManager
import com.eliasgonzalez.cuadernodegastos.ubicacion.PERMISOS_DE_UBICACION
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Razon
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.TipoDePropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Propuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.AplicarPropuesta
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.Aplicacion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.eliasgonzalez.cuadernodegastos.CuadernoApp
import com.eliasgonzalez.cuadernodegastos.dominio.asistente.FallaDelChat
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.PlanDelViaje
import com.eliasgonzalez.cuadernodegastos.red.Respuesta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Cómo abrir el asistente desde Hoy y Gastos, o null si el servidor no lo tiene encendido. */
@Composable
fun entradaAlAsistente(app: CuadernoApp, viaje: String, alAbrir: () -> Unit): (() -> Unit)? {
    val asistente by produceState<com.eliasgonzalez.cuadernodegastos.asistente.AsistenteDeLaApp?>(null, app) { value = withContext(Dispatchers.IO) { app.asistente } }
    val a = asistente ?: return null
    val disponible by a.disponible.collectAsState()
    LaunchedEffect(viaje) { withContext(Dispatchers.IO) { runCatching { a.revisar(viaje) } } }
    return if (disponible) alAbrir else null
}

fun puertosDelChat(app: CuadernoApp, viaje: String): PuertosDelChat {
    fun cliente() = app.asistente.cliente(viaje)
    fun delViaje() = app.sincronizacion.lector(viaje).viaje()
    return PuertosDelChat(
        viaje = {
            val v = delViaje()
            val momento = when (v?.let { EstadoDelViaje.estado(PlanDelViaje(it.estadoManual, it.fechaInicio, it.fechaFin, it.zonaHoraria), app.sincronizacion.ahora(viaje)) }) {
                EstadoViaje.CERRADO -> MomentoDelViaje.CERRADO
                EstadoViaje.PLANIFICADO -> MomentoDelViaje.PLANIFICADO
                else -> MomentoDelViaje.EN_CURSO
            }
            ViajeDelChat(v?.nombre.orEmpty(), momento)
        },
        pendientes = { app.sincronizacion.pendientes(viaje) },
        ligar = { app.asistente.ligar(viaje) },
        historial = { antes -> cliente()?.historial(antes) ?: Respuesta.Mal(FallaDelChat.REVOCADO) },
        borrar = { cliente()?.borrarElChat() ?: Respuesta.Mal(FallaDelChat.REVOCADO) },
        envio = { cliente()?.envio() },
        armar = { p ->
            val s = app.sincronizacion
            val lector = s.lector(p.viajeId)
            lector.viaje()?.let { v ->
                val monedas = lector.monedas()
                val gastos = lector.gastos()
                val autor = gastos.firstOrNull { g -> g.id == p.gastoId }?.autor
                ArmadoDeTarjeta.armar(
                    p, lector.categorias(), monedas.map { m -> m.moneda }, gastos, monedas.associate { m -> m.moneda.codigo to m.topeMinor }, s.ahora(p.viajeId),
                    otroViaje = v.nombre.takeIf { p.viajeId != viaje },
                    quien = lector.integrantes().firstOrNull { i -> i.id == autor }?.let { i -> "${i.emoji} ${i.apodo}" },
                    hayUbicacion = app.ajustes.ubicacion.value && PERMISOS_DE_UBICACION.any { permiso -> app.checkSelfPermission(permiso) == PackageManager.PERMISSION_GRANTED },
                )
            }
        },
        aplicar = { p -> aplicarPropuesta(app, p) },
        decidir = { p, estado -> app.asistente.anotarDecision(viaje, p.id, estado) },
        informar = { app.asistente.informarDecisiones() },
        decididas = { app.asistente.decididasSinAvisar() },
        yaGuardada = { p -> app.sincronizacion.lector(p.viajeId).gastos().any { it.id == p.gastoId } },
        datos = {
            val lector = app.sincronizacion.lector(viaje)
            val propio = app.sincronizacion.credenciales(viaje)?.integrante
            val zona = ZoneId.systemDefault()
            JsonObject(
                buildMap {
                    put("ahora", JsonPrimitive(OffsetDateTime.now(zona).withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)))
                    put("zona_horaria", JsonPrimitive(zona.id))
                    lector.integrantes().firstOrNull { it.id == propio }?.let { put("integrante", JsonPrimitive(it.apodo)) }
                    lector.viaje()?.let { put("viaje_en_pantalla", JsonObject(mapOf("id" to JsonPrimitive(it.id), "nombre" to JsonPrimitive(it.nombre)))) }
                    put("pendientes_de_enviar", JsonPrimitive(app.sincronizacion.pendientes(viaje)))
                },
            )
        },
    )
}

/** El mismo registro que hacen las pantallas: funciona sin conexión y queda a nombre de la persona. */
private fun aplicarPropuesta(app: CuadernoApp, p: Propuesta): ResultadoDeAplicar {
    val s = app.sincronizacion
    fun calcular(marca: String) = AplicarPropuesta.de(p, s.lector(p.viajeId).gastos(), s.ahora(p.viajeId), marca)
    return when (calcular("")) {
        Aplicacion.YaHecho -> ResultadoDeAplicar.HECHO
        Aplicacion.CambioEntretanto -> ResultadoDeAplicar.CAMBIO
        is Aplicacion.Registrar -> {
            val r = s.registrar(p.viajeId) { sinc -> (calcular(sinc.nuevaMarca()) as Aplicacion.Registrar).operacion }
            when {
                r is Resultado.Rechazada -> if (r.razon == Razon.VIAJE_CERRADO) ResultadoDeAplicar.CERRADO else ResultadoDeAplicar.NO_SE_PUDO
                else -> {
                    // como al guardar desde la pantalla de cargar (respeta el ajuste de ubicación)
                    if (p.tipo == TipoDePropuesta.CARGAR && !p.sinUbicacion) app.alcance.launch { app.ubicacion.alConfirmar(p.viajeId, p.gastoId) }
                    ResultadoDeAplicar.HECHO
                }
            }
        }
    }
}
