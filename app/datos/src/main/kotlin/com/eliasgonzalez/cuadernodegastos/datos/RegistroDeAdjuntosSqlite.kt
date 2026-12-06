// Los adjuntos del viaje en la base local (tabla adjunto_local).
package com.eliasgonzalez.cuadernodegastos.datos

import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AdjuntoLocal
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.EstadoAdjunto
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.RegistroDeAdjuntos

class RegistroDeAdjuntosSqlite(private val base: BaseSql, private val tripId: String) : RegistroDeAdjuntos {
    private val columnas = "attachment_id, mime, bytes, sha256, estado, tiene_miniatura, intentos, proximo_intento_en, ultimo_acceso_en"

    private fun deFila(f: Fila) = AdjuntoLocal(
        id = f[0] as String, mime = f[1] as String, bytes = f[2] as Long, sha256 = f[3] as String,
        estado = EstadoAdjunto.valueOf(f[4] as String), tieneMiniatura = f[5] == 1L, intentos = (f[6] as Long).toInt(),
        proximoIntentoEn = f[7] as Long?, ultimoAccesoEn = f[8] as Long?,
    )

    override fun guardar(a: AdjuntoLocal) = base.transaccion {
        // sin UPSERT (SQLite 3.18): se actualiza y, si no había fila, se inserta
        val cambiadas = base.ejecutar(
            "UPDATE adjunto_local SET mime = ?, bytes = ?, sha256 = ?, estado = ?, tiene_miniatura = ?, intentos = ?, proximo_intento_en = ?, ultimo_acceso_en = ? WHERE trip_id = ? AND attachment_id = ?",
            a.mime, a.bytes, a.sha256, a.estado.name, if (a.tieneMiniatura) 1L else 0L, a.intentos.toLong(), a.proximoIntentoEn, a.ultimoAccesoEn, tripId, a.id,
        )
        if (cambiadas == 0) {
            base.ejecutar(
                "INSERT INTO adjunto_local (trip_id, $columnas) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                tripId, a.id, a.mime, a.bytes, a.sha256, a.estado.name, if (a.tieneMiniatura) 1L else 0L, a.intentos.toLong(), a.proximoIntentoEn, a.ultimoAccesoEn,
            )
        }
    }

    override fun leer(id: String) = base.consultar("SELECT $columnas FROM adjunto_local WHERE trip_id = ? AND attachment_id = ?", tripId, id).firstOrNull()?.let(::deFila)

    override fun enEstado(estado: EstadoAdjunto) =
        base.consultar("SELECT $columnas FROM adjunto_local WHERE trip_id = ? AND estado = ? ORDER BY attachment_id", tripId, estado.name).map(::deFila)

    override fun todos() = base.consultar("SELECT $columnas FROM adjunto_local WHERE trip_id = ? ORDER BY attachment_id", tripId).map(::deFila)

    override fun borrar(id: String) {
        base.ejecutar("DELETE FROM adjunto_local WHERE trip_id = ? AND attachment_id = ?", tripId, id)
    }
}
