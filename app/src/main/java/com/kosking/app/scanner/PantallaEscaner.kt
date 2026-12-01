package com.kosking.app.scanner

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import com.kosking.app.dueno.DuenoViewModel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.kosking.app.local.LocalViewModel
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.scanner.components.*
import com.kosking.app.util.WhatsAppUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorModo(
    modo: TipoMovimiento,
    onModo: (TipoMovimiento) -> Unit
) {
    val opciones = listOf(TipoMovimiento.ANOTAR to "Anotar", TipoMovimiento.VENTA to "Vender")
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        opciones.forEachIndexed { index, (tipo, label) ->
            SegmentedButton(
                selected = modo == tipo,
                onClick = { onModo(tipo) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = opciones.size),
                label = {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (modo == tipo) FontWeight.Bold else FontWeight.Normal
                    )
                }
            )
        }
    }
}

@Composable
private fun SelectorCarrito(
    carritos: List<CarritoState>,
    activoIdx: Int,
    onSeleccionar: (Int) -> Unit,
    onAgregar: () -> Unit,
    onCerrar: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Siempre 3 slots fijos: carritos existentes + botón "+" + placeholders vacíos
        repeat(3) { idx ->
            Box(modifier = Modifier.weight(1f)) {
                when {
                    idx < carritos.size -> {
                        val carrito = carritos[idx]
                        val esActivo = idx == activoIdx
                        val cantItems = carrito.itemsAnotados.sumOf { it.cantidad }
                        Surface(
                            onClick = { onSeleccionar(idx) },
                            shape = RoundedCornerShape(50),
                            color = if (esActivo) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(32.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(start = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val label = carrito.clienteSeleccionado?.nombre?.split(" ")?.take(2)?.joinToString(" ")
                                    ?: "Cliente ${idx + 1}"
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (esActivo) MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (esActivo && carritos.size > 1) {
                                    Box(
                                        modifier = Modifier.size(36.dp).clickable { onCerrar(idx) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Close, null, Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                                    }
                                } else {
                                    Spacer(Modifier.width(12.dp))
                                }
                            }
                        }
                        if (cantItems > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-4).dp)
                                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("$cantItems", style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, maxLines = 1)
                            }
                        }
                    }
                    idx == carritos.size -> {
                        // Botón "+"
                        Surface(
                            onClick = onAgregar,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth().height(32.dp)
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, null, Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    else -> {
                        // Slot vacío — mantiene el espacio fijo
                        Spacer(modifier = Modifier.fillMaxWidth().height(32.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaEscaner(
    vm: DuenoViewModel,
    onCerrar: () -> Unit,
    modoInicial: TipoMovimiento = TipoMovimiento.VENTA,
    sinRol: Boolean = false,
    localVm: LocalViewModel = viewModel()
) {
    val context = LocalContext.current
    val escanerVm: EscanerViewModel = viewModel(factory = EscanerViewModel.factory(vm))
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val productos by vm.productos.collectAsState()
    val clientes by vm.clientes.collectAsState()
    val movimientos by vm.movimientosLocal.collectAsState()
    val cargandoVm by vm.cargando.collectAsState()
    val nombreLocal by vm.nombreLocal.collectAsState()

    val clientesOrdenados = remember(clientes, movimientos) {
        clientes.sortedByDescending { c ->
            movimientos.filter { it.clienteId == c.id }.maxOfOrNull { it.fecha.seconds } ?: 0L
        }
    }
    val busquedaClienteActiva = escanerVm.carritoActivo.busquedaCliente
    val filtradosCliente = remember(busquedaClienteActiva, clientesOrdenados) {
        if (busquedaClienteActiva.isBlank()) clientesOrdenados
        else clientesOrdenados.filter { it.nombre.contains(busquedaClienteActiva, ignoreCase = true) }
    }
    val cargandoLocal by localVm.cargando.collectAsState()
    val productoEscaneadoLocal by localVm.productoEscaneado.collectAsState()

    var permiso by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> permiso = granted }

    LaunchedEffect(modoInicial) {
        permiso = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!permiso) launcher.launch(Manifest.permission.CAMERA)
        escanerVm.resetear()
        escanerVm.tipoMovimiento = modoInicial
    }

    var mostrarDialogoSalir by remember { mutableStateOf(false) }
    val hayItemsEnCarrito = escanerVm.carritos.any { it.itemsAnotados.isNotEmpty() }

    fun intentarSalir() {
        if (hayItemsEnCarrito) mostrarDialogoSalir = true
        else onCerrar()
    }

    BackHandler { intentarSalir() }

    if (mostrarDialogoSalir) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoSalir = false },
            title = { Text("¿Salir del escáner?") },
            text = { Text("Tenés productos en el carrito que no fueron confirmados. Si salís, se van a perder.") },
            confirmButton = {
                TextButton(onClick = { mostrarDialogoSalir = false; onCerrar() }) {
                    Text("Salir")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoSalir = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // ── Pantalla confirmar (pantalla completa superpuesta) ──
    val clienteConfirmar = escanerVm.clienteSeleccionado
    val esVenta = escanerVm.tipoMovimiento == TipoMovimiento.VENTA
    if (escanerVm.mostrarConfirmar && (esVenta || clienteConfirmar != null)) {
        Box(modifier = Modifier.fillMaxSize()) {
            PantallaConfirmar(
                cliente = clienteConfirmar,
                items = escanerVm.itemsAnotados,
                tipo = if (esVenta) "venta" else "cargo",
                cargando = cargandoVm,
                onConfirmar = {
                    if (esVenta) escanerVm.registrarVenta()
                    else escanerVm.confirmarAnotacion(clienteConfirmar!!)
                },
                onCancelar = { escanerVm.mostrarConfirmar = false }
            )
        }
        return
    }

    // ── Snackbar: éxito venta ──
    LaunchedEffect(escanerVm.ventaExitosa) {
        val ex = escanerVm.ventaExitosa ?: return@LaunchedEffect
        val pendientes = escanerVm.carritos.count { it.itemsAnotados.isNotEmpty() }
        val sufijo = if (pendientes > 0) " · Quedan $pendientes cliente${if (pendientes > 1) "s" else ""}" else ""
        snackbarHostState.showSnackbar(
            message = "Venta registrada — $${"%.0f".format(ex.second)}$sufijo",
            duration = SnackbarDuration.Short
        )
        escanerVm.ventaExitosa = null
    }

    // ── Snackbar: éxito anotación ──
    LaunchedEffect(escanerVm.anotacionExitosa) {
        val ex = escanerVm.anotacionExitosa ?: return@LaunchedEffect
        val (cliente, items, tipo) = ex
        val pendientes = escanerVm.carritos.count { it.itemsAnotados.isNotEmpty() }
        val result = snackbarHostState.showSnackbar(
            message = "Anotado para ${cliente.nombre}" +
                if (pendientes > 0) " · Quedan $pendientes cliente${if (pendientes > 1) "s" else ""}" else "",
            actionLabel = if (cliente.telefono.isNotBlank()) "Avisar WA" else null,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed && cliente.telefono.isNotBlank()) {
            val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            WhatsAppUtil.abrirWhatsApp(
                context, cliente.telefono,
                WhatsAppUtil.ticketVisita(
                    nombreCliente = cliente.nombre,
                    nombreLocal = nombreLocal,
                    items = items.map { Triple(it.nombre, it.precio, it.cantidad) },
                    tipo = tipo,
                    hora = hora
                )
            )
        }
        escanerVm.anotacionExitosa = null
    }

    // ── Navegar a inicio cuando se confirmó el último carrito ──
    LaunchedEffect(escanerVm.irAInicio) {
        if (escanerVm.irAInicio) onCerrar()
    }

    // ── Pantalla principal ──
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {

            // Área de cámara
            Box(modifier = Modifier.fillMaxWidth().weight(0.35f)) {
                if (permiso) {
                    CamaraEscaner(
                        onCodigo = { codigo ->
                            if (sinRol) {
                                if (escanerVm.yaDetecto.get()) return@CamaraEscaner
                                escanerVm.yaDetecto.set(true)
                                localVm.buscarPorCodigo(codigo) { local ->
                                    if (local != null) {
                                        escanerVm.agregarALista(ItemAnotado(local.nombre, local.precio, ""))
                                        escanerVm.yaDetecto.set(false)
                                    } else {
                                        escanerVm.codigoDesconocido = codigo
                                    }
                                }
                            } else {
                                escanerVm.onCodigo(codigo)
                            }
                        },
                        isYaDetecto = { escanerVm.yaDetecto.get() },
                        buscandoProducto = if (sinRol) cargandoLocal else escanerVm.buscandoProducto,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MarcaEscaner(escaneoExitoso = escanerVm.escaneoExitoso, modifier = Modifier.size(220.dp))
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.CameraAlt, null,
                            Modifier.size(44.dp),
                            tint = Color.White.copy(alpha = 0.35f)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Se necesita acceso a la cámara",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.55f)
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { launcher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                        ) {
                            Text("Permitir cámara")
                        }
                    }
                }
                // Gradiente suave en el borde inferior para fundir con el panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))
                        )
                )
                IconButton(onClick = { intentarSalir() }, modifier = Modifier.padding(4.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
                }
                Row(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.QrCode, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(22.dp))
                    IconoCodigoBarras(color = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(width = 24.dp, height = 20.dp))
                }
            }

            // Panel inferior
            Surface(modifier = Modifier.fillMaxWidth().weight(1f), color = MaterialTheme.colorScheme.surface) {
                val onCambiarCantidad: (com.kosking.app.modelo.ItemAnotado, Int) -> Unit = { item, nueva ->
                    escanerVm.itemsAnotados = if (nueva <= 0)
                        escanerVm.itemsAnotados - item
                    else
                        escanerVm.itemsAnotados.map { if (it === item) it.copy(cantidad = nueva) else it }
                }

                Column(modifier = Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))) {
                    if (!sinRol) {
                        SelectorCarrito(
                            carritos = escanerVm.carritos,
                            activoIdx = escanerVm.carritoActivoIdx,
                            onSeleccionar = { escanerVm.seleccionarCarrito(it) },
                            onAgregar = { escanerVm.agregarCarrito() },
                            onCerrar = { escanerVm.cerrarCarrito(it) }
                        )
                        HorizontalDivider()
                        SelectorModo(
                            modo = escanerVm.tipoMovimiento,
                            onModo = { escanerVm.tipoMovimiento = it }
                        )
                        HorizontalDivider()
                    }
                    EscanerPanel(
                        itemsAnotados = escanerVm.itemsAnotados,
                        productos = productos,
                        clienteSeleccionado = escanerVm.clienteSeleccionado,
                        busquedaCliente = escanerVm.busquedaCliente,
                        filtradosCliente = filtradosCliente,
                        cargandoAnotacion = escanerVm.cargandoAnotacion,
                        onAgregarSugerencia = { escanerVm.agregarALista(it) },
                        onCambiarCantidad = onCambiarCantidad,
                        tipoMovimiento = escanerVm.tipoMovimiento,
                        onCobrar = { escanerVm.mostrarConfirmar = true },
                        onAnotar = { escanerVm.mostrarConfirmar = true },
                        onClienteSelected = { escanerVm.clienteSeleccionado = it; escanerVm.busquedaCliente = "" },
                        onBusquedaChange = { escanerVm.busquedaCliente = it },
                        onLimpiarCliente = { escanerVm.clienteSeleccionado = null; escanerVm.busquedaCliente = "" },
                        sinRol = sinRol,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // ── Producto no encontrado en catálogo ──
    val codigoDesconocido = escanerVm.codigoDesconocido
    if (codigoDesconocido != null) {
        if (sinRol) {
            // Sin catálogo: permitir ingresar nombre y precio, y guardar en Room para próximas veces
            var nombreManual by remember(productoEscaneadoLocal) {
                mutableStateOf(productoEscaneadoLocal?.nombreSugerido ?: "")
            }
            var precioManual by remember { mutableStateOf("") }
            val precioValido = precioManual.toDoubleOrNull()?.let { it > 0 } == true
            AlertDialog(
                onDismissRequest = {
                    escanerVm.codigoDesconocido = null
                    localVm.limpiarEscaneado()
                    escanerVm.yaDetecto.set(false)
                },
                title = { Text("Producto no encontrado") },
                text = {
                    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        Text("Ingresá el nombre y precio. Se va a guardar para la próxima vez.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = nombreManual,
                            onValueChange = { nombreManual = it },
                            label = { Text("Nombre") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = precioManual,
                            onValueChange = { precioManual = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Precio \$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val precio = precioManual.toDouble()
                            localVm.guardarProducto(nombreManual.trim(), precio, codigoDesconocido)
                            escanerVm.agregarALista(ItemAnotado(nombreManual.trim(), precio, ""))
                            localVm.limpiarEscaneado()
                            escanerVm.codigoDesconocido = null
                            escanerVm.yaDetecto.set(false)
                        },
                        enabled = nombreManual.isNotBlank() && precioValido
                    ) { Text("Guardar y agregar") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        escanerVm.codigoDesconocido = null
                        localVm.limpiarEscaneado()
                        escanerVm.yaDetecto.set(false)
                    }) { Text("Cancelar") }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { escanerVm.codigoDesconocido = null },
                title = { Text("Producto no encontrado") },
                text = {
                    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                        Text("Este código no está en tus productos.")
                        Text(
                            "Cargalo en la sección Productos para poder usarlo acá.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (codigoDesconocido.isNotBlank()) {
                            Text(
                                "Código: $codigoDesconocido",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { escanerVm.codigoDesconocido = null }) {
                        Text("Entendido")
                    }
                }
            )
        }
    }
}
