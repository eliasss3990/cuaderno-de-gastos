package com.eliasgonzalez.cuadernodegastos.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Los diálogos y las hojas de la app salen de un solo lugar (ui/componentes/dialogos): así se ven y se comportan igual en todas las
 * pantallas. Esta prueba falla si alguien vuelve a dibujar uno «a mano» con el de Material.
 */
class ComponentesComunesTest {
    private fun fuentes(): List<File> {
        val base = listOf("src/main/kotlin", "android/src/main/kotlin").map { File(it) }.first { it.isDirectory }
        return base.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    private fun usosFueraDe(carpeta: String, patron: Regex) =
        fuentes().filter { !it.path.replace('\\', '/').contains("/$carpeta/") }.filter { patron.containsMatchIn(it.readText()) }.map { it.name }

    @Test
    fun laPruebaEncuentraLasFuentes() {
        // si no las encontrara, las otras dos pasarían en vacío
        org.junit.Assert.assertTrue(fuentes().size > 50)
    }

    @Test
    fun losDialogosSeDibujanSoloConLaBaseComun() {
        // el selector de fecha es el de Material y tiene su propia forma
        val crudos = usosFueraDe("ui/componentes/dialogos", Regex("""\bAlertDialog\(""")).filter { it != "ElegirFecha.kt" }
        assertEquals("usar DialogoDeApp o DialogoDeConfirmar: $crudos", emptyList<String>(), crudos)
    }

    @Test
    fun lasHojasSeDibujanSoloConHojaDeApp() {
        val crudas = usosFueraDe("ui/componentes/dialogos", Regex("""\bModalBottomSheet\("""))
        assertEquals("usar HojaDeApp: $crudas", emptyList<String>(), crudas)
    }

    @Test
    fun elDiaConHoyYAyerSeEscribeSoloEnCampoDeDia() {
        // «(hoy)» y «(ayer)» junto a una fecha: un solo campo común, no uno por pantalla
        val sueltas = fuentes().filter { it.readText().contains("gasto_hoy_entre_parentesis") || it.readText().contains("gasto_ayer_entre_parentesis") }.map { it.name }
            .filter { it != "CampoDeDia.kt" }
        assertEquals("usar CampoDeDia: $sueltas", emptyList<String>(), sueltas)
    }

    @Test
    fun laTarjetaDeUbicacionSeDibujaSoloEnElComponenteComun() {
        // el texto de quitar la ubicación (y su confirmación) es de un solo lugar: el gasto y el fijo usan TarjetaDeUbicacion
        val sueltas = fuentes().filter { it.readText().contains("ubicacion_quitar_titulo") }.map { it.name }.filter { it != "TarjetaDeUbicacion.kt" }
        assertEquals("usar TarjetaDeUbicacion: $sueltas", emptyList<String>(), sueltas)
    }

    @Test
    fun elCirculoDeCargandoSeDibujaSoloEnLosComponentesComunes() {
        // Cargando / IndicadorDeEspera: el mismo círculo, con el mismo aviso para el lector de pantalla, en toda la app
        val sueltos = fuentes().filter { it.name != "Cargando.kt" && Regex("""\bCircularProgressIndicator\(""").containsMatchIn(it.readText()) }.map { it.name }
        assertEquals("usar Cargando o IndicadorDeEspera: $sueltos", emptyList<String>(), sueltos)
    }

    @Test
    fun losCamposDeMontoLeenYEscribenSoloConLasFuncionesDeDinero() {
        // minorEscrito / textoDeEntrada / enOtraMoneda: una sola forma de leer, escribir y cambiar de moneda un monto tipeado
        val sueltas = fuentes().filter { it.path.replace('\\', '/').contains("/pantallas/") }
            .filter { Regex("""Dinero\.parsear\(|substringBefore\(','\)""").containsMatchIn(it.readText()) }.map { it.name }
        assertEquals("usar Dinero.minorEscrito / Dinero.enOtraMoneda: $sueltas", emptyList<String>(), sueltas)
    }

    @Test
    fun loTecleadoEnUnCampoDeMontoPasaPorFormatearTecleado() {
        // solo el teclado propio de Cargar gasto (que arma el texto tecla a tecla) formatea sin mirar lo anterior
        val sueltas = fuentes().filter { it.name != "CargarGastoViewModel.kt" }
            .filter { Regex("""\bformatearEntrada\(""").containsMatchIn(it.readText()) }.map { it.name }
        assertEquals("usar Dinero.formatearTecleado: $sueltas", emptyList<String>(), sueltas)
    }

    @Test
    fun losBotonesParaSumarUnViajeSalenDeUnSoloLugar() {
        // «Crear» y «Unirme» de la hoja y de la pantalla de viajes: un componente (BotonesParaSumarViaje), no dos copias
        val sueltos = fuentes().filter { it.name != "ViajesPantalla.kt" && Regex("""R\.string\.viajes_crear""").containsMatchIn(it.readText()) }.map { it.name }
        assertEquals("usar BotonesParaSumarViaje: $sueltos", emptyList<String>(), sueltos)
        // «Unirme a un viaje con un código» solo en la bienvenida y en esos botones
        val copias = fuentes().filter { it.name !in setOf("ViajesPantalla.kt", "BienvenidaPantalla.kt") && it.readText().contains("R.string.unirme_con_codigo") }.map { it.name }
        assertEquals("el botón de unirse sale de la bienvenida o de BotonesParaSumarViaje: $copias", emptyList<String>(), copias)
    }

    @Test
    fun losBotonesDeLasConfirmacionesUsanLosTextosComunes() {
        // «Conservar» y «Borrar» se escriben una sola vez (confirmar_conservar / confirmar_borrar): nada de uno por pantalla
        val res = listOf("src/main/res/values/strings.xml", "android/src/main/res/values/strings.xml").map { File(it) }.first { it.isFile }.readText()
        val propios = Regex("""<string name="(\w*(?:conservar|borrar_si))">""").findAll(res).map { it.groupValues[1] }.filter { it != "confirmar_conservar" }.toList()
        assertEquals("usar confirmar_conservar / confirmar_borrar: $propios", emptyList<String>(), propios)
    }

    @Test
    fun losSelectoresDeMonedaYDePagoSalenDeLosComunes() {
        // SelectorDeMoneda / SelectorDePago: los mismos chips y textos en todos los formularios (sobre el monto, aLoAncho = true; la lista plegada de pagos, plegado = true)
        val aMano = fuentes().filter { !it.path.replace('\\', '/').contains("/pantallas/comun/") }
            .filter { it.name !in setOf("BuscarPantalla.kt", "ResumenPantalla.kt") }
            .filter { Regex("""for \(\w+ in METODOS_DE_PAGO\)|\$\{\w+\.simbolo\} \$\{""").containsMatchIn(it.readText()) }.map { it.name }
        assertEquals("usar SelectorDePago / opcionDeMoneda: $aMano", emptyList<String>(), aMano)
    }

    @Test
    fun elInterruptorSeDibujaSoloEnElComponenteComun() {
        assertEquals(emptyList<String>(), usosFueraDe("ui/componentes/estado", Regex("""\bSwitch\(""")))
    }
}
