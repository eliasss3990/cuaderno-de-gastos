package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListaDeViajesTest {
    private fun v(id: String, estado: EstadoViaje, inicio: String?) =
        ViajeEnLista(Viaje(id, id, "America/Asuncion", inicio, null, null, null), estado, 4, 0, emptyMap(), emptyMap())

    private val cerradoViejo = v("cerrado-viejo", EstadoViaje.CERRADO, "2026-01-03")
    private val cerradoNuevo = v("cerrado-nuevo", EstadoViaje.CERRADO, "2026-11-03")
    private val enCurso = v("en-curso", EstadoViaje.EN_CURSO, "2027-02-15")
    private val plan1 = v("plan-cerca", EstadoViaje.PLANIFICADO, "2027-03-01")
    private val plan2 = v("plan-lejos", EstadoViaje.PLANIFICADO, "2027-07-01")
    private val todos = listOf(cerradoViejo, plan2, cerradoNuevo, plan1, enCurso)

    @Test
    fun losAbiertosVanPrimeroYLosCerradosDelMasRecienteAlMasViejo() {
        assertEquals(listOf("en-curso", "plan-cerca", "plan-lejos", "cerrado-nuevo", "cerrado-viejo"), ListaDeViajes.ordenar(todos).map { it.viaje.id })
    }

    @Test
    fun sinElegirNingunoAbreElEnCursoSiNoElPlanificadoMasProximoSiNoElUltimoCerrado() {
        assertEquals("en-curso", ListaDeViajes.elegir(todos, null))
        assertEquals("plan-cerca", ListaDeViajes.elegir(listOf(cerradoViejo, plan2, plan1), null))
        assertEquals("cerrado-nuevo", ListaDeViajes.elegir(listOf(cerradoViejo, cerradoNuevo), null))
        assertNull(ListaDeViajes.elegir(emptyList(), null))
    }

    @Test
    fun elUltimoElegidoManda_ySiYaNoExisteSeUsaLaRegla() {
        assertEquals("cerrado-viejo", ListaDeViajes.elegir(todos, "cerrado-viejo"))
        assertEquals("en-curso", ListaDeViajes.elegir(todos, "borrado"))
    }
}
