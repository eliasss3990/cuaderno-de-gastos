// Los textos de la pestaña Efectivo del Resumen.
package com.eliasgonzalez.cuadernodegastos.pantallas.resumen

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.BaseDelEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.MovimientoDeEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.SaldoDeEfectivo
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.TipoDeMovimiento
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.ArmadoDeHoy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object ArmadoDeEfectivo {
    private val dias = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")

    /** «hoy 21:00», «ayer 21:00» o «lun 15 · 09:10». */
    fun cuando(ms: Long, ahoraMs: Long, zona: ZoneId): String {
        val f = Instant.ofEpochMilli(ms).atZone(zona)
        val hoy = Instant.ofEpochMilli(ahoraMs).atZone(zona).toLocalDate()
        val hora = "%02d:%02d".format(f.hour, f.minute)
        return when (f.toLocalDate()) {
            hoy -> "hoy $hora"
            hoy.minusDays(1) -> "ayer $hora"
            else -> "${dias[f.dayOfWeek.value - 1]} ${f.dayOfMonth} · $hora"
        }
    }

    private fun monto(minor: Long, codigo: String, monedas: Map<String, Moneda>) =
        (monedas[codigo]?.takeIf { minor <= Dinero.MAX_MONTO_MINOR && minor >= -Dinero.MAX_MONTO_MINOR }?.let { Dinero.formatear(minor, it) } ?: "$codigo $minor").replace(' ', '\u00a0')

    fun tarjeta(s: SaldoDeEfectivo, monedas: Map<String, Moneda>, ahoraMs: Long, zona: ZoneId): TarjetaDeEfectivo {
        fun m(v: Long) = monto(v, s.moneda, monedas)
        val partes = buildList {
            when (s.base) {
                BaseDelEfectivo.AJUSTE_A_MANO -> add("Ajustado a mano ${cuando(s.baseEn!!, ahoraMs, zona)} en ${m(s.baseMinor)}")
                BaseDelEfectivo.EFECTIVO_INICIAL -> add("Efectivo inicial ${m(s.baseMinor)}")
                BaseDelEfectivo.NINGUNA -> add("Sin efectivo inicial ni ajuste a mano: el saldo cuenta solo lo registrado")
            }
            if (s.recibidoMinor > 0) add("recibiste ${m(s.recibidoMinor)} (cambios y retiros)")
            if (s.entregadoMinor > 0) add("entregaste ${m(s.entregadoMinor)} en cambios")
            if (s.gastadoMinor > 0) add(if (s.base == BaseDelEfectivo.AJUSTE_A_MANO) "desde entonces gastaste ${m(s.gastadoMinor)}" else "gastos en efectivo ${m(s.gastadoMinor)}")
        }
        return TarjetaDeEfectivo(s.moneda, "Efectivo en ${ArmadoDeHoy.plural(s.moneda).lowercase()}", m(s.saldoMinor), s.saldoMinor < 0, partes.joinToString(" · "))
    }

    fun fila(mov: MovimientoDeEfectivo, monedas: Map<String, Moneda>, ahoraMs: Long, zona: ZoneId): FilaDeMovimiento {
        fun m(v: Long?, c: String?) = if (v != null && c != null) monto(v, c, monedas) else "?"
        val (emoji, titulo, detalle) = when (mov.tipo) {
            TipoDeMovimiento.CAMBIO -> Triple("💱", "Cambio", "Entregué ${m(mov.montoSaleMinor, mov.monedaSale)} · recibí ${m(mov.montoEntraMinor, mov.monedaEntra)}")
            TipoDeMovimiento.RETIRO -> Triple("🏧", "Retiro del cajero", "Recibí ${m(mov.montoEntraMinor, mov.monedaEntra)}")
            TipoDeMovimiento.AJUSTE -> Triple("✏️", "Ajuste manual", "Ahora tengo ${m(mov.saldoAjusteMinor, mov.monedaAjuste)}")
        }
        return FilaDeMovimiento(mov.id, emoji, titulo, listOfNotNull(detalle, mov.nota?.takeIf { it.isNotBlank() }).joinToString(" · "), cuando(mov.cuando, ahoraMs, zona))
    }
}
