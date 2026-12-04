package com.kosking.app.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kosking.app.datos.SesionState
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.EquipoViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.feature.kiosco.NavDueno
import com.kosking.app.feature.kiosco.PantallaHistorialVentas
import com.kosking.app.feature.kiosco.PantallaAgregarCliente
import com.kosking.app.feature.kiosco.detalle.PantallaDetalleCliente
import com.kosking.app.feature.kiosco.detalle.PantallaDetalleMovimiento
import com.kosking.app.feature.kiosco.tabs.TabClientes
import com.kosking.app.feature.kiosco.tabs.TabEquipo
import com.kosking.app.feature.kiosco.tabs.TabProductos
import com.kosking.app.scanner.PantallaEscaner
import com.kosking.app.scanner.ModoEscaner
import com.kosking.app.perfil.PantallaPerfil
import com.kosking.app.perfil.PantallaPrivacidad
import com.kosking.app.perfil.PantallaPoliticaPrivacidad
import com.kosking.app.perfil.PantallaConfigurarPerfil
import com.kosking.app.ajustes.PantallaSeguridad
import com.kosking.app.ajustes.PantallaConfiguracion
import com.kosking.app.ajustes.PantallaAcercaDe
import com.kosking.app.ajustes.PantallaNotificaciones
import com.kosking.app.ajustes.PantallaActivarPlan
import com.kosking.app.ajustes.PantallaApariencia
import com.kosking.app.ajustes.PantallaExportar
import com.kosking.app.ajustes.PantallaSoporte
import com.kosking.app.modelo.tienePlan
import kotlinx.coroutines.launch

private val VistaExtraSaver = Saver<VistaExtra, Int>(
    save = { v ->
        when (v) {
            is VistaExtra.Ninguna          -> 0
            is VistaExtra.Perfil           -> 1
            is VistaExtra.Seguridad        -> 2
            is VistaExtra.Privacidad       -> 3
            is VistaExtra.PoliticaPrivacidad -> 4
            is VistaExtra.ConfigurarPerfil -> 5
            is VistaExtra.Configuracion    -> 6
            is VistaExtra.Notificaciones   -> 7
            is VistaExtra.Apariencia       -> 8
            is VistaExtra.Exportar         -> 9
            is VistaExtra.MiEquipo         -> 10
            is VistaExtra.Soporte          -> 11
            is VistaExtra.AcercaDe         -> 12
            is VistaExtra.Alertas          -> 13
            is VistaExtra.ActivarPlan      -> 14
        }
    },
    restore = { n ->
        when (n) {
            1  -> VistaExtra.Perfil
            2  -> VistaExtra.Seguridad
            3  -> VistaExtra.Privacidad
            4  -> VistaExtra.PoliticaPrivacidad
            5  -> VistaExtra.ConfigurarPerfil
            6  -> VistaExtra.Configuracion
            7  -> VistaExtra.Notificaciones
            8  -> VistaExtra.Apariencia
            9  -> VistaExtra.Exportar
            10 -> VistaExtra.MiEquipo
            11 -> VistaExtra.Soporte
            12 -> VistaExtra.AcercaDe
            13 -> VistaExtra.Alertas
            14 -> VistaExtra.ActivarPlan
            else -> VistaExtra.Ninguna
        }
    }
)

internal sealed class VistaExtra {
    object Ninguna : VistaExtra()
    object Perfil : VistaExtra()
    object Seguridad : VistaExtra()
    object Privacidad : VistaExtra()
    object PoliticaPrivacidad : VistaExtra()
    object ConfigurarPerfil : VistaExtra()
    object Configuracion : VistaExtra()
    object Notificaciones : VistaExtra()
    object Apariencia : VistaExtra()
    object Exportar : VistaExtra()
    object MiEquipo : VistaExtra()
    object Soporte : VistaExtra()
    object AcercaDe : VistaExtra()
    object Alertas : VistaExtra()
    object ActivarPlan : VistaExtra()
}

internal enum class TabNav(val titulo: String) {
    MI_LOCAL("Local"),
    CLIENTES("Clientes"),
    ESCANER(""),
    HISTORIAL("Cuaderno"),
    MAS("Más")
}

@Composable
fun PantallaHome(
    abrirEscaner: Boolean = false,
    onEscanerConsumido: () -> Unit = {},
    sesion: SesionState,
    localVm: LocalViewModel,
    clientesVm: ClientesViewModel,
    equipoVm: EquipoViewModel,
    movimientosVm: MovimientosViewModel,
    productosVm: ProductosViewModel,
    onSoyDueno: () -> Unit,
    onSoyEmpleado: () -> Unit,
    onIniciarSesion: () -> Unit,
    onRegistrarse: () -> Unit = {},
    onCerrarSesionCuenta: () -> Unit,
    onCerrarSesionEmpleado: () -> Unit = {},
    onMiLocal: () -> Unit = {},
    onTemaChanged: (String) -> Unit = {},
) {
    val esDueno = sesion is SesionState.Dueno
    val esEmpleado = sesion is SesionState.Empleado
    val estaLogueado = sesion.estaLogueado
    val nombreUsuario = sesion.nombre

    var vistaDueno by remember { mutableStateOf<NavDueno>(NavDueno.Panel) }
    var tabNav by rememberSaveable { mutableStateOf(TabNav.MI_LOCAL) }
    var vistaExtra by rememberSaveable(stateSaver = VistaExtraSaver) { mutableStateOf<VistaExtra>(VistaExtra.Ninguna) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var escanerModoInicial by remember { mutableStateOf(ModoEscaner.VENTA) }
    var escanerDesdeWidget by remember { mutableStateOf(false) }

    LaunchedEffect(abrirEscaner) {
        if (abrirEscaner) {
            if (localData.tienePlan) {
                tabNav = TabNav.ESCANER
                escanerDesdeWidget = true
            } else {
                vistaExtra = VistaExtra.ActivarPlan
            }
            onEscanerConsumido()
        }
    }
    LaunchedEffect(sesion.tienePanel) {
        if (sesion.tienePanel) vistaDueno = NavDueno.Panel
    }

    BackHandler(enabled = vistaDueno !is NavDueno.Panel) {
        vistaDueno = NavDueno.Panel
    }
    BackHandler(enabled = vistaExtra !is VistaExtra.Ninguna) {
        vistaExtra = when (vistaExtra) {
            is VistaExtra.Seguridad, is VistaExtra.Privacidad, is VistaExtra.ConfigurarPerfil -> VistaExtra.Perfil
            is VistaExtra.PoliticaPrivacidad -> VistaExtra.Privacidad
            else -> VistaExtra.Ninguna
        }
    }
    BackHandler(enabled = tabNav == TabNav.ESCANER && !escanerDesdeWidget) {
        tabNav = TabNav.MI_LOCAL
        escanerModoInicial = ModoEscaner.VENTA
    }

    // State needed for NavDueno sub-screens and VistaExtra overlays
    val localData by localVm.localData.collectAsState()
    val clientes by clientesVm.clientes.collectAsState()
    val movimientos by movimientosVm.movimientosLocal.collectAsState()
    val cargandoInicial by localVm.cargandoInicial.collectAsState()
    val empleados by equipoVm.empleados.collectAsState()

    val enSubPantalla = vistaDueno !is NavDueno.Panel || vistaExtra !is VistaExtra.Ninguna

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            val sinRol = estaLogueado && !esDueno && !esEmpleado
            if (!enSubPantalla && (esDueno || sinRol || esEmpleado) && tabNav != TabNav.ESCANER) {
                NavigationBar {
                    TabNav.entries.forEach { tab ->
                        val deshabilitada = sinRol && (tab == TabNav.CLIENTES || tab == TabNav.HISTORIAL)
                        if (tab == TabNav.ESCANER) {
                            NavigationBarItem(
                                selected = false,
                                onClick = {
                                    if (localData.tienePlan) {
                                        tabNav = TabNav.ESCANER
                                        escanerDesdeWidget = false
                                    } else {
                                        vistaExtra = VistaExtra.ActivarPlan
                                    }
                                },
                                icon = {
                                    Surface(
                                        shape = androidx.compose.foundation.shape.CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Icon(Icons.Default.QrCodeScanner, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(26.dp))
                                        }
                                    }
                                },
                                label = { Text("") }
                            )
                        } else {
                            NavigationBarItem(
                                selected = tabNav == tab,
                                onClick = {
                                    if (deshabilitada) scope.launch { snackbarHostState.showSnackbar("Primero creá tu local para acceder a esta sección") }
                                    else tabNav = tab
                                },
                                enabled = !deshabilitada,
                                icon = {
                                    Icon(
                                        when (tab) {
                                            TabNav.MI_LOCAL  -> Icons.Default.Store
                                            TabNav.CLIENTES  -> Icons.Default.People
                                            TabNav.HISTORIAL -> Icons.Default.Receipt
                                            TabNav.MAS       -> Icons.Default.Menu
                                            TabNav.ESCANER   -> Icons.Default.QrCodeScanner
                                        },
                                        null
                                    )
                                },
                                label = { Text(tab.titulo) }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            // NavDueno sub-screens — render over any tab when active
            if (vistaDueno !is NavDueno.Panel) {
                when (val vista = vistaDueno) {
                    is NavDueno.AgregarCliente -> PantallaAgregarCliente(
                        onVolver = { vistaDueno = NavDueno.Panel },
                        onActivarPlan = { vistaDueno = NavDueno.Panel; vistaExtra = VistaExtra.ActivarPlan },
                        vm = clientesVm
                    )
                    is NavDueno.DetalleCliente -> PantallaDetalleCliente(
                        clienteId = vista.id,
                        onVolver = { vistaDueno = NavDueno.Panel },
                        onVerMovimiento = { movId -> vistaDueno = NavDueno.DetalleMovimiento(movId, clienteId = vista.id) },
                        vm = clientesVm,
                        movimientosVm = movimientosVm,
                        productosVm = productosVm,
                        esEmpleado = esEmpleado,
                        puedeVerDeuda = if (sesion is SesionState.Empleado) sesion.puedeVerDeuda else true,
                        nombreLocal = localData?.nombre ?: "",
                        tienePlan = localData.tienePlan
                    )
                    is NavDueno.DetalleMovimiento -> PantallaDetalleMovimiento(
                        movimientoId = vista.id,
                        onVolver = { vistaDueno = vista.clienteId?.let { NavDueno.DetalleCliente(it) } ?: NavDueno.Panel },
                        clientesVm = clientesVm,
                        movimientosVm = movimientosVm,
                        esEmpleado = esEmpleado
                    )
                    is NavDueno.Clientes -> TabClientes(
                        clientes = clientes,
                        movimientos = movimientos,
                        cargandoInicial = cargandoInicial,
                        onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                        onAgregarCliente = if (esEmpleado) { {} } else { { vistaDueno = NavDueno.AgregarCliente } },
                        nombreLocal = localData?.nombre ?: "",
                        onVolver = { vistaDueno = NavDueno.Panel },
                        onEliminarCliente = { c -> clientesVm.eliminarCliente(c) },
                        esEmpleado = esEmpleado
                    )
                    is NavDueno.HistorialVentas -> {
                        val ventasLocal by movimientosVm.ventasLocal.collectAsState()
                        val clienteMap = remember(clientes) { clientes.associateBy { it.id } }
                        PantallaHistorialVentas(
                            ventas = ventasLocal,
                            movimientos = movimientos,
                            clienteMap = clienteMap,
                            onVolver = { vistaDueno = NavDueno.Panel }
                        )
                    }
                    is NavDueno.Productos -> {
                        val productos by productosVm.productos.collectAsState()
                        val cargandoProd by productosVm.cargando.collectAsState()
                        val productosListos by productosVm.productosListos.collectAsState()
                        TabProductos(
                            productos = productos,
                            cargando = cargandoProd,
                            productosListos = productosListos,
                            tieneLocal = esDueno || esEmpleado,
                            esEmpleado = esEmpleado,
                            vm = productosVm,
                            onBuscarGlobal = { query -> productosVm.buscarProductosGlobales(query) },
                            onGuardar = { nombre, precio, _, productoId, uri, codigoBarras, detalle, unidadVenta, onExito ->
                                productosVm.guardarProducto(nombre, precio, productoId, "", uri, codigoBarras = codigoBarras, detalle = detalle, unidadVenta = unidadVenta, onExito = onExito)
                            },
                            onEliminar = { productosVm.eliminarProducto(it) },
                            onVolver = { vistaDueno = NavDueno.Panel }
                        )
                    }
                    is NavDueno.Panel -> {} // never reached here
                }
            } else {
                // Tab content
                when (tabNav) {
                    TabNav.MI_LOCAL -> TabLocalScreen(
                        sesion = sesion,
                        localVm = localVm,
                        clientesVm = clientesVm,
                        equipoVm = equipoVm,
                        movimientosVm = movimientosVm,
                        productosVm = productosVm,
                        snackbarHostState = snackbarHostState,
                        scope = scope,
                        onVerClientes = { vistaDueno = NavDueno.Clientes },
                        onAbrirAgregarCliente = { vistaDueno = NavDueno.AgregarCliente },
                        onAbrirDetalleCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                        onAbrirDetalleMovimiento = { vistaDueno = NavDueno.DetalleMovimiento(it) },
                        onAbrirProductos = { vistaDueno = NavDueno.Productos },
                        onAbrirNotificaciones = { vistaExtra = VistaExtra.Alertas },
                        onVerCuaderno = { tabNav = TabNav.HISTORIAL },
                        onVerTodasVentas = { vistaDueno = NavDueno.HistorialVentas },
                        onCerrarSesionEmpleado = onCerrarSesionEmpleado,
                        onRegistrarse = onRegistrarse,
                        onIniciarSesion = onIniciarSesion,
                        onAbrirPerfil = { vistaExtra = VistaExtra.Perfil },
                        onActivarPlan = { vistaExtra = VistaExtra.ActivarPlan }
                    )
                    TabNav.CLIENTES -> TabClientesScreen(
                        clientesVm = clientesVm,
                        movimientosVm = movimientosVm,
                        localVm = localVm,
                        esEmpleado = esEmpleado,
                        onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                        onAgregarCliente = { vistaDueno = NavDueno.AgregarCliente }
                    )
                    TabNav.ESCANER -> PantallaEscaner(
                        localVm = localVm,
                        clientesVm = clientesVm,
                        movimientosVm = movimientosVm,
                        productosVm = productosVm,
                        onCerrar = { tabNav = TabNav.MI_LOCAL; escanerModoInicial = ModoEscaner.VENTA },
                        modoInicial = escanerModoInicial,
                        tieneLocal = esDueno || esEmpleado
                    )
                    TabNav.HISTORIAL -> TabHistorialScreen(
                        movimientosVm = movimientosVm,
                        clientesVm = clientesVm,
                        localVm = localVm,
                        onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) }
                    )
                    TabNav.MAS -> TabMasScreen(
                        sesion = sesion,
                        onSoyDueno = { onSoyDueno(); tabNav = TabNav.MI_LOCAL },
                        onSoyEmpleado = onSoyEmpleado,
                        onIniciarSesion = onIniciarSesion,
                        onRegistrarse = onRegistrarse,
                        onCerrarSesion = onCerrarSesionCuenta,
                        onConfigurarPerfil = { vistaExtra = VistaExtra.ConfigurarPerfil },
                        onAbrirPerfil = { vistaExtra = VistaExtra.Perfil },
                        onConfiguracion = { if (esDueno) onMiLocal() else vistaExtra = VistaExtra.Configuracion },
                        onNotificaciones = { vistaExtra = VistaExtra.Notificaciones },
                        onApariencia = { vistaExtra = VistaExtra.Apariencia },
                        onExportar = { vistaExtra = VistaExtra.Exportar },
                        onMiEquipo = { vistaExtra = VistaExtra.MiEquipo },
                        onSoporte = { vistaExtra = VistaExtra.Soporte },
                        onAcercaDe = { vistaExtra = VistaExtra.AcercaDe }
                    )
                }
            }

            // VistaExtra overlays — render on top of everything
            when (vistaExtra) {
                is VistaExtra.Perfil -> PantallaPerfil(
                    nombreUsuario = nombreUsuario,
                    rol = when {
                        esDueno -> "Dueño de local"
                        esEmpleado -> "Empleado"
                        else -> "Cuenta personal"
                    },
                    onVolver = { vistaExtra = VistaExtra.Ninguna },
                    onInformacionPersonal = { vistaExtra = VistaExtra.ConfigurarPerfil },
                    onSeguridad = { vistaExtra = VistaExtra.Seguridad },
                    onPrivacidad = { vistaExtra = VistaExtra.Privacidad },
                )
                is VistaExtra.ConfigurarPerfil -> PantallaConfigurarPerfil(
                    nombreActual = nombreUsuario,
                    emailActual = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email ?: "",
                    onVolver = { vistaExtra = VistaExtra.Perfil }
                )
                is VistaExtra.Seguridad -> PantallaSeguridad(
                    onVolver = { vistaExtra = VistaExtra.Perfil }
                )
                is VistaExtra.Privacidad -> PantallaPrivacidad(
                    onVolver = { vistaExtra = VistaExtra.Perfil },
                    onPoliticaPrivacidad = { vistaExtra = VistaExtra.PoliticaPrivacidad },
                    onCuentaEliminada = onCerrarSesionCuenta
                )
                is VistaExtra.PoliticaPrivacidad -> PantallaPoliticaPrivacidad(
                    onVolver = { vistaExtra = VistaExtra.Privacidad }
                )
                is VistaExtra.Configuracion -> PantallaConfiguracion(
                    esDueno = esDueno,
                    esEmpleado = esEmpleado,
                    onVolver = { vistaExtra = VistaExtra.Ninguna },
                    onMiLocal = onMiLocal,
                    onApariencia = { vistaExtra = VistaExtra.Apariencia },
                    onSoporte = { vistaExtra = VistaExtra.Soporte },
                    onCerrarSesion = onCerrarSesionCuenta
                )
                is VistaExtra.Notificaciones -> PantallaNotificaciones(
                    esDueno = esDueno,
                    onVolver = { vistaExtra = VistaExtra.Ninguna }
                )
                is VistaExtra.Alertas -> PantallaAlertas(
                    clientes = clientes,
                    onVolver = { vistaExtra = VistaExtra.Ninguna }
                )
                is VistaExtra.Apariencia -> PantallaApariencia(
                    onVolver = { vistaExtra = VistaExtra.Ninguna },
                    onTemaChanged = onTemaChanged
                )
                is VistaExtra.Exportar -> PantallaExportar(
                    clientesVm = clientesVm,
                    localVm = localVm,
                    movimientosVm = movimientosVm,
                    onVolver = { vistaExtra = VistaExtra.Ninguna },
                    onActivarPlan = { vistaExtra = VistaExtra.ActivarPlan }
                )
                is VistaExtra.MiEquipo -> Scaffold(
                    topBar = {
                        @OptIn(ExperimentalMaterial3Api::class)
                        TopAppBar(
                            title = { Text("Mi Equipo", fontWeight = FontWeight.SemiBold) },
                            navigationIcon = {
                                IconButton(onClick = { vistaExtra = VistaExtra.Ninguna }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        TabEquipo(
                            empleados = empleados,
                            movimientos = movimientos,
                            onEliminarEmpleado = { equipoVm.eliminarEmpleado(it) },
                            vm = equipoVm,
                            tienePlan = localData.tienePlan,
                            onActivarPlan = { vistaExtra = VistaExtra.ActivarPlan }
                        )
                    }
                }
                is VistaExtra.Soporte -> PantallaSoporte(
                    onVolver = { vistaExtra = VistaExtra.Ninguna }
                )
                is VistaExtra.AcercaDe -> PantallaAcercaDe(
                    onVolver = { vistaExtra = VistaExtra.Ninguna },
                    onPrivacidad = { vistaExtra = VistaExtra.PoliticaPrivacidad }
                )
                is VistaExtra.ActivarPlan -> PantallaActivarPlan(
                    localId = localData?.id ?: "",
                    localNombre = localData?.nombre ?: "",
                    onVolver = { vistaExtra = VistaExtra.Ninguna }
                )
                else -> {}
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PerfilSheet(
    sesion: SesionState,
    onDismiss: () -> Unit,
    onConfigurarPerfil: () -> Unit
) {
    val estaLogueado = sesion.estaLogueado
    val nombreUsuario = sesion.nombre
    val esDueno = sesion is SesionState.Dueno
    val esEmpleado = sesion is SesionState.Empleado
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (estaLogueado && nombreUsuario.isNotBlank()) {
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            nombreUsuario.first().uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(nombreUsuario, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        esDueno -> "Dueño de local"
                        esEmpleado -> "Empleado"
                        else -> "Sin local asignado"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Icon(Icons.Default.Person, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("No iniciaste sesión", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            Button(onClick = onConfigurarPerfil, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Settings, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Configurar perfil")
            }
        }
    }
}
