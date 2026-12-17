package com.kosking.app.navegacion

import androidx.compose.runtime.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kosking.app.autenticacion.PantallaElegirRol
import com.kosking.app.autenticacion.PantallaLogin
import com.kosking.app.dueno.local.PantallaCrearLocal
import com.kosking.app.dueno.local.PantallaConfigurarLocal
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.EquipoViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.empleado.EmpleadoViewModel
import com.kosking.app.empleado.PantallaIngresarCodigo
import com.kosking.app.home.PantallaHome
import com.kosking.app.autenticacion.PantallaOnboarding
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    var abrirAgregarClienteEnHome by remember { mutableStateOf(false) }

    val sesion by sesionVm.sesion.collectAsState()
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

    val onboardingVisto = remember {
        PreferenciasRepository.isOnboardingVisto(context)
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
                onLoginExitoso = {
                    PreferenciasRepository.marcarOnboardingVisto(context)
                    nav.navigate(Rutas.INICIO) {
                        popUpTo(Rutas.ONBOARDING) { inclusive = true }
                    }
                },
                onSaltar = {
                    PreferenciasRepository.marcarOnboardingVisto(context)
                    nav.navigate(Rutas.LOGIN) {
                        popUpTo(Rutas.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Rutas.INICIO) {
            // Cerrar el splash de inmediato — Firebase Auth persiste localmente (síncrono).
            LaunchedEffect(Unit) {
                onStartupCompleto()
            }

            when (sesion) {
                is SesionState.Cargando -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
                is SesionState.SinCuenta -> PantallaLogin(
                    onLoginExitoso = {
                        nav.navigate(Rutas.INICIO) { popUpTo(0) { inclusive = true } }
                    }
                )
                is SesionState.SinRol -> PantallaElegirRol(
                    nombre = nombreUsuario,
                    onSoyDueno = { nav.navigate(Rutas.CREAR_LOCAL) },
                    onSoyEmpleado = { nav.navigate(Rutas.INGRESAR_CODIGO) }
                )
                else -> PantallaHome(
                    abrirEscaner = abrirEscaner,
                    onEscanerConsumido = onEscanerConsumido,
                    abrirAgregarCliente = abrirAgregarClienteEnHome,
                    onAgregarClienteConsumido = { abrirAgregarClienteEnHome = false },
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
                onVolver = { nav.popBackStack() }
            )
        }


        composable(Rutas.CREAR_LOCAL) {
            PantallaCrearLocal(
                onLocalCreado = { nav.popBackStack(Rutas.INICIO, inclusive = false) },
                onAgregarPrimerCliente = {
                    abrirAgregarClienteEnHome = true
                    nav.popBackStack(Rutas.INICIO, inclusive = false)
                },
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

