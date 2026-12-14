// Todo lo de sincronizar en la app, una instancia por proceso: los viajes vinculados, y por cada uno su ciclo (uno solo,
// lo comparten el coordinador y la tarea periódica) y su coordinador con el canal en vivo. Las llamadas públicas no
// bloquean: el trabajo pasa a un hilo propio (la base y el Keystore no se tocan desde el hilo principal).
package com.eliasgonzalez.cuadernodegastos.sincronizacion

import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.AdjuntoDelGasto
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.Apertura
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.EstadoAdjunto
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AdjuntoLocal
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.AltaDeAdjunto
import com.eliasgonzalez.cuadernodegastos.adjuntos.Preparado
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Cancelable
import com.eliasgonzalez.cuadernodegastos.red.ClienteDeArchivos
import com.eliasgonzalez.cuadernodegastos.datos.RegistroDeAdjuntosSqlite
import com.eliasgonzalez.cuadernodegastos.dominio.adjuntos.GestorDeAdjuntos
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDePlan
import com.eliasgonzalez.cuadernodegastos.dominio.base.Ids
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeFijos
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.LecturaDeUbicacion
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.ResultadoDePapelera
import com.eliasgonzalez.cuadernodegastos.dominio.base.Reloj
import com.eliasgonzalez.cuadernodegastos.datos.AlmacenSqlite
import com.eliasgonzalez.cuadernodegastos.datos.BaseSql
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Ciclo
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Coordinador
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoOp
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.FinDelCiclo
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.Sincronizador
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.TiemposDelCoordinador
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Operacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.ViajeLocal
import com.eliasgonzalez.cuadernodegastos.red.CanalEnHilo
import com.eliasgonzalez.cuadernodegastos.red.CanalEnVivo
import com.eliasgonzalez.cuadernodegastos.red.ClienteHttp
import com.eliasgonzalez.cuadernodegastos.red.Credenciales
import com.eliasgonzalez.cuadernodegastos.red.EstadoDelCelular
import com.eliasgonzalez.cuadernodegastos.sesion.Tokens
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.LectorDelViaje
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

class Sincronizacion(
    private val base: BaseSql,
    private val tokens: Tokens,
    private val servidor: String,
    private val versionDeLaApp: String,
    /** Llega desde hilos de fondo (el de cada viaje, el de la tarea periódica): la pantalla lo pasa a su hilo. */
    private val alCambiarEstado: (viaje: String, EstadoDeSincronizacion) -> Unit = { _, _ -> },
    private val hora: () -> Long = System::currentTimeMillis,
    /** Donde van los archivos de los adjuntos (una carpeta por viaje; fuera de las copias de seguridad). */
    private val carpetaDeAdjuntos: java.io.File? = null,
    private val tiempos: TiemposDelCoordinador = TiemposDelCoordinador(),
    /** La persona pidió subir los comprobantes solo con Wi-Fi: con datos móviles se espera (las bajadas no se frenan). */
    private val subirSoloConWifi: () -> Boolean = { false },
    private val hayWifi: () -> Boolean = { true },
    private val sacados: RegistroDeSacados = SacadosEnMemoria(),
) : AutoCloseable {
    /** Lo de un viaje: su almacén, su ciclo y su coordinador (con su planificador). */
    class DelViaje(val almacen: AlmacenSqlite, val sinc: Sincronizador, val ciclo: Ciclo, val coordinador: Coordinador, val planificador: PlanificadorDeHilos, val adjuntos: GestorDeAdjuntos?, val correr: () -> FinDelCiclo, val aparte: PlanificadorDeHilos, val subirAdjuntos: () -> Unit = {})

    private val _estados = MutableStateFlow<Map<String, EstadoDeSincronizacion>>(emptyMap())

    /** El último estado de cada viaje, para el indicador. */
    val estados: StateFlow<Map<String, EstadoDeSincronizacion>> = _estados

    private val _cambios = MutableStateFlow(0L)

    /** Sube cada vez que algo pudo cambiar lo que se ve (un ciclo, un registro): las pantallas vuelven a leer. */
    val cambios: StateFlow<Long> = _cambios

    private val _codigosUsados = MutableStateFlow<Map<String, Map<Long, String>>>(emptyMap())

    /** Por viaje, los códigos de invitación ya usados (vencimiento y apodo de quien entró), según el canal en vivo. */
    val codigosUsados: StateFlow<Map<String, Map<Long, String>>> = _codigosUsados

    private fun anotarSacados(viaje: String, ids: Set<String>) {
        if (sacados.leer(viaje) == ids) return
        sacados.guardar(viaje, ids)
        releer()
    }

    private fun avisar(viaje: String, e: EstadoDeSincronizacion) {
        _estados.update { it + (viaje to e) }
        _cambios.update { it + 1 }
        alCambiarEstado(viaje, e)
    }

    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "sincronizacion").apply { isDaemon = true } }

    // solo se toca desde `hilo` (y desde cicloDe, que también se sincroniza con él)
    private val porViaje = mutableMapOf<String, DelViaje>()
    private var enPantalla = false

    /** Los viajes vinculados en este celular. */
    fun viajes(): List<String> = base.consultar("SELECT trip_id FROM trip_local ORDER BY trip_id").map { it[0] as String }

    /** Los tokens de los viajes que este celular tiene (también los revocados: el servidor los distingue). Bloquea. */
    fun tokensGuardados(): List<String> = viajes().mapNotNull { tokens.leer(it) }

    /** Cómo quedó un viaje al que este celular ya no tiene acceso. */
    data class Revocacion(
        /** El servidor lo dijo; false: el token guardado no se puede leer (puede ser pasajero). */
        val porElServidor: Boolean,
        val ultimaSyncEn: Long?,
        val sinSubir: Int,
    )

    /** Null si el celular sigue vinculado (o el viaje no está); revocado o sin token legible, lo que quedó. Bloquea. */
    fun revocacion(viaje: String): Revocacion? {
        val almacen = AlmacenSqlite(base, viaje)
        val v = almacen.viajeLocal() ?: return null
        if (!v.revocado && tokens.leer(viaje) != null) return null
        val sinSubir = EstadoOp.entries.filter { it != EstadoOp.CONFIRMADA }.sumOf { almacen.enEstado(it).size }
        return Revocacion(v.revocado, v.ultimaSyncOkEn, sinSubir)
    }

    /**
     * Guarda las credenciales de un viaje nuevo (recién creado o recién unido). Si el celular ya lo tenía con otro acceso
     * (revocado, aunque todavía no se haya enterado), la copia vieja se borra (lo que nunca subió se pierde: la pantalla lo avisa antes) y se baja de cero.
     * Bloquea: llamar fuera del hilo principal.
     */
    fun vincular(c: Credenciales) {
        val almacen = AlmacenSqlite(base, c.viaje)
        // con el candado: ningún otro hilo arma el viaje a medio cambiar
        synchronized(porViaje) {
            val anterior = almacen.viajeLocal()
            val revocado = revocacion(c.viaje) != null || (anterior != null && anterior.dispositivo != c.dispositivo)
            check(revocado || anterior == null) { "el viaje ya está vinculado en este celular" }
            // primero el token: si no se puede guardar, no se borró nada
            tokens.guardar(c.viaje, c.token)
            porViaje.remove(c.viaje)?.let { it.planificador.close(); it.aparte.close() }
            // borrar la copia vieja y anotar el vínculo nuevo, las dos cosas o ninguna
            almacen.transaccion {
                if (revocado) almacen.borrarViaje()
                almacen.guardarViajeLocal(ViajeLocal(c.dispositivo, c.integrante))
            }
            // los archivos se borran recién con la base ya confirmada
            if (revocado) carpetaDeAdjuntos?.let { java.io.File(it, c.viaje).deleteRecursively() }
        }
        // con la app en pantalla arranca ya; si no, cuando vuelva o con la tarea periódica
        _cambios.update { it + 1 }
        en { if (enPantalla) delViaje(c.viaje)?.let { d -> d.planificador.despues(0) { d.coordinador.alPrimerPlano() } } }
    }

    /**
     * Arma (una vez) lo del viaje; null si ya quedó revocado o no tiene token legible (en los dos casos hay que volver a
     * vincular, y se avisa Revocado sin pedirle nada al servidor).
     */
    private fun delViaje(viaje: String): DelViaje? = synchronized(porViaje) {
        porViaje[viaje]?.let { return it }
        if (AlmacenSqlite(base, viaje).viajeLocal()?.revocado == true) {
            avisar(viaje, EstadoDeSincronizacion.Revocado)
            return null
        }
        val token = tokens.leer(viaje)
        if (token == null) {
            avisar(viaje, EstadoDeSincronizacion.Revocado)
            return null
        }
        val almacen = AlmacenSqlite(base, viaje)
        val sinc = Sincronizador(almacen, hora)
        val cliente = ClienteHttp(servidor, viaje, { token }, versionDeLaApp, {
            EstadoDelCelular(almacen.viajeLocal()?.ultimoSeq ?: 0, almacen.enEstado(EstadoOp.PENDIENTE).size)
        })
        val ciclo = Ciclo(sinc, almacen, cliente, hora)
        val planificador = PlanificadorDeHilos("sinc-${viaje.takeLast(4)}")
        val adjuntos = carpetaDeAdjuntos?.let {
            GestorDeAdjuntos(RegistroDeAdjuntosSqlite(base, viaje), almacen, ClienteDeArchivos(servidor, viaje, { token }, versionDeLaApp), java.io.File(it, viaje), hora)
        }
        // los adjuntos corren en su propio hilo: nunca frenan ni cambian el resultado de la sincronización de los gastos
        val aparte = PlanificadorDeHilos("adj-${viaje.takeLast(4)}")
        var proximaSubida: Cancelable? = null
        fun programarAdjuntos(ms: Long) {
            if (adjuntos == null) return
            synchronized(aparte) {
                proximaSubida?.cancelar()
                proximaSubida = aparte.despues(ms) {
                    runCatching { adjuntos.limpiar() }
                    // sin Wi-Fi y pedido solo con Wi-Fi: no se sube nada, se vuelve a mirar en un minuto
                    // (si no hay nada esperando no se vuelve a mirar: no se despierta cada minuto para nada)
                    val otraVez = if (subirSoloConWifi() && !hayWifi()) 60_000L.takeIf { adjuntos.hayPendientes() } else runCatching { adjuntos.subirPendientes() }.getOrDefault(60_000L)
                    if (otraVez != null) programarAdjuntos(otraVez)
                }
            }
        }
        // solo con los gastos al día (con la app vieja o sin acceso no hay a quién subirle)
        val completo = {
            val fin = ciclo.correr()
            if (fin == FinDelCiclo.AlDia) programarAdjuntos(0)
            fin
        }
        val coordinador = Coordinador(
            ciclo = completo,
            canal = CanalEnHilo(
                { usados -> _codigosUsados.update { it + (viaje to it[viaje].orEmpty() + usados.associate { u -> u.venceEn to u.apodo }) } },
                { ids -> anotarSacados(viaje, ids) },
            ) { CanalEnVivo(servidor, viaje, { token }, versionDeLaApp) },
            planificador = planificador,
            ultimoSeq = { almacen.viajeLocal()?.ultimoSeq ?: 0 },
            alCambiarEstado = { avisar(viaje, it) },
            tiempos = tiempos,
        )
        DelViaje(almacen, sinc, ciclo, coordinador, planificador, adjuntos, completo, aparte, { programarAdjuntos(0) }).also { porViaje[viaje] = it }
    }

    private fun en(accion: () -> Unit) {
        try {
            hilo.execute {
                try {
                    accion()
                } catch (_: Exception) {
                    // la base o el Keystore fallaron: lo próximo (otro aviso, la tarea periódica) vuelve a probar
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            // ya cerrado
        }
    }

    private fun aCadaUno(accion: (DelViaje) -> Unit) = en {
        for (v in viajes()) delViaje(v)?.let { d -> d.planificador.despues(0) { accion(d) } }
    }

    /** La app pasó a primer plano. */
    fun alPrimerPlano() {
        en { enPantalla = true }
        aCadaUno { it.coordinador.alPrimerPlano() }
    }

    fun alSegundoPlano() {
        en { enPantalla = false }
        aCadaUno { it.coordinador.alSegundoPlano() }
    }

    /** Se guardó un cambio en el viaje: subirlo cuanto antes. */
    fun alCambioLocal(viaje: String) = en { delViaje(viaje)?.let { d -> d.planificador.despues(0) { d.coordinador.alCambioLocal() } } }

    /** Volvió la red (el sistema avisó que hay conexión): cada viaje intenta subir y bajar ya, sin esperar su reintento. */
    fun alVolverLaRed() = aCadaUno { it.coordinador.sincronizarAhora() }

    /** El celular se quedó sin ninguna red: el indicador de cada viaje pasa a "Sin conexión" en el acto. */
    fun alPerderLaRed() = aCadaUno { it.coordinador.alPerderLaRed() }

    /** Que los comprobantes esperando se suban ya (por ejemplo, al apagar «solo con Wi-Fi»). */
    fun subirAdjuntosAhora() = en { for (v in viajes()) delViaje(v)?.subirAdjuntos?.invoke() }

    /** Cuánto ocupan, en todos los viajes, los comprobantes que ya están en el servidor y también acá (bloquea). */
    fun espacioLiberable(): Long = viajes().sumOf { delViaje(it)?.adjuntos?.espacioLiberable() ?: 0L }

    /** Borra esas copias de acá (se bajan de nuevo al abrirlas) y devuelve cuántos bytes liberó (bloquea). */
    fun liberarEspacio(): Long = viajes().sumOf { delViaje(it)?.adjuntos?.liberarEspacio() ?: 0L }

    fun sincronizarAhora(viaje: String) = en { delViaje(viaje)?.let { d -> d.planificador.despues(0) { d.coordinador.sincronizarAhora() } } }

    /** La hora corregida con el desfase aprendido del servidor (la de las marcas), o la del celular si no hay viaje. Bloquea. */
    fun ahora(viaje: String): Long =
        AlmacenSqlite(base, viaje).viajeLocal()?.let { Reloj.ahoraCorregida(System.currentTimeMillis(), it.desfaseMs) } ?: System.currentTimeMillis()

    /** Las credenciales guardadas de un viaje (para invitar), o null si no está vinculado, está revocado o el token no se lee. Bloquea. */
    fun credenciales(viaje: String): Credenciales? {
        val v = AlmacenSqlite(base, viaje).viajeLocal()?.takeIf { !it.revocado } ?: return null
        return Credenciales(viaje, v.dispositivo, v.integrante, tokens.leer(viaje) ?: return null)
    }

    /**
     * Registra una operación propia del viaje y avisa para subirla. Bloquea: llamar fuera del hilo principal. La marca
     * (que `op` pide con nuevaMarca) y el registro van en transacciones separadas: un ciclo puede correr en el medio, y
     * no pasa nada porque la marca queda reservada y se vuelve a validar al registrar. En un viaje revocado o sin token
     * lanza: la pantalla no deja cargar en ese caso. Desde cualquier hilo: `delViaje`
     * se sincroniza sobre `porViaje`.
     */
    fun registrar(viaje: String, op: (Sincronizador) -> Operacion): Resultado = cambiar(viaje) { it.registrar(op(it)) }

    /** Agrega la ubicación a un gasto, si todavía existe y no tiene una (no pisa la elegida a mano). Bloquea. */
    fun ubicar(viaje: String, gasto: String, lectura: LecturaDeUbicacion) {
        // mirar y escribir en la misma transacción: no se cuela un deshacer ni otra ubicación en el medio
        cambiar(viaje) { sinc ->
            // si alguien ya la puso o la quitó a mano, la automática no vuelve a escribir
            val tocada = AlmacenSqlite(base, viaje).leerCampo("expense", gasto, "lat") != null
            if (!tocada && lector(viaje).gastos().any { it.id == gasto }) {
                // la hora de la toma, corregida como la del resto del gasto
                val corregida = lectura.copy(tomadaEn = lectura.tomadaEn + ahora(viaje) - System.currentTimeMillis())
                sinc.registrar(CargaDeGastos.ubicar(gasto, corregida, Ids.nuevo(), sinc.nuevaMarca()))
            }
        }
    }

    /** Pone la ubicación elegida a mano, o la quita si [punto] es null. Bloquea. */
    fun fijarUbicacion(viaje: String, gasto: String, punto: Pair<Double, Double>?): Resultado = registrar(viaje) { sinc ->
        if (punto == null) CargaDeGastos.quitarUbicacion(gasto, Ids.nuevo(), sinc.nuevaMarca())
        else CargaDeGastos.ubicarAMano(gasto, punto.first, punto.second, Ids.nuevo(), sinc.nuevaMarca())
    }

    /** Lo mismo para un gasto fijo: pone la ubicación elegida en el mapa, o la quita si [punto] es null. Bloquea. */
    fun fijarUbicacionDeFijo(viaje: String, fijo: String, punto: Pair<Double, Double>?): Resultado = registrar(viaje) { sinc ->
        if (punto == null) CargaDeFijos.quitarUbicacion(fijo, Ids.nuevo(), sinc.nuevaMarca())
        else CargaDeFijos.ubicarAMano(fijo, punto.first, punto.second, Ids.nuevo(), sinc.nuevaMarca())
    }

    private class PlanRechazado : RuntimeException()

    /**
     * Registra los cambios del plan, todos o ninguno: false si alguno se rechaza o si, juntados con lo que cambió otro
     * celular, las fechas quedan al revés. Bloquea.
     */
    fun guardarPlan(viaje: String, cambios: List<CambioDePlan>): Boolean = try {
        cambiar(viaje) { sinc ->
            // un gasto que haya llegado mientras se editaba también impide sacar su moneda
            val conGastos = lector(viaje).let { l -> l.gastos().filter { !it.eliminado }.map { it.moneda } + l.gastosFijos().map { it.moneda } }.toSet()
            if (cambios.any { it.tipo == "currency.disable" && it.entidadId in conGastos }) throw PlanRechazado()
            // editar un fijo que otro celular borró descartaría en silencio lo escrito
            val fijos = lector(viaje).gastosFijos().map { it.id }.toSet() + cambios.filter { it.tipo == "fixed.create" }.map { it.entidadId }
            if (cambios.any { it.tipo == "fixed.update" && it.entidadId !in fijos }) throw PlanRechazado()
            for (c in cambios) {
                val r = sinc.registrar(c.operacion(Ids.nuevo(), sinc.nuevaMarca()))
                if (r !is Resultado.Aceptada && r != Resultado.Duplicada) throw PlanRechazado()
            }
            val v = lector(viaje).viaje()
            if (v?.fechaInicio != null && v.fechaFin != null && v.fechaFin!! < v.fechaInicio!!) throw PlanRechazado()
        }
        true
    } catch (_: PlanRechazado) {
        false
    }

    /**
     * Anota un comprobante de un gasto: lo mueve a la carpeta de los adjuntos, anota el alta y lo registra para subirlo. El
     * orden importa: primero el alta (sin ella, el gestor borraría la copia). Devuelve false si no se pudo (no queda nada a medias).
     */
    fun agregarAdjunto(viaje: String, duenoTipo: String, duenoId: String, p: Preparado, id: String): Boolean {
        val d = delViaje(viaje) ?: return false
        val gestor = d.adjuntos ?: return false
        val destino = gestor.archivoDe(AdjuntoLocal(id, p.datos.mime, p.datos.bytes, p.datos.sha256, EstadoAdjunto.PENDIENTE_SUBIDA, p.datos.tieneMiniatura))
        val miniatura = gestor.miniaturaDe(AdjuntoLocal(id, p.datos.mime, p.datos.bytes, p.datos.sha256, EstadoAdjunto.PENDIENTE_SUBIDA, p.datos.tieneMiniatura))
        try {
            destino.parentFile?.mkdirs()
            p.archivo.copyTo(destino, overwrite = true)
            p.miniatura?.copyTo(miniatura, overwrite = true)
            val r = cambiar(viaje) { sinc ->
                val r = sinc.registrar(AltaDeAdjunto.operacion(Ids.nuevo(), id, sinc.nuevaMarca(), duenoTipo, duenoId, p.datos))
                if (r is Resultado.Aceptada) gestor.agregar(AdjuntoLocal(id, p.datos.mime, p.datos.bytes, p.datos.sha256, EstadoAdjunto.PENDIENTE_SUBIDA, p.datos.tieneMiniatura))
                r
            }
            if (r !is Resultado.Aceptada) {
                destino.delete()
                miniatura.delete()
                return false
            }
            p.archivo.delete()
            p.miniatura?.delete()
            return true
        } catch (e: Exception) {
            destino.delete()
            miniatura.delete()
            if (e is ViajeNoVinculado) return false
            throw e
        }
    }

    /** Los comprobantes de un gasto o gasto fijo (bloquea); cada uno queda anotado para poder bajarlo. */
    fun comprobantes(viaje: String, dueno: String): List<AdjuntoDelGasto> {
        val gestor = delViaje(viaje)?.adjuntos
        return lector(viaje).adjuntosDe(dueno).also { lista ->
            for (a in lista) gestor?.conocer(AdjuntoLocal(a.id, a.mime, a.bytes, a.sha256, EstadoAdjunto.SUBIDO, a.tieneMiniatura))
        }
    }

    /** La miniatura de un comprobante (se baja si falta); null si no se pudo (bloquea). */
    fun miniatura(viaje: String, adjunto: String): java.io.File? = delViaje(viaje)?.adjuntos?.miniatura(adjunto)

    /** El archivo completo (se baja si falta) (bloquea). */
    fun abrirAdjunto(viaje: String, adjunto: String): Apertura = delViaje(viaje)?.adjuntos?.abrir(adjunto) ?: Apertura.NoSePudo

    /** Saca un comprobante para toda la familia (bloquea); null si no se pudo. */
    fun quitarAdjunto(viaje: String, adjunto: String): Resultado? = runCatching {
        cambiar(viaje) { sinc -> sinc.registrar(Operacion(Ids.nuevo(), "attachment.remove", "attachment", adjunto, sinc.nuevaMarca(), kotlinx.serialization.json.JsonObject(mapOf("quitado" to kotlinx.serialization.json.JsonPrimitive(1))), 1)) }
    }.getOrNull()

    /** Como [registrar], para restaurar o eliminar desde la papelera. */
    fun registrarEnPapelera(viaje: String, op: (Sincronizador) -> Operacion): ResultadoDePapelera = cambiar(viaje) { it.registrarEnPapelera(op(it)) }

    private fun <T> cambiar(viaje: String, hacer: (Sincronizador) -> T): T {
        val d = delViaje(viaje) ?: throw ViajeNoVinculado()
        // se mira en la misma transacción del registro: la revocación puede haber llegado con el viaje ya armado
        val r = d.almacen.transaccion {
            if (d.almacen.viajeLocal()?.revocado != false) throw ViajeNoVinculado()
            hacer(d.sinc)
        }
        _cambios.update { it + 1 }
        alCambioLocal(viaje)
        return r
    }

    /** El campo ya tiene un valor en este celular. Bloquea. */
    fun tieneValor(viaje: String, entidad: String, id: String, campo: String): Boolean =
        AlmacenSqlite(base, viaje).leerCampo(entidad, id, campo).let { it != null && it != kotlinx.serialization.json.JsonNull }

    /** Volver a intentar con un viaje cuyo token no se podía leer: se arma de nuevo y arranca como al abrir la app. */
    fun reintentar(viaje: String) = en {
        delViaje(viaje)?.let { d -> d.planificador.despues(0) { if (enPantalla) d.coordinador.alPrimerPlano() else d.coordinador.sincronizarAhora() } }
        releer()
    }

    fun dispositivo(viaje: String): String? = AlmacenSqlite(base, viaje).viajeLocal()?.dispositivo

    /** El integrante que usa este celular en el viaje. Bloquea. */
    fun integrante(viaje: String): String? = AlmacenSqlite(base, viaje).viajeLocal()?.integrante

    /** Para que las pantallas vuelvan a leer. */
    fun releer() = _cambios.update { it + 1 }

    /** Lo que muestran las pantallas del viaje. Bloquea: fuera del hilo principal. */
    fun lector(viaje: String): LectorDelViaje = LectorDelViaje(AlmacenSqlite(base, viaje), sacados.leer(viaje))

    /** Cuántas operaciones propias esperan subir (pendientes o enviándose). Bloquea. */
    fun pendientes(viaje: String): Int = AlmacenSqlite(base, viaje).let { it.enEstado(EstadoOp.PENDIENTE).size + it.enEstado(EstadoOp.ENVIANDO).size }

    /** Un resumen del viaje para revisar a mano (sin el token). Bloquea. */
    fun resumen(viaje: String): String {
        val a = AlmacenSqlite(base, viaje)
        val v = a.viajeLocal()
        val gastos = base.consultar("SELECT COUNT(*) FROM entity WHERE trip_id = ? AND tipo = 'expense'", viaje).single()[0]
        val porEstado = EstadoOp.entries.joinToString(" ") { e -> "${e.name.lowercase()}=${a.enEstado(e).size}" }
        return "viaje=$viaje seq=${v?.ultimoSeq} revocado=${v?.revocado} gastos=$gastos $porEstado"
    }

    /** Corre un ciclo del viaje en este hilo (bloquea) y dice cómo terminó; sin token o revocado, Revocado. */
    fun cicloDe(viaje: String): FinDelCiclo {
        val d = delViaje(viaje) ?: return FinDelCiclo.Revocado
        return try {
            d.correr()
        } catch (_: Exception) {
            FinDelCiclo.Error
        }
    }

    /** Para la tarea periódica: un ciclo de cada viaje, en este hilo (bloquea). Devuelve cómo terminó cada uno. */
    fun cicloDeTodos(): Map<String, FinDelCiclo> = viajes().associateWith { v ->
        val d = delViaje(v) ?: return@associateWith FinDelCiclo.Revocado
        try {
            d.correr()
        } catch (_: Exception) {
            FinDelCiclo.Error
        }
    }

    override fun close() {
        hilo.shutdownNow()
        synchronized(porViaje) { porViaje.values.forEach { it.planificador.close(); it.aparte.close() } }
    }
}

/** El viaje está revocado o sin token: no se puede registrar nada hasta volver a vincularlo. */
class ViajeNoVinculado : IllegalStateException("el viaje está revocado o sin token: hay que volver a vincular")
