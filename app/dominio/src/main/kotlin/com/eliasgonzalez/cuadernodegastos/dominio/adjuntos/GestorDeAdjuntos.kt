// Sube los adjuntos pendientes, baja los que se abren y limpia lo que ya no existe. Corre aparte de la sincronización de los
// gastos: un adjunto pendiente nunca la frena. El archivo solo se sube cuando el servidor ya aceptó el alta del adjunto (si
// no, no lo conoce). Los pedidos de red van fuera del candado; el candado solo protege la fila (se lee de nuevo antes de
// escribir, para no pisar lo que hizo otro hilo).
package com.eliasgonzalez.cuadernodegastos.dominio.adjuntos

import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Cola
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Espera
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoOp
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Cómo salió abrir un adjunto. */
sealed interface Apertura {
    data class Lista(val archivo: File) : Apertura

    /** Sin red o el servidor ocupado: probar de nuevo. */
    data object SinRed : Apertura

    /** No se pudo bajar bien (huella distinta, no existe): no hay archivo. */
    data object NoSePudo : Apertura

    data object Revocado : Apertura
}

class GestorDeAdjuntos(
    private val registro: RegistroDeAdjuntos,
    private val cola: Cola,
    private val servidor: ServidorDeArchivos,
    /** La carpeta de este viaje: fuera de las copias de seguridad. */
    private val carpeta: File,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
) {
    private val candado = Any()

    private fun uuid(id: String) = require(UUID.matches(id)) { "el id de un adjunto es un UUID" }

    fun archivoDe(a: AdjuntoLocal) = File(carpeta, "${a.id.also(::uuid)}.${a.extension}")

    fun miniaturaDe(a: AdjuntoLocal) = File(carpeta, "${a.id.also(::uuid)}.thumb.jpg")

    /** Anota un adjunto hecho acá, con sus archivos ya en la carpeta; la subida la hace [subirPendientes]. */
    fun agregar(a: AdjuntoLocal) {
        check(a.estado == EstadoAdjunto.PENDIENTE_SUBIDA && archivoDe(a).isFile) { "falta el archivo del adjunto" }
        synchronized(candado) { registro.guardar(a) }
    }

    /** Un adjunto que bajó de otro celular: se anota (si todavía no se conocía) para poder verlo. */
    fun conocer(a: AdjuntoLocal) {
        synchronized(candado) { if (registro.leer(a.id) == null) registro.guardar(a) }
    }

    /** Cambia la fila solo si sigue como se leyó y es de las que se pueden cambiar (otro hilo pudo tocarla). */
    private fun actualizar(id: String, vale: (AdjuntoLocal) -> Boolean = { true }, cambio: (AdjuntoLocal) -> AdjuntoLocal?) = synchronized(candado) {
        val fresca = registro.leer(id) ?: return@synchronized
        if (vale(fresca)) cambio(fresca)?.let(registro::guardar)
    }

    /** Hay comprobantes esperando para subirse. */
    fun hayPendientes(): Boolean = synchronized(candado) { registro.enEstado(EstadoAdjunto.PENDIENTE_SUBIDA).isNotEmpty() }

    /** Sube lo que se pueda. Devuelve en cuánto volver a intentar, o null si no queda nada esperando. */
    fun subirPendientes(): Long? {
        var proximo: Long? = null
        for (a in synchronized(candado) { registro.enEstado(EstadoAdjunto.PENDIENTE_SUBIDA) }) {
            try {
                val espera = subirUno(a)
                if (espera == PARAR) return null
                if (espera != null) proximo = menor(proximo, espera)
            } catch (_: RuntimeException) {
                // uno que falla no frena a los demás: se vuelve a probar
                proximo = menor(proximo, REINTENTO_POR_FALLA_MS)
            }
        }
        return proximo
    }

    /** Devuelve en cuánto volver a mirar este adjunto, null si no hace falta, o [PARAR] si ya no se puede pedir nada. */
    private fun subirUno(a: AdjuntoLocal): Long? {
        val ahora = ahoraMs()
        if (cola.entidadTerminada("attachment", a.id)) {
            borrarLocal(a)
            return null
        }
        val alta = cola.opsDeEntidad("attachment", a.id).firstOrNull { it.op.tipo == "attachment.add" }
        when {
            // el alta se descartó a mano: no hay a dónde subir y nadie lo va a pedir
            alta == null -> {
                borrarLocal(a)
                return null
            }
            // en cuarentena puede reintentarse: el adjunto espera con su archivo
            alta.estado == EstadoOp.CUARENTENA -> return null
            // todavía no la aceptó: se espera al próximo ciclo
            alta.estado != EstadoOp.CONFIRMADA -> return ESPERA_DEL_ALTA_MS
        }
        if (a.proximoIntentoEn != null && a.proximoIntentoEn > ahora) return a.proximoIntentoEn - ahora
        return when (val r = subir(a)) {
            ResultadoDeArchivo.Listo -> {
                actualizar(a.id, { it.estado == EstadoAdjunto.PENDIENTE_SUBIDA }) { it.copy(estado = EstadoAdjunto.DESCARGADO, intentos = 0, proximoIntentoEn = null) }
                null
            }
            ResultadoDeArchivo.Rechazado -> {
                actualizar(a.id, { it.estado == EstadoAdjunto.PENDIENTE_SUBIDA }) { it.copy(estado = EstadoAdjunto.ERROR) }
                null
            }
            ResultadoDeArchivo.Revocado -> PARAR
            is ResultadoDeArchivo.Reintentar -> {
                val espera = (r.enMs ?: Espera.tras(a.intentos + 1)).coerceAtMost(Espera.MAXIMA_MS)
                // demasiados intentos seguidos: ya no se insiste (el archivo queda para quien lo mire)
                val sigue = a.intentos + 1 < MAXIMO_DE_INTENTOS
                actualizar(a.id, { it.estado == EstadoAdjunto.PENDIENTE_SUBIDA }) {
                    if (sigue) it.copy(intentos = it.intentos + 1, proximoIntentoEn = ahora + espera) else it.copy(estado = EstadoAdjunto.ERROR)
                }
                if (sigue) espera else null
            }
        }
    }

    private fun menor(a: Long?, b: Long) = if (a == null || b < a) b else a

    /** El archivo y, si tiene, la miniatura: la miniatura primero (si falla, se repite todo). */
    private fun subir(a: AdjuntoLocal): ResultadoDeArchivo {
        val archivo = archivoDe(a)
        if (!archivo.isFile) return ResultadoDeArchivo.Rechazado
        if (a.tieneMiniatura) {
            val m = miniaturaDe(a)
            if (!m.isFile) return ResultadoDeArchivo.Rechazado
            val r = servidor.subir(a.id, m, "image/jpeg", miniatura = true)
            if (r != ResultadoDeArchivo.Listo) return r
        }
        return servidor.subir(a.id, archivo, a.mime, miniatura = false)
    }

    /** El archivo completo: el que ya está (en cualquier estado) o, si falta, se baja y se comprueba su huella y su tamaño. */
    fun abrir(id: String): Apertura {
        val a = synchronized(candado) { registro.leer(id) } ?: return Apertura.NoSePudo
        val archivo = archivoDe(a)
        // un archivo ausente es un archivo no descargado
        if (archivo.isFile) {
            actualizar(id) { it.copy(ultimoAccesoEn = ahoraMs()) }
            return Apertura.Lista(archivo)
        }
        if (a.estado == EstadoAdjunto.PENDIENTE_SUBIDA) return Apertura.NoSePudo
        carpeta.mkdirs()
        // un nombre por intento: dos aperturas a la vez no se pisan
        val temporal = File.createTempFile("${a.id}.", ".tmp", carpeta)
        try {
            val huella = MessageDigest.getInstance("SHA-256")
            val r = temporal.outputStream().buffered().use { salida ->
                servidor.bajar(a.id, miniatura = false, destino = object : java.io.OutputStream() {
                    override fun write(b: Int) {
                        huella.update(b.toByte())
                        salida.write(b)
                    }

                    override fun write(b: ByteArray, off: Int, len: Int) {
                        huella.update(b, off, len)
                        salida.write(b, off, len)
                    }
                })
            }
            return when (r) {
                ResultadoDeArchivo.Listo -> {
                    val bien = temporal.length() == a.bytes && huella.digest().joinToString("") { "%02x".format(it) } == a.sha256
                    if (!bien || !temporal.renameTo(archivo)) {
                        actualizar(id) { it.copy(estado = EstadoAdjunto.ERROR) }
                        Apertura.NoSePudo
                    } else {
                        actualizar(id) { it.copy(estado = EstadoAdjunto.DESCARGADO, ultimoAccesoEn = ahoraMs()) }
                        Apertura.Lista(archivo)
                    }
                }
                is ResultadoDeArchivo.Reintentar -> Apertura.SinRed
                ResultadoDeArchivo.Rechazado -> Apertura.NoSePudo
                ResultadoDeArchivo.Revocado -> Apertura.Revocado
            }
        } catch (_: IOException) {
            return Apertura.SinRed
        } finally {
            temporal.delete()
        }
    }

    /** La miniatura: la que ya está o se baja (sin huella declarada: quien la muestra comprueba que se decodifique). */
    fun miniatura(id: String): File? {
        val a = synchronized(candado) { registro.leer(id) }?.takeIf { it.tieneMiniatura } ?: return null
        val archivo = miniaturaDe(a)
        if (archivo.isFile) return archivo
        if (a.estado == EstadoAdjunto.PENDIENTE_SUBIDA) return null
        carpeta.mkdirs()
        val temporal = File.createTempFile("${a.id}.thumb.", ".tmp", carpeta)
        return try {
            val r = temporal.outputStream().buffered().use { servidor.bajar(a.id, miniatura = true, destino = it) }
            if (r == ResultadoDeArchivo.Listo && temporal.length() > 0 && temporal.renameTo(archivo)) archivo else null
        } catch (_: IOException) {
            null
        } finally {
            temporal.delete()
        }
    }

    /**
     * Lo que ya no existe se borra: adjuntos de gastos purgados (fila, archivo y miniatura), temporales viejos y archivos
     * sin fila. Nunca toca algo reciente (un archivo recién escrito todavía puede no tener su fila) ni los pendientes de
     * subida (son la única copia).
     */
    fun limpiar() {
        val filas = synchronized(candado) { registro.todos() }
        // lo purgado y también lo quitado: quien lo quitó no espera que siga en su celular
        for (a in filas) if (cola.entidadTerminada("attachment", a.id) || estaQuitado(a.id)) borrarLocal(a)
        val conocidos = synchronized(candado) { registro.todos() }.flatMap { listOf(archivoDe(it).name, miniaturaDe(it).name) }.toSet()
        val ahora = ahoraMs()
        for (f in carpeta.listFiles().orEmpty()) {
            if (f.isFile && f.name !in conocidos && ahora - f.lastModified() > UN_DIA_MS) f.delete()
        }
    }

    private fun estaQuitado(id: String) = (cola.leerCampo("attachment", id, "quitado") as? kotlinx.serialization.json.JsonPrimitive)?.let { !it.isString && it.content.toDoubleOrNull() == 1.0 } == true

    private fun borrarLocal(a: AdjuntoLocal) = synchronized(candado) {
        archivoDe(a).delete()
        miniaturaDe(a).delete()
        registro.borrar(a.id)
    }

    /** Cuánto ocupan los comprobantes que ya están en el servidor y también acá: lo que [liberarEspacio] devolvería. */
    fun espacioLiberable(): Long = synchronized(candado) {
        registro.enEstado(EstadoAdjunto.DESCARGADO).sumOf { archivoDe(it).takeIf { f -> f.isFile }?.length() ?: 0L }
    }

    /**
     * Borra la copia de acá de los comprobantes que ya están en el servidor (se bajan de nuevo al abrirlos) y devuelve cuántos
     * bytes liberó (un archivo que ya no está solo corrige la fila). Si el visor lo abre justo ahora, se vuelve a bajar. Deja las miniaturas y nunca toca lo que espera subirse (es la única copia) ni lo que dio error.
     */
    fun liberarEspacio(): Long = synchronized(candado) {
        var liberado = 0L
        for (a in registro.enEstado(EstadoAdjunto.DESCARGADO)) {
            val f = archivoDe(a)
            val peso = if (f.isFile) f.length() else 0L
            if (!f.exists() || f.delete()) {
                registro.guardar(a.copy(estado = EstadoAdjunto.SUBIDO))
                liberado += peso
            }
        }
        liberado
    }

    /** Todo lo de este viaje en este celular (al volver a vincularlo): la fila y los archivos. */
    fun borrarTodo() = synchronized(candado) {
        for (a in registro.todos()) registro.borrar(a.id)
        carpeta.deleteRecursively()
    }

    private companion object {
        const val ESPERA_DEL_ALTA_MS = 5_000L
        const val REINTENTO_POR_FALLA_MS = 60_000L
        const val UN_DIA_MS = 24 * 60 * 60 * 1000L
        const val MAXIMO_DE_INTENTOS = 30
        const val PARAR = -1L
        val UUID = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    }
}
