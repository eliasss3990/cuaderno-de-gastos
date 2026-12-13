// La identidad de la persona ante el asistente: 32 bytes al azar que solo conoce su celular. El servidor guarda una huella.
package com.eliasgonzalez.cuadernodegastos.dominio.asistente

import java.security.SecureRandom
import java.util.Base64

object SecretoDePersona {
    private val FORMA = Regex("^[A-Za-z0-9_-]{43}$")

    fun nuevo(azar: SecureRandom = SecureRandom()): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(azar::nextBytes))

    fun esValido(secreto: String): Boolean = FORMA.matches(secreto)
}
