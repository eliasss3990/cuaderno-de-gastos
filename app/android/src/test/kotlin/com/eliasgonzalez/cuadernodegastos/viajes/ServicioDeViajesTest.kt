package com.eliasgonzalez.cuadernodegastos.viajes

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado as ResultadoDelMotor
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoOp
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.FinDelCiclo
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.OpDelServidor
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Sincronizador
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.ViajeLocal
import com.eliasgonzalez.cuadernodegastos.red.Credenciales
import com.eliasgonzalez.cuadernodegastos.red.MonedaNueva
import com.eliasgonzalez.cuadernodegastos.red.Perfil
import com.eliasgonzalez.cuadernodegastos.red.Rechazo
import com.eliasgonzalez.cuadernodegastos.red.Resultado
import com.eliasgonzalez.cuadernodegastos.red.ViajeNuevo
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Un servidor de mentira: crea el viaje, y al sincronizar baja su alta (como lo escribe el servidor). */
private class Puertos : PuertosDeViajes {
    val viaje = "018f3a6e-1000-7000-8000-000000000001"
    val dispositivo = "018f3a6e-0000-7000-8000-00000000000a"
    val almacen = AlmacenMemoria()
    val sinc = Sincronizador(almacen) { 1_802_000_000_000 }
    var alta: Resultado<Credenciales> = Resultado.Ok(Credenciales(viaje, dispositivo, "018f3a6e-0b00-7000-8000-000000000001", "t"))
    var finesDeBajar = ArrayDeque<FinDelCiclo>()
    var creado: ViajeNuevo? = null
    var codigo: String? = null
    val vinculados = mutableListOf<String>()
    private var bajado = false

    override fun crear(viaje: ViajeNuevo, quien: Perfil): Resultado<Credenciales> {
        creado = viaje
        return alta
    }

    override fun unirse(codigo: String, quien: Perfil): Resultado<Credenciales> {
        this.codigo = codigo
        return alta
    }

    override fun vinculado(viaje: String) = viaje in vinculados

    override fun bajado(viaje: String) = LectorDelViaje(almacen).viaje() != null

    override fun tieneValor(viaje: String, entidad: String, id: String, campo: String) =
        almacen.leerCampo(entidad, id, campo).let { it != null && it != kotlinx.serialization.json.JsonNull }

    /** Tipos de operación que el viaje no acepta. */
    var rechaza = emptySet<String>()

    override fun vincular(c: Credenciales) {
        vinculados += c.viaje
        almacen.guardarViajeLocal(ViajeLocal(c.dispositivo, c.integrante))
    }

    override fun sincronizar(viaje: String): FinDelCiclo {
        val fin = finesDeBajar.removeFirstOrNull() ?: FinDelCiclo.AlDia
        if (fin == FinDelCiclo.AlDia && !bajado) {
            val v = creado ?: ViajeNuevo("V", "America/Asuncion", listOf(MonedaNueva("PYG", 0, "₲")))
            val monedas = JsonArray(v.monedas.map { JsonObject(mapOf("codigo" to JsonPrimitive(it.codigo), "decimales" to JsonPrimitive(it.decimales), "simbolo" to JsonPrimitive(it.simbolo))) })
            val payload = buildMap {
                put("nombre", JsonPrimitive(v.nombre))
                put("zona_horaria", JsonPrimitive(v.zonaHoraria))
                put("monedas", monedas)
                v.fechaInicio?.let { put("fecha_inicio", JsonPrimitive(it)) }
                v.fechaFin?.let { put("fecha_fin", JsonPrimitive(it)) }
            }
            sinc.aplicarBajada(listOf(OpDelServidor("018f3a6e-9000-7000-8000-000000000000", "trip.create", "trip", this.viaje, Reloj.formatear(Hlc(1_801_999_000_000, 0, dispositivo)), JsonObject(payload), 1, 1)), null)
            bajado = true
        }
        return fin
    }

    override fun registrar(viaje: String, op: (Sincronizador) -> Operacion): ResultadoDelMotor =
        op(sinc).let { o -> if (o.tipo in rechaza) ResultadoDelMotor.Rechazada(com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Razon.VIAJE_CERRADO) else sinc.registrar(o) }
}

class ServicioDeViajesTest {
    private val p = Puertos()
    private val esperas = mutableListOf<Long>()
    private val s = ServicioDeViajes(p, { 1_802_000_000_000 }) { esperas += it }
    private val yo = Perfil("Pixel", "Eli", "#E8E4F3", "🙂")
    private val plan = PlanNuevo(
        nombre = "Brasil 2027",
        zonaHoraria = "America/Asuncion",
        monedas = listOf(MonedaNueva("PYG", 0, "₲"), MonedaNueva("BRL", 2, "R$")),
        fechaInicio = "2027-02-15",
        fechaFin = "2027-02-28",
        topes = mapOf("PYG" to 10_000_000L, "BRL" to 560_000L),
        efectivoInicial = mapOf("PYG" to 1_500_000L),
        objetivos = "Conocer las Cataratas",
    )

    @Test
    fun crearDaDeAltaBajaElViajeYGuardaElPlanParaSubir() {
        assertEquals(AltaDeViaje.Lista(p.viaje), s.crear(plan, yo))
        assertEquals(ViajeNuevo("Brasil 2027", "America/Asuncion", plan.monedas, "2027-02-15", "2027-02-28"), p.creado)
        assertEquals(listOf(p.viaje), p.vinculados)
        val lector = LectorDelViaje(p.almacen)
        val m = lector.monedas().associateBy { it.moneda.codigo }
        assertEquals(10_000_000L to 1_500_000L, m.getValue("PYG").topeMinor to m.getValue("PYG").efectivoInicialMinor)
        assertEquals(560_000L to null, m.getValue("BRL").topeMinor to m.getValue("BRL").efectivoInicialMinor)
        assertEquals("Conocer las Cataratas", lector.viaje()!!.objetivos)
        // dos monedas con algo y los objetivos: tres operaciones propias esperando subir
        assertEquals(3, p.almacen.enEstado(EstadoOp.PENDIENTE).size)
    }

    @Test
    fun siElViajeQuedoRevocadoNoSeSigueIntentando() {
        val q = Puertos().also { it.finesDeBajar.addAll(listOf(FinDelCiclo.Revocado)) }
        assertEquals(AltaDeViaje.SinPlan(q.viaje, plan), ServicioDeViajes(q, { 1_802_000_000_000 }) { error("no debía esperar") }.crear(plan, yo))
        // los otros dos fines quedaron sin pedir
        assertEquals(0, q.finesDeBajar.size)
    }

    @Test
    fun unPlanSinTopesNiObjetivosNoGuardaNadaMas() {
        assertEquals(AltaDeViaje.Lista(p.viaje), s.crear(plan.copy(topes = emptyMap(), efectivoInicial = mapOf("PYG" to null), objetivos = "  "), yo))
        assertTrue(p.almacen.enEstado(EstadoOp.PENDIENTE).isEmpty())
    }

    @Test
    fun siNoSePuedeBajarReintentaYSigueSinElPlan() {
        p.finesDeBajar.addAll(listOf(FinDelCiclo.Reintentar(1000), FinDelCiclo.Reintentar(1000)))
        assertEquals(AltaDeViaje.Lista(p.viaje), s.crear(plan, yo))
        // espera lo que pide el ciclo (con un tope de 3 s) entre intentos, no después del último
        assertEquals(listOf(1000L, 1000L), esperas)
        val q = Puertos().also { it.finesDeBajar.addAll(listOf(FinDelCiclo.Reintentar(60_000), FinDelCiclo.Reintentar(500), FinDelCiclo.Reintentar(9))) }
        val esperasQ = mutableListOf<Long>()
        val sq = ServicioDeViajes(q, { 1_802_000_000_000 }) { esperasQ += it }
        // el plan cargado viaja en el resultado y se puede volver a intentar
        assertEquals(AltaDeViaje.SinPlan(q.viaje, plan), sq.crear(plan, yo))
        assertEquals(listOf(3_000L, 500L), esperasQ)
        assertEquals(listOf(q.viaje), q.vinculados)
        assertTrue(q.almacen.enEstado(EstadoOp.PENDIENTE).isEmpty())
        assertEquals(AltaDeViaje.Lista(q.viaje), sq.guardarPlan(q.viaje, plan))
        assertEquals(10_000_000L, LectorDelViaje(q.almacen).monedas().single { it.moneda.codigo == "PYG" }.topeMinor)
    }

    @Test
    fun unPlanInvalidoNoLlegaAlServidor() {
        val casos = listOf(
            plan.copy(nombre = " ") to "nombre",
            plan.copy(monedas = emptyList(), topes = emptyMap(), efectivoInicial = emptyMap()) to "monedas",
            plan.copy(monedas = plan.monedas + MonedaNueva("PYG", 0, "₲")) to "monedas",
            plan.copy(fechaFin = "2027-02-14") to "fecha_fin",
            plan.copy(topes = mapOf("USD" to 5L)) to "monedas",
            plan.copy(efectivoInicial = mapOf("PYG" to -1L)) to "montos",
            plan.copy(topes = mapOf("BRL" to -5L)) to "montos",
            plan.copy(zonaHoraria = "Marte/Olympus") to "zona_horaria",
            plan.copy(zonaHoraria = "") to "zona_horaria",
            plan.copy(fechaInicio = "15/02/2027") to "fechas",
            plan.copy(fechaFin = "2027-02-30") to "fechas",
        )
        for ((malo, campo) in casos) {
            val r = s.crear(malo, yo)
            assertEquals(malo.toString(), campo, (r as AltaDeViaje.PlanInvalido).campo)
        }
        assertEquals(null, p.creado)
        // sin fecha de fin, o el mismo día, está bien
        assertEquals(null, plan.copy(fechaFin = null).problema())
        assertEquals(null, plan.copy(fechaFin = "2027-02-15").problema())
    }

    @Test
    fun unaFallaAlCrearOUnirseNoVinculaNada() {
        for (f in listOf(Resultado.SinConexion, Resultado.Incierto, Resultado.AppDesactualizada, Resultado.Rechazado(Rechazo.CODIGO_INVALIDO, "código inválido"))) {
            p.alta = f
            assertEquals(AltaDeViaje.Fallo(f), s.crear(plan, yo))
            assertEquals(AltaDeViaje.Fallo(f), s.unirse("abcd2345", yo))
        }
        assertTrue(p.vinculados.isEmpty())
    }

    @Test
    fun unirseNormalizaElCodigoVinculaYBaja() {
        assertEquals(AltaDeViaje.Lista(p.viaje), s.unirse("  k7m4-9xq2 ", yo))
        assertEquals("K7M4-9XQ2", p.codigo)
        assertEquals(listOf(p.viaje), p.vinculados)
        assertEquals("V", LectorDelViaje(p.almacen).viaje()!!.nombre)
        // sin conexión después de unirse: igual queda vinculado, y la pantalla sabe que falta bajar
        val q = Puertos().also { it.finesDeBajar.addAll(List(3) { FinDelCiclo.Reintentar(1000) }) }
        assertEquals(AltaDeViaje.Lista(q.viaje, alDia = false), ServicioDeViajes(q).unirse("X", yo))
        // otra vez el mismo viaje: ya estaba, y no se vincula de nuevo
        assertEquals(AltaDeViaje.YaEstaba(p.viaje), s.unirse("otro-codigo", yo))
        assertEquals(listOf(p.viaje), p.vinculados)
    }

    @Test
    fun elPlanQueNoSePudoGuardarQuedaAnotadoYSeAplicaCuandoElViajeBaja() {
        val guardados = PlanesEnMemoria()
        val q = Puertos().also { it.finesDeBajar.addAll(List(3) { FinDelCiclo.Reintentar(1) }) }
        val sq = ServicioDeViajes(q, { 1_802_000_000_000 }, guardados) { }
        assertEquals(AltaDeViaje.SinPlan(q.viaje, plan), sq.crear(plan, yo))
        assertTrue(sq.planSinGuardar(q.viaje) == PlanSinGuardar.PENDIENTE)
        // sin el viaje bajado no se registra nada
        sq.aplicarPendiente(q.viaje)
        assertTrue(sq.planSinGuardar(q.viaje) == PlanSinGuardar.PENDIENTE && q.almacen.enEstado(EstadoOp.PENDIENTE).isEmpty())
        // otro servicio (la app se cerró y volvió) con lo anotado
        q.sincronizar(q.viaje)
        val otro = ServicioDeViajes(q, { 1_802_000_000_000 }, guardados) { }
        otro.aplicarPendiente(q.viaje)
        otro.aplicarPendiente(q.viaje)
        assertEquals(3, q.almacen.enEstado(EstadoOp.PENDIENTE).size)
        assertEquals("Conocer las Cataratas", LectorDelViaje(q.almacen).viaje()!!.objetivos)
        assertTrue(otro.planSinGuardar(q.viaje) == PlanSinGuardar.NO)
    }


    @Test
    fun unRechazoNoArrastraAlRestoYQuedaDicho() {
        p.rechaza = setOf("currency.update")
        assertEquals(AltaDeViaje.Lista(p.viaje), s.crear(plan, yo))
        assertEquals("Conocer las Cataratas", LectorDelViaje(p.almacen).viaje()!!.objetivos)
        assertEquals(PlanSinGuardar.RECHAZADO, s.planSinGuardar(p.viaje))
        // no se reintenta para siempre
        p.rechaza = emptySet()
        s.aplicarPendiente(p.viaje)
        assertEquals(1, p.almacen.enEstado(EstadoOp.PENDIENTE).size)
        s.descartarPlan(p.viaje)
        assertEquals(PlanSinGuardar.NO, s.planSinGuardar(p.viaje))
    }

    @Test
    fun alAplicarTardeNoSePisaLoQueAlguienYaCargo() {
        val guardados = PlanesEnMemoria()
        assertEquals(AltaDeViaje.Lista(p.viaje), s.crear(plan.copy(topes = mapOf("PYG" to 7L), efectivoInicial = emptyMap(), objetivos = "los de otro"), yo))
        guardados.guardar(p.viaje, PlanPendiente(mapOf("PYG" to 99L, "BRL" to 5L), emptyMap(), "los míos"))
        ServicioDeViajes(p, { 1_802_000_000_000 }, guardados) { }.aplicarPendiente(p.viaje)
        val lector = LectorDelViaje(p.almacen)
        assertEquals(listOf(7L, 5L), listOf("PYG", "BRL").map { c -> lector.monedas().single { it.moneda.codigo == c }.topeMinor })
        assertEquals("los de otro", lector.viaje()!!.objetivos)
        assertEquals(null, guardados.leer(p.viaje))
    }

    @Test
    fun alVolverAUnirseElPlanViejoSeDescartaYSinVinculoNoSeAplica() {
        val guardados = PlanesEnMemoria()
        val sq = ServicioDeViajes(p, { 1_802_000_000_000 }, guardados) { }
        guardados.guardar(p.viaje, PlanPendiente(mapOf("PYG" to 99L), emptyMap(), null))
        sq.aplicarPendiente(p.viaje)
        assertTrue(p.almacen.enEstado(EstadoOp.PENDIENTE).isEmpty() && guardados.leer(p.viaje) != null)
        sq.unirse("codigo", yo)
        assertEquals(null, guardados.leer(p.viaje))
    }

    @Test
    fun siGuardarElPlanFallaDespuesDeCrearSeEntraIgual() {
        val roto = object : PlanesPendientes by PlanesEnMemoria() {
            override fun guardar(viaje: String, plan: PlanPendiente) = error("disco lleno")
        }
        assertEquals(AltaDeViaje.SinPlan(p.viaje, plan), ServicioDeViajes(p, { 1_802_000_000_000 }, roto) { }.crear(plan, yo))
        assertEquals(listOf(p.viaje), p.vinculados)
    }
}
