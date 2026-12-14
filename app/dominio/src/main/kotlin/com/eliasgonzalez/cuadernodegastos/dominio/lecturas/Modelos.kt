// Lo que las pantallas leen del viaje, ya con sus tipos (el almacén guarda cada entidad como campos JSON sueltos).
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.Moneda

data class Viaje(
    val id: String,
    val nombre: String,
    val zonaHoraria: String,
    val fechaInicio: String?,
    val fechaFin: String?,
    val objetivos: String?,
    /** Solo EN_CURSO o CERRADO si alguien lo fijó a mano; si no, manda lo que digan las fechas. */
    val estadoManual: EstadoViaje?,
)

/** Un comprobante de un gasto (los quitados no se listan). */
data class AdjuntoDelGasto(val id: String, val mime: String, val bytes: Long, val sha256: String, val tieneMiniatura: Boolean)

/** Un atajo: un gasto que se repite, listo para registrarse con un toque (el ícono es el de su categoría). */
data class Atajo(
    val id: String,
    val nombre: String,
    val montoMinor: Long,
    val moneda: String,
    val categoriaId: String,
    val metodoPago: String?,
    val aliasTarjeta: String?,
    val lugar: String?,
    val orden: Long,
)

/** Una moneda del viaje con lo que el plan le fija. */
data class MonedaDelPlan(
    val moneda: Moneda,
    val habilitada: Boolean,
    val topeMinor: Long?,
    val efectivoInicialMinor: Long?,
    /** Cuándo se fijó el efectivo inicial (ms), para el viaje sin fecha de inicio. */
    val efectivoInicialEn: Long? = null,
)

data class Integrante(
    val id: String,
    val apodo: String,
    val color: String,
    val emoji: String,
    val esOrganizador: Boolean,
    /** Le sacaron el celular y no tiene otro (lo dice el servidor). Quien organiza nunca. */
    val yaNoEsta: Boolean = false,
)

data class Categoria(val id: String, val nombre: String, val color: String, val emoji: String, val archivada: Boolean, val orden: Long? = null)

data class Gasto(
    val id: String,
    val montoMinor: Long,
    val moneda: String,
    val categoriaId: String,
    /** Cuándo pasó (ms epoch UTC). */
    val cuandoOcurrio: Long,
    /** El día al que cuenta (AAAA-MM-DD, en la zona del viaje). */
    val diaImputado: String,
    val concepto: String?,
    val lugar: String?,
    val metodoPago: String?,
    val aliasTarjeta: String?,
    val nota: String?,
    /** En la papelera (borrado, todavía se puede restaurar). */
    val eliminado: Boolean,
    /** El integrante que lo cargó, o null si no se sabe. */
    val autor: String?,
    /** Tiene cambios propios que el servidor todavía no confirmó. */
    val sinConfirmar: Boolean,
    /** Tiene un cambio propio que el servidor rechazó: lo que se ve acá puede no coincidir con los demás. */
    val enCuarentena: Boolean = false,
    /** Dónde se anotó, si se tomó la ubicación. */
    val coordenadas: Coordenadas? = null,
)

data class GastoFijo(
    val id: String,
    val nombre: String,
    val moneda: String,
    val montoUnitarioMinor: Long,
    val cantidad: Long,
    val metodoPago: String?,
    /** Cuándo se marcó pagado (ms epoch UTC); null si está pendiente. */
    val pagadoEn: Long?,
    val unidad: String? = null,
    val aliasTarjeta: String? = null,
    val lugar: String? = null,
    val nota: String? = null,
    val categoriaId: String? = null,
    /** Dónde está (el hotel, el alquiler), elegida en el mapa; null si no tiene. */
    val coordenadas: Coordenadas? = null,
    /** Tiene un cambio propio que el servidor todavía no confirmó. */
    val sinConfirmar: Boolean = false,
    /** Tiene un cambio propio que el servidor rechazó: lo que se ve acá puede no coincidir con los demás. */
    val enCuarentena: Boolean = false,
) {
    /** No desborda: la validación rechaza un fijo cuyo total no entra. */
    val totalMinor: Long get() = montoUnitarioMinor * cantidad
}

/** Un envío a la papelera: quién (null si no se sabe) y la marca con la que quedó. */
data class Borrado(val autor: String?, val marca: String)
