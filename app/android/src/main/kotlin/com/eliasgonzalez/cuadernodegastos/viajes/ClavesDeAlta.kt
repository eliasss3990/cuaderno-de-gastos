// La clave de idempotencia de cada alta sin respuesta: repetir el mismo pedido con ella no crea otro viaje ni gasta
// otro código. Mientras vale, vale tanto como el token: se guarda cifrada y se borra apenas hay una respuesta.
package com.eliasgonzalez.cuadernodegastos.viajes

import android.content.SharedPreferences
import com.eliasgonzalez.cuadernodegastos.sesion.Cifrador
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

interface ClavesDeAlta {
    /** La clave de este pedido: la misma mientras no se olvide ni venza. */
    fun para(pedido: String): String

    fun olvidar(pedido: String)
}

/** 256 bits en base64url, como la espera el servidor. */
fun claveNueva(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })

class ClavesEnMemoria : ClavesDeAlta {
    private val claves = java.util.concurrent.ConcurrentHashMap<String, String>()

    override fun para(pedido: String) = claves.getOrPut(pedido) { claveNueva() }

    override fun olvidar(pedido: String) {
        claves.remove(pedido)
    }
}

/** Escribe en disco: llamar fuera del hilo principal. */
class ClavesEnPreferencias(
    private val preferencias: SharedPreferences,
    private val cifrador: Cifrador,
    private val ahora: () -> Long = System::currentTimeMillis,
) : ClavesDeAlta {
    companion object {
        const val ARCHIVO = "claves_de_alta"

        /** Un poco menos de lo que la recuerda el servidor (24 h). */
        const val VIGENCIA_MS = 23 * 60 * 60 * 1000L
    }

    // respaldo de lo que no se pudo escribir o leer: sin él, una falla del llavero haría crear otro viaje al reintentar
    private val enMemoria = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()

    // del pedido (lleva el código de invitación) solo se guarda su huella
    private fun nombre(pedido: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(pedido.toByteArray(Charsets.UTF_8)))

    // en los dos sentidos: un reloj que se corrige hacia atrás no descarta la clave (el servidor controla el vencimiento)
    private fun vigente(creada: Long) = kotlin.math.abs(ahora() - creada) < VIGENCIA_MS

    @Synchronized
    override fun para(pedido: String): String {
        val nombre = nombre(pedido)
        borrarVencidas()
        // primero la guardada: si el llavero se recupera, vale la de antes y no la provisoria
        val guardada = preferencias.getString(nombre, null)
        guardada?.let(::leer)?.let { return it }
        enMemoria[nombre]?.takeIf { vigente(it.second) }?.let { return it.first }
        val clave = claveNueva()
        val creada = ahora()
        enMemoria[nombre] = clave to creada
        // lo guardado que ahora no se puede leer no se pisa: la falla puede ser pasajera
        if (guardada == null) {
            // si no se puede cifrar, en claro no se guarda: queda solo mientras la app siga abierta
            runCatching {
                val cifrada = Base64.getEncoder().encodeToString(cifrador.cifrar(clave.toByteArray(Charsets.UTF_8)))
                preferencias.edit().putString(nombre, "$creada:$cifrada").commit()
            }
        }
        return clave
    }

    private fun leer(guardada: String): String? = runCatching {
        cifrador.descifrar(Base64.getDecoder().decode(guardada.substringAfter(':'))).toString(Charsets.UTF_8)
    }.getOrNull()

    private fun borrarVencidas() {
        val vencidas = preferencias.all.filterValues { v -> (v as? String)?.substringBefore(':')?.toLongOrNull()?.let(::vigente) != true }.keys
        if (vencidas.isNotEmpty()) preferencias.edit().apply { vencidas.forEach(::remove) }.commit()
    }

    @Synchronized
    override fun olvidar(pedido: String) {
        enMemoria.remove(nombre(pedido))
        preferencias.edit().remove(nombre(pedido)).commit()
    }
}
