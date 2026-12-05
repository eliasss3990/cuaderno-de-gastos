package com.eliasgonzalez.cuadernodegastos.red.actualizacion

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.InetSocketAddress
import java.security.MessageDigest

class ActualizacionesTest {
    @get:Rule
    val carpeta = TemporaryFolder()

    private val instalador = ByteArray(200_000) { (it % 251).toByte() }
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private var destino = "/o/r/releases/tag/app-v0.10.0"
    private var huella = "${sha(instalador)}  $NOMBRE_DEL_INSTALADOR\n"
    private var servido = instalador
    private var anunciado: Long? = null
    private var pedidosDelInstalador = 0

    private val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/o/r/releases/latest") { x ->
            x.responseHeaders.add("Location", destino)
            x.sendResponseHeaders(302, -1)
            x.close()
        }
        createContext("/o/r/releases/download/app-v0.10.0/") { x ->
            val esHuella = x.requestURI.path.endsWith(".sha256")
            if (!esHuella) pedidosDelInstalador++
            val b = if (esHuella) huella.toByteArray() else servido
            runCatching {
                x.sendResponseHeaders(200, if (esHuella) b.size.toLong() else anunciado ?: b.size.toLong())
                x.responseBody.write(b)
                x.responseBody.close()
            }
            x.close()
        }
        start()
    }
    private val base get() = "http://127.0.0.1:${http.address.port}/o/r"
    private val cliente get() = ClienteDeActualizaciones(base, 2_000)

    @After
    fun cerrar() = http.stop(0)

    @Test
    fun laUltimaSaleDeLaRedireccionYSoloCuentanLasDeLaApp() {
        assertEquals(Busqueda.Ultima(publicada(base, "0.10.0")), cliente.ultima())
        for (otra in listOf("/o/r/releases/tag/server-v0.2.0", "/o/r/releases/tag/v1.0.0", "/o/r/releases", "/o/r/releases/tag/app-vX")) {
            destino = otra
            assertEquals(otra, Busqueda.Fallo(FalloDeActualizacion.SIN_PUBLICACION), cliente.ultima())
        }
        assertEquals(Busqueda.Fallo(FalloDeActualizacion.SIN_CONEXION), ClienteDeActualizaciones("http://127.0.0.1:1/o/r", 500).ultima())
    }

    @Test
    fun compararVersionesEsPorNumeros() {
        assertTrue(esMasNueva("0.10.0", "0.9.9"))
        assertTrue(esMasNueva("1.0", "0.9.9"))
        assertTrue(esMasNueva("0.1.2", "0.1.1-debug"))
        assertFalse(esMasNueva("0.1.1", "0.1.1"))
        assertFalse(esMasNueva("0.1.1", "0.1.1.0"))
        assertFalse(esMasNueva("0.1.0", "0.1.1"))
        assertNull(versionDeLaEtiqueta("app-v1"))
    }

    @Test
    fun bajaCompruebaLaHuellaYNoVuelveABajarLoQueYaEsta() {
        val avances = mutableListOf<Int>()
        val v = publicada(base, "0.10.0")
        val r = cliente.bajar(v, carpeta.root) { avances += it } as Descarga.Lista
        assertTrue(r.instalador.readBytes().contentEquals(instalador))
        assertEquals(100, avances.last())
        assertEquals(Descarga.Lista(r.instalador), cliente.bajar(v, carpeta.root))
        assertEquals(1, pedidosDelInstalador)
        assertEquals(listOf(r.instalador.name), carpeta.root.list()!!.toList())
    }

    @Test
    fun loDanadoCortadoOSinHuellaNoSeDejaParaInstalar() {
        val v = publicada(base, "0.10.0")
        servido = instalador.copyOf().also { it[5] = 99 }
        assertEquals(Descarga.Fallo(FalloDeActualizacion.ARCHIVO_DANADO), cliente.bajar(v, carpeta.root))
        // llega menos de lo anunciado
        servido = instalador.copyOf(1000)
        anunciado = instalador.size.toLong()
        val cortado = cliente.bajar(v, carpeta.root)
        assertTrue("$cortado", cortado is Descarga.Fallo)
        anunciado = null
        servido = instalador
        huella = "no es una huella"
        assertEquals(Descarga.Fallo(FalloDeActualizacion.SIN_PUBLICACION), cliente.bajar(v, carpeta.root))
        assertEquals(emptyList<String>(), carpeta.root.list()!!.toList())
    }
}
