// El resumen del día: lo gastado hoy por la familia, contra lo previsto y lo que más pesó en cada moneda.
package com.eliasgonzalez.cuadernodegastos.dominio.lecturas

data class ResumenDelDia(
    val viaje: Viaje,
    /** El día (AAAA-MM-DD, en la zona del viaje). */
    val hoy: String,
    /** Cuántos gastos se anotaron hoy (sin la papelera) y cuántas personas distintas los anotaron. */
    val gastos: Int,
    val personas: Int,
    /** Por moneda habilitada, con lo previsto si hay promedio. */
    val totales: List<TotalDeHoy>,
    /** El gasto más grande de hoy en cada moneda en la que se gastó algo (el más reciente si empatan). */
    val masPesaron: List<GastoDeHoy>,
)

object ResumenDeUnDia {
    /** Null si el viaje todavía no está (el celular no bajó su alta). */
    fun armar(lector: LectorDelViaje, ahoraMs: Long): ResumenDelDia? {
        val r = Hoy.resumen(lector, ahoraMs) ?: return null
        // solo lo de las monedas que se ofrecen: la cuenta tiene que cuadrar con las tarjetas
        val ofrecidas = r.totales.map { it.moneda.codigo }.toSet()
        val deHoy = r.ultimos.filter { it.gasto.moneda in ofrecidas }
        return ResumenDelDia(
            viaje = r.viaje,
            hoy = r.hoy,
            gastos = deHoy.size,
            personas = deHoy.mapNotNull { it.gasto.autor }.distinct().size,
            totales = r.totales,
            masPesaron = r.totales.mapNotNull { t ->
                deHoy.filter { it.gasto.moneda == t.moneda.codigo }
                    .maxWithOrNull(compareBy<GastoDeHoy> { it.gasto.montoMinor }.thenBy { it.gasto.cuandoOcurrio })
            },
        )
    }
}
