// Arma los textos del resumen del día a partir de las cuentas.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumendeldia

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenDelDia
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import java.time.LocalDate

object ArmadoDeResumenDelDia {
    private val dias = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

    private fun monto(minor: Long, moneda: com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda) = Dinero.formatear(minor, moneda).replace(' ', '\u00a0')

    /** [frases]: las del banco de frases (una por día, siempre la misma para el mismo día); con [serio] no hay emoji ni frase. */
    fun armar(r: ResumenDelDia, serio: Boolean, frases: Array<String>): ResumenDelDiaEstado {
        val dia = LocalDate.parse(r.hoy)
        val nombre = dias[dia.dayOfWeek.value - 1]
        val vacio = r.gastos == 0
        return ResumenDelDiaEstado(
            titulo = if (serio) "Resumen del día" else "Resumen del $nombre",
            emoji = "🌙".takeIf { !serio },
            frase = frases.takeIf { !serio && !vacio && it.isNotEmpty() }?.let { it[Math.floorMod(r.hoy.hashCode(), it.size)] },
            vacio = vacio,
            totales = r.totales.filter { it.gastadoMinor > 0 }.map { TotalDelDia(ArmadoDeHoy.plural(it.moneda.codigo), monto(it.gastadoMinor, it.moneda)) },
            cuenta = (if (r.gastos == 1) "1 gasto" else "${r.gastos} gastos") + when (r.personas) {
                0 -> ""
                1 -> " · 1 persona anotó"
                else -> " · ${r.personas} personas anotaron"
            },
            previstos = r.totales.mapNotNull { t ->
                val p = t.previsto ?: return@mapNotNull null
                ContraPrevisto("${monto(p.gastadoMinor, t.moneda)} de ${monto(p.limiteMinor, t.moneda)}", p.porcentaje, p.nivel)
            },
            masPesaron = r.masPesaron.mapNotNull { g ->
                val moneda = r.totales.firstOrNull { it.moneda.codigo == g.gasto.moneda }?.moneda ?: return@mapNotNull null
                LoQueMasPeso(g.categoria?.emoji?.ifBlank { null } ?: "📦", ArmadoDeHoy.titulo(g), monto(g.gasto.montoMinor, moneda))
            },
        )
    }
}
