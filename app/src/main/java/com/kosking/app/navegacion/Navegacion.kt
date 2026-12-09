package com.kosking.app.navegacion

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.autenticacion.PantallaElegirRol
import com.kosking.app.autenticacion.PantallaLogin
import com.kosking.app.autenticacion.PantallaRegistro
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
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kosking.app.datos.PreferenciasRepository
import com.kosking.app.datos.SesionState

@Composable
fun KoskingNavHost(
    onTemaChanged: (String) -> Unit = {},
    abrirEscaner: Boolean = false,
    onEscanerConsumido: () -> Unit = {},
    onStartupCompleto: () -> Unit = {}
) {
    val nav = rememberNavController()
    val localVm: LocalViewModel = hiltViewModel()
    val clientesVm: ClientesViewModel = hiltViewModel()
    val equipoVm: EquipoViewModel = hiltViewModel()
    val movimientosVm: MovimientosViewModel = hiltViewModel()
    val productosVm: ProductosViewModel = hiltViewModel()
    val empleadoVm: EmpleadoViewModel = hiltViewModel()
    val sesionVm: SesionViewModel = viewModel(
        factory = SesionViewModel.Factory(localVm, empleadoVm)
    )
    val sesion by sesionVm.sesion.collectAsState()
    val estaLogueado = sesion.estaLogueado
    val nombreUsuario by sesionVm.nombreUsuario.collectAsState()
    val localId by localVm.localId.collectAsState()
    val nombreLocal by localVm.nombreLocal.collectAsState()

    // Propagar nombreUsuario/nombreLocal cuando estén disponibles (localId ya se propaga via LocalIdRepository)
    LaunchedEffect(localId, nombreUsuario) {
        if (localId.isNotBlank()) {
            movimientosVm.inicializar(localId, nombreUsuario)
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
        startDestination = if (onboardingVisto) Rutas.INICIO else Rutas.ONBOARDING
    ) {

        composable(Rutas.ONBOARDING) {
            PantallaOnboarding(
                onEmpezar = {
                    PreferenciasRepository.marcarOnboardingVisto(context)
                    nav.navigate(Rutas.REGISTRO) {
                        popUpTo(Rutas.ONBOARDING) { inclusive = true }
                    }
                },
                onSaltar = {
                    PreferenciasRepository.marcarOnboardingVisto(context)
                    nav.navigate(Rutas.INICIO) {
                        popUpTo(Rutas.ONBOARDING) { inclusive = true }
                    }
                },
                onYaTengoCuenta = {
                    PreferenciasRepository.marcarOnboardingVisto(context)
                    nav.navigate(Rutas.LOGIN) {
                        popUpTo(Rutas.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Rutas.INICIO) {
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

            when (sesion) {
                is SesionState.Cargando -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
                is SesionState.SinCuenta -> PantallaBienvenida(
                    onRegistrarse = { nav.navigate(Rutas.REGISTRO) },
                    onIniciarSesion = { nav.navigate(Rutas.LOGIN) }
                )
                is SesionState.SinRol -> PantallaElegirRol(
                    nombre = nombreUsuario,
                    onSoyDueno = { nav.navigate(Rutas.CREAR_LOCAL) },
                    onSoyEmpleado = { nav.navigate(Rutas.INGRESAR_CODIGO) }
                )
                else -> PantallaHome(
                    abrirEscaner = abrirEscaner,
                    onEscanerConsumido = onEscanerConsumido,
                    sesion = sesion,
                    localVm = localVm,
                    clientesVm = clientesVm,
                    equipoVm = equipoVm,
                    movimientosVm = movimientosVm,
                    productosVm = productosVm,
                    onTemaChanged = onTemaChanged,
                    onCerrarSesionCuenta = {
                        empleadoVm.cerrarCuenta()
                        localVm.cerrarSesion()
                        nav.navigate(Rutas.INICIO) { popUpTo(0) { inclusive = true } }
                    },
                    onCerrarSesionEmpleado = {
                        empleadoVm.cerrarSesion()
                        localVm.cerrarSesion()
                    },
                    onMiLocal = { nav.navigate(Rutas.CONFIGURAR_LOCAL) },
                )
            }
        }

        composable(Rutas.LOGIN) {
            PantallaLogin(
                onLoginExitoso = { nav.popBackStack() },
                onIrARegistro = { nav.navigate(Rutas.REGISTRO) },
                onVolver = { nav.popBackStack() }
            )
        }

        composable(Rutas.REGISTRO) {
            PantallaRegistro(
                onRegistroExitoso = { nav.popBackStack(Rutas.INICIO, inclusive = false) },
                onIrALogin = {
                    nav.navigate(Rutas.LOGIN) {
                        popUpTo(Rutas.REGISTRO) { inclusive = true }
                    }
                },
                onVolver = { nav.popBackStack() }
            )
        }

        composable(Rutas.CREAR_LOCAL) {
            PantallaCrearLocal(
                onLocalCreado = { nav.popBackStack(Rutas.INICIO, inclusive = false) },
                onVolver = { nav.popBackStack(Rutas.INICIO, inclusive = false) },
                vm = localVm
            )
        }

        composable(Rutas.INGRESAR_CODIGO) {
            PantallaIngresarCodigo(
                onEmpleadoVerificado = {
                    nav.popBackStack(Rutas.INICIO, inclusive = false)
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
                onGuardar = { nombre, direccion, telefono ->
                    localVm.actualizarLocalCompleto(nombre, direccion, telefono) {
                        nav.popBackStack()
                    }
                },
                onVolver = { nav.popBackStack() }
            )
        }

    }
}

@Composable
private fun PantallaBienvenida(
    onRegistrarse: () -> Unit,
    onIniciarSesion: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("🏪", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(16.dp))
        Text(
            "Kosking",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Manejá los fiaditos de tu local de forma simple.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onRegistrarse,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
        ) {
            Text("Crear cuenta", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onIniciarSesion,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
        ) {
            Text("Ya tengo cuenta — Iniciar sesión", style = MaterialTheme.typography.titleSmall)
        }
    }
}
