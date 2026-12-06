// Lee los viajes del celular (bloquea: se usa fuera del hilo principal) y recuerda cuál se abrió por última vez.
package com.eliasgonzalez.cuadernodegastos.pantallas.viajes

import android.content.Context
import com.eliasgonzalez.cuadernodegastos.CuadernoApp
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ListaDeViajes
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ViajeEnLista

private const val PREFERENCIAS = "viajes"
private const val ULTIMO = "ultimo"

/** Los viajes con su estado, los abiertos primero. */
fun leerViajes(app: CuadernoApp): List<ViajeEnLista> {
    val s = app.sincronizacion
    return ListaDeViajes.ordenar(s.viajes().mapNotNull { id -> runCatching { ListaDeViajes.de(s.lector(id), s.ahora(id)) }.getOrNull() })
}

fun recordarViaje(contexto: Context, viaje: String) {
    contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).edit().putString(ULTIMO, viaje).apply()
}

fun ultimoViaje(contexto: Context): String? = contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).getString(ULTIMO, null)

/** Con qué viaje abrir la app (D15), o null sin viajes. */
fun viajeParaAbrir(app: CuadernoApp): String? {
    val ids = app.sincronizacion.viajes()
    // el último que se eligió, aunque todavía no haya bajado su alta (se abre «descargando») y sin leer todos los gastos al arrancar
    ultimoViaje(app)?.takeIf { it in ids }?.let { return it }
    return ListaDeViajes.elegir(leerViajes(app), null) ?: ids.lastOrNull()
}
