// Arma los textos de las cuatro láminas del resumen final a partir de las cuentas.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MonedaFinal
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenFinalDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import java.time.LocalDate

object ArmadoDeResumenFinal {
    private val dias = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")
    private val meses = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    /** «sáb 20 feb». */
    fun diaCorto(dia: String): String = LocalDate.parse(dia).let { "${dias[it.dayOfWeek.value - 1]} ${it.dayOfMonth} ${meses[it.monthValue - 1]}" }

    private fun monto(minor: Long, m: Moneda) = Dinero.formatear(minor, m).replace(' ', '\u00a0')

    /** Con [serio] (el modo serio de Ajustes) los títulos son neutros: sin emojis ni frases graciosas. */
    fun armar(r: ResumenFinalDelViaje, serio: Boolean): ResumenFinalEstado {
        fun e(emoji: String) = if (serio) "" else " $emoji"
        val rotulo = "${r.viaje.nombre.uppercase()} · ${if (r.dias == 1) "1 DÍA" else "${r.dias} DÍAS"}"
        val hayTopes = r.monedas.any { it.usoDelTope != null }
        fun pasoElTope(m: MonedaFinal) = m.usoDelTope?.let { u -> u.gastadoMinor > u.limiteMinor } == true
        val seFueronDelTope = r.monedas.any(::pasoElTope)
        val todasPasaron = r.monedas.filter { it.usoDelTope != null }.all(::pasoElTope)
        // con unas monedas dentro y otras pasadas no hay un solo veredicto: cada una lo dice en la última lámina
        val verdicto = when {
            !hayTopes -> ""
            todasPasaron -> " · se pasaron del tope"
            seFueronDelTope -> ""
            else -> " · dentro del tope ✓"
        }

        val lamina1 = Lamina(
            rotulo = rotulo,
            titular = if (serio) "Se anotaron ${r.gastos} gastos" else "Ustedes anotaron ${r.gastos} gastos${e("🎉")}",
            tarjetas = buildList {
                add(TarjetaDeLamina("En total gastaron", r.monedas.map { LineaDeLamina(monto(it.totalMinor, it.moneda), grande = true) }, "con fijos y preparación$verdicto"))
                for (m in r.monedas) {
                    val lineas = listOfNotNull(
                        m.gastoMasGrande?.let { LineaDeLamina("Gasto más grande", "${it.categoria?.emoji ?: "📦"} ${ArmadoDeHoy.titulo(it)} · ${monto(it.gasto.montoMinor, m.moneda)}") },
                        m.categoriaTop?.let { LineaDeLamina("Lo que más pesó", "${it.categoria?.emoji ?: "📦"} ${it.categoria?.nombre ?: "Otro"} · ${monto(it.montoMinor, m.moneda)}") },
                    )
                    if (lineas.isNotEmpty()) add(TarjetaDeLamina("En ${ArmadoDeHoy.plural(m.moneda.codigo).lowercase()}", lineas))
                }
            },
        )

        val conDias = r.monedas.filter { it.diaMasCaro != null }
        val lamina2 = Lamina(
            rotulo = "LOS DÍAS",
            titular = if (serio) "Del día más caro al más barato" else "Del día más caro al más tranqui${e("📅")}",
            tarjetas = conDias.map { m ->
                TarjetaDeLamina(
                    "En ${ArmadoDeHoy.plural(m.moneda.codigo).lowercase()}",
                    listOfNotNull(
                        m.diaMasCaro?.let { LineaDeLamina("${if (serio) "" else "📈 "}Más caro · ${diaCorto(it.dia)}", monto(it.montoMinor, m.moneda)) },
                        m.diaMasBarato?.let { LineaDeLamina("${if (serio) "" else "📉 "}Más barato · ${diaCorto(it.dia)}", monto(it.montoMinor, m.moneda)) },
                    ),
                )
            },
            pie = "Sin contar los gastos fijos ni la preparación.",
        )

        val conPromedio = r.monedas.filter { it.promedioMinor != null }
        val conPrevisto = conPromedio.filter { it.previstoMinor != null }
        val pasaron = conPrevisto.all { (it.promedioMinor ?: 0) > (it.previstoMinor ?: 0) }
        val algunaPaso = conPrevisto.any { (it.promedioMinor ?: 0) > (it.previstoMinor ?: 0) }
        val lamina3 = Lamina(
            rotulo = "SU RITMO",
            titular = "${r.gastos} gastos en ${if (r.dias == 1) "1 día" else "${r.dias} días"}${e("🧾")}",
            tarjetas = buildList {
                add(TarjetaDeLamina("Gastaron por día, en promedio", conPromedio.map { LineaDeLamina(monto(it.promedioMinor!!, it.moneda), grande = true) }))
                if (conPrevisto.isNotEmpty()) {
                    add(
                        TarjetaDeLamina(
                            "Lo previsto era", listOf(LineaDeLamina(conPrevisto.joinToString(" · ") { monto(it.previstoMinor!!, it.moneda) }, grande = true)),
                            when {
                                pasaron -> "Se pasaron de lo previsto"
                                algunaPaso -> "Según la moneda: en algunas se pasaron"
                                else -> "✓ Se quedaron por debajo"
                            },
                        ),
                    )
                }
            },
            pie = "Promedio sin gastos fijos ni preparación.",
        )

        val conTope = r.monedas.filter { it.usoDelTope != null }
        val lamina4 = Lamina(
            rotulo = rotulo,
            titular = if (serio) "Gracias por anotar todo" else "Gracias por anotar todo${e("💸")}",
            emojis = r.integrantes.map { it.emoji },
            tarjetas = listOf(
                if (conTope.isNotEmpty()) {
                    val mixto = seFueronDelTope && !todasPasaron
                    TarjetaDeLamina(
                        when {
                            mixto -> "Contra el tope"
                            seFueronDelTope -> "Se pasaron del tope"
                            else -> "Dentro del tope"
                        },
                        conTope.map {
                            val marca = if (!mixto) "" else if (pasoElTope(it)) " ⛔" else " ✓"
                            LineaDeLamina("${monto(it.usoDelTope!!.gastadoMinor, it.moneda)} de ${monto(it.usoDelTope!!.limiteMinor, it.moneda)}$marca", grande = true)
                        },
                    )
                } else {
                    TarjetaDeLamina("En total gastaron", r.monedas.map { LineaDeLamina(monto(it.totalMinor, it.moneda), grande = true) })
                },
            ),
            pie = if (serio) null else "¡Buen viaje de vuelta! 🚙",
        )
        return ResumenFinalEstado(listOf(lamina1, lamina2, lamina3, lamina4))
    }
}
