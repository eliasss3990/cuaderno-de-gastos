package com.eliasgonzalez.cuadernodegastos.actualizacion

import com.eliasgonzalez.cuadernodegastos.red.actualizacion.Busqueda
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.Descarga
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.FalloDeActualizacion
import com.eliasgonzalez.cuadernodegastos.red.actualizacion.publicada
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ActualizadorTest {
    @get:Rule
    val carpeta = TemporaryFolder()
    private val hilo = UnconfinedTestDispatcher()
    private var hay: Busqueda = Busqueda.Ultima(publicada("r", "0.2.0"))
    private var descarga: Descarga? = null
    private var busquedas = 0
    private var bajadas = 0
    private var ahora = 0L
    private var esta = true

    private fun actualizador() = Actualizador(
        "0.1.1", { busquedas++; hay },
        { _, avance -> bajadas++; avance(40); descarga ?: Descarga.Lista(carpeta.newFile()) },
        CoroutineScope(hilo), { esta }, hilo, { ahora },
    )

    @Test
    fun buscarSolaAvisaSinBajarYNoInsisteEnseguida() {
        val a = actualizador()
        a.buscar()
        a.buscar()
        assertEquals(listOf(Fase.HAY, "0.2.0", 1, 0), listOf(a.estado.value.fase, a.estado.value.version, busquedas, bajadas))
        ahora += Actualizador.ENTRE_BUSQUEDAS_MS
        hay = Busqueda.Fallo(FalloDeActualizacion.SIN_CONEXION)
        a.buscar()
        // lo que ya se sabía queda
        assertEquals(Fase.HAY to "0.2.0", a.estado.value.fase to a.estado.value.version)
    }

    @Test
    fun actualizarBajaYQuedaListaYNoSeBajaDosVeces() {
        val a = actualizador()
        a.actualizar()
        assertEquals(Fase.LISTA, a.estado.value.fase)
        a.actualizar()
        assertEquals(1, bajadas)
        // si el archivo desapareció (se limpió la caché), se baja de nuevo
        a.estado.value.instalador!!.delete()
        a.actualizar()
        assertEquals(2, bajadas)
    }

    @Test
    fun cadaFallaQuedaDichaYSePuedeReintentar() {
        val a = actualizador()
        descarga = Descarga.Fallo(FalloDeActualizacion.ARCHIVO_DANADO)
        a.actualizar()
        assertEquals(Fase.FALLO to FalloDeActualizacion.ARCHIVO_DANADO, a.estado.value.fase to a.estado.value.fallo)
        hay = Busqueda.Fallo(FalloDeActualizacion.SIN_CONEXION)
        a.actualizar()
        assertEquals(Fase.FALLO to FalloDeActualizacion.SIN_CONEXION, a.estado.value.fase to a.estado.value.fallo)
        hay = Busqueda.Ultima(publicada("r", "0.1.1"))
        a.actualizar()
        assertEquals(Fase.AL_DIA to null, a.estado.value.fase to a.estado.value.version)
    }

    @Test
    fun unaBusquedaSinSenalDespuesDeUnaFallaNoOlvidaLaVersionNueva() {
        val a = actualizador()
        descarga = Descarga.Fallo(FalloDeActualizacion.SIN_CONEXION)
        a.actualizar()
        hay = Busqueda.Fallo(FalloDeActualizacion.SIN_CONEXION)
        a.buscar()
        assertEquals(Fase.FALLO to "0.2.0", a.estado.value.fase to a.estado.value.version)
    }

    @Test
    fun siElArchivoListoDesaparecioSeVuelveABajar() {
        val a = actualizador()
        a.actualizar()
        val primero = a.paraInstalar()!!
        primero.delete()
        assertEquals(null, a.paraInstalar())
        assertEquals(2, bajadas)
        assertEquals(Fase.LISTA, a.estado.value.fase)
    }

    @Test
    fun loBajadoQueNoEsEstaAppSeBorraYNoSeInstala() {
        esta = false
        val bajado = carpeta.newFile()
        descarga = Descarga.Lista(bajado)
        val a = actualizador()
        a.actualizar()
        assertEquals(Fase.FALLO to FalloDeActualizacion.NO_ES_ESTA_APP, a.estado.value.fase to a.estado.value.fallo)
        assertEquals(false, bajado.exists())
        assertEquals(null, a.paraInstalar())
    }

    @Test
    fun soloEsEstaAppElMismoPaqueteConLaMismaFirmaYNoMasVieja() {
        val yo = IdentidadDeApp("p", 2, setOf("f"))
        assertEquals(true, mismaApp(yo, yo.copy(version = 3)))
        assertEquals(true, mismaApp(yo, yo))
        for (otra in listOf(yo.copy(paquete = "q"), yo.copy(version = 1), yo.copy(firmas = setOf("g")), yo.copy(firmas = emptySet()))) assertEquals("$otra", false, mismaApp(yo, otra))
    }

    @Test
    fun conElServidorRechazandoSeBuscaSinEsperar() {
        val a = actualizador()
        a.buscar()
        a.buscar(ya = true)
        assertEquals(2, busquedas)
    }

    @Test
    @Suppress("DEPRECATION")
    fun desdeAndroid9LasFirmasSePidenDeLasDosFormas() {
        assertEquals(android.content.pm.PackageManager.GET_SIGNATURES, marcasDeFirma(27))
        for (sdk in listOf(28, 29, 33, 36)) {
            assertEquals("$sdk", android.content.pm.PackageManager.GET_SIGNATURES or android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES, marcasDeFirma(sdk))
        }
    }
}
