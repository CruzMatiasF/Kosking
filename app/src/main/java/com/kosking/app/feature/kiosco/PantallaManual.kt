package com.kosking.app.feature.kiosco

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kosking.app.modelo.CategoriaLocal
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.Producto
import com.kosking.app.modelo.divisorPeso
import com.kosking.app.modelo.esPorPeso
import kotlin.math.roundToInt
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.scanner.PantallaConfirmar
import com.kosking.app.scanner.PantallaExitoAnotacion
import kotlinx.coroutines.launch

enum class ModoManual { VENDER, ANOTAR }

/** Estado inmutable de un carrito en la pantalla manual. */
private data class CarritoManual(
    val id: Int,
    val modo: ModoManual = ModoManual.VENDER,
    val items: List<ItemAnotado> = emptyList(),
    val clienteSeleccionado: Cliente? = null,
    val busquedaCliente: String = "",
    val mostrarSugerencias: Boolean = false,
    val categoriaSeleccionada: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaManual(
    modoInicial: ModoManual = ModoManual.VENDER,
    productos: List<Producto>,
    categorias: List<CategoriaLocal> = emptyList(),
    clientes: List<Cliente>,
    cargando: Boolean,
    nombreLocal: String = "",
    onConfirmarVenta: (items: List<ItemAnotado>, onExito: () -> Unit, onError: () -> Unit) -> Unit,
    onConfirmarAnotacion: (clienteId: String, items: List<ItemAnotado>, onExito: () -> Unit, onError: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var carritos by remember { mutableStateOf(listOf(CarritoManual(id = 1, modo = modoInicial))) }
    var carritoActivoIdx by remember { mutableStateOf(0) }
    var mostrarConfirmar by remember { mutableStateOf(false) }
    var mostrarDialogoSalir by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Estado para mostrar pantalla de éxito con comprobante
    var exitoVenta        by remember { mutableStateOf<Pair<List<ItemAnotado>, Double>?>(null) }
    var exitoAnotacion    by remember { mutableStateOf<Triple<String, List<ItemAnotado>, TipoMovimiento>?>(null) }
    var descartarAlListo  by remember { mutableStateOf(true) }

    val carrito = carritos[carritoActivoIdx]

    val hayItems = carritos.any { it.items.isNotEmpty() }
    fun intentarSalir() { if (hayItems) mostrarDialogoSalir = true else onDismiss() }

    if (mostrarDialogoSalir) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoSalir = false },
            title = { Text("¿Salir sin confirmar?") },
            text = { Text("Tenés productos en el carrito que no fueron confirmados. Si salís, se van a perder.") },
            confirmButton = {
                TextButton(onClick = { mostrarDialogoSalir = false; onDismiss() }) {
                    Text("Salir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoSalir = false }) { Text("Seguir cargando") }
            }
        )
    }

    fun updateCarrito(block: CarritoManual.() -> CarritoManual) {
        carritos = carritos.mapIndexed { i, c -> if (i == carritoActivoIdx) c.block() else c }
    }

    val nombresCategoria = remember(categorias, productos) {
        val deLocal = categorias.map { it.nombre }
        val deProductos = productos.map { it.categoria.ifBlank { "Otros" } }
            .filter { it !in deLocal }
            .distinct()
        (deLocal + deProductos).sorted()
    }
    val productosFiltrados = remember(productos, carrito.categoriaSeleccionada) {
        productos
            .filter { carrito.categoriaSeleccionada == null || it.categoria.ifBlank { "Otros" } == carrito.categoriaSeleccionada }
            .sortedByDescending { it.vecesUsado }
    }
    var productoParaGramos by remember { mutableStateOf<Producto?>(null) }
    var gramosTexto by remember { mutableStateOf("") }
    var ultimosPesos by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    fun agregar(prod: Producto) {
        if (prod.esPorPeso) {
            val existente = carrito.items.firstOrNull { it.productoId == prod.id }
            gramosTexto = when {
                existente != null && existente.gramos > 0 -> "${existente.gramos}"
                ultimosPesos.containsKey(prod.id) -> "${ultimosPesos[prod.id]}"
                else -> ""
            }
            productoParaGramos = prod
            return
        }
        val idx = carrito.items.indexOfFirst { it.productoId == prod.id }
        updateCarrito {
            if (idx >= 0)
                copy(items = items.mapIndexed { i, it -> if (i == idx) it.copy(cantidad = it.cantidad + 1) else it })
            else
                copy(items = items + ItemAnotado(prod.nombre, prod.ultimoPrecio, prod.id, 1))
        }
    }

    val onErr: () -> Unit = {
        mostrarConfirmar = false
        scope.launch {
            snackbarHostState.showSnackbar(
                "No se pudo guardar. Verificá tu conexión.",
                duration = SnackbarDuration.Long
            )
        }
    }

    // BottomSheet numpad para productos por peso
    if (productoParaGramos != null) {
        val prod = productoParaGramos!!
        val gramosCalculados = parsearGramos(gramosTexto)
        val precioPreview = if (gramosCalculados > 0) prod.ultimoPrecio * gramosCalculados / prod.divisorPeso else 0.0

        fun confirmarGramos() {
            if (gramosCalculados > 0) {
                val idx = carrito.items.indexOfFirst { it.productoId == prod.id }
                updateCarrito {
                    if (idx >= 0)
                        copy(items = items.mapIndexed { i, it ->
                            if (i == idx) it.copy(precio = precioPreview, gramos = gramosCalculados) else it
                        })
                    else
                        copy(items = items + ItemAnotado(prod.nombre, precioPreview, prod.id, 1, gramosCalculados))
                }
                ultimosPesos = ultimosPesos + (prod.id to gramosCalculados)
                productoParaGramos = null
                gramosTexto = ""
            }
        }

        ModalBottomSheet(
            onDismissRequest = { productoParaGramos = null; gramosTexto = "" },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(prod.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { productoParaGramos = null; gramosTexto = "" }) {
                        Icon(Icons.Default.Close, null)
                    }
                }

                // Display peso + precio
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (gramosTexto.isEmpty()) "0 g" else "${gramosTexto} g",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (gramosTexto.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            if (gramosCalculados > 0) "= \$${"%,.0f".format(precioPreview)}" else "— ",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Numpad
                val teclas = listOf("1","2","3","4","5","6","7","8","9","⌫","0","✓")
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    userScrollEnabled = false
                ) {
                    items(teclas) { tecla ->
                        val esConfirmar = tecla == "✓"
                        val esBorrar = tecla == "⌫"
                        Surface(
                            onClick = {
                                when {
                                    esConfirmar -> confirmarGramos()
                                    esBorrar -> if (gramosTexto.isNotEmpty()) gramosTexto = gramosTexto.dropLast(1)
                                    gramosTexto.length < 5 -> gramosTexto += tecla
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                esConfirmar && gramosCalculados > 0 -> MaterialTheme.colorScheme.primary
                                esConfirmar -> MaterialTheme.colorScheme.surfaceVariant
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Text(
                                    tecla,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = when {
                                        esConfirmar && gramosCalculados > 0 -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Todo el flujo vive dentro del mismo Dialog para garantizar foco y toques correctos
    Dialog(
        onDismissRequest = { intentarSalir() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { intentarSalir() }

        // ── Pantalla de éxito / comprobante ────────────────────────────────
        exitoVenta?.let { (items, _) ->
            PantallaExitoAnotacion(
                nombreCliente = "",
                nombreLocal = nombreLocal,
                items = items,
                tipo = TipoMovimiento.VENTA,
                onListo = { exitoVenta = null; if (descartarAlListo) onDismiss() }
            )
            return@Dialog
        }
        exitoAnotacion?.let { (nombre, items, tipo) ->
            PantallaExitoAnotacion(
                nombreCliente = nombre,
                nombreLocal = nombreLocal,
                items = items,
                tipo = tipo,
                onListo = { exitoAnotacion = null; if (descartarAlListo) onDismiss() }
            )
            return@Dialog
        }

        // ── Pantalla confirmar ──────────────────────────────────────────────
        if (mostrarConfirmar) {
            PantallaConfirmar(
                cliente = carrito.clienteSeleccionado,
                clientes = clientes,
                busquedaCliente = carrito.busquedaCliente,
                onBusquedaChanged = { q -> updateCarrito { copy(busquedaCliente = q, mostrarSugerencias = q.isNotBlank()) } },
                onClienteSeleccionado = { c -> updateCarrito { copy(clienteSeleccionado = c, busquedaCliente = "", mostrarSugerencias = false) } },
                onLimpiarCliente = { updateCarrito { copy(clienteSeleccionado = null, busquedaCliente = "", mostrarSugerencias = false) } },
                items = carrito.items,
                tipo = if (carrito.modo == ModoManual.VENDER) com.kosking.app.modelo.TipoMovimiento.VENTA else com.kosking.app.modelo.TipoMovimiento.CARGO,
                cargando = cargando,
                onTipoChanged = { nuevoTipo ->
                    updateCarrito {
                        copy(
                            modo = if (nuevoTipo == com.kosking.app.modelo.TipoMovimiento.VENTA) ModoManual.VENDER else ModoManual.ANOTAR,
                            clienteSeleccionado = if (nuevoTipo == com.kosking.app.modelo.TipoMovimiento.VENTA) null else clienteSeleccionado,
                            busquedaCliente = ""
                        )
                    }
                },
                onConfirmar = {
                    if (carrito.modo == ModoManual.VENDER) {
                        val itemsConfirmados = carrito.items
                        onConfirmarVenta(itemsConfirmados, {
                            mostrarConfirmar = false
                            val total = itemsConfirmados.sumOf { it.precio * it.cantidad }
                            if (carritos.size > 1) {
                                val idx = carritoActivoIdx
                                carritos = carritos.filterIndexed { i, _ -> i != idx }
                                carritoActivoIdx = minOf(idx, carritos.size - 1)
                                descartarAlListo = false
                            } else {
                                descartarAlListo = true
                            }
                            exitoVenta = itemsConfirmados to total
                        }, onErr)
                    } else {
                        val cliente = carrito.clienteSeleccionado ?: return@PantallaConfirmar
                        val itemsConfirmados = carrito.items
                        onConfirmarAnotacion(cliente.id, itemsConfirmados, {
                            mostrarConfirmar = false
                            if (carritos.size > 1) {
                                val idx = carritoActivoIdx
                                carritos = carritos.filterIndexed { i, _ -> i != idx }
                                carritoActivoIdx = minOf(idx, carritos.size - 1)
                                descartarAlListo = false
                            } else {
                                descartarAlListo = true
                            }
                            exitoAnotacion = Triple(cliente.nombre, itemsConfirmados, TipoMovimiento.CARGO)
                        }, onErr)
                    }
                },
                onCancelar = { mostrarConfirmar = false }
            )
            return@Dialog
        }

        // ── Pantalla principal: selección de productos ──────────────────────
        Scaffold(
            contentWindowInsets = WindowInsets.systemBars,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            carritos.forEachIndexed { idx, c ->
                                val esActivo = idx == carritoActivoIdx
                                val cantItems = c.items.sumOf { it.cantidad }
                                Surface(
                                    onClick = { carritoActivoIdx = idx },
                                    shape = RoundedCornerShape(50),
                                    color = if (esActivo) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            "Cliente ${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (esActivo) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (cantItems > 0) Text(
                                            "·$cantItems",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (esActivo) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                        if (esActivo && carritos.size > 1) Icon(
                                            Icons.Default.Close, null,
                                            Modifier.size(12.dp).clickable {
                                                carritos = carritos.filterIndexed { i, _ -> i != idx }
                                                carritoActivoIdx = minOf(carritoActivoIdx, carritos.size - 1)
                                            },
                                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                            if (carritos.size < 2) {
                                Surface(
                                    onClick = {
                                        val newId = (carritos.maxOf { it.id }) + 1
                                        carritos = carritos + CarritoManual(id = newId, modo = carrito.modo)
                                        carritoActivoIdx = carritos.size - 1
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { intentarSalir() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                        }
                    }
                )
            },
            bottomBar = {
                val total = carrito.items.sumOf { it.precio * it.cantidad }
                val puedeConfirmar = carrito.items.isNotEmpty()
                Surface(shadowElevation = 8.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { mostrarConfirmar = true },
                            enabled = puedeConfirmar && !cargando,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                "Continuar",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "$${"%.0f".format(total)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (total > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {

                Column(modifier = Modifier.fillMaxSize()) {

                    // ── Catálogo: chips de categorías + grilla de productos ──
                    Column(modifier = Modifier.weight(1f)) {
                        val chipListState = rememberLazyListState()
                        val todasLasCategorias = remember(nombresCategoria) { listOf(null) + nombresCategoria }
                        val filaArriba = remember(todasLasCategorias) {
                            todasLasCategorias.filterIndexed { i, _ -> i % 2 == 0 }
                        }
                        val filaAbajo = remember(todasLasCategorias) {
                            todasLasCategorias.filterIndexed { i, _ -> i % 2 == 1 }
                        }
                        val columnas = remember(filaArriba, filaAbajo) {
                            filaArriba.mapIndexed { i, top -> top to filaAbajo.getOrNull(i) }
                        }
                        val idxSeleccionado = remember(carrito.categoriaSeleccionada, todasLasCategorias) {
                            (todasLasCategorias.indexOf(carrito.categoriaSeleccionada).coerceAtLeast(0)) / 2
                        }
                        LaunchedEffect(idxSeleccionado) {
                            chipListState.animateScrollToItem(idxSeleccionado)
                        }
                        LazyRow(
                            state = chipListState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(columnas) { (top, bottom) ->
                                Column(
                                    modifier = Modifier.width(IntrinsicSize.Max),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    FilterChip(
                                        selected = carrito.categoriaSeleccionada == top,
                                        onClick = { updateCarrito { copy(categoriaSeleccionada = top) } },
                                        label = { Text(top ?: "Todos", style = MaterialTheme.typography.labelMedium) },
                                        modifier = Modifier.fillMaxWidth().height(28.dp)
                                    )
                                    if (bottom != null) {
                                        FilterChip(
                                            selected = carrito.categoriaSeleccionada == bottom,
                                            onClick = { updateCarrito { copy(categoriaSeleccionada = bottom) } },
                                            label = { Text(bottom, style = MaterialTheme.typography.labelMedium) },
                                            modifier = Modifier.fillMaxWidth().height(28.dp)
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(productosFiltrados, key = { it.id }) { prod ->
                                val cant = carrito.items.firstOrNull { it.productoId == prod.id }?.cantidad ?: 0
                                ProductoManualCard(prod = prod, cantEnCarrito = cant, onClick = { agregar(prod) })
                            }
                        }
                    }

                    HorizontalDivider()

                    // ── Remito fijo (3 filas) ──
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 16.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Producto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("Cant.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(36.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(60.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        HorizontalDivider()
                        val FILAS_FIJAS = 3
                        val totalLineas = maxOf(FILAS_FIJAS, carrito.items.size)
                        LazyColumn(modifier = Modifier.heightIn(max = (44 * FILAS_FIJAS).dp)) {
                                items(totalLineas) { i ->
                                    val item = carrito.items.getOrNull(i)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        if (item != null) {
                                            Text(
                                                item.nombre,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp)
                                            )
                                            val itemIdx = carrito.items.indexOf(item)
                                            if (item.gramos > 0) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.width(56.dp),
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    IconButton(
                                                        onClick = {
                                                            updateCarrito {
                                                                copy(items = items.filterIndexed { j, _ -> j != itemIdx })
                                                            }
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    ) {
                                                        Icon(Icons.Default.Delete, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.error)
                                                    }
                                                    Text(
                                                        "${item.gramos}g",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier
                                                            .padding(horizontal = 2.dp)
                                                            .clickable {
                                                                val prod = productos.find { it.id == item.productoId }
                                                                if (prod != null) { gramosTexto = "${item.gramos}"; productoParaGramos = prod }
                                                            }
                                                    )
                                                }
                                            } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.width(36.dp),
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        updateCarrito {
                                                            if (item.cantidad <= 1)
                                                                copy(items = items.filterIndexed { j, _ -> j != itemIdx })
                                                            else
                                                                copy(items = items.mapIndexed { j, it ->
                                                                    if (j == itemIdx) it.copy(cantidad = it.cantidad - 1) else it
                                                                })
                                                        }
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                ) {
                                                    Icon(
                                                        if (item.cantidad <= 1) Icons.Default.Delete
                                                        else Icons.Default.Remove,
                                                        null,
                                                        Modifier.size(12.dp),
                                                        tint = if (item.cantidad <= 1) MaterialTheme.colorScheme.error
                                                               else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    "${item.cantidad}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 2.dp)
                                                )
                                            }
                                            } // end else
                                            Text(
                                                "$${"%.0f".format(item.precio * item.cantidad)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.width(56.dp),
                                                textAlign = androidx.compose.ui.text.style.TextAlign.End
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                    )
                                }
                        }
                    }
                }

            }
        }
    }
}

/** Acepta gramos enteros ("350") o formato balanza ("0,350" / "0.350" / "1.250"). */
private fun parsearGramos(texto: String): Int {
    val normalizado = texto.trim().replace(',', '.')
    val valor = normalizado.toDoubleOrNull() ?: return 0
    return if (valor in 0.001..9.999) (valor * 1000).roundToInt()
    else valor.toInt()
}

@Composable
private fun ProductoManualCard(
    prod: Producto,
    cantEnCarrito: Int,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (cantEnCarrito > 0) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (prod.imagenUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(prod.imagenUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Default.ShoppingCart, null,
                        Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
                if (cantEnCarrito > 0) {
                    Badge(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                        Text("$cantEnCarrito")
                    }
                }
                if (prod.esPorPeso) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text("⚖", style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    prod.nombre,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (prod.detalle.isNotBlank()) {
                    Text(
                        prod.detalle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    if (prod.ultimoPrecio > 0) "$${"%.0f".format(if (prod.esPorPeso) prod.ultimoPrecio * 10 else prod.ultimoPrecio)}${if (prod.esPorPeso) "/kg" else ""}" else "—",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (cantEnCarrito > 0) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
