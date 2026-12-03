package com.kosking.app.navegacion

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.autenticacion.PantallaLogin
import com.kosking.app.autenticacion.PantallaRegistro
import com.kosking.app.autenticacion.AuthViewModel
import com.kosking.app.dueno.local.PantallaCrearLocal
import com.kosking.app.dueno.local.PantallaConfigurarLocal
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.EquipoViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.feature.kiosco.detalle.PantallaDetalleMovimiento
import com.kosking.app.empleado.EmpleadoViewModel
import com.kosking.app.empleado.PantallaIngresarCodigo
import com.kosking.app.home.PantallaHome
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
    val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
    val localVm: LocalViewModel = viewModel(factory = LocalViewModel.Factory)
    val clientesVm: ClientesViewModel = viewModel(factory = ClientesViewModel.Factory)
    val equipoVm: EquipoViewModel = viewModel(factory = EquipoViewModel.Factory)
    val movimientosVm: MovimientosViewModel = viewModel(factory = MovimientosViewModel.Factory)
    val productosVm: ProductosViewModel = viewModel(factory = ProductosViewModel.Factory)
    val empleadoVm: EmpleadoViewModel = viewModel(factory = EmpleadoViewModel.Factory)
    val sesionVm: SesionViewModel = viewModel(
        factory = SesionViewModel.Factory(localVm, empleadoVm)
    )
    var destinoPostLogin by remember { mutableStateOf<DestinoPostLogin?>(null) }
    var tipoRubroElegido by remember { mutableStateOf("Kiosco") }

    val sesion by sesionVm.sesion.collectAsState()
    val estaLogueado = sesion.estaLogueado
    val nombreUsuario by sesionVm.nombreUsuario.collectAsState()
    val localId by localVm.localId.collectAsState()
    val nombreLocal by localVm.nombreLocal.collectAsState()

    // Inicializar ViewModels dependientes cuando el localId esté disponible
    LaunchedEffect(localId, nombreUsuario) {
        if (localId.isNotBlank()) {
            movimientosVm.inicializar(localId, nombreUsuario)
            productosVm.setLocalId(localId)
            clientesVm.inicializar(localId, nombreUsuario)
            equipoVm.inicializar(localId, nombreLocal)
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
            val pendingMigracion by empleadoVm.pendingMigracion.collectAsState()

            // Cerrar el splash de inmediato — Firebase Auth persiste localmente (síncrono).
            LaunchedEffect(Unit) {
                onStartupCompleto()
            }

            pendingMigracion?.let { pending ->
                AlertDialog(
                    onDismissRequest = { empleadoVm.descartarProductosPersonales() },
                    title = { Text("Importar productos") },
                    text = {
                        Text(
                            "Tenés ${pending.cantidadProductos} producto${if (pending.cantidadProductos == 1) "" else "s"} guardado${if (pending.cantidadProductos == 1) "" else "s"}. ¿Los importás al local? Los que ya existan no se duplican."
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { empleadoVm.confirmarMigracion() }) {
                            Text("Importar")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { empleadoVm.descartarProductosPersonales() }) {
                            Text("No, descartar")
                        }
                    }
                )
            }

            PantallaHome(
                abrirEscaner = abrirEscaner,
                onEscanerConsumido = onEscanerConsumido,
                sesion = sesion,
                localVm = localVm,
                clientesVm = clientesVm,
                equipoVm = equipoVm,
                movimientosVm = movimientosVm,
                productosVm = productosVm,
                onSoyDueno = {
                    when {
                        !estaLogueado -> {
                            destinoPostLogin = DestinoPostLogin.CrearLocal
                            nav.navigate(Rutas.REGISTRO)
                        }
                        else -> nav.navigate(Rutas.ELEGIR_RUBRO)
                    }
                },
                onSoyEmpleado = {
                    when {
                        !estaLogueado -> {
                            destinoPostLogin = DestinoPostLogin.IngresarCodigo
                            nav.navigate(Rutas.LOGIN)
                        }
                        else -> nav.navigate(Rutas.INGRESAR_CODIGO)
                    }
                },
                onTemaChanged = onTemaChanged,
                onIniciarSesion = { nav.navigate(Rutas.LOGIN) },
                onRegistrarse = { nav.navigate(Rutas.REGISTRO) },
                onCerrarSesionCuenta = {
                    empleadoVm.cerrarCuenta()
                    localVm.cerrarSesion()
                    nav.navigate(Rutas.EXPLORAR) { popUpTo(0) { inclusive = true } }
                },
                onCerrarSesionEmpleado = {
                    empleadoVm.cerrarSesion()
                    localVm.cerrarSesion()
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
                    tipoRubroElegido = tipo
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
            PantallaCrearLocal(
                onLocalCreado = { nav.popBackStack(Rutas.EXPLORAR, inclusive = false) },
                onVolver = { nav.popBackStack(Rutas.EXPLORAR, inclusive = false) },
                tipoInicial = tipoRubroElegido,
                vm = localVm
            )
        }

        composable(Rutas.INGRESAR_CODIGO) {
            PantallaIngresarCodigo(
                onEmpleadoVerificado = {
                    nav.popBackStack(Rutas.EXPLORAR, inclusive = false)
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
                clientesVm = clientesVm,
                movimientosVm = movimientosVm,
                esEmpleado = esEmpleadoVal
            )
        }

        composable(Rutas.CONFIGURAR_LOCAL) {
            val localData by localVm.localData.collectAsState()
            val cargando by localVm.cargando.collectAsState()
            val local = localData ?: run {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@composable
            }
            PantallaConfigurarLocal(
                localData = local,
                cargando = cargando,
                onGuardar = { nombre, direccion, telefono, horarios ->
                    localVm.actualizarLocalCompleto(nombre, direccion, telefono, horarios) {
                        nav.popBackStack()
                    }
                },
                onVolver = { nav.popBackStack() }
            )
        }

    }
}
