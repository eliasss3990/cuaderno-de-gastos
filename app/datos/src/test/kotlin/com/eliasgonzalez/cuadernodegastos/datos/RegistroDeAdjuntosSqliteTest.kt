package com.eliasgonzalez.cuadernodegastos.datos

import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AdjuntoLocal
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.EstadoAdjunto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegistroDeAdjuntosSqliteTest {
    private val a = AdjuntoLocal("018f3a6e-3000-7000-8000-000000000001", "image/webp", 1234, "ab".repeat(32), EstadoAdjunto.PENDIENTE_SUBIDA, true)

    @Test
    fun guardaActualizaYSeparaPorViaje() {
        BaseJdbc().use { b ->
            Migraciones.aplicar(b)
            val uno = RegistroDeAdjuntosSqlite(b, "viaje-1")
            val dos = RegistroDeAdjuntosSqlite(b, "viaje-2")
            uno.guardar(a)
            uno.guardar(a.copy(estado = EstadoAdjunto.DESCARGADO, intentos = 2, proximoIntentoEn = 99, ultimoAccesoEn = 5))
            assertEquals(a.copy(estado = EstadoAdjunto.DESCARGADO, intentos = 2, proximoIntentoEn = 99, ultimoAccesoEn = 5), uno.leer(a.id))
            assertEquals(listOf(a.id), uno.enEstado(EstadoAdjunto.DESCARGADO).map { it.id })
            assertEquals(emptyList<AdjuntoLocal>(), uno.enEstado(EstadoAdjunto.ERROR))
            assertNull(dos.leer(a.id))
            uno.borrar(a.id)
            assertEquals(emptyList<AdjuntoLocal>(), uno.todos())
        }
    }
}
