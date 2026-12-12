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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.kosking.app.datos.OpenFoodFactsRepository
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.Producto
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.modelo.divisorPeso
import com.kosking.app.modelo.esPorPeso
import com.kosking.app.modelo.puedeUsarFeaturesPremium
import com.kosking.app.scanner.components.*

@Composable
private fun SelectorModo(
    modo: ModoEscaner,
    onModo: (ModoEscaner) -> Unit
) {
    val opciones = listOf(ModoEscaner.ANOTAR to "Anotar", ModoEscaner.VENTA to "Vender")
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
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
            .height(44.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Siempre 2 slots fijos: carritos existentes + botón "+" + placeholder vacío
        repeat(2) { idx ->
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
                                    overflow = TextOverflow.Ellipsis,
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

@Composable
fun PantallaEscaner(
    localVm: LocalViewModel,
    clientesVm: ClientesViewModel,
    movimientosVm: MovimientosViewModel,
    productosVm: ProductosViewModel,
    onCerrar: () -> Unit,
    onVerPlanes: () -> Unit = {},
    modoInicial: ModoEscaner = ModoEscaner.VENTA,
    tieneLocal: Boolean = true,
    esEmpleado: Boolean = false,
) {
    val context = LocalContext.current
    val escanerVm: EscanerViewModel = viewModel(factory = EscanerViewModel.factory(movimientosVm, productosVm, localVm, clientesVm))

    val localData by localVm.localData.collectAsState()
    val cargandoLocal by localVm.cargandoInicial.collectAsState()

    // Esperar a que cargue el local antes de decidir si bloquear
    if (tieneLocal && cargandoLocal) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Mostrar lock si no puede usar el escáner
    if (tieneLocal && !localData.puedeUsarFeaturesPremium) {
        PantallaEscanerBloqueado(
            esEmpleado = esEmpleado,
            onVerPlanes = onVerPlanes,
            onCerrar = onCerrar,
        )
        return
    }

    val productos by productosVm.productos.collectAsState()
    val clientes by clientesVm.clientes.collectAsState()
    val movimientos by movimientosVm.movimientosLocal.collectAsState()
    val cargandoVm by movimientosVm.cargando.collectAsState()
    val nombreLocal by localVm.nombreLocal.collectAsState()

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
    // Sugerencia de nombre de OpenFoodFacts para barcode desconocido
    var nombreSugeridoOFF by remember { mutableStateOf<String?>(null) }
    var buscandoSugerenciaOFF by remember { mutableStateOf(false) }

    var permiso by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> permiso = granted }

    LaunchedEffect(modoInicial) {
        permiso = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!permiso) launcher.launch(Manifest.permission.CAMERA)
        escanerVm.resetear()
        escanerVm.tipoMovimiento = modoInicial
    }

    // Dialog para productos por peso (desde sugerencia o scan de código)
    var productoPeso by remember { mutableStateOf<Producto?>(null) }
    var gramosEscaner by remember { mutableStateOf("") }

    LaunchedEffect(escanerVm.productoEscaneadoPeso) {
        val prod = escanerVm.productoEscaneadoPeso ?: return@LaunchedEffect
        productoPeso = prod
        gramosEscaner = ""
        escanerVm.productoEscaneadoPeso = null
    }

    fun agregarProducto(prod: Producto) {
        if (prod.esPorPeso) {
            productoPeso = prod
            gramosEscaner = ""
        } else {
            escanerVm.agregarALista(ItemAnotado(prod.nombre, prod.ultimoPrecio, prod.id))
        }
    }

    productoPeso?.let { prod ->
        val gramosCalculadosEsc = parsearGramosEscaner(gramosEscaner)
        val precioPreviewEsc = if (gramosCalculadosEsc > 0) prod.ultimoPrecio * gramosCalculadosEsc / prod.divisorPeso else 0.0
        AlertDialog(
            onDismissRequest = { productoPeso = null; gramosEscaner = "" },
            title = { Text(prod.nombre) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gramosEscaner,
                        onValueChange = { v -> gramosEscaner = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(7) },
                        label = { Text("Peso (g o kg)") },
                        placeholder = { Text("350  ó  0,350") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (gramosCalculadosEsc > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${gramosCalculadosEsc}g",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "= $${"%,.0f".format(precioPreviewEsc)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (gramosCalculadosEsc > 0) {
                            escanerVm.agregarALista(ItemAnotado(prod.nombre, precioPreviewEsc, prod.id, 1, gramosCalculadosEsc))
                            productoPeso = null; gramosEscaner = ""
                        }
                    },
                    enabled = gramosCalculadosEsc > 0
                ) { Text("Listo") }
            },
            dismissButton = {
                TextButton(onClick = { productoPeso = null; gramosEscaner = "" }) { Text("Cancelar") }
            }
        )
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
    val esVenta = escanerVm.tipoMovimiento == ModoEscaner.VENTA
    if (escanerVm.mostrarConfirmar) {
        Box(modifier = Modifier.fillMaxSize()) {
            PantallaConfirmar(
                cliente = clienteConfirmar,
                clientes = clientesOrdenados,
                busquedaCliente = escanerVm.carritoActivo.busquedaCliente,
                onBusquedaChanged = { q -> escanerVm.busquedaCliente = q },
                onClienteSeleccionado = { c -> escanerVm.clienteSeleccionado = c; escanerVm.busquedaCliente = "" },
                onLimpiarCliente = { escanerVm.clienteSeleccionado = null; escanerVm.busquedaCliente = "" },
                items = escanerVm.itemsAnotados,
                tipo = if (esVenta) TipoMovimiento.VENTA else TipoMovimiento.CARGO,
                cargando = cargandoVm,
                onTipoChanged = { nuevoTipo ->
                    escanerVm.tipoMovimiento = if (nuevoTipo == TipoMovimiento.VENTA)
                        ModoEscaner.VENTA else ModoEscaner.ANOTAR
                    if (nuevoTipo == TipoMovimiento.VENTA) { escanerVm.clienteSeleccionado = null; escanerVm.busquedaCliente = "" }
                },
                onConfirmar = {
                    if (escanerVm.tipoMovimiento == ModoEscaner.VENTA) escanerVm.registrarVenta()
                    else escanerVm.confirmarAnotacion(escanerVm.clienteSeleccionado ?: return@PantallaConfirmar)
                },
                onCancelar = { escanerVm.mostrarConfirmar = false }
            )
        }
        return
    }

    // ── Pantalla de éxito (venta o anotación) ──
    val exitoVenta = escanerVm.ventaExitosa
    val exitoAnotacion = escanerVm.anotacionExitosa

    if (exitoVenta != null) {
        val (itemsVenta, _) = exitoVenta
        PantallaExitoAnotacion(
            nombreCliente = "",
            nombreLocal = nombreLocal,
            items = itemsVenta,
            tipo = com.kosking.app.modelo.TipoMovimiento.VENTA,
            onListo = {
                escanerVm.ventaExitosa = null
                if (escanerVm.irAInicio) onCerrar()
            }
        )
        return
    }

    if (exitoAnotacion != null) {
        val (cliente, items, tipo) = exitoAnotacion
        PantallaExitoAnotacion(
            nombreCliente = cliente.nombre,
            nombreLocal = nombreLocal,
            items = items,
            tipo = tipo,
            onListo = {
                escanerVm.anotacionExitosa = null
                if (escanerVm.irAInicio) onCerrar()
            }
        )
        return
    }

    // ── Pantalla principal ──
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {

            // Área de cámara
            Box(modifier = Modifier.fillMaxWidth().weight(0.35f)) {
                if (permiso) {
                    CamaraEscaner(
                        onCodigo = { codigo -> escanerVm.onCodigo(codigo) },
                        isYaDetecto = { escanerVm.yaDetecto.get() },
                        pausado = escanerVm.buscandoProducto,
                        buscandoProducto = escanerVm.buscandoProducto,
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
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(14.dp)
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
                val onCambiarCantidad: (ItemAnotado, Int) -> Unit = { item, nueva ->
                    escanerVm.itemsAnotados = if (nueva <= 0)
                        escanerVm.itemsAnotados - item
                    else
                        escanerVm.itemsAnotados.map { if (it === item) it.copy(cantidad = nueva) else it }
                }

                Column(modifier = Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))) {
                    SelectorCarrito(
                        carritos = escanerVm.carritos,
                        activoIdx = escanerVm.carritoActivoIdx,
                        onSeleccionar = { escanerVm.seleccionarCarrito(it) },
                        onAgregar = { escanerVm.agregarCarrito() },
                        onCerrar = { escanerVm.cerrarCarrito(it) }
                    )
                    HorizontalDivider()
                    if (tieneLocal) {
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
                        onAgregarSugerencia = { item ->
                            val prod = productos.firstOrNull { it.id == item.productoId }
                            if (prod != null) agregarProducto(prod)
                            else escanerVm.agregarALista(item)
                        },
                        onCambiarCantidad = onCambiarCantidad,
                        tipoMovimiento = escanerVm.tipoMovimiento,
                        onCobrar = { escanerVm.mostrarConfirmar = true },
                        onAnotar = { escanerVm.mostrarConfirmar = true },
                        onClienteSelected = { escanerVm.clienteSeleccionado = it; escanerVm.busquedaCliente = "" },
                        onBusquedaChange = { escanerVm.busquedaCliente = it },
                        onLimpiarCliente = { escanerVm.clienteSeleccionado = null; escanerVm.busquedaCliente = "" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

    }

    // ── Producto no encontrado en catálogo — buscar nombre en OpenFoodFacts ──
    val codigoDesconocido = escanerVm.codigoDesconocido
    LaunchedEffect(codigoDesconocido) {
        nombreSugeridoOFF = null
        val codigo = codigoDesconocido ?: return@LaunchedEffect
        buscandoSugerenciaOFF = true
        try {
            val result = OpenFoodFactsRepository.buscarPorCodigo(codigo)
            nombreSugeridoOFF = result?.nombre?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {}
        buscandoSugerenciaOFF = false
    }

    if (codigoDesconocido != null) {
        var nombreManual by remember(nombreSugeridoOFF) {
            mutableStateOf(nombreSugeridoOFF ?: "")
        }
        var precioManual by remember { mutableStateOf("") }
        val precioValido = precioManual.toDoubleOrNull()?.let { it > 0 } == true

        AlertDialog(
            onDismissRequest = { escanerVm.codigoDesconocido = null; escanerVm.yaDetecto.set(false) },
            title = { Text("Producto no encontrado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (buscandoSugerenciaOFF) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        "Ingresá el nombre y precio para agregarlo a tus productos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        label = { Text("Precio $") },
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
                        productosVm.guardarProducto(nombreManual.trim(), precio, null, codigoBarras = codigoDesconocido)
                        escanerVm.agregarALista(ItemAnotado(nombreManual.trim(), precio, ""))
                        escanerVm.codigoDesconocido = null
                        escanerVm.yaDetecto.set(false)
                    },
                    enabled = nombreManual.isNotBlank() && precioValido
                ) { Text("Guardar y agregar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    escanerVm.codigoDesconocido = null
                    escanerVm.yaDetecto.set(false)
                }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PantallaEscanerBloqueado(
    esEmpleado: Boolean = false,
    onVerPlanes: () -> Unit = {},
    onCerrar: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onCerrar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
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
            Icon(Icons.Default.QrCode, null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(20.dp))
            Text("Escáner de código de barras",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                if (esEmpleado)
                    "El escáner requiere el plan activo. Pedile al dueño que lo active."
                else
                    "El escáner es una función del plan premium.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            if (!esEmpleado) {
                Button(
                    onClick = onVerPlanes,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Ver planes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun parsearGramosEscaner(texto: String): Int {
    val normalizado = texto.trim().replace(',', '.')
    val valor = normalizado.toDoubleOrNull() ?: return 0
    return if (valor in 0.001..9.999) (valor * 1000).toInt()
    else valor.toInt()
}
