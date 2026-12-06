// La operación que anota un adjunto nuevo (de un gasto o de un gasto fijo).
package com.eliasgonzalez.cuadernodegastos.dominio.adjuntos

import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Un adjunto ya listo para anotar: archivos escritos, con su tipo, tamaño y huella. */
data class AdjuntoPreparado(val mime: String, val bytes: Long, val sha256: String, val tieneMiniatura: Boolean)

object AltaDeAdjunto {
    /** Hasta cuántos adjuntos lleva un gasto o un gasto fijo. */
    const val MAXIMO_POR_DUENO = 3

    const val MAX_BYTES_IMAGEN = 5L * 1024 * 1024
    const val MAX_BYTES_PDF = 10L * 1024 * 1024

    fun operacion(opId: String, id: String, marca: String, duenoTipo: String, duenoId: String, p: AdjuntoPreparado) = Operacion(
        opId, "attachment.add", "attachment", id, marca,
        JsonObject(
            mapOf(
                "owner_tipo" to JsonPrimitive(duenoTipo),
                "owner_id" to JsonPrimitive(duenoId),
                "mime" to JsonPrimitive(p.mime),
                "bytes" to JsonPrimitive(p.bytes),
                "sha256" to JsonPrimitive(p.sha256),
                "tiene_miniatura" to JsonPrimitive(if (p.tieneMiniatura) 1 else 0),
            ),
        ),
        1,
    )
}
