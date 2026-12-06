// Empezar, cerrar y reabrir el viaje. El estado no se guarda: se cambia el estado a mano o la fecha de fin.
package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.PlanDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate

/** Hasta cuándo se estira un viaje que terminó: [dias] desde hoy, o sin fecha de fin (null). */
enum class NuevoFin(val dias: Long?) { TRES_DIAS(3), UNA_SEMANA(7), SIN_FECHA(null) }

object CambioDeEstado {
    fun plan(v: Viaje) = PlanDelViaje(v.estadoManual, v.fechaInicio, v.fechaFin, v.zonaHoraria)

    /** Sin el estado puesto a mano, ¿seguiría cerrado? (Entonces para reabrir hace falta otra fecha de fin.) */
    fun terminoPorFechas(v: Viaje, ahoraMs: Long) = EstadoDelViaje.estado(plan(v).copy(estadoManual = null), ahoraMs) == EstadoViaje.CERRADO

    fun empezar(viaje: String) = cambio(viaje, mapOf("estado_manual" to JsonPrimitive("EN_CURSO")))

    fun cerrar(viaje: String) = cambio(viaje, mapOf("estado_manual" to JsonPrimitive("CERRADO")))

    fun automatico(viaje: String) = cambio(viaje, mapOf("estado_manual" to JsonNull))

    /** En qué quedaría sin el estado puesto a mano. */
    fun sinLoPuestoAMano(v: Viaje, ahoraMs: Long) = EstadoDelViaje.estado(plan(v).copy(estadoManual = null), ahoraMs)

    /** Reabre uno cerrado a mano: vuelve a seguir las fechas, salvo que así quedara sin empezar (estaba en curso). */
    fun reabrirCerradoAMano(viaje: String, v: Viaje, ahoraMs: Long) =
        if (sinLoPuestoAMano(v, ahoraMs) == EstadoViaje.PLANIFICADO) empezar(viaje) else automatico(viaje)

    /** La fecha de fin que quedaría, contando desde hoy en la zona del viaje. */
    fun fin(v: Viaje, nuevo: NuevoFin, ahoraMs: Long): String? =
        nuevo.dias?.let { LocalDate.parse(EstadoDelViaje.diaEn(ahoraMs, v.zonaHoraria)).plusDays(it).toString() }

    /** Reabre un viaje que terminó por fechas: nueva fecha de fin; si así quedara sin empezar (sin salida), en curso. */
    fun reabrir(viaje: String, v: Viaje, nuevo: NuevoFin, ahoraMs: Long): List<CambioDePlan> {
        val fin = fin(v, nuevo, ahoraMs)
        val queda = EstadoDelViaje.estado(plan(v).copy(estadoManual = null, fechaFin = fin), ahoraMs)
        val campos = buildMap<String, JsonElement> {
            put("fecha_fin", fin?.let(::JsonPrimitive) ?: JsonNull)
            if (queda == EstadoViaje.PLANIFICADO) put("estado_manual", JsonPrimitive("EN_CURSO"))
            else if (v.estadoManual != null) put("estado_manual", JsonNull)
        }
        return cambio(viaje, campos)
    }

    private fun cambio(viaje: String, campos: Map<String, JsonElement>) = listOf(CambioDePlan("trip.update", "trip", viaje, JsonObject(campos)))
}
