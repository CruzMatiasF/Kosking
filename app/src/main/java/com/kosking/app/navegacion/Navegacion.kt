package com.kosking.app.navegacion

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.kosking.app.autenticacion.PantallaLogin
import com.kosking.app.autenticacion.PantallaRegistro
import com.kosking.app.autenticacion.AuthViewModel
import com.kosking.app.dueno.local.PantallaCrearLocal
import com.kosking.app.dueno.local.PantallaConfigurarLocal
import com.kosking.app.dueno.DuenoViewModel
import com.kosking.app.feature.kiosco.detalle.PantallaDetalleMovimiento
import com.kosking.app.empleado.EmpleadoViewModel
import com.kosking.app.empleado.PantallaIngresarCodigo
import com.kosking.app.home.PantallaHome
import com.kosking.app.datos.FiadoRepository
import com.kosking.app.datos.StartupUseCase
import com.kosking.app.datos.StartupDestino
import com.kosking.app.autenticacion.PantallaOnboarding
import com.kosking.app.autenticacion.PantallaElegirRubro
import com.kosking.app.autenticacion.PantallaDescargandoRubro
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kosking.app.datos.PreferenciasRepository
import com.kosking.app.datos.SesionState

private sealed class DestinoPostLogin {
    object CrearLocal : DestinoPostLogin()
    object IngresarCodigo : DestinoPostLogin()
}

@Composable
fun KoskingNavHost(
    onTemaChanged: (String) -> Unit = {},
    abrirEscaner: Boolean = false,
    onEscanerConsumido: () -> Unit = {},
    onStartupCompleto: () -> Unit = {}
) {
    val nav = rememberNavController()
    val authVm: AuthViewModel = viewModel()
    val duenoVm: DuenoViewModel = viewModel()
    val empleadoVm: EmpleadoViewModel = viewModel()
    var mostrarPanelDueno by remember { mutableStateOf(false) }
    var destinoPostLogin by remember { mutableStateOf<DestinoPostLogin?>(null) }

    val authUser by produceState<FirebaseUser?>(
        initialValue = FirebaseAuth.getInstance().currentUser?.takeIf { !it.isAnonymous }
    ) {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            value = fa.currentUser?.takeIf { !it.isAnonymous }
        }
        FirebaseAuth.getInstance().addAuthStateListener(listener)
        awaitDispose { FirebaseAuth.getInstance().removeAuthStateListener(listener) }
    }

    val estaLogueado = authUser != null

    var nombreUsuario by remember { mutableStateOf("") }
    var usuarioCompleto by remember { mutableStateOf<com.kosking.app.modelo.Usuario?>(null) }
    LaunchedEffect(authUser?.uid) {
        val uid = authUser?.uid ?: run { nombreUsuario = ""; usuarioCompleto = null; return@LaunchedEffect }
        try {
            val u = FiadoRepository.obtenerUsuario(uid)
            usuarioCompleto = u
            nombreUsuario = u?.nombre ?: authUser?.displayName ?: ""
        } catch (_: Exception) {}
    }

    val duenoLocalId by duenoVm.localId.collectAsState()
    val esEmpleado by empleadoVm.tieneSession.collectAsState()
    val puedeVerDeuda by empleadoVm.puedeVerDeuda.collectAsState()
    val empleadoLocalId by empleadoVm.localId.collectAsState()
    val nombreEmpleado by empleadoVm.nombreEmpleado.collectAsState()

    // ── Estado de sesión unificado ────────────────────────────────────────
    val sesion: SesionState = when {
        !estaLogueado -> SesionState.SinCuenta
        esEmpleado && empleadoLocalId.isNotBlank() ->
            SesionState.Empleado(nombreUsuario, empleadoLocalId, puedeVerDeuda)
        duenoLocalId.isNotBlank() ->
            SesionState.Dueno(nombreUsuario, duenoLocalId)
        else -> SesionState.SinRol(nombreUsuario)
    }

    // Si el timeout de startup disparó antes de que Firebase cargara, corregir aquí
    LaunchedEffect(duenoLocalId) {
        if (duenoLocalId.isNotBlank() && !mostrarPanelDueno) {
            mostrarPanelDueno = true
        }
    }

    // Inicializar duenoVm con datos del local del empleado y mostrar panel
    LaunchedEffect(esEmpleado, empleadoLocalId) {
        if (esEmpleado && empleadoLocalId.isNotBlank()) {
            duenoVm.inicializarDesdeEmpleado(empleadoLocalId, nombreEmpleado)
            mostrarPanelDueno = true
        }
    }

    val context = LocalContext.current

    // SharedPreferences se borra al reinstalar, pero Firebase Auth persiste.
    // Si hay sesión activa, el usuario ya usó la app → saltar onboarding.
    val onboardingVisto = remember {
        val visto = PreferenciasRepository.isOnboardingVisto(context)
        if (!visto && FirebaseAuth.getInstance().currentUser?.takeIf { !it.isAnonymous } != null) {
            PreferenciasRepository.marcarOnboardingVisto(context)
            true
        } else {
            visto
        }
    }

    // Usuario nuevo: no hay startup que esperar, el splash puede cerrarse de inmediato
    LaunchedEffect(Unit) {
        if (!onboardingVisto) onStartupCompleto()
    }

    NavHost(
        navController = nav,
        startDestination = if (onboardingVisto) Rutas.EXPLORAR else Rutas.ONBOARDING
    ) {

        composable(Rutas.ONBOARDING) {
            PantallaOnboarding(
                onEmpezar = {
                    PreferenciasRepository.marcarOnboardingVisto(context)
                    // Pone EXPLORAR en el stack y abre REGISTRO encima
                    nav.navigate(Rutas.EXPLORAR) {
                        popUpTo(Rutas.ONBOARDING) { inclusive = true }
                    }
                    nav.navigate(Rutas.REGISTRO)
                },
                onSaltar = {
                    PreferenciasRepository.marcarOnboardingVisto(context)
                    nav.navigate(Rutas.EXPLORAR) {
                        popUpTo(Rutas.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Rutas.EXPLORAR) {
            val ctx = LocalContext.current
            var startupResuelto by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                if (startupResuelto) {
                    onStartupCompleto()
                    return@LaunchedEffect
                }
                val destino = StartupUseCase.resolver(
                    context = ctx,
                    empleadoTieneSession = empleadoVm.tieneSession.value,
                    duenoLocalIdFlow = duenoVm.localId,
                    duenoCargandoInicialFlow = duenoVm.cargandoInicial
                )

                when (destino) {
                    StartupDestino.PanelEmpleado -> mostrarPanelDueno = true
                    StartupDestino.PanelDueno -> mostrarPanelDueno = true
                    else -> {}
                }
                startupResuelto = true
                onStartupCompleto()
            }

            if (!startupResuelto) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@composable
            }

            PantallaHome(
                abrirEscaner = abrirEscaner,
                onEscanerConsumido = onEscanerConsumido,
                sesion = sesion,
                duenoVm = duenoVm,
                mostrarPanelDueno = mostrarPanelDueno,
                onCerrarPanelDueno = { mostrarPanelDueno = false },
                onSoyDueno = {
                    when {
                        !estaLogueado -> {
                            destinoPostLogin = DestinoPostLogin.CrearLocal
                            nav.navigate(Rutas.REGISTRO)
                        }
                        duenoLocalId.isNotBlank() -> mostrarPanelDueno = true
                        else -> nav.navigate(Rutas.ELEGIR_RUBRO)
                    }
                },
                onSoyEmpleado = {
                    when {
                        !estaLogueado -> {
                            destinoPostLogin = DestinoPostLogin.IngresarCodigo
                            nav.navigate(Rutas.LOGIN)
                        }
                        esEmpleado -> mostrarPanelDueno = true
                        else -> nav.navigate(Rutas.INGRESAR_CODIGO)
                    }
                },
                onTemaChanged = onTemaChanged,
                onIniciarSesion = { nav.navigate(Rutas.LOGIN) },
                onRegistrarse = { nav.navigate(Rutas.REGISTRO) },
                onCerrarSesionCuenta = {
                    empleadoVm.cerrarCuenta()
                    duenoVm.cerrarSesion()
                    mostrarPanelDueno = false
                    nav.navigate(Rutas.EXPLORAR) { popUpTo(0) { inclusive = true } }
                },
                onCerrarSesionEmpleado = {
                    empleadoVm.cerrarSesion()
                    duenoVm.cerrarSesion()
                    mostrarPanelDueno = false
                },
                onMiLocal = { nav.navigate(Rutas.CONFIGURAR_LOCAL) },
            )
        }

        composable(Rutas.LOGIN) {
            PantallaLogin(
                onLoginExitoso = {
                    nav.popBackStack()
                    val destino = destinoPostLogin
                    destinoPostLogin = null
                    when (destino) {
                        DestinoPostLogin.CrearLocal -> nav.navigate(Rutas.ELEGIR_RUBRO)
                        DestinoPostLogin.IngresarCodigo -> nav.navigate(Rutas.INGRESAR_CODIGO)
                        null -> {}
                    }
                },
                onIrARegistro = { nav.navigate(Rutas.REGISTRO) },
                onVolver = { nav.popBackStack() }
            )
        }

        composable(Rutas.REGISTRO) {
            PantallaRegistro(
                onRegistroExitoso = {
                    nav.popBackStack(Rutas.EXPLORAR, inclusive = false)
                    val destino = destinoPostLogin
                    destinoPostLogin = null
                    when (destino) {
                        DestinoPostLogin.CrearLocal -> nav.navigate(Rutas.ELEGIR_RUBRO)
                        DestinoPostLogin.IngresarCodigo -> nav.navigate(Rutas.INGRESAR_CODIGO)
                        null -> {}
                    }
                },
                onIrALogin = { nav.navigate(Rutas.LOGIN) },
                onVolver = { nav.popBackStack() }
            )
        }

        composable(Rutas.ELEGIR_RUBRO) {
            PantallaElegirRubro(
                onRubroElegido = { tipo ->
                    nav.navigate(Rutas.descargandoRubro(tipo))
                }
            )
        }

        composable(
            Rutas.DESCARGANDO_RUBRO,
            arguments = listOf(navArgument("tipo") { type = NavType.StringType })
        ) { back ->
            val tipo = back.arguments?.getString("tipo") ?: "Kiosco"
            PantallaDescargandoRubro(
                tipo = tipo,
                onListo = {
                    nav.navigate(Rutas.CREAR_LOCAL) {
                        popUpTo(Rutas.ELEGIR_RUBRO) { inclusive = true }
                    }
                }
            )
        }

        composable(Rutas.CREAR_LOCAL) {
            val scope = rememberCoroutineScope()
            PantallaCrearLocal(
                onLocalCreado = {
                    scope.launch {
                        // Migrar productos personales (guardados bajo UID) al nuevo local
                        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                        val localId = duenoVm.localId.value
                        if (uid != null && localId.isNotBlank()) {
                            try { com.kosking.app.datos.FiadoRepository.migrarProductosUsuario(uid, localId) }
                            catch (_: Exception) {}
                        }
                        nav.popBackStack(Rutas.EXPLORAR, inclusive = false)
                        mostrarPanelDueno = true
                    }
                },
                onVolver = { nav.popBackStack(Rutas.EXPLORAR, inclusive = false) },
                vm = duenoVm
            )
        }

        composable(Rutas.INGRESAR_CODIGO) {
            PantallaIngresarCodigo(
                onEmpleadoVerificado = {
                    nav.popBackStack(Rutas.EXPLORAR, inclusive = false)
                    mostrarPanelDueno = true
                },
                onVolver = { nav.popBackStack() },
                vm = empleadoVm
            )
        }

        composable(
            Rutas.DETALLE_MOVIMIENTO,
            arguments = listOf(navArgument("movimientoId") { type = NavType.StringType })
        ) { back ->
            val movimientoId = back.arguments?.getString("movimientoId") ?: return@composable
            val esEmpleadoVal by empleadoVm.tieneSession.collectAsState()
            PantallaDetalleMovimiento(
                movimientoId = movimientoId,
                onVolver = { nav.popBackStack() },
                vm = duenoVm,
                esEmpleado = esEmpleadoVal
            )
        }

        composable(Rutas.CONFIGURAR_LOCAL) {
            val localData by duenoVm.localData.collectAsState()
            val cargando by duenoVm.cargando.collectAsState()
            val local = localData ?: return@composable
            PantallaConfigurarLocal(
                localData = local,
                cargando = cargando,
                onGuardar = { nombre, direccion, telefono, horarios ->
                    duenoVm.actualizarLocalCompleto(nombre, direccion, telefono, horarios) {
                        nav.popBackStack()
                    }
                },
                onVolver = { nav.popBackStack() }
            )
        }

    }
}
