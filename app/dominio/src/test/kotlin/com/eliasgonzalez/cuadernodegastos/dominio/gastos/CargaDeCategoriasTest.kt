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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CargaDeCategoriasTest {
    private val ahora = 1_802_971_920_000L
    private val a = AlmacenMemoria()
    private val ingesta = Ingesta(a) { ahora }
    private var n = 0
    private val id = "018f3a6e-4000-7000-8000-000000000001"

    private fun procesar(op: (String, String) -> Operacion): Resultado {
        n++
        return ingesta.procesar(op("018f3a6e-9000-7000-8000-${n.toString().padStart(12, '0')}", Reloj.formatear(Hlc(ahora - 1000 + n, 0, "018f3a6e-0000-7000-8000-000000000001"))))
    }

    private fun aplicar(c: List<CambioDePlan>) = c.forEach { x -> val r = procesar(x::operacion); assertTrue("${x.tipo} $r", r is Resultado.Aceptada) }

    private fun categoria(i: String) = LectorDelViaje(a).categorias().single { it.id == i }

    @Before
    fun antes() {
        procesar { op, m -> Operacion(op, "trip.create", "trip", "018f3a6e-1000-7000-8000-000000000001", m, Json.parseToJsonElement("""{"nombre":"B","zona_horaria":"America/Asuncion","monedas":[{"codigo":"BRL","decimales":2,"simbolo":"R$"}]}""").jsonObject, 1) }
    }

    @Test
    fun seCreaSeEditaSeArchivaYSeRecupera() {
        val comida = BorradorDeCategoria(" Comida ", "🍽️", "#FDE3D3")
        aplicar(CargaDeCategorias.alta(id, comida))
        assertEquals(comida.copy(nombre = "Comida"), CargaDeCategorias.como(categoria(id)))
        val antes = CargaDeCategorias.como(categoria(id))
        assertEquals(emptyList<CambioDePlan>(), CargaDeCategorias.edicion(id, antes, antes))
        val c = CargaDeCategorias.edicion(id, antes, antes.copy(emoji = "🍦"))
        assertEquals(setOf("emoji"), c.single().payload.keys)
        aplicar(c)
        aplicar(CargaDeCategorias.archivar(id, true))
        assertEquals(true, categoria(id).archivada)
        aplicar(CargaDeCategorias.archivar(id, false))
        assertEquals(false, categoria(id).archivada)
    }

    @Test
    fun elOrdenElegidoMandaYSoloViajanLasQueSeMueven() {
        val b = "018f3a6e-4000-7000-8000-000000000002"
        aplicar(CargaDeCategorias.alta(id, BorradorDeCategoria("Zapatos", "🎁", "#FFF0CC")))
        aplicar(CargaDeCategorias.alta(b, BorradorDeCategoria("Agua", "☕", "#FFF0CC")))
        fun ids() = LectorDelViaje(a).categorias().map { it.id }
        // sin ordenar: por nombre y "Otro" al final
        assertEquals(listOf(b, id, CargaDeGastos.OTRO), ids())
        aplicar(CargaDeCategorias.reordenar(LectorDelViaje(a).categorias(), listOf(CargaDeGastos.OTRO, id, b)))
        assertEquals(listOf(CargaDeGastos.OTRO, id, b), ids())
        val c = CargaDeCategorias.reordenar(LectorDelViaje(a).categorias(), listOf(CargaDeGastos.OTRO, b, id))
        assertEquals(listOf(b, id), c.map { it.entidadId })
        aplicar(c)
        // una nueva, sin orden, queda después de las ordenadas
        val nueva = "018f3a6e-4000-7000-8000-000000000003"
        aplicar(CargaDeCategorias.alta(nueva, BorradorDeCategoria("Aaa", "☕", "#FFF0CC")))
        assertEquals(listOf(CargaDeGastos.OTRO, b, id, nueva), ids())
        // con "Otro" último, la nueva queda antes que él
        aplicar(CargaDeCategorias.reordenar(LectorDelViaje(a).categorias(), listOf(b, id, nueva, CargaDeGastos.OTRO)))
        val otraMas = "018f3a6e-4000-7000-8000-000000000004"
        aplicar(CargaDeCategorias.alta(otraMas, BorradorDeCategoria("Bbb", "☕", "#FFF0CC")))
        assertEquals(listOf(b, id, nueva, otraMas, CargaDeGastos.OTRO), ids())
        // una archivada con número mayor que el de "Otro" no lo saca del final
        aplicar(CargaDeCategorias.reordenar(LectorDelViaje(a).categorias(), listOf(b, id, nueva, otraMas, CargaDeGastos.OTRO)))
        aplicar(CargaDeCategorias.archivar(otraMas, true))
        aplicar(CargaDeCategorias.reordenar(LectorDelViaje(a).categorias().filter { !it.archivada }, listOf(id, b, nueva, CargaDeGastos.OTRO)))
        val ultimaNueva = "018f3a6e-4000-7000-8000-000000000005"
        aplicar(CargaDeCategorias.alta(ultimaNueva, BorradorDeCategoria("Ccc", "☕", "#FFF0CC")))
        assertEquals(listOf(id, b, nueva, ultimaNueva, CargaDeGastos.OTRO), LectorDelViaje(a).categorias().filter { !it.archivada }.map { it.id })
        // recuperada con un número que empata con el de "Otro": queda antes que él
        aplicar(CargaDeCategorias.reordenar(LectorDelViaje(a).categorias().filter { !it.archivada }, listOf(id, b, nueva, ultimaNueva, CargaDeGastos.OTRO)))
        aplicar(CargaDeCategorias.archivar(ultimaNueva, true))
        aplicar(CargaDeCategorias.reordenar(LectorDelViaje(a).categorias().filter { !it.archivada }, listOf(b, id, nueva, CargaDeGastos.OTRO)))
        aplicar(CargaDeCategorias.archivar(ultimaNueva, false))
        assertEquals(CargaDeGastos.OTRO, ids().last())
    }

    @Test
    fun otroSeRenombraPeroNoSeArchivaYNoSeRepitenNombres() {
        val otro = CargaDeCategorias.como(categoria(CargaDeGastos.OTRO))
        aplicar(CargaDeCategorias.edicion(CargaDeGastos.OTRO, otro, otro.copy(nombre = "Varios")))
        assertTrue(procesar(CargaDeCategorias.archivar(CargaDeGastos.OTRO, true).single()::operacion) is Resultado.Rechazada)
        aplicar(CargaDeCategorias.alta(id, BorradorDeCategoria("Súper", "🛒", "#E0F0E1")))
        val todas = LectorDelViaje(a).categorias()
        assertEquals(true, CargaDeCategorias.repetida(todas, " super", null))
        assertEquals(false, CargaDeCategorias.repetida(todas, "super", id))
        aplicar(CargaDeCategorias.archivar(id, true))
        assertEquals(false, CargaDeCategorias.repetida(LectorDelViaje(a).categorias(), "super", null))
    }
}
