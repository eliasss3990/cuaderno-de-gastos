// Cuánto se ve un aviso, según tenga «Deshacer» o no y lo que pida la accesibilidad del celular.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import android.view.accessibility.AccessibilityManager

/** 8 s con «Deshacer», 4 s sin él, o más si la accesibilidad lo pide (antes de Android 10 no hay duración recomendada). */
fun duracionDelAviso(accesibilidad: AccessibilityManager?, seDeshace: Boolean = false): Long {
    val base = if (seDeshace) ControlDeAvisos.DURACION_CON_DESHACER else ControlDeAvisos.DURACION
    if (accesibilidad == null || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return base
    return accesibilidad.getRecommendedTimeoutMillis(
        base.toInt(),
        AccessibilityManager.FLAG_CONTENT_ICONS or AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS,
    ).toLong()
}
