package com.eliasgonzalez.cuadernodegastos.pantallas.viaje

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Integrante
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Viaje
import com.eliasgonzalez.cuadernodegastos.red.CelularDelViaje
import com.eliasgonzalez.cuadernodegastos.red.Familia
import com.eliasgonzalez.cuadernodegastos.ui.componentes.estado.Tono
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArmadoDeViajeTest {
    // 18 de febrero de 2027 en Asunción
    private val ahora = 1_802_971_920_000L
    private val viaje = Viaje("v", "Brasil", "America/Asuncion", "2027-02-15", "2027-02-28", null, null)

    @Test
    fun lasFechasDicenQueDiaEs() {
        assertEquals("15 feb al 28 feb · día 4 de 14", ArmadoDeViaje.fechas(viaje, ahora))
        assertEquals("En curso", ArmadoDeViaje.situacion(viaje, ahora))
        assertEquals("15 mar al 20 mar · 6 días", ArmadoDeViaje.fechas(viaje.copy(fechaInicio = "2027-03-15", fechaFin = "2027-03-20"), ahora))
        assertEquals("Desde el 15 feb", ArmadoDeViaje.fechas(viaje.copy(fechaFin = null), ahora))
        assertEquals("Sin fecha de salida", ArmadoDeViaje.fechas(viaje.copy(fechaInicio = null, fechaFin = null), ahora))
        assertEquals("Cerrado", ArmadoDeViaje.situacion(viaje.copy(fechaInicio = "2027-01-01", fechaFin = "2027-01-05"), ahora))
    }

    private fun celular(integrante: String, visto: Long?, seq: Long = 10, pendientes: Long = 0, revocado: Boolean = false) =
        CelularDelViaje("d-$integrante-$revocado", integrante, "Poco", visto, seq, pendientes, revocado)

    @Test
    fun cadaCelularDiceComoEsta() {
        val f = Familia(emptyList(), 10, ahora)
        fun de(c: CelularDelViaje, yo: Boolean = false) = ArmadoDeViaje.celular(c, f, yo).let { listOf(it.visto, it.estado, it.tono) }
        assertEquals(listOf("hace 2 min", "Al día la última vez", Tono.BIEN), de(celular("a", ahora - 120_000)))
        assertEquals(listOf("hace 2 min", "4 sin enviar", Tono.PENDIENTE), de(celular("a", ahora - 120_000, pendientes = 4)))
        // lo último bajado que recuerda el servidor es viejo por un pedido: no se afirma que le falte
        assertEquals(listOf("hace 2 min", "Al día la última vez", Tono.BIEN), de(celular("a", ahora - 120_000, seq = 9)))
        assertEquals(listOf("hace 25 h", "Hace más de un día que no se conecta", Tono.MAL), de(celular("a", ahora - 25 * 3_600_000L)))
        assertEquals(listOf("", "Todavía no se conectó", Tono.PENDIENTE), de(celular("a", null)))
        // el propio está acá y dice lo que sabe él, no lo que recuerda el servidor
        assertEquals(listOf("este celular", "Al día", Tono.BIEN), de(celular("a", null, seq = 0), yo = true))
        assertEquals("2 sin enviar", ArmadoDeViaje.celular(celular("a", ahora, pendientes = 0), f, true, 2).estado)
        assertEquals("15 mar al 15 mar · 1 día", ArmadoDeViaje.fechas(viaje.copy(fechaInicio = "2027-03-15", fechaFin = "2027-03-15"), ahora))
    }

    @Test
    fun organizaPrimeroYSoloCuentaElCelularActivo() {
        val integrantes = listOf(Integrante("n", "Nico", "#FFE2B8", "🐢", false), Integrante("p", "Papá", "#FFE2B8", "🦁", true), Integrante("l", "Lu", "#FFE2B8", "🦜", false))
        val f = Familia(listOf(celular("n", ahora, revocado = true), celular("n", ahora), celular("p", ahora), celular("l", ahora, revocado = true)), 10, ahora)
        val r = ArmadoDeViaje.integrantes(integrantes, f, "p", autores = setOf("l"))
        // sin celular pero con gastos: al final
        assertEquals(listOf("Papá", "Nico", "Lu"), r.map { it.apodo })
        assertEquals("d-n-false", r[1].celular!!.dispositivo)
        assertNull(r[2].celular)
        assertEquals(true, r[0].soyYo)
        assertEquals(listOf(false, false, true), r.map { it.sinCelular })
        // sin celular y sin gastos: no se muestra
        assertEquals(listOf("Papá", "Nico"), ArmadoDeViaje.integrantes(integrantes, f, "p").map { it.apodo })
        // quien organiza se muestra siempre
        val sinOrganizador = Familia(listOf(celular("n", ahora), celular("p", ahora, revocado = true)), 10, ahora)
        assertEquals(listOf("Lu", "Nico", "Papá"), ArmadoDeViaje.integrantes(integrantes, sinOrganizador, "n").map { it.apodo }.sorted())
        // quien se sumó después de pedir la familia no está en ella: se muestra y no se dice que no tenga celular
        val vieja = ArmadoDeViaje.integrantes(integrantes, Familia(listOf(celular("p", ahora)), 10, ahora), "p")
        assertEquals(listOf("Papá", "Lu", "Nico"), vieja.map { it.apodo })
        assertEquals(listOf(false, false, false), vieja.map { it.sinCelular })
        // sin el servidor: del propio igual se sabe; de los demás nada, y no se afirma que no tengan
        val sin = ArmadoDeViaje.integrantes(integrantes, null, "p", 3)
        assertEquals(listOf("Este celular", "3 sin enviar"), listOf(sin[0].celular!!.nombre, sin[0].celular!!.estado))
        assertEquals(listOf(null, null), sin.drop(1).map { it.celular })
        assertEquals(listOf(false, false, false), sin.map { it.sinCelular })
    }
}
