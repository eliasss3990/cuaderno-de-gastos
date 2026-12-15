// El grafo de navegación: solo conecta rutas con pantallas y les da sus dependencias; cada pantalla vive en su carpeta.
package com.eliasgonzalez.cuadernodegastos.ui.navegacion

import com.eliasgonzalez.cuadernodegastos.dominio.base.Dinero
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeAtajos
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.AccionesDeComprobantes
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.UbicacionEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.comprobantes.ComprobantesDelDueno
import com.eliasgonzalez.cuadernodegastos.adjuntos.PreparadorDeAdjuntos
import androidx.compose.runtime.State
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CambioDeEstado
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoViaje
import com.eliasgonzalez.cuadernodegastos.dominio.base.EstadoDelViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.viaje.estado.EstadoEnRuta
import com.eliasgonzalez.cuadernodegastos.pantallas.viaje.estado.EstadoDelViajeViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.categorias.AccionesDeCategorias
import com.eliasgonzalez.cuadernodegastos.pantallas.categorias.CategoriasPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.atajos.AccionesDeAtajos
import androidx.compose.runtime.DisposableEffect
import com.eliasgonzalez.cuadernodegastos.pantallas.ajustes.AjustesPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.ajustes.AjustesEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.ajustes.AccionesDeAjustes
import com.eliasgonzalez.cuadernodegastos.pantallas.ajustes.AccionesDeMiPerfil
import com.eliasgonzalez.cuadernodegastos.pantallas.ajustes.MiPerfilViewModel
import com.eliasgonzalez.cuadernodegastos.BuildConfig
import com.eliasgonzalez.cuadernodegastos.pantallas.buscar.AccionesDeBuscar
import com.eliasgonzalez.cuadernodegastos.pantallas.resumenfinal.ResumenFinalRuta
import com.eliasgonzalez.cuadernodegastos.pantallas.resumendeldia.ResumenDelDiaRuta
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenDeUnDia
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Historial
import com.eliasgonzalez.cuadernodegastos.pantallas.historial.HistorialRuta
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.ResumenFinal
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.CalculoDelViajeViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.efectivo.AccionesDeEfectivo
import com.eliasgonzalez.cuadernodegastos.pantallas.efectivo.EfectivoViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.AccionesDeViajes
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.ArmadoDeViajes
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.SelectorDeViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.ViajeEnPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.ViajesPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.leerViajes
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.recordarViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.viajes.ultimoViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.buscar.BuscarPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.buscar.BuscarViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.atajos.AtajosPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.atajos.AtajosViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.categorias.CategoriasViewModel
import androidx.navigation.navArgument
import androidx.navigation.compose.currentBackStackEntryAsState
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.AccionesDeFijo
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijoPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijoViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijosPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.fijos.FijosViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.PlanLeido
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.PlanEditable
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.EdicionDelPlan
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.EdicionDePlan
import androidx.compose.runtime.key
import com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion.Vista
import com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion.Eleccion
import com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion.AccionesDelMapa
import androidx.compose.runtime.produceState
import com.eliasgonzalez.cuadernodegastos.sincronizacion.Sincronizacion
import com.eliasgonzalez.cuadernodegastos.dominio.operaciones.Resultado
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.PuntoDeArranque
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Coordenadas
import com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion.MapaLibre
import com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion.ControlDelMapa
import com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion.EstadoDelMapa
import com.eliasgonzalez.cuadernodegastos.pantallas.ubicacion.ElegirUbicacionPantalla
import com.eliasgonzalez.cuadernodegastos.ubicacion.RegistroDeUbicacion
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.Context
import com.eliasgonzalez.cuadernodegastos.ubicacion.tienePermisoDeUbicacion
import com.eliasgonzalez.cuadernodegastos.ubicacion.PERMISOS_DE_UBICACION
import android.widget.Toast
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.abrirEnMapa
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.ResumenViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.ResumenPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.resumen.AccionesDeResumen
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.eliasgonzalez.cuadernodegastos.dominio.sincronizacion.EstadoDeSincronizacion
import com.eliasgonzalez.cuadernodegastos.pantallas.actualizar.AccionesDeActualizar
import com.eliasgonzalez.cuadernodegastos.pantallas.actualizar.ActualizarPantalla
import com.eliasgonzalez.cuadernodegastos.actualizacion.pedirPermisoParaInstalar
import com.eliasgonzalez.cuadernodegastos.actualizacion.puedeInstalar
import com.eliasgonzalez.cuadernodegastos.actualizacion.instalar
import com.eliasgonzalez.cuadernodegastos.actualizacion.Actualizador
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.prepararEscaner
import androidx.compose.ui.platform.LocalResources
import android.content.Intent
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.codigoParaLeer
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.enlaceDeInvitacion
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.escanearQr
import com.eliasgonzalez.cuadernodegastos.pantallas.invitar.AccionesDeInvitar
import com.eliasgonzalez.cuadernodegastos.pantallas.invitar.InvitarPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.invitar.InvitarViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.viaje.AccionesDeViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.viaje.ViajePantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.viaje.FamiliaEnPreferencias
import com.eliasgonzalez.cuadernodegastos.pantallas.viaje.ViajeViewModel
import kotlinx.coroutines.launch
import com.eliasgonzalez.cuadernodegastos.ui.tema.Tema
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateMapOf
import com.eliasgonzalez.cuadernodegastos.viajes.PlanSinGuardar
import com.eliasgonzalez.cuadernodegastos.pantallas.revocado.Acceso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.eliasgonzalez.cuadernodegastos.pantallas.revocado.haceCuanto
import com.eliasgonzalez.cuadernodegastos.pantallas.revocado.RevocadoPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.revocado.RevocadoEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.AccionesDelAsistente
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.AsistentePantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.AsistenteViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.entradaAlAsistente
import com.eliasgonzalez.cuadernodegastos.pantallas.asistente.puertosDelChat
import com.eliasgonzalez.cuadernodegastos.pantallas.papelera.PapeleraViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.papelera.PapeleraPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.papelera.AccionesDePapelera
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.GastosEstado
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.activity.compose.BackHandler
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisosViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.AvisoDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto.DetalleViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto.DetallePantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.detallegasto.AccionesDeDetalle
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.GastosViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.GastosPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.AccionesDeGastos
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.GastoGuardado
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.CargarGastoEstado
import kotlinx.coroutines.delay
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.duracionDelAviso
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import android.view.accessibility.AccessibilityManager
import androidx.navigation.NavBackStackEntry
import androidx.compose.ui.platform.LocalConfiguration
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ALTO_PARA_LISTA_Y_DETALLE
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.ANCHO_PARA_LISTA_Y_DETALLE
import com.eliasgonzalez.cuadernodegastos.pantallas.gastos.SinGastoElegido
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.eliasgonzalez.cuadernodegastos.CuadernoApp
import com.eliasgonzalez.cuadernodegastos.dominio.base.Ids
import com.eliasgonzalez.cuadernodegastos.dominio.gastos.CargaDeGastos
import com.eliasgonzalez.cuadernodegastos.dominio.lecturas.Hoy
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.AccionesDeCargarGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.CargarGastoPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.CargarGastoViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.bienvenida.BienvenidaPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.AccionesDeHoy
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.HoyPantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.hoy.HoyViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.AccionesDeNuevoViaje
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.NuevoViajePantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.nuevoviaje.NuevoViajeViewModel
import com.eliasgonzalez.cuadernodegastos.pantallas.unirse.AccionesDeUnirse
import com.eliasgonzalez.cuadernodegastos.pantallas.unirse.UnirsePantalla
import com.eliasgonzalez.cuadernodegastos.pantallas.unirse.UnirseViewModel
import kotlinx.coroutines.flow.map

/**
 * `viajeInicial`: si ya hay un viaje en el celular, la app abre en su Hoy. `invitacion`: se abrió con un enlace de invitación
 * ("" si su código no sirve); se abre la pantalla de unirse con el código escrito y se avisa con `alAtenderInvitacion`.
 */
@Composable
fun Navegacion(viajeInicial: String?, accesoInicial: Acceso? = null, invitacion: String? = null, alAtenderInvitacion: () -> Unit = {}) {
    val nav = rememberNavController()
    val app = LocalContext.current.applicationContext as CuadernoApp
    val celular = android.os.Build.MODEL
    val accesibilidad = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    // un solo aviso para toda la app: lo ven Hoy, Gastos, Resumen y la papelera (no se pierde al pasar de una a otra)
    val avisos = viewModel {
        AvisosViewModel(
            deshacerAlta = { viaje, id -> app.sincronizacion.registrar(viaje) { sinc -> CargaDeGastos.deshacerAlta(id, Ids.nuevo(), sinc.nuevaMarca()) } },
            restaurar = { viaje, id -> app.sincronizacion.registrar(viaje) { sinc -> CargaDeGastos.restaurar(id, Ids.nuevo(), sinc.nuevaMarca()) } },
            duracion = duracionDelAviso(accesibilidad),
            duracionConDeshacer = duracionDelAviso(accesibilidad, seDeshace = true),
        )
    }
    val aviso by avisos.aviso.collectAsState()
    // la pestaña de Gastos (del viaje o preparación) se recuerda aunque se vaya a Hoy y se vuelva
    var pestanaDeGastos by rememberSaveable { mutableIntStateOf(0) }
    // el segmento que había antes de entrar a Fijos desde la ficha de Hoy (-1: ninguno): «Gastos» vuelve a ese
    var segmentoAntesDeFijos by rememberSaveable { mutableIntStateOf(-1) }
    // la moneda elegida en el resumen se recuerda aunque se vaya a otra pestaña
    var monedaDelResumen by rememberSaveable { mutableStateOf<String?>(null) }
    var pestanaDelResumen by rememberSaveable { mutableIntStateOf(0) }
    var vistaDelResumen by rememberSaveable { mutableIntStateOf(0) }
    var lugaresAbiertos by rememberSaveable { mutableStateOf(listOf<String>()) }
    // en un viaje revocado, si ya se eligió mirar la copia
    var viendoCopia by rememberSaveable { mutableStateOf("") }
    // el servidor ya no acepta esta versión, pero se eligió seguir (anotando sin sincronizar)
    var sinActualizar by rememberSaveable { mutableStateOf(false) }
    val accesos = remember { mutableStateMapOf<String, Acceso>().apply { if (viajeInicial != null && accesoInicial != null) put(viajeInicial, accesoInicial) } }
    // lo último que mostró Gastos (con su viaje), para no volver a verla vacía al entrar
    var ultimaListaDeGastos by remember { mutableStateOf(GastosEstado() to "") }
    val entradaActual = nav.currentBackStackEntryAsState().value
    val contextoDeLaInvitacion = LocalContext.current
    // el aviso de «espero a que termines» sale una vez por invitación
    var invitacionAvisada by remember { mutableStateOf<String?>(null) }
    // abierta con un enlace: hasta llegar a unirse se ve solo el fondo, sin asomar la pantalla de arranque
    var tapandoElArranque by remember { mutableStateOf(invitacion != null) }
    // la ruta cambia antes de que se dibuje: se destapa cuando unirse es lo único que se ve
    val visibles by nav.visibleEntries.collectAsState()
    if (visibles.singleOrNull()?.destination?.route == Rutas.UNIRSE) SideEffect { tapandoElArranque = false }
    LaunchedEffect(invitacion, entradaActual) {
        if (invitacion == null) return@LaunchedEffect
        // un formulario a medio llenar espera: unirse deja la app en el viaje nuevo y borraría lo de abajo
        val decision = decidirInvitacion(entradaActual?.destination?.route, invitacion, entradaActual?.arguments?.getString("codigo"))
        when (decision) {
            DecisionDeInvitacion.Esperar -> Unit
            DecisionDeInvitacion.EsperarConAviso -> if (invitacionAvisada != invitacion) {
                invitacionAvisada = invitacion
                Toast.makeText(contextoDeLaInvitacion, R.string.invitacion_espera, Toast.LENGTH_LONG).show()
            }
            DecisionDeInvitacion.YaEstaAbierta -> alAtenderInvitacion()
            is DecisionDeInvitacion.Abrir -> {
                // si unirse ya estaba abierta con otro código (otro enlace mientras se escribía), se reemplaza: el código nuevo manda
                if (decision.reemplazandoUnirse) nav.popBackStack()
                nav.navigate(Rutas.unirse(invitacion.ifEmpty { null }, enlaceMalo = invitacion.isEmpty()))
                alAtenderInvitacion()
            }
        }
    }
    // entre pantallas, "fade through": la que sale se va rápido y recién después entra la otra (no se leen encimadas)
    NavHost(
        navController = nav, startDestination = viajeInicial?.let(Rutas::hoy) ?: Rutas.BIENVENIDA,
        enterTransition = { if (tapandoElArranque) EnterTransition.None else entra() }, exitTransition = { if (tapandoElArranque) ExitTransition.None else sale() },
        popEnterTransition = { entra() }, popExitTransition = { sale() },
    ) {
        composable(Rutas.BIENVENIDA) {
            val actualizacion = app.actualizador?.estado?.collectAsState()?.value
            BienvenidaPantalla(
                alCrearViaje = { nav.navigate(Rutas.NUEVO_VIAJE) }, alTenerCodigo = { nav.navigate(Rutas.unirse()) },
                versionNueva = actualizacion?.version, alActualizar = { nav.navigate(Rutas.ACTUALIZAR) },
            )
        }
        composable(Rutas.NUEVO_VIAJE) {
            val vm = viewModel { NuevoViajeViewModel(app.viajes::crear, celular, java.time.ZoneId.systemDefault().id) }
            val e by vm.estado.collectAsState()
            ofrecerSiLaRechazan(app, nav, e.mensaje)
            LaunchedEffect(e.entrarA) { e.entrarA?.let { entrar(nav, it) } }
            NuevoViajePantalla(
                e,
                AccionesDeNuevoViaje(
                    alCerrar = { salirDe(nav, Rutas.NUEVO_VIAJE) },
                    alVolver = { if (!vm.alVolver()) salirDe(nav, Rutas.NUEVO_VIAJE) },
                    alCambiarNombre = vm::alCambiarNombre,
                    alElegirInicio = vm::alElegirInicio,
                    alElegirFin = vm::alElegirFin,
                    alCambiarSinFin = vm::alCambiarSinFin,
                    alCambiarMoneda = vm::alCambiarMoneda,
                    alCambiarApodo = vm::alCambiarApodo,
                    alElegirEmoji = vm::alElegirEmoji,
                    alSeguir = vm::alSeguir,
                    alCambiarTope = vm::alCambiarTope,
                    alCambiarEfectivo = vm::alCambiarEfectivo,
                    alCambiarObjetivos = vm::alCambiarObjetivos,
                    alGuardar = vm::alGuardar,
                ),
            )
        }
        composable(Rutas.CATEGORIAS) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel { CategoriasViewModel({ s.lector(viaje) }, s.cambios, { s.guardarPlan(viaje, it) }, { Ids.nuevo() }) }
            val e by vm.estado.collectAsState()
            val accesibilidadDeCategorias = LocalContext.current.getSystemService(AccessibilityManager::class.java)
            // con la hoja abierta el aviso no se ve: su tiempo corre desde que se cierra
            LaunchedEffect(e.mensaje, e.hoja == null) {
                if (e.mensaje != null && e.hoja == null) {
                    // con "Deshacer" hace falta tiempo para leer y decidir
                    delay(duracionDelAviso(accesibilidadDeCategorias, seDeshace = e.mensaje == R.string.categoria_orden_cambiado))
                    vm.alVencerElAviso()
                }
            }
            CategoriasPantalla(
                e,
                AccionesDeCategorias(
                    alVolver = { salirDe(nav, Rutas.CATEGORIAS) },
                    alNueva = vm::alNueva,
                    alAbrir = vm::alAbrir,
                    alRecuperar = vm::alRecuperar,
                    alCambiarNombre = vm::alCambiarNombre,
                    alElegirEmoji = vm::alElegirEmoji,
                    alElegirColor = vm::alElegirColor,
                    alGuardar = vm::alGuardar,
                    alArchivar = vm::alArchivar,
                    alCerrarHoja = vm::alCerrarHoja,
                    alSeguirEditando = vm::alSeguirEditando,
                    alDescartar = vm::alDescartar,
                    alReordenar = vm::alReordenar,
                    alMover = vm::alMover,
                    alDeshacerOrden = vm::alDeshacerOrden,
                ),
                soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado,
            )
        }
        composable(Rutas.AJUSTES) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val contexto = LocalContext.current
            val ubicacion by app.ajustes.ubicacion.collectAsState()
            val soloWifi by app.ajustes.soloWifi.collectAsState()
            // se vuelve a mirar al volver de los ajustes del sistema, donde se pudo dar el permiso
            var permiso by remember { mutableStateOf(tienePermisoDeUbicacion(contexto)) }
            val ciclo = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
            DisposableEffect(ciclo) {
                val oyente = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) permiso = tienePermisoDeUbicacion(contexto) }
                ciclo.addObserver(oyente)
                onDispose { ciclo.removeObserver(oyente) }
            }
            // lo que ocupan los comprobantes ya subidos: se vuelve a calcular al abrir y después de liberar
            val alcanceDeAjustes = androidx.compose.runtime.rememberCoroutineScope()
            var revisado by remember { mutableStateOf(0) }
            val espacio by produceState(0L, revisado) { value = withContext(Dispatchers.IO) { runCatching { app.sincronizacion.espacioLiberable() }.getOrDefault(0L) } }
            val s1 = app.sincronizacion
            val perfilVm = viewModel { MiPerfilViewModel({ s1.lector(viaje) }, s1.cambios, { s1.credenciales(viaje)?.integrante }, { s1.guardarPlan(viaje, it) }) }
            val perfil by perfilVm.estado.collectAsState()
            AjustesPantalla(
                AjustesEstado(ubicacion, permiso, soloWifi, BuildConfig.VERSION_NAME, app.actualizador != null, espacio),
                AccionesDeAjustes(
                    alLiberarEspacio = { alcanceDeAjustes.launch(Dispatchers.IO) { runCatching { app.sincronizacion.liberarEspacio() }; withContext(Dispatchers.Main) { revisado++ } } },
                    alVolver = { salirDe(nav, Rutas.AJUSTES) },
                    alCambiarUbicacion = { v -> app.ajustes.ubicacionActiva(v); app.ubicacion.alCambiarHabilitada(v) },
                    alCambiarSoloWifi = { v ->
                        app.ajustes.soloWifi(v)
                        // al apagarlo, lo que esperaba Wi-Fi se sube enseguida
                        if (!v) app.sincronizacion.subirAdjuntosAhora()
                    },
                    alAbrirAjustesDelSistema = {
                        runCatching {
                            contexto.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", contexto.packageName, null)))
                        }
                    },
                    alSincronizarAhora = { app.sincronizacion.sincronizarAhora(viaje) },
                    alBuscarActualizacion = { if (nav.currentDestination?.route == Rutas.AJUSTES) nav.navigate(Rutas.ACTUALIZAR) },
                ),
                soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado,
                miPerfil = perfil,
                accionesDePerfil = AccionesDeMiPerfil(
                    alAbrir = perfilVm::alAbrir, alCambiarApodo = perfilVm::alCambiarApodo, alElegirEmoji = perfilVm::alElegirEmoji, alElegirColor = perfilVm::alElegirColor,
                    alGuardar = perfilVm::alGuardar, alCerrar = perfilVm::alCerrar, alSeguirEditando = perfilVm::alSeguirEditando, alDescartar = perfilVm::alDescartar,
                ),
            )
        }
        composable(Rutas.RESUMEN_FINAL) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel { CalculoDelViajeViewModel({ s.lector(viaje) }, s.cambios, calcular = ResumenFinal::armar) }
            ResumenFinalRuta(vm)
        }
        composable(Rutas.HISTORIAL) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val gasto = entrada.arguments?.getString("gasto").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel { CalculoDelViajeViewModel({ s.lector(viaje) }, s.cambios, calcular = { l, _ -> Historial.armar(l, gasto) }) }
            HistorialRuta(vm, alVolver = { salirDe(nav, Rutas.HISTORIAL) })
        }
        composable(Rutas.RESUMEN_DEL_DIA) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel { CalculoDelViajeViewModel({ s.lector(viaje) }, s.cambios, calcular = ResumenDeUnDia::armar) }
            ResumenDelDiaRuta(vm, alVolver = { salirDe(nav, Rutas.RESUMEN_DEL_DIA) })
        }
        composable(Rutas.VIAJES) {
            val cambiosDeViajes by app.sincronizacion.cambios.collectAsState(0L)
            val actual = remember { ultimoViaje(app) }
            var cargado by remember { mutableStateOf(false) }
            val viajes by produceState(emptyList<ViajeEnPantalla>(), cambiosDeViajes) {
                value = withContext(Dispatchers.IO) { leerViajes(app).map { ArmadoDeViajes.armar(it, it.viaje.id == actual) } }
                cargado = true
            }
            ViajesPantalla(
                viajes, !cargado,
                AccionesDeViajes(
                    alVolver = { salirDe(nav, Rutas.VIAJES) },
                    // el viaje que ya se está viendo no se recrea: solo se vuelve
                    alElegir = { id -> if (nav.currentDestination?.route == Rutas.VIAJES) { if (id == actual) salirDe(nav, Rutas.VIAJES) else entrar(nav, id) } },
                    alCrear = { if (nav.currentDestination?.route == Rutas.VIAJES) nav.navigate(Rutas.NUEVO_VIAJE) },
                    alUnirse = { if (nav.currentDestination?.route == Rutas.VIAJES) nav.navigate(Rutas.unirse()) },
                ),
            )
        }
        composable(Rutas.BUSCAR) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel { BuscarViewModel({ s.lector(viaje) }, s.cambios) }
            val e by vm.estado.collectAsState()
            val escrito by vm.criterios.collectAsState()
            BuscarPantalla(
                e,
                AccionesDeBuscar(
                    alVolver = { salirDe(nav, Rutas.BUSCAR) },
                    alCambiarTexto = vm::alCambiarTexto,
                    alTocarCategoria = vm::alTocarCategoria,
                    alTocarIntegrante = vm::alTocarIntegrante,
                    alTocarMoneda = vm::alTocarMoneda,
                    alTocarPago = vm::alTocarPago,
                    alElegirDia = vm::alElegirDia,
                    alLimpiar = vm::alLimpiar,
                    alAbrirGasto = { id -> if (nav.currentDestination?.route == Rutas.BUSCAR) nav.navigate(Rutas.detalle(viaje, id)) },
                ),
                escrito,
            )
        }
        composable(Rutas.ATAJOS) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel { AtajosViewModel({ s.lector(viaje) }, s.cambios, { s.guardarPlan(viaje, it) }) }
            val e by vm.estado.collectAsState()
            val accesibilidadDeAtajos = LocalContext.current.getSystemService(AccessibilityManager::class.java)
            LaunchedEffect(e.mensaje, e.hoja == null) {
                if (e.mensaje != null && e.hoja == null) {
                    delay(duracionDelAviso(accesibilidadDeAtajos))
                    vm.alVencerElAviso()
                }
            }
            AtajosPantalla(
                e,
                AccionesDeAtajos(
                    alVolver = { salirDe(nav, Rutas.ATAJOS) },
                    alAbrir = vm::alAbrir,
                    alCambiarNombre = vm::alCambiarNombre,
                    alElegirMoneda = vm::alElegirMoneda,
                    alCambiarMonto = vm::alCambiarMonto,
                    alElegirCategoria = vm::alElegirCategoria,
                    alElegirMetodo = vm::alElegirMetodo,
                    alCambiarLugar = vm::alCambiarLugar,
                    alGuardar = vm::alGuardar,
                    alBorrar = vm::alBorrar,
                    alCerrarHoja = vm::alCerrarHoja,
                    alSeguirEditando = vm::alSeguirEditando,
                    alDescartar = vm::alDescartar,
                    alMover = vm::alMover,
                ),
                soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado,
            )
        }
        composable(Rutas.FIJOS) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel { FijosViewModel({ s.lector(viaje) }, s.cambios, ahoraMs = { s.ahora(viaje) }, guardar = { s.guardarPlan(viaje, it) }) }
            val e by vm.estado.collectAsState()
            val viajeCerradoDeFijos by cerradoDelViaje(app, viaje)
            val accesibilidadDeFijos = LocalContext.current.getSystemService(AccessibilityManager::class.java)
            LaunchedEffect(e.aviso) {
                if (e.aviso != null) {
                    delay(duracionDelAviso(accesibilidadDeFijos, seDeshace = e.aviso?.seDeshace == true))
                    vm.alVencerElAviso()
                }
            }
            FijosPantalla(
                e,
                alPagar = vm::alPagar,
                alDeshacer = vm::alDeshacer,
                alVolver = { salirDe(nav, Rutas.FIJOS) },
                alNuevo = { if (nav.currentDestination?.route == Rutas.FIJOS) nav.navigate(Rutas.fijo(viaje)) },
                alAbrir = { id -> if (nav.currentDestination?.route == Rutas.FIJOS) nav.navigate(Rutas.fijo(viaje, id)) },
                soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado,
                cerrado = viajeCerradoDeFijos,
            )
        }
        composable(Rutas.FIJO, arguments = listOf(navArgument("id") { nullable = true })) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val id = entrada.arguments?.getString("id")
            val s = app.sincronizacion
            val vm = viewModel {
                FijoViewModel(
                    { s.lector(viaje) }, { s.ahora(viaje) }, { s.guardarPlan(viaje, it) }, { Ids.nuevo() }, editar = id,
                    crearComprobantes = { alcance ->
                        ComprobantesDelDueno(
                            alcance, s.cambios, kotlinx.coroutines.Dispatchers.IO, { s.comprobantes(viaje, id.orEmpty()) }, { a -> s.miniatura(viaje, a) }, { a -> s.abrirAdjunto(viaje, a) },
                            { a -> s.quitarAdjunto(viaje, a) }, { uri, adjunto -> PreparadorDeAdjuntos(app.contentResolver, java.io.File(app.cacheDir, "adjuntos-nuevos")).preparar(uri, adjunto) },
                            { adjunto, p -> s.agregarAdjunto(viaje, "FIXED_COST", id.orEmpty(), p, adjunto) }, { archivo -> copiaParaVer(app, archivo) }, { Ids.nuevo() },
                        )
                    },
                )
            }
            val e by vm.estado.collectAsState()
            val viajeCerradoDelFijo by cerradoDelViaje(app, viaje)
            val contexto = LocalContext.current
            // la ubicación del fijo se elige en otra pantalla y se guarda ahí: se vuelve a leer con cada cambio
            val cambiosDelViaje by s.cambios.collectAsState()
            // null mientras se lee; adentro, la ubicación o null si el fijo no tiene
            val ubicacionDelFijo by produceState<LecturaDeUbicacion?>(null, id, cambiosDelViaje) {
                value = LecturaDeUbicacion(
                    if (id == null) null
                    else withContext(Dispatchers.IO) {
                        try {
                            s.lector(viaje).gastosFijos().firstOrNull { it.id == id }?.coordenadas
                        } catch (c: kotlinx.coroutines.CancellationException) {
                            throw c
                        } catch (_: Exception) {
                            null
                        }
                    }?.let { UbicacionEnPantalla(null, "${it.lat},${it.lon}") },
                )
            }
            val alcanceDelFijo = rememberCoroutineScope()
            val comp = vm.comprobantes
            val listaDeComprobantes by (comp?.lista ?: kotlinx.coroutines.flow.MutableStateFlow(emptyList())).collectAsState()
            val trabajandoConComprobante by (comp?.trabajando ?: kotlinx.coroutines.flow.MutableStateFlow(false)).collectAsState()
            val errorDeComprobante by (comp?.error ?: kotlinx.coroutines.flow.MutableStateFlow<Int?>(null)).collectAsState()
            val paraVer by (comp?.paraVer ?: kotlinx.coroutines.flow.MutableStateFlow<Pair<android.net.Uri, String>?>(null)).collectAsState()
            // un comprobante bajado se abre con el visor del sistema
            LaunchedEffect(paraVer) {
                paraVer?.let { (uri, tipo) ->
                    comp?.alAbrirlo()
                    if (!abrirComprobanteConElVisor(contexto, uri, tipo)) Toast.makeText(contexto, R.string.comprobante_sin_visor, Toast.LENGTH_LONG).show()
                }
            }
            LaunchedEffect(e.listo) {
                if (e.listo) {
                    Toast.makeText(contexto, if (e.borrando) R.string.fijo_borrado else R.string.fijo_guardado, Toast.LENGTH_SHORT).show()
                    salirDe(nav, Rutas.FIJO)
                }
            }
            FijoPantalla(
                e,
                AccionesDeFijo(
                    alCerrar = { salirDe(nav, Rutas.FIJO) },
                    alCambiarNombre = vm::alCambiarNombre,
                    alElegirMoneda = vm::alElegirMoneda,
                    alCambiarMonto = vm::alCambiarMonto,
                    alCambiarCantidad = vm::alCambiarCantidad,
                    alUsarLosDias = vm::alUsarLosDias,
                    alCambiarUnidad = vm::alCambiarUnidad,
                    alElegirEstado = vm::alElegirEstado,
                    alElegirMetodo = vm::alElegirMetodo,
                    alCambiarAlias = vm::alCambiarAlias,
                    alCambiarLugar = vm::alCambiarLugar,
                    alCambiarNota = vm::alCambiarNota,
                    alElegirCategoria = vm::alElegirCategoria,
                    alGuardar = vm::alGuardar,
                    alBorrar = vm::alBorrar,
                    alVerEnElMapa = { que -> if (!abrirEnMapa(contexto, que)) Toast.makeText(contexto, R.string.lugares_sin_mapa, Toast.LENGTH_LONG).show() },
                    alCambiarUbicacion = { if (id != null && nav.currentDestination?.route == Rutas.FIJO) nav.navigate(Rutas.ubicacionDeFijo(viaje, id)) },
                    alQuitarUbicacion = { if (id != null) alcanceDelFijo.launch { guardarUbicacion(contexto, s, viaje, id, null, true) } },
                ),
                comprobantes = comp?.let {
                    ComprobantesEnPantalla(
                        listaDeComprobantes, trabajandoConComprobante, errorDeComprobante,
                        AccionesDeComprobantes(it::alVer, it::alAbrir, it::alQuitar, it::alAgregar, it::alRomperseLaMiniatura),
                    )
                },
                ubicacion = ubicacionDelFijo?.ubicacion,
                ubicacionLeida = ubicacionDelFijo != null,
                cerrado = viajeCerradoDelFijo,
            )
        }
        composable(Rutas.PLAN) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel {
                NuevoViajeViewModel(
                    app.viajes::crear, celular, java.time.ZoneId.systemDefault().id,
                    edicion = object : EdicionDePlan {
                        override fun leer() = s.lector(viaje).let { l -> l.viaje()?.let { PlanLeido(it, l.monedas(), l.gastos(), l.gastosFijos(), s.ahora(viaje)) } }

                        override fun guardar(viaje: String, antes: PlanEditable, despues: PlanEditable, cierra: Boolean) =
                            s.guardarPlan(viaje, EdicionDelPlan.cambios(viaje, antes, despues, cierra))
                    },
                )
            }
            val e by vm.estado.collectAsState()
            val contexto = LocalContext.current
            LaunchedEffect(e.entrarA) {
                if (e.entrarA != null) {
                    Toast.makeText(contexto, R.string.plan_guardado, Toast.LENGTH_SHORT).show()
                    salirDe(nav, Rutas.PLAN)
                }
            }
            NuevoViajePantalla(e, accionesDelPlan(vm) { salirDe(nav, Rutas.PLAN) })
        }
        composable(Rutas.UNIRSE, arguments = listOf(navArgument("codigo") { nullable = true }, navArgument("malo") { nullable = true })) { entrada ->
            // el código que trae un enlace de invitación llega escrito; nunca une solo: falta el apodo y tocar «Unirme»
            val codigoDelEnlace = entrada.arguments?.getString("codigo")
            val enlaceMalo = entrada.arguments?.getString("malo") != null
            val vm = viewModel { UnirseViewModel(app.viajes::unirse, celular, codigoInicial = codigoDelEnlace, enlaceMalo = enlaceMalo) }
            val e by vm.estado.collectAsState()
            ofrecerSiLaRechazan(app, nav, e.mensaje)
            LaunchedEffect(e.entrarA) {
                e.entrarA?.let {
                    // lo que se sabía del viaje (revocado) ya no vale
                    accesos.remove(it)
                    entrar(nav, it)
                }
            }
            val contexto = LocalContext.current
            LaunchedEffect(Unit) { prepararEscaner(contexto) }
            UnirsePantalla(
                e,
                AccionesDeUnirse(
                    vm::alCambiarCodigo, vm::alCambiarApodo, vm::alElegirEmoji, vm::alUnirse, alVolver = { salirDe(nav, Rutas.UNIRSE) },
                    alEscanear = { escanearQr(contexto, alLeer = vm::alEscanear, alFallar = { vm.alEscanear(null) }) },
                ),
            )
        }
        // entre las pestañas de la barra (Hoy y Gastos) no hay fundido: la barra queda quieta
        // sin animación solo hacia y desde Gastos; al resto, el fundido común (si no, lo que entra queda encima de Hoy)
        composable(
            Rutas.HOY,
            enterTransition = { if (initialState.destination.route in pestanas) EnterTransition.None else entra() },
            exitTransition = { if (targetState.destination.route in pestanas) ExitTransition.None else sale() },
            popEnterTransition = { if (initialState.destination.route in pestanas) EnterTransition.None else entra() },
        ) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            // el viaje que se está viendo es el que se abre la próxima vez (también si está revocado o todavía no bajó)
            val contextoParaRecordar = LocalContext.current
            LaunchedEffect(viaje) { recordarViaje(contextoParaRecordar, viaje) }
            val s = app.sincronizacion
            val vm = viewModel {
                HoyViewModel(
                    { Hoy.resumen(s.lector(viaje), System.currentTimeMillis()) }, { s.pendientes(viaje) }, s.cambios, s.estados.map { it[viaje] },
                    planSinGuardar = { app.viajes.planSinGuardar(viaje) },
                )
            }
            val e by vm.estado.collectAsState()
            val acceso = accesoDe(app, viaje, accesos)
            val revocado = (acceso as? Acceso.Revocado)?.estado
            // hasta saberlo no se muestra nada que después haya que sacar
            if (acceso == Acceso.SinSaber) {
                Box(Modifier.fillMaxSize().background(Tema.colores.fondo))
                return@composable
            }
            LaunchedEffect(acceso) { if (acceso == Acceso.Vinculado && viendoCopia == viaje) viendoCopia = "" }
            if (revocado != null && viendoCopia != viaje) {
                RevocadoPantalla(
                    revocado,
                    alVerCopia = { viendoCopia = viaje },
                    alUnirse = { if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.unirse()) },
                    alProbarDeNuevo = { s.reintentar(viaje) },
                )
                return@composable
            }
            // atrás desde la copia vuelve a la pantalla que ofrece unirse
            BackHandler(enabled = revocado != null) { viendoCopia = "" }
            val alcance = rememberCoroutineScope()
            val actualizador = app.actualizador
            val actualizacion = actualizador?.estado?.collectAsState()?.value
            val estados by s.estados.collectAsState()
            val rechazada = estados[viaje] == EstadoDeSincronizacion.AppDesactualizada
            // el servidor la rechazó: preguntar ya cuál es la nueva, sin esperar
            LaunchedEffect(rechazada) { if (rechazada) actualizador?.buscar(ya = true) }
            if (actualizador != null && rechazada && !sinActualizar && revocado == null) {
                PantallaDeActualizar(actualizador, obligatoria = true, alSalir = { sinActualizar = true })
                return@composable
            }
            var viajeCerrado by rememberSaveable { mutableStateOf(false) }
            var paraCargar by rememberSaveable { mutableStateOf(false) }
            var abriendoCarga by remember { mutableStateOf(false) }
            var atajoEnCurso by remember { mutableStateOf(false) }
            val contextoDeHoy = LocalContext.current
            val cerradoAhora by cerradoDelViaje(app, viaje)
            var eligiendoViaje by rememberSaveable { mutableStateOf(false) }
            if (eligiendoViaje) {
                val cambiosDeViajes by app.sincronizacion.cambios.collectAsState(0L)
                val viajes by produceState(emptyList<ViajeEnPantalla>(), cambiosDeViajes) {
                    value = withContext(Dispatchers.IO) { leerViajes(app).map { ArmadoDeViajes.armar(it, it.viaje.id == viaje) } }
                }
                SelectorDeViaje(
                    viajes,
                    AccionesDeViajes(
                        alElegir = { id ->
                            eligiendoViaje = false
                            if (id != viaje && nav.currentDestination?.route == Rutas.HOY) entrar(nav, id)
                        },
                        alVerAnteriores = { eligiendoViaje = false; if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.VIAJES) },
                        alCrear = { eligiendoViaje = false; if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.NUEVO_VIAJE) },
                        alUnirse = { eligiendoViaje = false; if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.unirse()) },
                    ),
                    alCerrar = { eligiendoViaje = false },
                )
            }
            HoyPantalla(
                e,
                AccionesDeHoy(
                    alElegirViaje = { eligiendoViaje = true },
                    alCargarGasto = {
                        if (!abriendoCarga) {
                            abriendoCarga = true
                            alcance.launch {
                                try {
                                    val cerrado = withContext(Dispatchers.IO) { estaCerrado(app, viaje) }
                                    // se mira después de leer: otro toque u otra pestaña pudieron cambiar de pantalla
                                    if (nav.currentDestination?.route == Rutas.HOY) {
                                        if (cerrado) {
                                            paraCargar = true
                                            viajeCerrado = true
                                        } else {
                                            nav.navigate(Rutas.cargarGasto(viaje))
                                        }
                                    }
                                } finally {
                                    abriendoCarga = false
                                }
                            }
                        }
                    },
                    alDeshacerGasto = avisos::alDeshacer,
                    alVerFijos = if (revocado != null) null else ({
                        if (nav.currentDestination?.route == Rutas.HOY) {
                            if (segmentoAntesDeFijos < 0) segmentoAntesDeFijos = pestanaDeGastos
                            pestanaDeGastos = 2
                            nav.navigate(Rutas.gastos(viaje)) { launchSingleTop = true }
                        }
                    }),
                    alTocarAtajo = { id ->
                        if (!atajoEnCurso) {
                            atajoEnCurso = true
                            alcance.launch {
                                try {
                                    val r = withContext(Dispatchers.IO) { registrarAtajo(app, viaje, id) }
                                    when {
                                        r == null -> Toast.makeText(contextoDeHoy, R.string.atajo_no_se_pudo, Toast.LENGTH_LONG).show()
                                        r.first == null -> viajeCerrado = true
                                        else -> {
                                            avisos.mostrar(viaje, AvisoDeGastos.Guardado(r.first!!, r.second, null))
                                        }
                                    }
                                } finally {
                                    atajoEnCurso = false
                                }
                            }
                        }
                    },
                    alAbrirPapelera = { if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.papelera(viaje)) },
                    alAbrirAsistente = entradaAlAsistente(app, viaje) { if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.asistente(viaje)) },
                    alAbrirGasto = { id -> if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.detalle(viaje, id)) },
                    alActualizar = { if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.ACTUALIZAR) },
                    alSalirDeLaCopia = { viendoCopia = "" },
                    alProbarAhora = { s.sincronizarAhora(viaje) },
                    alDescartarPlan = {
                        alcance.launch(Dispatchers.IO) {
                            app.viajes.descartarPlan(viaje)
                            s.releer()
                        }
                    },
                    alIrA = { p ->
                        if (nav.currentDestination?.route == Rutas.HOY) {
                            if (p == 1) {
                                if (segmentoAntesDeFijos >= 0) pestanaDeGastos = segmentoAntesDeFijos
                                segmentoAntesDeFijos = -1
                                nav.navigate(Rutas.gastos(viaje)) { launchSingleTop = true }
                            }
                            if (p == 2) nav.navigate(Rutas.resumen(viaje)) { launchSingleTop = true }
                            if (p == 3) nav.navigate(Rutas.viaje(viaje)) { launchSingleTop = true }
                        }
                    },
                ),
                aviso, soloLectura = revocado != null, versionNueva = actualizacion?.version?.takeIf { revocado == null }, hayQueActualizar = rechazada && actualizador != null && revocado == null,
                alVerCerrado = if (cerradoAhora) ({ paraCargar = false; viajeCerrado = true }) else null,
                alVerResumenFinal = { nav.navigate(Rutas.resumenFinal(viaje)) },
                alVerResumenDelDia = { nav.navigate(Rutas.resumenDelDia(viaje)) },
                atajoEnCurso = atajoEnCurso,
            )
            if (viajeCerrado) {
                EstadoEnRuta(
                    estadoDelViajeVm(app, viaje),
                    alCambiarFechas = {
                        viajeCerrado = false
                        if (nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.plan(viaje))
                    },
                    alSalir = { viajeCerrado = false },
                    // reabierto: sigue a lo que se quería hacer
                    alGuardar = {
                        viajeCerrado = false
                        if (paraCargar && nav.currentDestination?.route == Rutas.HOY) nav.navigate(Rutas.cargarGasto(viaje))
                    },
                )
            }
        }
        composable(Rutas.GASTOS, enterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None }) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel {
                GastosViewModel(
                    { s.lector(viaje) }, { s.pendientes(viaje) }, s.cambios, s.estados.map { it[viaje] },
                    // arranca con lo último que se vio (Gastos se rearma en cada visita: así no aparece vacía)
                    inicial = ultimaListaDeGastos.takeIf { it.second == viaje }?.first ?: GastosEstado(),
                )
            }
            val e by vm.estado.collectAsState()
            val vmDeFijos = viewModel { FijosViewModel({ s.lector(viaje) }, s.cambios, ahoraMs = { s.ahora(viaje) }, guardar = { s.guardarPlan(viaje, it) }) }
            val fijos by vmDeFijos.estado.collectAsState()
            val accesibilidadDeFijos = LocalContext.current.getSystemService(AccessibilityManager::class.java)
            LaunchedEffect(fijos.aviso) {
                if (fijos.aviso != null) {
                    delay(duracionDelAviso(accesibilidadDeFijos, seDeshace = fijos.aviso?.seDeshace == true))
                    vmDeFijos.alVencerElAviso()
                }
            }
            // solo una lista buena (un error de lectura no reemplaza lo último que se vio)
            LaunchedEffect(e) { if (!e.cargando && !e.noSePudoLeer) ultimaListaDeGastos = e to viaje }
            var viajeCerrado by rememberSaveable { mutableStateOf(false) }
            var paraCargar by rememberSaveable { mutableStateOf(false) }
            var abriendoCarga by remember { mutableStateOf(false) }
            val cerradoAhora by cerradoDelViaje(app, viaje)
            val alcance = rememberCoroutineScope()
            var elegido by rememberSaveable { mutableStateOf<String?>(null) }
            var eleccion by rememberSaveable { mutableIntStateOf(0) }
            var enviandoEnPanel by remember { mutableStateOf(false) }
            val ventana = LocalConfiguration.current
            val conPanel = ventana.screenWidthDp >= ANCHO_PARA_LISTA_Y_DETALLE && ventana.screenHeightDp >= ALTO_PARA_LISTA_Y_DETALLE
            // sin panel (girado a vertical) no queda un gasto «elegido» viejo para cuando vuelva
            LaunchedEffect(conPanel) { if (!conPanel && !enviandoEnPanel) elegido = null }
            // Atrás cierra primero el gasto abierto del panel (no sale de Gastos)
            BackHandler(enabled = conPanel && pestanaDeGastos != 2 && elegido != null && !enviandoEnPanel) { elegido = null }
            GastosPantalla(
                e, pestanaDeGastos,
                AccionesDeGastos(
                    alElegirPestana = {
                        pestanaDeGastos = it
                        segmentoAntesDeFijos = -1
                    },
                    alAbrirGasto = { id ->
                        // mientras se manda a la papelera no se cambia de gasto (se perdería el aviso con deshacer)
                        if (conPanel) { if (!enviandoEnPanel && id != elegido) { elegido = id; eleccion++ } } else if (nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.detalle(viaje, id))
                    },
                    alCargarGasto = {
                        if (!abriendoCarga) {
                            abriendoCarga = true
                            alcance.launch {
                                try {
                                    val cerrado = withContext(Dispatchers.IO) { estaCerrado(app, viaje) }
                                    // se mira después de leer: otro toque u otra pestaña pudieron cambiar de pantalla
                                    if (nav.currentDestination?.route == Rutas.GASTOS) {
                                        if (cerrado) {
                                            paraCargar = true
                                            viajeCerrado = true
                                        } else {
                                            nav.navigate(Rutas.cargarGasto(viaje))
                                        }
                                    }
                                } finally {
                                    abriendoCarga = false
                                }
                            }
                        }
                    },
                    // Hoy queda siempre debajo: volver a Hoy es sacar Gastos
                    alIrA = { p ->
                        if (p == 0) salirDe(nav, Rutas.GASTOS)
                        if (p == 2 && nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.resumen(viaje)) { popUpTo(Rutas.HOY) }
                        if (p == 3 && nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.viaje(viaje)) { popUpTo(Rutas.HOY) }
                    },
                    alDeshacer = avisos::alDeshacer,
                    alAbrirPapelera = { if (nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.papelera(viaje)) },
                    alAbrirAsistente = entradaAlAsistente(app, viaje) { if (nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.asistente(viaje)) },
                    alBuscar = { if (nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.buscar(viaje)) },
                    alNuevoFijo = { if (nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.fijo(viaje)) },
                    alAbrirFijo = { id -> if (nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.fijo(viaje, id)) },
                    alPagarFijo = vmDeFijos::alPagar,
                    alDeshacerFijo = vmDeFijos::alDeshacer,
                    alProbarAhora = { s.sincronizarAhora(viaje) },
                    alSalirDeLaCopia = {
                        viendoCopia = ""
                        salirDe(nav, Rutas.GASTOS)
                    },
                ),
                aviso, soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado,
                alVerCerrado = if (cerradoAhora) ({ paraCargar = false; viajeCerrado = true }) else null,
                elegido = elegido.takeIf { conPanel },
                fijos = fijos, fijosCerrado = cerradoAhora,
                panel = if (conPanel && pestanaDeGastos != 2) ({
                    val actual = elegido
                    if (actual == null) SinGastoElegido() else key(actual) {
                        DetalleEnRuta(
                            app, nav, viaje, actual, entrada, Rutas.GASTOS, avisos, accesibilidad, accesos, enPanel = true, alCerrar = { elegido = null },
                            claveDelModelo = "$actual#$eleccion", alCambiarEnvio = { enviandoEnPanel = it },
                        )
                    }
                }) else null,
            )
            if (viajeCerrado) {
                EstadoEnRuta(
                    estadoDelViajeVm(app, viaje),
                    alCambiarFechas = {
                        viajeCerrado = false
                        if (nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.plan(viaje))
                    },
                    alSalir = { viajeCerrado = false },
                    // reabierto: sigue a lo que se quería hacer
                    alGuardar = {
                        viajeCerrado = false
                        if (paraCargar && nav.currentDestination?.route == Rutas.GASTOS) nav.navigate(Rutas.cargarGasto(viaje))
                    },
                )
            }
        }
        composable(Rutas.RESUMEN, enterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None }) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val contexto = LocalContext.current
            val vm = viewModel { ResumenViewModel({ s.lector(viaje) }, s.cambios, s.estados.map { it[viaje] }) }
            val e by vm.estado.collectAsState()
            val efectivoVm = viewModel { EfectivoViewModel({ s.lector(viaje) }, { s.ahora(viaje) }, { s.guardarPlan(viaje, it) }, { Ids.nuevo() }) }
            val hojaDeEfectivo by efectivoVm.hoja.collectAsState()
            val cerradoDelResumen by cerradoDelViaje(app, viaje)
            ResumenPantalla(
                e, monedaDelResumen,
                AccionesDeResumen(
                    alIrA = { p ->
                        if (nav.currentDestination?.route == Rutas.RESUMEN) {
                            if (p == 0) nav.popBackStack(Rutas.HOY, inclusive = false)
                            if (p == 1) nav.navigate(Rutas.gastos(viaje)) { popUpTo(Rutas.HOY) }
                            if (p == 3) nav.navigate(Rutas.viaje(viaje)) { popUpTo(Rutas.HOY) }
                        }
                    },
                    alElegirMoneda = { monedaDelResumen = it },
                    alElegirPestana = { pestanaDelResumen = it },
                    alElegirVista = { vistaDelResumen = it },
                    alAbrirLugar = { c -> lugaresAbiertos = if (c in lugaresAbiertos) lugaresAbiertos - c else lugaresAbiertos + c },
                    alDeshacer = avisos::alDeshacer,
                    alAbrirMapa = { que -> if (!abrirEnMapa(contexto, que)) Toast.makeText(contexto, R.string.lugares_sin_mapa, Toast.LENGTH_LONG).show() },
                    alAbrirGasto = { id -> if (nav.currentDestination?.route == Rutas.RESUMEN) nav.navigate(Rutas.detalle(viaje, id)) },
                    alProbarAhora = { s.sincronizarAhora(viaje) },
                    alSalirDeLaCopia = {
                        viendoCopia = ""
                        salirDe(nav, Rutas.RESUMEN)
                    },
                ),
                soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado, pestana = pestanaDelResumen, vista = vistaDelResumen, lugaresAbiertos = lugaresAbiertos, aviso = aviso,
                efectivoHoja = hojaDeEfectivo,
                viajeCerrado = cerradoDelResumen,
                accionesDeEfectivo = AccionesDeEfectivo(
                    alAbrir = efectivoVm::alAbrir, alElegirMoneda = efectivoVm::alElegirMoneda, alCambiarMonto = efectivoVm::alCambiarMonto, alCambiarNota = efectivoVm::alCambiarNota,
                    alGuardar = efectivoVm::alGuardar, alBorrar = efectivoVm::alBorrar, alElegirDia = efectivoVm::alElegirDia, alAbrirMovimiento = efectivoVm::alAbrirMovimiento, alCerrar = efectivoVm::alCerrar, alSeguirEditando = efectivoVm::alSeguirEditando, alDescartar = efectivoVm::alDescartar,
                ),
            )
        }
        composable(Rutas.VIAJE, enterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None }) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel {
                ViajeViewModel(
                    { s.lector(viaje) }, { s.integrante(viaje) }, { s.pendientes(viaje) }, s.cambios, s.estados.map { it[viaje] },
                    pedirFamilia = { s.credenciales(viaje)?.let(app.identidad::familia) },
                    revocar = { d -> s.credenciales(viaje)?.let { app.identidad.revocar(it, d) } },
                    guardada = FamiliaEnPreferencias(app.getSharedPreferences(FamiliaEnPreferencias.ARCHIVO, android.content.Context.MODE_PRIVATE), viaje),
                    ahoraMs = { s.ahora(viaje) },
                )
            }
            val e by vm.estado.collectAsState()
            val sacado by vm.sacado.collectAsState()
            // al volver a esta pantalla (después de invitar, por ejemplo) se vuelve a preguntar
            LaunchedEffect(Unit) {
                vm.alVerSacado()
                vm.actualizar()
            }
            // si alguien entra mientras se mira la familia (volver a entrar no trae ninguna operación)
            val yaUsados = remember { s.codigosUsados.value[viaje].orEmpty().keys }
            val usados by remember { s.codigosUsados.map { it[viaje].orEmpty().keys } }.collectAsState(yaUsados)
            LaunchedEffect(usados) { if (usados != yaUsados) vm.actualizar() }
            val seSumo by entrada.savedStateHandle.getStateFlow<String?>(SE_SUMO, null).collectAsState()
            val accesibilidadDelAviso = LocalContext.current.getSystemService(AccessibilityManager::class.java)
            LaunchedEffect(seSumo) {
                if (seSumo != null) {
                    delay(duracionDelAviso(accesibilidadDelAviso))
                    entrada.savedStateHandle[SE_SUMO] = null
                }
            }
            // si se sale antes de que venza, al volver no tiene que aparecer de nuevo
            DisposableEffect(Unit) { onDispose { entrada.savedStateHandle[SE_SUMO] = null } }
            var viendoEstado by rememberSaveable { mutableStateOf(false) }
            ViajePantalla(
                e,
                AccionesDeViaje(
                    alIrA = { p ->
                        if (nav.currentDestination?.route == Rutas.VIAJE) {
                            if (p == 0) nav.popBackStack(Rutas.HOY, inclusive = false)
                            if (p == 1) nav.navigate(Rutas.gastos(viaje)) { popUpTo(Rutas.HOY) }
                            if (p == 2) nav.navigate(Rutas.resumen(viaje)) { popUpTo(Rutas.HOY) }
                        }
                    },
                    alInvitar = { if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.invitar(viaje)) },
                    alEditarPlan = { if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.plan(viaje)) },
                    alVerFijos = { if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.fijos(viaje)) },
                    alVerEstado = { viendoEstado = true },
                    alVerCategorias = { if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.categorias(viaje)) },
                    alVerAtajos = { if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.atajos(viaje)) },
                    alVerAjustes = { if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.ajustes(viaje)) },
                    alVolverAInvitar = { m -> if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.invitar(viaje, m)) },
                    alSacar = vm::alSacar,
                    alSalirDeLaCopia = {
                        viendoCopia = ""
                        salirDe(nav, Rutas.VIAJE)
                    },
                ),
                sacado, soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado, seSumo = seSumo,
            )
            if (viendoEstado) {
                EstadoEnRuta(
                    estadoDelViajeVm(app, viaje),
                    alCambiarFechas = {
                        viendoEstado = false
                        if (nav.currentDestination?.route == Rutas.VIAJE) nav.navigate(Rutas.plan(viaje))
                    },
                    alSalir = { viendoEstado = false },
                    alGuardar = { viendoEstado = false },
                )
            }
        }
        composable(Rutas.INVITAR) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val reemplaza = entrada.arguments?.getString("reemplaza")
            val s = app.sincronizacion
            val vm = viewModel {
                InvitarViewModel(
                    nombres = {
                        val l = s.lector(viaje)
                        l.viaje()?.nombre.orEmpty() to l.integrantes().firstOrNull { it.id == reemplaza }?.apodo
                    },
                    invitar = { nuevo ->
                        s.credenciales(viaje)?.let { c ->
                            app.codigos.obtener("$viaje $reemplaza", nuevo, { app.identidad.familia(c) }, { app.identidad.invitar(c, reemplaza) })
                        }
                    },
                    esReemplazo = reemplaza != null,
                    usados = s.codigosUsados.map { it[viaje].orEmpty() },
                )
            }
            val e by vm.estado.collectAsState()
            // ya se usó: no tiene sentido seguir mostrándolo; Viaje avisa quién entró
            LaunchedEffect(e.usadoPor) {
                val quien = e.usadoPor ?: return@LaunchedEffect
                if (nav.currentDestination?.route == Rutas.INVITAR) {
                    nav.previousBackStackEntry?.savedStateHandle?.set(SE_SUMO, quien)
                    nav.popBackStack()
                }
            }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(60_000)
                    vm.alPasarElTiempo()
                }
            }
            val contexto = LocalContext.current
            val recursos = LocalResources.current
            InvitarPantalla(
                e,
                AccionesDeInvitar(
                    alVolver = { salirDe(nav, Rutas.INVITAR) },
                    alCompartir = { codigo ->
                        val texto = recursos.getString(R.string.invitar_mensaje, e.viaje, codigoParaLeer(codigo), e.hasta, enlaceDeInvitacion(codigo))
                        val enviar = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
                        runCatching { contexto.startActivity(Intent.createChooser(enviar, null)) }
                    },
                    alPedirOtro = { vm.pedir(true) },
                    alReintentar = { vm.pedir(false) },
                ),
            )
        }
        composable(Rutas.ACTUALIZAR) {
            app.actualizador?.let { a -> PantallaDeActualizar(a, obligatoria = false, alSalir = { salirDe(nav, Rutas.ACTUALIZAR) }) }
        }
        composable(Rutas.ASISTENTE) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val vm = viewModel { AsistenteViewModel(puertosDelChat(app, viaje)) }
            val e by vm.estado.collectAsState()
            AsistentePantalla(
                e,
                AccionesDelAsistente(
                    alVolver = { salirDe(nav, Rutas.ASISTENTE) },
                    alEnviar = vm::alEnviar,
                    alReintentar = vm::alReintentar,
                    alCargarAnteriores = vm::alCargarAnteriores,
                    alBorrar = vm::alBorrar,
                    alConfirmar = vm::alConfirmar,
                    alCancelar = vm::alCancelar,
                    alEscribir = { app.asistente.borradores[viaje] = it },
                ),
                borradorInicial = app.asistente.borradores[viaje].orEmpty(),
            )
        }
        composable(Rutas.PAPELERA) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel {
                PapeleraViewModel(
                    { s.lector(viaje) }, { s.pendientes(viaje) }, s.cambios, s.estados.map { it[viaje] },
                    restaurar = { id -> s.registrarEnPapelera(viaje) { sinc -> CargaDeGastos.restaurar(id, Ids.nuevo(), sinc.nuevaMarca()) } },
                    eliminar = { id -> s.registrarEnPapelera(viaje) { sinc -> CargaDeGastos.eliminarParaSiempre(id, Ids.nuevo(), sinc.nuevaMarca()) } },
                    avisar = { avisos.mostrar(viaje, it) },
                    alcance = app.alcance,
                )
            }
            val e by vm.estado.collectAsState()
            val enCurso by vm.enCurso.collectAsState()
            val vaciando by vm.vaciando.collectAsState()
            val desde = remember(entrada) { if (nav.previousBackStackEntry?.destination?.route == Rutas.GASTOS) 1 else 0 }
            PapeleraPantalla(
                e,
                AccionesDePapelera(
                    alVolver = { salirDe(nav, Rutas.PAPELERA) },
                    alAbrirGasto = { id -> if (nav.currentDestination?.route == Rutas.PAPELERA) nav.navigate(Rutas.detalle(viaje, id)) },
                    alRestaurar = vm::alRestaurar,
                    alEliminar = vm::alEliminar,
                    alVaciar = vm::alVaciar,
                    alDeshacer = avisos::alDeshacer,
                    alIrA = { p ->
                        if (p == desde) salirDe(nav, Rutas.PAPELERA)
                        else if (nav.currentDestination?.route == Rutas.PAPELERA) {
                            if (p == 0) nav.popBackStack(Rutas.HOY, inclusive = false)
                            else if (p == 1) nav.navigate(Rutas.gastos(viaje)) { popUpTo(Rutas.HOY) }
                            else if (p == 2) nav.navigate(Rutas.resumen(viaje)) { popUpTo(Rutas.HOY) }
                            else if (p == 3) nav.navigate(Rutas.viaje(viaje)) { popUpTo(Rutas.HOY) }
                        }
                    },
                ),
                enCurso = enCurso, vaciando = vaciando, aviso = aviso, desde = desde, soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado,
            )
        }
        composable(Rutas.DETALLE) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val gasto = entrada.arguments?.getString("gasto").orEmpty()
            DetalleEnRuta(app, nav, viaje, gasto, entrada, Rutas.DETALLE, avisos, accesibilidad, accesos, enPanel = false, alCerrar = { nav.popBackStack() })
        }
        composable(Rutas.UBICACION) { entrada ->
            RutaDeUbicacion(app, nav, entrada.arguments?.getString("viaje").orEmpty(), entrada.arguments?.getString("gasto").orEmpty(), esFijo = false, ruta = Rutas.UBICACION)
        }
        composable(Rutas.UBICACION_FIJO) { entrada ->
            RutaDeUbicacion(app, nav, entrada.arguments?.getString("viaje").orEmpty(), entrada.arguments?.getString("fijo").orEmpty(), esFijo = true, ruta = Rutas.UBICACION_FIJO)
        }
        composable(Rutas.CARGAR_GASTO, arguments = listOf(navArgument("duplica") { nullable = true })) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val duplica = entrada.arguments?.getString("duplica")
            val s = app.sincronizacion
            val vm = viewModel {
                CargarGastoViewModel(
                    lector = { s.lector(viaje) },
                    yo = { s.credenciales(viaje)?.integrante },
                    registrar = { _, _, _, operacion -> s.registrar(viaje) { sinc -> operacion(sinc.nuevaMarca()) } },
                    ahoraMs = { s.ahora(viaje) },
                    duplicar = duplica,
                    alConfirmarNuevo = { gasto -> app.ubicacion.alConfirmar(viaje, gasto) },
                    preparar = { uri, id -> PreparadorDeAdjuntos(app.contentResolver, java.io.File(app.cacheDir, "adjuntos-nuevos")).preparar(uri, id) },
                    agregarAdjunto = { adjunto, gasto, p -> s.agregarAdjunto(viaje, "EXPENSE", gasto, p, adjunto) },
                )
            }
            val e by vm.estado.collectAsState()
            // con la ubicación apagada en Ajustes no se pide el permiso
            val ubicacionActiva by app.ajustes.ubicacion.collectAsState()
            if (ubicacionActiva) PedirPermisoDeUbicacion(app.ubicacion)
            FormularioDeGasto(e, vm, alCerrar = { salirDe(nav, Rutas.CARGAR_GASTO) }) { g ->
                // la pantalla de abajo (Hoy o Gastos) muestra el aviso con deshacer; solo si todavía está acá
                if (nav.currentDestination?.route == Rutas.CARGAR_GASTO) {
                    avisos.mostrar(viaje, AvisoDeGastos.Guardado(g.id, g.monto, g.otroDia))
                    nav.popBackStack()
                }
            }
        }
        composable(Rutas.EDITAR) { entrada ->
            val viaje = entrada.arguments?.getString("viaje").orEmpty()
            val gasto = entrada.arguments?.getString("gasto").orEmpty()
            val s = app.sincronizacion
            val vm = viewModel {
                CargarGastoViewModel(
                    lector = { s.lector(viaje) },
                    yo = { s.credenciales(viaje)?.integrante },
                    // lo que cambió lo arma el ViewModel contra lo que se vio al abrir
                    registrar = { _, _, _, operacion -> s.registrar(viaje) { sinc -> operacion(sinc.nuevaMarca()) } },
                    ahoraMs = { s.ahora(viaje) },
                    editar = gasto,
                )
            }
            val e by vm.estado.collectAsState()
            FormularioDeGasto(e, vm, alCerrar = { salirDe(nav, Rutas.EDITAR) }) {
                if (nav.currentDestination?.route == Rutas.EDITAR) {
                    nav.previousBackStackEntry?.savedStateHandle?.set(CAMBIOS_GUARDADOS, true)
                    nav.popBackStack()
                }
            }
        }
    }
    if (tapandoElArranque) Box(Modifier.fillMaxSize().background(Tema.colores.fondo))
}

/**
 * El detalle de un gasto con su lógica. Lo usan la ruta propia (pantalla completa) y el panel derecho de Gastos en pantallas anchas:
 * [ruta] es la pantalla que lo contiene y [alCerrar] lo saca (vuelve atrás, o deja el panel sin gasto elegido).
 */
@Composable
private fun DetalleEnRuta(
    app: CuadernoApp, nav: NavHostController, viaje: String, gasto: String, entrada: NavBackStackEntry, ruta: String,
    avisos: AvisosViewModel, accesibilidad: AccessibilityManager, accesos: MutableMap<String, Acceso>, enPanel: Boolean, alCerrar: () -> Unit,
    // cada vez que se elige el gasto en el panel va una clave nueva: el ViewModel no arrastra un «enviado» de la vez anterior
    claveDelModelo: String = gasto, alCambiarEnvio: (Boolean) -> Unit = {},
) {
    val viajeCerrado by cerradoDelViaje(app, viaje)
    val s = app.sincronizacion
    val vm = viewModel(key = "detalle-$claveDelModelo") {
        DetalleViewModel(
            { s.lector(viaje) }, gasto, s.cambios,
            aLaPapelera = { id -> s.registrar(viaje) { sinc -> CargaDeGastos.aLaPapelera(id, Ids.nuevo(), sinc.nuevaMarca()) } },
            restaurar = { id -> s.registrar(viaje) { sinc -> CargaDeGastos.restaurar(id, Ids.nuevo(), sinc.nuevaMarca()) } },
            comprobantes = { g -> s.comprobantes(viaje, g) },
            miniatura = { a -> s.miniatura(viaje, a) },
            abrirComprobante = { a -> s.abrirAdjunto(viaje, a) },
            quitarComprobante = { a -> s.quitarAdjunto(viaje, a) },
            preparar = { uri, id -> PreparadorDeAdjuntos(app.contentResolver, java.io.File(app.cacheDir, "adjuntos-nuevos")).preparar(uri, id) },
            agregarComprobante = { adjunto, p -> s.agregarAdjunto(viaje, "EXPENSE", gasto, p, adjunto) },
            copiaParaVer = { archivo -> copiaParaVer(app, archivo) },
            guardarAtajo = { nombre -> guardarComoAtajo(app, viaje, gasto, nombre) },
        )
    }
    val mensajeDeAtajo by vm.mensajeDeAtajo.collectAsState()
    val e by vm.estado.collectAsState()
    val accion by vm.accion.collectAsState()
    val enviando = accion.ocupada
    DisposableEffect(enviando) {
        alCambiarEnvio(enviando)
        onDispose { alCambiarEnvio(false) }
    }
    val fallo by vm.fallo.collectAsState()
    val enviado by vm.enviado.collectAsState()
    // mandado a la papelera: vuelve y la pantalla de abajo avisa con deshacer
    LaunchedEffect(enviado) {
        enviado?.let { (id, monto) ->
            if (nav.currentDestination?.route == ruta) {
                avisos.mostrar(viaje, AvisoDeGastos.EnPapelera(id, monto))
                alCerrar()
            }
        }
    }
    // volvió de editar con cambios: se avisa un rato (la marca se borra al leerla: no reaparece)
    val marca by entrada.savedStateHandle.getStateFlow(CAMBIOS_GUARDADOS, false).collectAsState()
    var cambios by rememberSaveable { mutableStateOf(false) }
    // la marca se borra al leerla; la espera va en otro efecto (borrar la marca no la corta)
    LaunchedEffect(marca) {
        if (marca) {
            entrada.savedStateHandle[CAMBIOS_GUARDADOS] = false
            cambios = true
        }
    }
    LaunchedEffect(cambios) {
        if (cambios) {
            delay(duracionDelAviso(accesibilidad))
            cambios = false
        }
    }
    val contextoDelMapa = LocalContext.current
    val alcanceDelDetalle = rememberCoroutineScope()
    BackHandler(enabled = enviando) {}
    val paraVer by vm.paraVer.collectAsState()
    val errorDeComprobante by vm.errorDeComprobante.collectAsState()
    val trabajando by vm.trabajandoConComprobante.collectAsState()
    // un comprobante bajado se abre con el visor del sistema (una copia pasajera, que se limpia sola)
    LaunchedEffect(paraVer) {
        paraVer?.let { (uri, tipo) ->
            vm.alAbrirlo()
            if (!abrirComprobanteConElVisor(contextoDelMapa, uri, tipo)) Toast.makeText(contextoDelMapa, R.string.comprobante_sin_visor, Toast.LENGTH_LONG).show()
        }
    }
    DetallePantalla(
        e,
        AccionesDeDetalle(
            alCambiarUbicacion = { if (nav.currentDestination?.route == ruta && !enviando) nav.navigate(Rutas.ubicacion(viaje, gasto)) },
            alQuitarUbicacion = { alcanceDelDetalle.launch { guardarUbicacion(contextoDelMapa, s, viaje, gasto, null) } },
            alVerEnElMapa = { que -> if (!abrirEnMapa(contextoDelMapa, que)) Toast.makeText(contextoDelMapa, R.string.lugares_sin_mapa, Toast.LENGTH_LONG).show() },
            // mientras se manda a la papelera no se sale (si no, se perdería el aviso con deshacer)
            alVolver = { if (!enviando) { if (enPanel) alCerrar() else salirDe(nav, ruta) } },
            alEditar = { if (nav.currentDestination?.route == ruta) nav.navigate(Rutas.editar(viaje, gasto)) },
            alDuplicar = { if (nav.currentDestination?.route == ruta && !enviando && !viajeCerrado) nav.navigate(Rutas.cargarGasto(viaje, gasto)) },
            alVerHistorial = { if (nav.currentDestination?.route == ruta) nav.navigate(Rutas.historial(viaje, gasto)) },
            alEnviarAPapelera = vm::alEnviarAPapelera,
            alRestaurar = vm::alRestaurar,
            alVerComprobantes = vm::alVerComprobantes,
            alAbrirComprobante = vm::alAbrirComprobante,
            alQuitarComprobante = vm::alQuitarComprobante,
            alAgregarComprobante = vm::alAgregarComprobante,
            alDescartarErrorDeComprobante = vm::alDescartarErrorDeComprobante,
            alRomperseLaMiniatura = vm::alRomperseLaMiniatura,
            alGuardarComoAtajo = vm::alGuardarComoAtajo,
        ),
        accion = accion, fallo = fallo, errorDeComprobante = errorDeComprobante, trabajando = trabajando, mensajeDeAtajo = mensajeDeAtajo, sePuedeDuplicar = !viajeCerrado,
        aviso = if (cambios) stringResource(R.string.detalle_cambios_guardados) else null, soloLectura = accesoDe(app, viaje, accesos) is Acceso.Revocado, enPanel = enPanel,
    )
}

private fun accionesDelPlan(vm: NuevoViajeViewModel, alCerrar: () -> Unit) = AccionesDeNuevoViaje(
    alCerrar = alCerrar,
    alVolver = alCerrar,
    alCambiarNombre = vm::alCambiarNombre,
    alElegirInicio = vm::alElegirInicio,
    alElegirFin = vm::alElegirFin,
    alCambiarSinFin = vm::alCambiarSinFin,
    alCambiarMoneda = vm::alCambiarMoneda,
    alCambiarTope = vm::alCambiarTope,
    alCambiarEfectivo = vm::alCambiarEfectivo,
    alCambiarObjetivos = vm::alCambiarObjetivos,
    alGuardar = vm::alGuardar,
)

/** Lo leído de la ubicación de un fijo: [ubicacion] es null si el fijo no tiene. */
private class LecturaDeUbicacion(val ubicacion: UbicacionEnPantalla?)

/** El mapa para elegir la ubicación de un gasto o de un gasto fijo ([esFijo]); [ruta] es la que se cierra al volver. */
@Composable
private fun RutaDeUbicacion(app: CuadernoApp, nav: NavHostController, viaje: String, id: String, esFijo: Boolean, ruta: String) {
    val s = app.sincronizacion
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    // null mientras se busca dónde abrir el mapa
    // (leído, dónde abrir, si ese punto es del propio gasto)
    val inicio by produceState<Triple<Boolean, Coordenadas?, Boolean>?>(null) {
        value = withContext(Dispatchers.IO) {
            val l = s.lector(viaje)
            val propio = runCatching { if (esFijo) l.gastosFijos().any { it.id == id && it.coordenadas != null } else l.gastos().any { it.id == id && it.coordenadas != null } }.getOrDefault(false)
            Triple(true, runCatching { if (esFijo) PuntoDeArranque.paraFijo(l, id) else PuntoDeArranque.para(l, id) }.getOrNull(), propio)
        }
    }
    var mapa by remember { mutableStateOf(EstadoDelMapa.CARGANDO) }
    var intento by remember { mutableIntStateOf(0) }
    // lo movido sobrevive a girar el celular
    var quedo by rememberSaveable { mutableStateOf<List<Double>?>(null) }
    val vista = quedo?.let { Vista(it[0], it[1], it[2]) }
    val control = remember(intento) { ControlDelMapa() }
    var guardando by remember { mutableStateOf(false) }
    val punto = inicio?.second
    val delGasto = inicio?.third == true
    ElegirUbicacionPantalla(
        mapa,
        Eleccion.falta(vista, punto, delGasto),
        AccionesDelMapa(
            alVolver = { salirDe(nav, ruta) },
            alAcercar = { control.acercar() },
            alAlejar = { control.alejar() },
            alProbarDeNuevo = {
                mapa = EstadoDelMapa.CARGANDO
                intento++
            },
            alUsar = {
                // lo que está bajo el pin ahora, no donde frenó la última vez
                val vista = control.vista()
                if (vista != null && !guardando && Eleccion.falta(vista, punto, delGasto) == null) {
                    // sin mover la que ya tenía, no se cambia nada (no pasa a "marcada a mano")
                    if (delGasto && !Eleccion.movido(vista, punto, true)) {
                        salirDe(nav, ruta)
                    } else {
                        guardando = true
                        alcance.launch {
                            if (guardarUbicacion(contexto, s, viaje, id, vista.lat to vista.lon, esFijo)) salirDe(nav, ruta) else guardando = false
                        }
                    }
                }
            },
        ),
    ) { m ->
        inicio?.let {
            key(intento) { MapaLibre(it.second, vista, control, { e -> mapa = e }, { v -> quedo = listOf(v.lat, v.lon, v.zoom) }, m) }
        }
    }
}

/** Guarda la ubicación elegida (o la quita); si no se puede, lo dice. */
private suspend fun guardarUbicacion(contexto: Context, s: Sincronizacion, viaje: String, id: String, punto: Pair<Double, Double>?, esFijo: Boolean = false): Boolean {
    val r = withContext(Dispatchers.IO) { runCatching { if (esFijo) s.fijarUbicacionDeFijo(viaje, id, punto) else s.fijarUbicacion(viaje, id, punto) }.getOrNull() }
    val bien = r is Resultado.Aceptada || r == Resultado.Duplicada
    if (!bien) Toast.makeText(contexto, R.string.ubicacion_no_se_pudo, Toast.LENGTH_LONG).show()
    return bien
}

/** El permiso de ubicación se pide la primera vez que se carga un gasto; no se muestra nada más. */
@Composable
private fun PedirPermisoDeUbicacion(registro: RegistroDeUbicacion) {
    val contexto = LocalContext.current
    val recordado = remember { contexto.getSharedPreferences("ubicacion", Context.MODE_PRIVATE) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        // quien dijo que no, no vuelve a ver el pedido; con «solo esta vez» se vuelve a preguntar cuando Android lo retira
        if (r.isNotEmpty() && r.values.none { it }) recordado.edit().putBoolean("pedido", true).apply()
        registro.alDarPermiso()
    }
    LaunchedEffect(Unit) {
        if (!tienePermisoDeUbicacion(contexto) && !recordado.getBoolean("pedido", false)) permiso.launch(PERMISOS_DE_UBICACION)
    }
}

/** Cargar o editar: la misma pantalla con las acciones del ViewModel. */
@Composable
private fun FormularioDeGasto(e: CargarGastoEstado, vm: CargarGastoViewModel, alCerrar: () -> Unit, alGuardado: (GastoGuardado) -> Unit) {
    CargarGastoPantalla(
        e,
        AccionesDeCargarGasto(
            alCerrar = alCerrar,
            alGuardado = alGuardado,
            alTocarTecla = vm::alTocarTecla,
            alBorrar = vm::alBorrar,
            alBorrarTodo = vm::alBorrarTodo,
            alElegirMoneda = vm::alElegirMoneda,
            alElegirCategoria = vm::alElegirCategoria,
            alElegirMetodo = vm::alElegirMetodo,
            alCambiarLugar = vm::alCambiarLugar,
            alCambiarConcepto = vm::alCambiarConcepto,
            alCambiarAlias = vm::alCambiarAlias,
            alCambiarNota = vm::alCambiarNota,
            alElegirDia = vm::alElegirDia,
            alElegirComprobante = vm::alElegirComprobante,
            alQuitarComprobante = vm::alQuitarComprobante,
            alDeshacerQuitar = vm::alDeshacerQuitar,
            alVencerQuitar = vm::alVencerQuitar,
            alGuardar = vm::alGuardar,
            alGuardarIgual = vm::alGuardarIgual,
            alRevisarDuplicado = vm::alRevisarDuplicado,
        ),
    )
}

@Composable
private fun estadoDelViajeVm(app: CuadernoApp, viaje: String): EstadoDelViajeViewModel {
    val s = app.sincronizacion
    return viewModel(key = "estado") { EstadoDelViajeViewModel(viaje, { s.lector(viaje) }, s.cambios, { s.guardarPlan(viaje, it) }, { s.ahora(viaje) }) }
}

/** Bloquea. Si no se puede leer, no se frena la carga: ella misma lo dice. */
private fun estaCerrado(app: CuadernoApp, viaje: String): Boolean = runCatching {
    app.sincronizacion.lector(viaje).viaje()?.let { EstadoDelViaje.estado(CambioDeEstado.plan(it), app.sincronizacion.ahora(viaje)) == EstadoViaje.CERRADO }
}.getOrNull() == true

/**
 * Registra el gasto de un atajo (bloquea): el id del gasto y su monto para el aviso; el id es null si el viaje está cerrado
 * (se ofrece reabrirlo); null entero si no se pudo.
 */
private fun registrarAtajo(app: CuadernoApp, viaje: String, atajo: String): Pair<String?, String>? = runCatching {
    val s = app.sincronizacion
    val l = s.lector(viaje)
    val a = l.atajos().firstOrNull { it.id == atajo } ?: return@runCatching null
    val v = l.viaje() ?: return@runCatching null
    val ahora = s.ahora(viaje)
    if (EstadoDelViaje.estado(CambioDeEstado.plan(v), ahora) == EstadoViaje.CERRADO) return@runCatching null to ""
    // una moneda deshabilitada no se ofrece al cargar a mano: tampoco con un atajo
    val moneda = l.monedas().firstOrNull { it.habilitada && it.moneda.codigo == a.moneda }?.moneda ?: return@runCatching null
    val gasto = Ids.nuevo()
    val hoy = CargaDeAtajos.dia(EstadoDelViaje.diaEn(ahora, v.zonaHoraria), v.fechaFin)
    val r = s.registrar(viaje) { sinc -> CargaDeAtajos.gastoDesde(a, ahora, hoy, Ids.nuevo(), gasto, sinc.nuevaMarca()) }
    if (r !is Resultado.Aceptada && r != Resultado.Duplicada) return@runCatching null
    // el gasto ya está guardado: si la ubicación falla, no se avisa de un error (el toque siguiente lo duplicaría)
    runCatching { app.ubicacion.alConfirmar(viaje, gasto) }
    gasto to Dinero.formatear(a.montoMinor, moneda)
}.getOrNull()

/** Guarda un gasto como atajo (bloquea): null si salió bien, o el recurso de lo que pasó (lleno, falló). */
private fun guardarComoAtajo(app: CuadernoApp, viaje: String, gasto: String, nombre: String): Int? {
    val s = app.sincronizacion
    val l = s.lector(viaje)
    val atajos = l.atajos()
    if (atajos.size >= CargaDeAtajos.MAXIMO) return R.string.atajo_lleno
    val g = l.gastos().firstOrNull { it.id == gasto && !it.eliminado } ?: return R.string.atajo_no_se_guardo
    val cambios = CargaDeAtajos.desdeGasto(g, Ids.nuevo(), nombre, CargaDeAtajos.ordenSiguiente(atajos))
    return if (s.guardarPlan(viaje, cambios)) null else R.string.atajo_no_se_guardo
}

/** Se vuelve a mirar con cada cambio y al volver a la pantalla. */
@Composable
private fun cerradoDelViaje(app: CuadernoApp, viaje: String): State<Boolean> {
    val cambios by app.sincronizacion.cambios.collectAsState()
    return produceState(false, viaje, cambios) { value = withContext(Dispatchers.IO) { estaCerrado(app, viaje) } }
}

/** Una copia pasajera del comprobante en la caché, para prestársela al visor (bloquea); null si no se pudo. Las anteriores se borran. */
private fun copiaParaVer(app: CuadernoApp, archivo: java.io.File): Pair<android.net.Uri, java.io.File>? = try {
    val carpeta = java.io.File(app.cacheDir, "ver").apply { mkdirs() }
    carpeta.listFiles()?.forEach { it.delete() }
    val copia = java.io.File(carpeta, archivo.name)
    archivo.copyTo(copia, overwrite = true)
    androidx.core.content.FileProvider.getUriForFile(app, app.packageName + ".fotos", copia) to copia
} catch (_: java.io.IOException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

/** Abre un comprobante con el visor del sistema (false si no hay con qué abrirlo o no se pudo). */
private fun abrirComprobanteConElVisor(contexto: android.content.Context, uri: android.net.Uri, tipo: String): Boolean = try {
    contexto.startActivity(
        android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, tipo).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    true
} catch (_: android.content.ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

/** El detalle sabe por acá que volvió de editar con cambios. */
private const val CAMBIOS_GUARDADOS = "cambios_guardados"

/** El apodo de quien entró con el código, de la pantalla de invitar a la de Viaje. */
private const val SE_SUMO = "se_sumo"

/** Sale de [ruta] solo si es la de arriba: un segundo toque durante la transición no saca también la de abajo. */
private fun salirDe(nav: NavHostController, ruta: String) {
    if (nav.currentDestination?.route == ruta) nav.popBackStack()
}

/** Qué se puede hacer con el viaje. Bloquea: fuera del hilo principal. */
fun leerAcceso(app: CuadernoApp, viaje: String): Acceso {
    val r = app.sincronizacion.revocacion(viaje) ?: return Acceso.Vinculado
    val lector = app.sincronizacion.lector(viaje)
    val plan = if (app.viajes.planSinGuardar(viaje) == PlanSinGuardar.PENDIENTE) 1 else 0
    return Acceso.Revocado(
        RevocadoEstado(
            lector.viaje()?.nombre.orEmpty(), lector.gastos().count { !it.eliminado },
            r.ultimaSyncEn?.let { haceCuanto(it, System.currentTimeMillis()) }, r.sinSubir + plan, r.porElServidor,
        ),
    )
}

/** El acceso al viaje, al día con cada cambio. Lo último sabido queda en [sabidos]: al entrar a otra pantalla no parpadea. */
@Composable
private fun accesoDe(app: CuadernoApp, viaje: String, sabidos: MutableMap<String, Acceso>): Acceso {
    val cambios by app.sincronizacion.cambios.collectAsState()
    LaunchedEffect(viaje, cambios) {
        // si leer falla queda lo que se sabía; sin nada sabido se entra igual (la pantalla dice que no pudo leer, y
        // registrar en un viaje revocado se rechaza de todos modos)
        withContext(Dispatchers.IO) { runCatching { leerAcceso(app, viaje) } }
            .onSuccess { sabidos[viaje] = it }
            .onFailure { sabidos.getOrPut(viaje) { Acceso.Vinculado } }
    }
    return sabidos[viaje] ?: Acceso.SinSaber
}

/** Crear o unirse rechazados por versión vieja: se busca la nueva y se abre la pantalla de actualizar. */
@Composable
private fun ofrecerSiLaRechazan(app: CuadernoApp, nav: NavHostController, mensaje: Int?) {
    val a = app.actualizador
    UnaVez(mensaje == R.string.alta_app_desactualizada && a != null) {
        a?.buscar(ya = true)
        nav.navigate(Rutas.ACTUALIZAR) { launchSingleTop = true }
    }
}

/** La pantalla de actualizar, conectada: baja, pide el permiso si falta y abre el instalador apenas está listo. */
@Composable
private fun PantallaDeActualizar(a: Actualizador, obligatoria: Boolean, alSalir: () -> Unit) {
    val contexto = LocalContext.current
    val estado by a.estado.collectAsState()
    var faltaPermiso by remember { mutableStateOf(!puedeInstalar(contexto)) }
    var fallo by remember { mutableStateOf(false) }
    var pedido by rememberSaveable { mutableStateOf(false) }
    // el permiso se da en los ajustes: al volver se vuelve a mirar
    LifecycleResumeEffect(Unit) {
        faltaPermiso = !puedeInstalar(contexto)
        onPauseOrDispose { }
    }
    LaunchedEffect(estado.instalador, faltaPermiso) {
        if (pedido && estado.instalador != null && !faltaPermiso) {
            // si el archivo ya no está, se baja de nuevo y se sigue esperando
            a.paraInstalar()?.let {
                pedido = false
                fallo = !instalar(contexto, it)
            }
        }
    }
    ActualizarPantalla(
        estado, a.instalada,
        AccionesDeActualizar(
            alActualizar = {
                pedido = true
                a.actualizar()
            },
            alInstalar = {
                pedido = true
                // si el archivo ya no está, se baja de nuevo y se instala solo
                a.paraInstalar()?.let {
                    pedido = false
                    fallo = !instalar(contexto, it)
                }
            },
            alDarPermiso = {
                pedido = true
                pedirPermisoParaInstalar(contexto)
            },
            alSalir = alSalir,
        ),
        obligatoria, faltaPermiso, fallo,
    )
}

/** Las otras pestañas de la barra: entre ellas y Hoy no hay fundido. */
private val pestanas = setOf(Rutas.GASTOS, Rutas.RESUMEN, Rutas.VIAJE)

/** Entrar a un viaje: Hoy queda como la primera pantalla (atrás no vuelve a crear ni a unirse). */
private fun entrar(nav: NavHostController, viaje: String) {
    nav.navigate(Rutas.hoy(viaje)) { popUpTo(nav.graph.id) { inclusive = true } }
}

/** "Fade through": la pantalla que sale se va rápido y recién después entra la otra (nunca se leen encimadas). */
private fun entra() = fadeIn(tween(210, delayMillis = 90))

private fun sale() = fadeOut(tween(90))
