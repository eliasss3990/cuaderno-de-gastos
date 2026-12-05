package com.eliasgonzalez.cuadernodegastos.pantallas.papelera

import com.eliasgonzalez.cuadernodegastos.dominio.base.Hlc
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Ingesta
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.ResultadoDePapelera
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CoroutineScope
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import com.eliasgonzalez.cuadernodegastos.ui.componentes.botones.EstadoDeAccion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PapeleraViewModelTest {
    private val hilo = StandardTestDispatcher()
    private val ahora = 1_802_971_920_000L
    private val almacen = AlmacenMemoria()
    private var n = 0
    private val uno = "018f3a6e-2000-7000-8000-0000000000e1"
    private val dos = "018f3a6e-2000-7000-8000-0000000000e2"
    private val avisos = mutableListOf<AvisoDeGastos>()
    private val hechas = mutableListOf<String>()
    private var falla = setOf<String>()
    private var responde = mapOf<String, ResultadoDePapelera>()

    private fun aplicar(tipo: String, entidad: String, id: String, payload: String) {
        n++
        val op = Operacion("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", tipo, entidad, id, Reloj.formatear(Hlc(ahora - 100_000 + n, 0, "018f3a6e-0000-7000-8000-000000000001")), Json.parseToJsonElement(payload).jsonObject, 1)
        assertTrue(Ingesta(almacen) { ahora }.procesar(op) is Resultado.Aceptada)
    }

    private fun gasto(id: String, monto: Int) {
        aplicar("expense.create", "expense", id, """{"monto_minor":$monto,"moneda":"BRL","categoria_id":"otro","cuando_ocurrio":1802969280000,"dia_imputado":"2027-02-18"}""")
        aplicar("expense.delete", "expense", id, """{"eliminado":1}""")
    }

    private fun accion(nombre: String): (String) -> ResultadoDePapelera = { id ->
        hechas += "$nombre $id"
        if (id in falla) error("base") else responde[id] ?: ResultadoDePapelera.HECHO
    }

    private fun vm(alcance: CoroutineScope? = null, restaurar: (String) -> ResultadoDePapelera = accion("restaurar"), eliminar: (String) -> ResultadoDePapelera = accion("eliminar")) =
        PapeleraViewModel({ LectorDelViaje(almacen) }, { 0 }, MutableStateFlow(0L), MutableStateFlow(null), restaurar, eliminar, { avisos += it }, hilo, alcance)

    @Before
    fun antes() {
        Dispatchers.setMain(hilo)
        aplicar("trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", """{"nombre":"Brasil","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""")
        gasto(uno, 800)
        gasto(dos, 950)
    }

    @After
    fun despues() = Dispatchers.resetMain()

    @Test
    fun restaurarYEliminarAvisanComoSalio() = runTest(hilo) {
        val v = vm()
        advanceUntilIdle()
        assertEquals(listOf(dos, uno), v.estado.value.gastos.map { it.fila.id })
        v.alRestaurar(uno)
        // un segundo toque mientras está en camino no manda otra vez, ni la otra acción sobre el mismo gasto
        v.alRestaurar(uno)
        v.alEliminar(uno)
        assertEquals(setOf(uno), v.enCurso.value)
        advanceUntilIdle()
        assertEquals(listOf("restaurar $uno"), hechas)
        assertEquals(AvisoDeGastos.Restaurado("R$ 8,00", "Gasto sin detalle"), avisos.last())
        assertEquals(emptySet<String>(), v.enCurso.value)
        falla = setOf(dos)
        v.alEliminar(dos)
        advanceUntilIdle()
        assertEquals(AvisoDeGastos.NoSePudoEliminar, avisos.last())
        v.alRestaurar(dos)
        advanceUntilIdle()
        assertEquals(AvisoDeGastos.NoSePudoRestaurar, avisos.last())
    }

    @Test
    fun cadaMotivoTieneSuAviso() = runTest(hilo) {
        val v = vm()
        advanceUntilIdle()
        suspend fun con(r: ResultadoDePapelera, hacer: (String) -> Unit): AvisoDeGastos {
            responde = mapOf(uno to r)
            hacer(uno)
            advanceUntilIdle()
            return avisos.last()
        }
        assertEquals(AvisoDeGastos.YaEliminado, con(ResultadoDePapelera.YA_ELIMINADO, v::alRestaurar))
        assertEquals(AvisoDeGastos.ViajeCerrado, con(ResultadoDePapelera.VIAJE_CERRADO, v::alRestaurar))
        assertEquals(AvisoDeGastos.Eliminado("R$ 8,00", "Gasto sin detalle"), con(ResultadoDePapelera.YA_ELIMINADO, v::alEliminar))
        assertEquals(AvisoDeGastos.LoRestauraron("Gasto sin detalle"), con(ResultadoDePapelera.RESTAURADO, v::alEliminar))
        assertEquals(AvisoDeGastos.ViajeCerrado, con(ResultadoDePapelera.VIAJE_CERRADO, v::alEliminar))
    }

    @Test
    fun vaciarEliminaLoConfirmadoUnaSolaVezYDiceComoSalio() = runTest(hilo) {
        val v = vm()
        advanceUntilIdle()
        v.alVaciar(listOf(dos, uno))
        v.alVaciar(listOf(dos, uno))
        assertEquals(EstadoDeAccion.EN_CURSO, v.vaciando.value)
        // mientras se vacía no se restaura nada
        v.alRestaurar(uno)
        advanceUntilIdle()
        assertEquals(listOf("eliminar $dos", "eliminar $uno"), hechas)
        assertEquals(AvisoDeGastos.PapeleraVaciada(2), avisos.last())
        assertEquals(EstadoDeAccion.LISTA, v.vaciando.value)
        // solo lo confirmado; lo que otro restauró no cuenta ni como eliminado ni como fallo
        hechas.clear()
        responde = mapOf(uno to ResultadoDePapelera.RESTAURADO)
        v.alVaciar(listOf(uno))
        advanceUntilIdle()
        assertEquals(listOf("eliminar $uno"), hechas)
        assertEquals(AvisoDeGastos.VaciadaSalvoRestaurados(0, 1), avisos.last())
        responde = emptyMap()
        falla = setOf(uno)
        v.alVaciar(listOf(dos, uno))
        advanceUntilIdle()
        assertEquals(AvisoDeGastos.NoSeVacio(1), avisos.last())
        falla = emptySet()
        responde = mapOf(uno to ResultadoDePapelera.VIAJE_CERRADO)
        v.alVaciar(listOf(uno))
        advanceUntilIdle()
        assertEquals(AvisoDeGastos.ViajeCerrado, avisos.last())
    }

    @Test
    fun siSeSaleMientrasSeVaciaIgualTerminaYAvisa() = runTest(hilo) {
        val store = ViewModelStore()
        val alcance = CoroutineScope(hilo)
        val v = ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = vm(alcance, eliminar = { store.clear(); ResultadoDePapelera.HECHO }) as T
            },
        )[PapeleraViewModel::class.java]
        advanceUntilIdle()
        v.alVaciar(listOf(uno))
        advanceUntilIdle()
        assertEquals(listOf<AvisoDeGastos>(AvisoDeGastos.PapeleraVaciada(1)), avisos)
    }

    @Test
    fun sinViajeEsperaYSiLeerFallaLoDice() = runTest(hilo) {
        val sinViaje = PapeleraViewModel({ LectorDelViaje(AlmacenMemoria()) }, { 0 }, MutableStateFlow(0L), MutableStateFlow(null), accion("r"), accion("e"), {}, hilo)
        val rota = PapeleraViewModel({ error("base") }, { 0 }, MutableStateFlow(0L), MutableStateFlow(null), accion("r"), accion("e"), {}, hilo)
        advanceUntilIdle()
        assertEquals(true, sinViaje.estado.value.cargando)
        assertEquals(true, rota.estado.value.noSePudoLeer)
    }
}
