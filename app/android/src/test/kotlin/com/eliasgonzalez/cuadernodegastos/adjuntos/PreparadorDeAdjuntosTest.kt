package com.eliasgonzalez.cuadernodegastos.adjuntos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PreparadorDeAdjuntosTest {
    private lateinit var entrada: File
    private lateinit var salida: File
    private lateinit var preparador: PreparadorDeAdjuntos
    private val id = "018f3a6e-3000-7000-8000-000000000001"

    @Before
    fun antes() {
        entrada = java.nio.file.Files.createTempDirectory("ent").toFile()
        salida = java.nio.file.Files.createTempDirectory("sal").toFile()
        preparador = PreparadorDeAdjuntos(ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver, salida)
    }

    @After
    fun despues() {
        entrada.deleteRecursively()
        salida.deleteRecursively()
    }

    private fun foto(ancho: Int, alto: Int, exif: (ExifInterface) -> Unit = {}): Uri {
        val b = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }
        val f = File(entrada, "foto.jpg")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ExifInterface(f.absolutePath).also { exif(it); it.saveAttributes() }
        return Uri.fromFile(f)
    }

    private fun listo(r: ResultadoDePreparar) = (r as ResultadoDePreparar.Listo).preparado

    @Test
    fun unaFotoGrandeSeAchicaSinMetadatosYConMiniatura() {
        val uri = foto(4000, 3000) {
            it.setAttribute(ExifInterface.TAG_GPS_LATITUDE, "25/1,16/1,0/1")
            it.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "S")
            it.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, "57/1,38/1,0/1")
            it.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, "W")
            it.setAttribute(ExifInterface.TAG_MAKE, "Celu")
        }
        // la de entrada sí tiene ubicación
        assertTrue(ExifInterface(File(uri.path!!).absolutePath).getAttribute(ExifInterface.TAG_GPS_LATITUDE) != null)
        val p = listo(preparador.preparar(uri, id, "image/jpeg"))
        val m = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(p.archivo.path, it) }
        assertEquals(1600, maxOf(m.outWidth, m.outHeight))
        // la ubicación y el resto de los datos de la cámara no viajan
        val e = ExifInterface(p.archivo.absolutePath)
        assertNull(e.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        assertNull(e.getAttribute(ExifInterface.TAG_GPS_LONGITUDE))
        assertNull(e.getAttribute(ExifInterface.TAG_MAKE))
        val t = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(p.miniatura!!.path, it) }
        assertEquals(256, maxOf(t.outWidth, t.outHeight))
        assertEquals("image/jpeg", p.datos.mime)
        assertEquals(p.archivo.length(), p.datos.bytes)
        assertEquals(MessageDigest.getInstance("SHA-256").digest(p.archivo.readBytes()).joinToString("") { "%02x".format(it) }, p.datos.sha256)
        assertTrue(p.datos.tieneMiniatura)
        assertTrue(p.datos.bytes < 5L * 1024 * 1024)
    }

    @Test
    fun laOrientacionDeLaCamaraSeAplicaAlPixel() {
        val uri = foto(800, 400) { it.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString()) }
        val p = listo(preparador.preparar(uri, id, "image/jpeg"))
        val m = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(p.archivo.path, it) }
        assertEquals(400 to 800, m.outWidth to m.outHeight)
    }

    @Test
    fun unPdfSeCopiaTalCualYSeVerificaQueSeaUnPdf() {
        val pdf = File(entrada, "a.pdf").apply { writeBytes("%PDF-1.4\n1 0 obj<<>>endobj\n%%EOF".toByteArray()) }
        val p = listo(preparador.preparar(Uri.fromFile(pdf), id, "application/pdf"))
        assertEquals(pdf.readBytes().toList(), p.archivo.readBytes().toList())
        assertEquals("application/pdf" to false, p.datos.mime to p.datos.tieneMiniatura)
        assertNull(p.miniatura)
        // dice ser PDF y no lo es
        val falso = File(entrada, "b.pdf").apply { writeText("hola") }
        assertEquals(ResultadoDePreparar.TipoNoPermitido, preparador.preparar(Uri.fromFile(falso), "018f3a6e-3000-7000-8000-000000000002", "application/pdf"))
        assertFalse(File(salida, "018f3a6e-3000-7000-8000-000000000002.pdf").exists())
    }

    @Test
    fun unPdfDeMasDe10MbSeRechazaYNoQuedaNada() {
        val grande = File(entrada, "g.pdf").apply { outputStream().use { o -> o.write("%PDF-1.4\n".toByteArray()); repeat(11) { o.write(ByteArray(1024 * 1024)) } } }
        assertEquals(ResultadoDePreparar.DemasiadoGrande, preparador.preparar(Uri.fromFile(grande), id, "application/pdf"))
        assertFalse(File(salida, "$id.pdf").exists())
    }

    @Test
    fun otrosTiposNoSeAceptan() {
        val texto = File(entrada, "t.txt").apply { writeText("hola") }
        assertEquals(ResultadoDePreparar.TipoNoPermitido, preparador.preparar(Uri.fromFile(texto), id, "text/plain"))
        assertEquals(ResultadoDePreparar.TipoNoPermitido, preparador.preparar(Uri.fromFile(texto), id, "image/gif"))
        // una imagen que no se puede leer
        assertEquals(ResultadoDePreparar.TipoNoPermitido, preparador.preparar(Uri.fromFile(texto), id, "image/jpeg"))
    }
}
