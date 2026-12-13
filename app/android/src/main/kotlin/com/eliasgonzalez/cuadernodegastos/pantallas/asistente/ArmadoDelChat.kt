// Une el chat con la app: de dónde sale cada cosa que necesita.
package com.eliasgonzalez.cuadernodegastos.pantallas.asistente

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
