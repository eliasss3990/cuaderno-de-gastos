// Arma la papelera a partir de lo que da el dominio: probado aparte.
package com.eliasgonzalez.cuadernodegastos.pantallas.papelera

import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.GastoBorrado
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import java.time.LocalDate
import java.time.ZoneId

object ArmadoDePapelera {
    private val dias = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    private val meses = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    fun armar(borrados: List<GastoBorrado>, monedas: Map<String, Moneda>, zonaHoraria: String): PapeleraEstado {
        val zona = ZoneId.of(zonaHoraria)
        return PapeleraEstado(
            cargando = false,
            gastos = borrados.map { b ->
                val g = b.gasto
                val fila = ArmadoDeHoy.filaDe(g, monedas, zona)
                val d = LocalDate.parse(g.gasto.diaImputado)
                // en la papelera importa de qué día era, no la hora
                val dia = "${dias[d.dayOfWeek.value - 1]} ${d.dayOfMonth} ${meses[d.monthValue - 1]}"
                BorradoEnPantalla(
                    fila.copy(quien = listOfNotNull(g.autor?.let { "${it.emoji} ${it.apodo}" }, dia).joinToString(" · ")),
                    b.borradoPor?.let { "${it.emoji} ${it.apodo}" },
                )
            },
        )
    }
}
