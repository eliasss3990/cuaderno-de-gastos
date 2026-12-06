package com.eliasgonzalez.cuadernodegastos.dominio.gastos

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CambioDeEstadoTest {
    private var ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private val ingesta = Ingesta(a) { ahora }
    private var n = 0
    private val id = "018f3a6e-4000-7000-8000-000000000001"

    private fun procesar(op: (String, String) -> Operacion): Resultado {
        n++
        return ingesta.procesar(op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))))
    }

    private fun aplicar(c: List<CambioDePlan>) = c.forEach { x -> val r = procesar(x::operacion); assertTrue("${x.tipo} $r", r is Resultado.Aceptada) }

    private val viaje = "018f3a6e-1000-7000-8000-000000000001"

    private fun leido() = LectorDelViaje(a).viaje()!!
    private fun estado() = EstadoDelViaje.estado(CambioDeEstado.plan(leido()), ahora)
    private fun avanzar() { n += 10 }

    @Before
    fun antes() {
        procesar { op, m -> Operacion(op, "trip.create", "trip", viaje, m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1) }
    }

    @Test
    fun empezarCerrarYVolverAlAutomatico() {
        assertEquals(EstadoViaje.PLANIFICADO, estado())
        aplicar(CambioDeEstado.empezar(viaje))
        assertEquals(EstadoViaje.EN_CURSO, estado())
        avanzar()
        aplicar(CambioDeEstado.cerrar(viaje))
        assertEquals(EstadoViaje.CERRADO, estado())
        assertEquals(false, CambioDeEstado.terminoPorFechas(leido(), ahora))
        avanzar()
        aplicar(CambioDeEstado.automatico(viaje))
        assertEquals(EstadoViaje.PLANIFICADO, estado())
    }

    @Test
    fun unViajeTerminadoSeReabreConOtraFechaContadaDesdeHoy() {
        val hoy = EstadoDelViaje.diaEn(ahora, "America/Asuncion")
        val antes = EdicionDelPlan.de(leido(), LectorDelViaje(a).monedas())
        aplicar(EdicionDelPlan.cambios(viaje, antes, antes.copy(fechaInicio = "2027-01-01", fechaFin = "2027-01-10")))
        assertEquals(EstadoViaje.CERRADO, estado())
        assertEquals(true, CambioDeEstado.terminoPorFechas(leido(), ahora))
        avanzar()
        aplicar(CambioDeEstado.reabrir(viaje, leido(), NuevoFin.TRES_DIAS, ahora))
        assertEquals(java.time.LocalDate.parse(hoy).plusDays(3).toString(), leido().fechaFin)
        assertEquals(EstadoViaje.EN_CURSO, estado())
        assertEquals(null, CambioDeEstado.fin(leido(), NuevoFin.SIN_FECHA, ahora))
    }

    @Test
    fun reabrirUnoCerradoAManoSinFechasLoDejaEnCurso() {
        aplicar(CambioDeEstado.empezar(viaje))
        avanzar()
        aplicar(CambioDeEstado.cerrar(viaje))
        avanzar()
        aplicar(CambioDeEstado.reabrirCerradoAMano(viaje, leido(), ahora))
        assertEquals(EstadoViaje.EN_CURSO, estado())
    }

    @Test
    fun unoSinSalidaQueTerminoSeReabreEnCurso() {
        val antes = EdicionDelPlan.de(leido(), LectorDelViaje(a).monedas())
        aplicar(EdicionDelPlan.cambios(viaje, antes, antes.copy(fechaFin = "2027-01-10"), cierra = true))
        assertEquals(EstadoViaje.CERRADO, estado())
        avanzar()
        aplicar(CambioDeEstado.reabrir(viaje, leido(), NuevoFin.UNA_SEMANA, ahora))
        assertEquals(EstadoViaje.EN_CURSO, estado())
    }

    @Test
    fun cambiarLasFechasEnElPlanBorraElEstadoPuestoAMano() {
        val antes = EdicionDelPlan.de(leido(), LectorDelViaje(a).monedas())
        // lo cerraron mientras se editaba: cambiar una fecha igual vuelve a las fechas
        aplicar(CambioDeEstado.cerrar(viaje))
        avanzar()
        assertTrue("estado_manual" !in EdicionDelPlan.cambios(viaje, antes, antes.copy(nombre = "Otro")).single().payload)
        aplicar(EdicionDelPlan.cambios(viaje, antes, antes.copy(fechaInicio = "2027-12-01")))
        assertEquals(null, leido().estadoManual)
    }
}
