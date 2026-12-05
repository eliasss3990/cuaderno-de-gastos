// El último código pedido de cada destino, para no pedir uno cada vez que se abre la pantalla (el servidor admite
// pocos sin usar). Vive mientras la app esté abierta.
package com.eliasgonzalez.cuadernodegastos.pantallas.invitar

import com.eliasgonzalez.cuadernodegastos.red.Familia
import com.eliasgonzalez.cuadernodegastos.red.Invitacion
import com.eliasgonzalez.cuadernodegastos.red.Resultado

class CodigosVigentes(private val ahoraMs: () -> Long = System::currentTimeMillis) {
    private class Guardado(val invitacion: Invitacion, val celulares: Set<String>)

    private val guardados = java.util.concurrent.ConcurrentHashMap<String, Guardado>()

    /**
     * El código para ese destino: el de antes si le queda tiempo y no se sumó ningún celular desde entonces (pudo
     * haberse usado); [forzar] pide uno nuevo siempre. Bloquea.
     */
    fun obtener(destino: String, forzar: Boolean, familia: () -> Resultado<Familia>?, pedir: () -> Resultado<Invitacion>?): Resultado<Invitacion>? {
        val vista = familia()
        val celulares = (vista as? Resultado.Ok)?.valor?.celulares?.map { it.dispositivo }?.toSet()
        val antes = guardados[destino]
        // sin poder ver la familia (sin conexión) vale el de antes: tampoco se podría pedir otro
        if (!forzar && antes != null && antes.invitacion.venceEn - ahoraMs() > MARGEN_MS && (vista == Resultado.SinConexion || celulares == antes.celulares)) {
            return Resultado.Ok(antes.invitacion)
        }
        val r = pedir()
        // sin saber quiénes estaban no se puede saber después si se usó: se olvida el anterior
        if (r is Resultado.Ok) {
            if (celulares != null) guardados[destino] = Guardado(r.valor, celulares) else guardados.remove(destino)
        }
        return r
    }

    private companion object {
        /** Con menos de esto por delante ya conviene uno nuevo. */
        const val MARGEN_MS = 60 * 60 * 1000L
    }
}
