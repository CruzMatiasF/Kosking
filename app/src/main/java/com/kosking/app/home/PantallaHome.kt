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
import com.kosking.app.ajustes.PantallaMiPlan
import com.kosking.app.ajustes.PantallaApariencia
import com.kosking.app.ajustes.PantallaExportar
import com.kosking.app.ajustes.PantallaSoporte
import com.kosking.app.datos.PreferenciasRepository
import com.kosking.app.modelo.puedeUsarFeaturesPremium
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
            is VistaExtra.Apariencia       -> 8
            is VistaExtra.Exportar         -> 9
            is VistaExtra.MiEquipo         -> 10
            is VistaExtra.Soporte          -> 11
            is VistaExtra.AcercaDe         -> 12
            is VistaExtra.Alertas          -> 13
            is VistaExtra.MiPlan           -> 14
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
            8  -> VistaExtra.Apariencia
            9  -> VistaExtra.Exportar
            10 -> VistaExtra.MiEquipo
            11 -> VistaExtra.Soporte
            12 -> VistaExtra.AcercaDe
            13 -> VistaExtra.Alertas
            14 -> VistaExtra.MiPlan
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
    object Apariencia : VistaExtra()
    object Exportar : VistaExtra()
    object MiEquipo : VistaExtra()
    object Soporte : VistaExtra()
    object AcercaDe : VistaExtra()
    object Alertas : VistaExtra()
    object MiPlan : VistaExtra()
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

    // State needed for NavDueno sub-screens and VistaExtra overlays
    val localData by localVm.localData.collectAsState()
    val clientes by clientesVm.clientes.collectAsState()
    val movimientos by movimientosVm.movimientosLocal.collectAsState()
    val cargandoInicial by localVm.cargandoInicial.collectAsState()
    val empleados by equipoVm.empleados.collectAsState()

    LaunchedEffect(abrirEscaner) {
        if (abrirEscaner) {
            if (esDueno || esEmpleado) {
                tabNav = TabNav.ESCANER
                escanerDesdeWidget = true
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
    BackHandler(
        enabled = vistaExtra is VistaExtra.Ninguna &&
                  vistaDueno is NavDueno.Panel &&
                  tabNav != TabNav.MI_LOCAL &&
                  tabNav != TabNav.ESCANER
    ) {
        tabNav = TabNav.MI_LOCAL
    }

    val enSubPantalla = vistaDueno !is NavDueno.Panel || vistaExtra !is VistaExtra.Ninguna

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!enSubPantalla && (esDueno || esEmpleado) && tabNav != TabNav.ESCANER) {
                NavigationBar {
                    TabNav.entries.forEach { tab ->
                        if (tab == TabNav.ESCANER) {
                            NavigationBarItem(
                                selected = false,
                                onClick = {
                                    tabNav = TabNav.ESCANER
                                    escanerDesdeWidget = false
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
                                onClick = { tabNav = tab },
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
        val context = androidx.compose.ui.platform.LocalContext.current
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
            // NavDueno sub-screens — render over any tab when active
            if (vistaDueno !is NavDueno.Panel) {
                when (val vista = vistaDueno) {
                    is NavDueno.AgregarCliente -> PantallaAgregarCliente(
                        onVolver = { vistaDueno = NavDueno.Panel },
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
                        puedeUsarFeaturesPremium = localData.puedeUsarFeaturesPremium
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
                        esEmpleado = esEmpleado,
                    )
                    is NavDueno.HistorialVentas -> {
                        val ventasLocal by movimientosVm.ventasLocal.collectAsState()
                        PantallaHistorialVentas(
                            ventas = ventasLocal,
                            nombreLocal = localData?.nombre ?: "",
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
                    TabNav.MI_LOCAL -> TabInicioScreen(
                        sesion = sesion,
                        localVm = localVm,
                        clientesVm = clientesVm,
                        equipoVm = equipoVm,
                        movimientosVm = movimientosVm,
                        productosVm = productosVm,
                        onVerClientes = { vistaDueno = NavDueno.Clientes },
                        onAbrirAgregarCliente = { vistaDueno = NavDueno.AgregarCliente },
                        onAbrirDetalleCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                        onAbrirDetalleMovimiento = { vistaDueno = NavDueno.DetalleMovimiento(it) },
                        onAbrirProductos = { vistaDueno = NavDueno.Productos },
                        onAbrirNotificaciones = { vistaExtra = VistaExtra.Alertas },
                        onVerCuaderno = { tabNav = TabNav.HISTORIAL },
                        onVerTodasVentas = { vistaDueno = NavDueno.HistorialVentas },
                        onCerrarSesionEmpleado = onCerrarSesionEmpleado,
                        onAbrirPerfil = { vistaExtra = VistaExtra.Perfil },
                        onActivarPlan = { vistaExtra = VistaExtra.MiPlan },
                    )
                    TabNav.CLIENTES -> TabClientesScreen(
                        clientesVm = clientesVm,
                        movimientosVm = movimientosVm,
                        localVm = localVm,
                        esEmpleado = esEmpleado,
                        onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                        onAgregarCliente = { vistaDueno = NavDueno.AgregarCliente }
                    )
                    TabNav.ESCANER -> if (!esDueno && !esEmpleado) {
                        EscanerSinLocal(
                            onCrearLocal = { tabNav = TabNav.MAS },
                            onCerrar = { tabNav = TabNav.MI_LOCAL }
                        )
                    } else {
                        PantallaEscaner(
                            localVm = localVm,
                            clientesVm = clientesVm,
                            movimientosVm = movimientosVm,
                            productosVm = productosVm,
                            onCerrar = { tabNav = TabNav.MI_LOCAL; escanerModoInicial = ModoEscaner.VENTA },
                            onVerPlanes = { vistaExtra = VistaExtra.MiPlan },
                            modoInicial = escanerModoInicial,
                            tieneLocal = esDueno || esEmpleado,
                            esEmpleado = esEmpleado
                        )
                    }
                    TabNav.HISTORIAL -> TabCuadernoScreen(
                        movimientosVm = movimientosVm,
                        clientesVm = clientesVm,
                        localVm = localVm,
                        onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) }
                    )
                    TabNav.MAS -> TabMas(
                        sesion = sesion,
                        onCerrarSesion = onCerrarSesionCuenta,
                        onConfigurarPerfil = { vistaExtra = VistaExtra.ConfigurarPerfil },
                        onAbrirPerfil = { vistaExtra = VistaExtra.Perfil },
                        onConfiguracion = { if (esDueno) onMiLocal() else vistaExtra = VistaExtra.Configuracion },
                        onApariencia = { vistaExtra = VistaExtra.Apariencia },
                        onExportar = { vistaExtra = VistaExtra.Exportar },
                        onMiEquipo = { vistaExtra = VistaExtra.MiEquipo },
                        onMiPlan = { vistaExtra = VistaExtra.MiPlan },
                        onSoporte = { vistaExtra = VistaExtra.Soporte },
                        onAcercaDe = { vistaExtra = VistaExtra.AcercaDe }
                    )
                }
            }

        } // end Box weight(1f)
        } // end Column

            // VistaExtra overlays — render on top of everything, full screen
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
                    onVolver = { vistaExtra = VistaExtra.Ninguna },
                    onVerPlanes = { vistaExtra = VistaExtra.MiPlan }
                )
                is VistaExtra.MiEquipo -> Scaffold(
                    contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                    topBar = {
                        @OptIn(ExperimentalMaterial3Api::class)
                        TopAppBar(
                            title = { Text("Mi Equipo", fontWeight = FontWeight.SemiBold) },
                            navigationIcon = {
                                IconButton(onClick = { vistaExtra = VistaExtra.Ninguna }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                                }
                            },
                            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
                        )
                    }
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        TabEquipo(
                            empleados = empleados,
                            movimientos = movimientos,
                            onEliminarEmpleado = { equipoVm.eliminarEmpleado(it) },
                            vm = equipoVm,
                            puedeUsarFeaturesPremium = localData.puedeUsarFeaturesPremium,
                            onVerPlanes = { vistaExtra = VistaExtra.MiPlan }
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
                is VistaExtra.MiPlan -> PantallaMiPlan(
                    onVolver = { vistaExtra = VistaExtra.Ninguna },
                    localVm = localVm,
                )
                else -> {}
            }
        } // end Box fillMaxSize
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EscanerSinLocal(
    onCrearLocal: () -> Unit,
    onCerrar: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onCerrar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.QrCodeScanner, null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "Escáner de código de barras",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Para usar el escáner necesitás crear tu local o unirte al de un dueño.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onCrearLocal,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Crear o unirme a un local", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

