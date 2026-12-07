package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.AlmacenMemoria
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CalculoDelViajeViewModelTest {
    private val hilo = UnconfinedTestDispatcher()

    @Before
    fun antes() = Dispatchers.setMain(hilo)

    @After
    fun despues() = Dispatchers.resetMain()

    private val lector = { LectorDelViaje(AlmacenMemoria()) }

    @Test
    fun calculaAlEmpezarYRehaceConCadaCambioYConCadaTictacDelReloj() {
        val cambios = MutableStateFlow(0L)
        val reloj = MutableSharedFlow<Unit>(replay = 1).also { it.tryEmit(Unit) }
        var veces = 0
        val vm = CalculoDelViajeViewModel(lector, cambios, reloj, { _, _ -> ++veces }, hilo)
        assertEquals(1, vm.dato.value.valor)
        cambios.value = 1
        assertEquals(2, vm.dato.value.valor)
        // pasada la medianoche no cambia nada en los datos: el reloj hace que «hoy» se vuelva a calcular
        reloj.tryEmit(Unit)
        assertEquals(3, vm.dato.value.valor)
        assertTrue(!vm.dato.value.cargando)
    }

    @Test
    fun siElCalculoFallaDiceQueNoSePudoLeerEnVezDeCerrarLaApp() {
        val vm = CalculoDelViajeViewModel<Int>(lector, MutableStateFlow(0L), MutableStateFlow(Unit), { _, _ -> error("no se pudo") }, hilo)
        assertTrue(vm.dato.value.noSePudoLeer)
        assertEquals(null, vm.dato.value.valor)
    }

    @Test
    fun sinViajeNoHayValorPeroTampocoEsUnError() {
        val vm = CalculoDelViajeViewModel<Int>(lector, MutableStateFlow(0L), MutableStateFlow(Unit), { _, _ -> null }, hilo)
        assertEquals(listOf(false, false, null), listOf(vm.dato.value.cargando, vm.dato.value.noSePudoLeer, vm.dato.value.valor))
    }
}
