// Entrega el archivo bajado al instalador del sistema. Android pide, una sola vez, que la persona habilite a la app.
package com.eliasgonzalez.cuadernodegastos.actualizacion

import android.os.Build
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/** El mismo paquete, firmado igual y no más viejo: lo demás no se instala desde acá. */
fun esDeEstaApp(contexto: Context, archivo: File): Boolean {
    val pm = contexto.packageManager
    val marca = marcasDeFirma(Build.VERSION.SDK_INT)
    val nuevo = pm.getPackageArchiveInfo(archivo.absolutePath, marca) ?: return false
    val actual = pm.getPackageInfo(contexto.packageName, marca)
    return mismaApp(huellaDeApp(actual), huellaDeApp(nuevo))
}

/** Lo que identifica a una app instalable. */
data class IdentidadDeApp(val paquete: String, val version: Long, val firmas: Set<String>)

fun mismaApp(instalada: IdentidadDeApp, nueva: IdentidadDeApp) =
    nueva.paquete == instalada.paquete && nueva.version >= instalada.version && nueva.firmas.isNotEmpty() && nueva.firmas == instalada.firmas

/**
 * Las dos formas de pedir las firmas a la vez: en Android 9, 10 y el primer 13, un archivo sin instalar solo las trae
 * con la forma vieja.
 */
@Suppress("DEPRECATION")
fun marcasDeFirma(sdk: Int): Int = if (sdk >= 28) PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES else PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
private fun huellaDeApp(p: PackageInfo): IdentidadDeApp {
    val nuevas = if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else null
    val firmas = nuevas?.takeIf { it.isNotEmpty() } ?: p.signatures
    val version = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
    return IdentidadDeApp(p.packageName, version, firmas.orEmpty().map { it.toCharsString() }.toSet())
}

fun puedeInstalar(contexto: Context) = contexto.packageManager.canRequestPackageInstalls()

fun pedirPermisoParaInstalar(contexto: Context) {
    runCatching {
        contexto.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${contexto.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** False si no se pudo abrir el instalador. */
fun instalar(contexto: Context, archivo: File): Boolean = runCatching {
    val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.actualizaciones", archivo)
    contexto.startActivity(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )
}.isSuccess
