// Arma las frases del historial de un gasto: «Mamá cambió Lugar: «Do Porto» → «Restaurante Do Porto»».
package com.eliasgonzalez.cuadernodegastos.pantallas.historial

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.CambioDeHistorial
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.HistorialDelGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Formatos
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.Perfiles
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.ZoneId

object ArmadoDeHistorial {
    private val etiquetas = mapOf(
        "monto_minor" to "Monto", "moneda" to "Moneda", "categoria_id" to "Categoría", "cuando_ocurrio" to "Hora", "dia_imputado" to "Día",
        "concepto" to "Concepto", "lugar" to "Lugar", "metodo_pago" to "Forma de pago", "alias_tarjeta" to "Tarjeta", "nota" to "Nota",
    )

    private fun valor(h: HistorialDelGasto, c: CambioDeHistorial.Campo, v: JsonElement?, zona: ZoneId): String? {
        val campo = c.campo
        if (v == null || v is JsonNull) return null
        val p = v as? JsonPrimitive ?: return v.toString()
        return when (campo) {
            "monto_minor" -> p.longOrNull?.let { Dinero.formatear(it, c.moneda?.let(h.monedas::get) ?: h.moneda) }
            "categoria_id" -> h.categorias[p.content] ?: p.content
            "dia_imputado" -> Formatos.fechaLarga(p.content)
            "cuando_ocurrio" -> p.longOrNull?.let { Instant.ofEpochMilli(it).atZone(zona).let { t -> "%02d:%02d".format(java.util.Locale.ROOT, t.hour, t.minute) } }
            "metodo_pago" -> ArmadoDeHoy.metodoDePago(p.content)
            else -> p.content
        } ?: p.content
    }

    /** «Hoy 13:55», «Ayer 20:10» o «6 dic 13:55». */
    fun cuando(ms: Long, ahoraMs: Long, zona: ZoneId): String {
        val t = Instant.ofEpochMilli(ms).atZone(zona)
        val hoy = Instant.ofEpochMilli(ahoraMs).atZone(zona).toLocalDate()
        val hora = "%02d:%02d".format(java.util.Locale.ROOT, t.hour, t.minute)
        return when (t.toLocalDate()) {
            hoy -> "Hoy $hora"
            hoy.minusDays(1) -> "Ayer $hora"
            else -> "${Formatos.diaYMes(t.toLocalDate().toString())} $hora"
        }
    }

    fun armar(h: HistorialDelGasto, ahoraMs: Long): HistorialEstado {
        val zona = ZoneId.of(h.zonaHoraria)
        return HistorialEstado(
            gasto = "${ArmadoDeHoy.titulo(h.gasto)} · ${Dinero.formatear(h.gasto.gasto.montoMinor, h.moneda)}",
            filas = h.entradas.map { e ->
                val quien = e.autor?.apodo ?: "Alguien"
                val emoji = e.autor?.emoji ?: "🙂"
                val fondo = Perfiles.emojis.firstOrNull { it.emoji == emoji }?.fondo ?: "#E8E8E8"
                val frase = buildList {
                    add(Trozo(quien, fuerte = true))
                    when (val c = e.cambio) {
                        CambioDeHistorial.Creado -> add(Trozo(" creó el gasto"))
                        is CambioDeHistorial.Campo -> {
                            val campo = etiquetas[c.campo] ?: c.campo
                            val antes = valor(h, c, c.antes, zona)
                            val despues = valor(h, c, c.despues, zona)
                            when {
                                despues == null -> { add(Trozo(" quitó ")); add(Trozo(campo, fuerte = true)) }
                                antes == null -> { add(Trozo(" agregó ")); add(Trozo(campo, fuerte = true)); add(Trozo(": «$despues»")) }
                                else -> { add(Trozo(" cambió ")); add(Trozo(campo, fuerte = true)); add(Trozo(": «$antes» → «$despues»")) }
                            }
                        }
                        is CambioDeHistorial.PonerUbicacion -> {
                            add(Trozo(if (c.habiaOtra) " cambió la " else " agregó la "))
                            add(Trozo("ubicación", fuerte = true))
                            c.precisionM?.let { add(Trozo(" (±${Math.round(it)} m)")) }
                        }
                        CambioDeHistorial.QuitarUbicacion -> { add(Trozo(" quitó la ")); add(Trozo("ubicación", fuerte = true)) }
                        CambioDeHistorial.Papelera -> add(Trozo(" envió el gasto a la papelera"))
                        CambioDeHistorial.Restaurado -> add(Trozo(" restauró el gasto"))
                        CambioDeHistorial.ComprobanteAgregado -> add(Trozo(" agregó un comprobante"))
                        CambioDeHistorial.ComprobanteQuitado -> add(Trozo(" quitó un comprobante"))
                        CambioDeHistorial.SinDetalle -> add(Trozo(" cambió algo del gasto"))
                    }
                }
                FilaDeHistorial(emoji, fondo, frase, cuando(e.ms, ahoraMs, zona), sinEnviar = e.sinEnviar)
            },
        )
    }
}
