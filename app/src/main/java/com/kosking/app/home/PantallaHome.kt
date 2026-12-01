package com.kosking.app.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kosking.app.dueno.DuenoViewModel
import com.kosking.app.feature.kiosco.NavDueno
import com.kosking.app.feature.kiosco.PanelDuenoEmbedido
import com.kosking.app.feature.kiosco.PantallaHistorialVentas
import com.kosking.app.feature.kiosco.PantallaAgregarCliente
import com.kosking.app.feature.kiosco.detalle.PantallaDetalleCliente
import com.kosking.app.feature.kiosco.detalle.PantallaDetalleMovimiento
import com.kosking.app.feature.kiosco.tabs.TabClientes
import com.kosking.app.feature.kiosco.tabs.TabEquipo
import com.kosking.app.feature.kiosco.tabs.TabProductos
import com.kosking.app.scanner.PantallaEscaner
import com.kosking.app.scanner.TipoMovimiento
import com.kosking.app.perfil.PantallaPerfil
import com.kosking.app.perfil.PantallaPrivacidad
import com.kosking.app.perfil.PantallaPoliticaPrivacidad
import com.kosking.app.perfil.PantallaConfigurarPerfil
import com.kosking.app.ajustes.PantallaSeguridad
import com.kosking.app.ajustes.PantallaConfiguracion
import com.kosking.app.ajustes.PantallaAcercaDe
import com.kosking.app.ajustes.PantallaNotificaciones
import com.kosking.app.ajustes.PantallaApariencia
import com.kosking.app.ajustes.PantallaExportar
import com.kosking.app.ajustes.PantallaSoporte
import com.kosking.app.util.WhatsAppUtil
import androidx.compose.ui.platform.LocalContext

private sealed class VistaExtra {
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
}

// Tabs de la barra inferior — siempre los mismos para todos los rubros
private enum class TabNav(val titulo: String) {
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
    estaLogueado: Boolean,
    nombreUsuario: String,
    esDueno: Boolean,
    esEmpleado: Boolean,
    duenoVm: DuenoViewModel,
    mostrarPanelDueno: Boolean,
    onCerrarPanelDueno: () -> Unit,
    onSoyDueno: () -> Unit,
    onSoyEmpleado: () -> Unit,
    onIniciarSesion: () -> Unit,
    onRegistrarse: () -> Unit = {},
    onCerrarSesionCuenta: () -> Unit,
    onMiLocal: () -> Unit = {},
    onTemaChanged: (String) -> Unit = {},
    onExplorarSinCuenta: () -> Unit = {},
    onVerProductosLocal: () -> Unit = {},
) {
    var vistaDueno by remember { mutableStateOf<NavDueno>(NavDueno.Panel) }
    var tabNav by rememberSaveable { mutableStateOf(TabNav.MI_LOCAL) }
    var vistaExtra by remember { mutableStateOf<VistaExtra>(VistaExtra.Ninguna) }
    var escanerModoInicial by remember { mutableStateOf(TipoMovimiento.VENTA) }
    // true = entró al escáner desde el widget (no hay pantalla anterior a la que volver)
    var escanerDesdeWidget by remember { mutableStateOf(false) }
    LaunchedEffect(abrirEscaner) {
        if (abrirEscaner) {
            tabNav = TabNav.ESCANER
            escanerDesdeWidget = true
            onEscanerConsumido()
        }
    }

    LaunchedEffect(mostrarPanelDueno) {
        if (mostrarPanelDueno) vistaDueno = NavDueno.Panel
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

    // Solo intercepta Atrás si el escáner fue abierto desde la app (no desde el widget)
    BackHandler(enabled = tabNav == TabNav.ESCANER && !escanerDesdeWidget) {
        tabNav = TabNav.MI_LOCAL
        escanerModoInicial = TipoMovimiento.VENTA
    }

    val enSubPantalla = vistaDueno !is NavDueno.Panel || vistaExtra !is VistaExtra.Ninguna

    // Empleados y clientes para Mi Equipo
    val empleados by duenoVm.empleados.collectAsState()
    val movimientos by duenoVm.movimientosLocal.collectAsState()
    val clientes by duenoVm.clientes.collectAsState()
    val cargandoInicial by duenoVm.cargandoInicial.collectAsState()
    val localData by duenoVm.localData.collectAsState()
    val context = LocalContext.current

    val onWhatsAppClienteDeuda: (com.kosking.app.modelo.Cliente) -> Unit = { cliente ->
        val nombreLocal = localData?.nombre ?: "el local"
        WhatsAppUtil.abrirWhatsApp(
            context = context,
            telefono = cliente.telefono,
            mensaje = WhatsAppUtil.mensajeResumen(
                nombreCliente = cliente.nombre,
                nombreLocal = nombreLocal,
                deudaTotal = cliente.deudaTotal
            )
        )
    }

    var mostrarPerfilSheet by remember { mutableStateOf(false) }

    if (mostrarPerfilSheet) {
        PerfilSheet(
            estaLogueado = estaLogueado,
            nombreUsuario = nombreUsuario,
            esDueno = esDueno,
            esEmpleado = esEmpleado,
            onDismiss = { mostrarPerfilSheet = false },
            onConfigurarPerfil = { mostrarPerfilSheet = false; vistaExtra = VistaExtra.Perfil }
        )
    }

    Scaffold(
        bottomBar = {
            if (!enSubPantalla && esDueno && tabNav != TabNav.ESCANER) {
                NavigationBar {
                    TabNav.entries.forEach { tab ->
                        if (tab == TabNav.ESCANER) {
                            NavigationBarItem(
                                selected = false,
                                onClick = { tabNav = TabNav.ESCANER; escanerDesdeWidget = false },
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
        Box(modifier = Modifier.padding(padding)) {
            when {
                // Sub-pantallas de navegación (DetalleCiente, AgregarFiado, etc.)
                enSubPantalla -> when (val vista = vistaDueno) {
                    is NavDueno.Panel -> {
                        // vistaExtra está activa
                    }
                    is NavDueno.AgregarCliente -> PantallaAgregarCliente(
                        onVolver = { vistaDueno = NavDueno.Panel },
                        vm = duenoVm
                    )
                    is NavDueno.DetalleCliente -> PantallaDetalleCliente(
                        clienteId = vista.id,
                        onVolver = { vistaDueno = NavDueno.Panel },
                        onVerMovimiento = { movId ->
                            vistaDueno = NavDueno.DetalleMovimiento(movId, clienteId = vista.id)
                        },
                        vm = duenoVm
                    )
                    is NavDueno.DetalleMovimiento -> PantallaDetalleMovimiento(
                        movimientoId = vista.id,
                        onVolver = {
                            vistaDueno = vista.clienteId?.let { NavDueno.DetalleCliente(it) } ?: NavDueno.Panel
                        },
                        vm = duenoVm
                    )
                    is NavDueno.Clientes -> {
                        TabClientes(
                            clientes = clientes,
                            movimientos = movimientos,
                            cargandoInicial = cargandoInicial,
                            onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                            onAgregarCliente = { vistaDueno = NavDueno.AgregarCliente },
                            onWhatsAppCliente = onWhatsAppClienteDeuda,
                            nombreLocal = localData?.nombre ?: "",
                            onVolver = { vistaDueno = NavDueno.Panel },
                            onEliminarCliente = { c -> duenoVm.eliminarCliente(c) {} }
                        )
                    }
                    is NavDueno.HistorialVentas -> {
                        val ventasLocal by duenoVm.ventasLocal.collectAsState()
                        val movimientosLocal by duenoVm.movimientosLocal.collectAsState()
                        val clientes by duenoVm.clientes.collectAsState()
                        val clienteMap = remember(clientes) { clientes.associateBy { it.id } }
                        PantallaHistorialVentas(
                            ventas = ventasLocal,
                            movimientos = movimientosLocal,
                            clienteMap = clienteMap,
                            onVolver = { vistaDueno = NavDueno.Panel }
                        )
                    }
                    is NavDueno.Productos -> {
                        val productos by duenoVm.productos.collectAsState()
                        val cargando by duenoVm.cargando.collectAsState()
                        TabProductos(
                            productos = productos,
                            cargando = cargando,
                            vm = duenoVm,
                            onBuscarGlobal = { query -> duenoVm.buscarProductosGlobales(query) },
                            onGuardar = { nombre, precio, _, productoId, uri, codigoBarras, detalle, unidadVenta, onExito ->
                                duenoVm.guardarProducto(nombre, precio, productoId, "", uri, codigoBarras = codigoBarras, detalle = detalle, unidadVenta = unidadVenta, onExito = onExito)
                            },
                            onEliminar = { duenoVm.eliminarProducto(it) },
                            onVolver = { vistaDueno = NavDueno.Panel }
                        )
                    }
                }

                // Tab Mi Local
                tabNav == TabNav.MI_LOCAL -> {
                    when {
                        mostrarPanelDueno -> PanelDuenoEmbedido(
                            vm = duenoVm,
                            onVerClientes = { vistaDueno = NavDueno.Clientes },
                            onAbrirAgregarCliente = { vistaDueno = NavDueno.AgregarCliente },
                            onAbrirDetalleCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                            onAbrirDetalleMovimiento = { vistaDueno = NavDueno.DetalleMovimiento(it) },
                            onAbrirProductos = { vistaDueno = NavDueno.Productos },
                            onAbrirPerfil = { mostrarPerfilSheet = true },
                            onAbrirNotificaciones = { vistaExtra = VistaExtra.Alertas },
                            onVerCuaderno = { tabNav = TabNav.HISTORIAL },
                            onVerTodasVentas = { vistaDueno = NavDueno.HistorialVentas }
                        )
                        esEmpleado -> {
                            // Empleado logueado — su panel se carga via PANEL_EMPLEADO en Navegacion
                            // Este estado no debería ocurrir normalmente, pero por si acaso:
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(32.dp)
                                ) {
                                    Text("👋", style = MaterialTheme.typography.displayMedium)
                                    Text(
                                        "Sos empleado",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Cerrá la app y volvé a abrirla para acceder a tu panel.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                        !estaLogueado -> {
                            // No tiene sesión — invitar a registrarse
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(32.dp)
                                ) {
                                    Text("👋", style = MaterialTheme.typography.displayMedium)
                                    Text(
                                        "Bienvenido a Kosking",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Creá tu cuenta para empezar a usar la app.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = onRegistrarse, modifier = Modifier.fillMaxWidth()) {
                                        Text("Crear cuenta")
                                    }
                                    TextButton(onClick = onIniciarSesion) {
                                        Text("Ya tengo cuenta — Iniciar sesión")
                                    }
                                }
                            }
                        }
                        else -> {
                            // Logueado pero sin rol — acceso limitado
                            androidx.compose.foundation.lazy.LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item {
                                    Text(
                                        if (nombreUsuario.isNotBlank()) "Hola, $nombreUsuario" else "Hola",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Podés usar el escáner y los productos para guiarte con los precios.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                item {
                                    // Accesos rápidos
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Card(
                                            onClick = onExplorarSinCuenta,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.QrCodeScanner, null,
                                                    tint = MaterialTheme.colorScheme.primary)
                                                Text("Escáner",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold)
                                                Text("Sumá precios escaneando",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Card(
                                            onClick = onVerProductosLocal,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.Inventory2, null,
                                                    tint = MaterialTheme.colorScheme.secondary)
                                                Text("Productos",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold)
                                                Text("Cargá y consultá precios",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                                item {
                                    HorizontalDivider()
                                    Spacer(Modifier.height(4.dp))
                                    Text("¿Tenés un negocio?",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                item {
                                    OutlinedButton(
                                        onClick = onSoyDueno,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Store, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Crear mi local")
                                    }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = onSoyEmpleado,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Groups, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Unirme a un kiosco")
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab Clientes
                tabNav == TabNav.CLIENTES -> {
                    TabClientes(
                        clientes = clientes,
                        movimientos = movimientos,
                        cargandoInicial = cargandoInicial,
                        onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) },
                        onAgregarCliente = { vistaDueno = NavDueno.AgregarCliente },
                        onWhatsAppCliente = onWhatsAppClienteDeuda,
                        nombreLocal = localData?.nombre ?: "",
                    )
                }

                // Tab Escáner
                tabNav == TabNav.ESCANER -> {
                    PantallaEscaner(
                        vm = duenoVm,
                        onCerrar = { tabNav = TabNav.MI_LOCAL; escanerModoInicial = TipoMovimiento.VENTA },
                        modoInicial = escanerModoInicial
                    )
                }

                // Tab Historial
                tabNav == TabNav.HISTORIAL -> {
                    TabCuaderno(
                        vm = duenoVm,
                        clientes = clientes,
                        nombreLocal = localData?.nombre ?: "",
                        onVerCliente = { vistaDueno = NavDueno.DetalleCliente(it) }
                    )
                }

                // Tab Más
                else -> TabMas(
                    estaLogueado = estaLogueado,
                    nombreUsuario = nombreUsuario,
                    esDueno = esDueno,
                    esEmpleado = esEmpleado,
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
                    onAcercaDe = { vistaExtra = VistaExtra.AcercaDe },
                )
            }

            // Sub-pantallas de perfil (encima de todo)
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
                    vm = duenoVm,
                    onVolver = { vistaExtra = VistaExtra.Ninguna }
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
                            onEliminarEmpleado = { duenoVm.eliminarEmpleado(it) },
                            vm = duenoVm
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
                else -> {}
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PerfilSheet(
    estaLogueado: Boolean,
    nombreUsuario: String,
    esDueno: Boolean,
    esEmpleado: Boolean,
    onDismiss: () -> Unit,
    onConfigurarPerfil: () -> Unit
) {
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
