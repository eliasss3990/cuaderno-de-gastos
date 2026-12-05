// Abre el lector de códigos del sistema (Google): él pide la cámara, la app no necesita permiso.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import android.content.Context
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

private fun lectorDeQr(contexto: Context) =
    GmsBarcodeScanning.getClient(contexto, GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build())

/** La primera vez el lector se baja: se pide apenas se abre la pantalla que lo ofrece, para que esté cuando se toque. */
fun prepararEscaner(contexto: Context) {
    runCatching { ModuleInstall.getClient(contexto).installModules(ModuleInstallRequest.newBuilder().addApi(lectorDeQr(contexto)).build()) }
}

/** [alLeer] con lo escaneado; [alFallar] si el lector no se puede usar (cancelar no llama a ninguno). */
fun escanearQr(contexto: Context, alLeer: (String) -> Unit, alFallar: () -> Unit) {
    prepararEscaner(contexto)
    lectorDeQr(contexto).startScan()
        .addOnSuccessListener { alLeer(it.rawValue.orEmpty()) }
        .addOnFailureListener { alFallar() }
}
