package com.kosking.app.feature.kiosco.tabs

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kosking.app.datos.CatalogoRepository
import com.kosking.app.datos.OpenFoodFactsRepository
import kotlinx.coroutines.Job
import com.kosking.app.dueno.DuenoViewModel
import kotlinx.coroutines.launch
import com.kosking.app.modelo.CategoriaLocal
import com.kosking.app.modelo.Producto
import com.kosking.app.scanner.components.ScannerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabProductos(
    productos: List<Producto>,
    cargando: Boolean,
    modifier: Modifier = Modifier,
    mostrarHeader: Boolean = true,
    mostrarDialogExterno: Boolean = false,
    onDismissDialogExterno: () -> Unit = {},
    onBuscarGlobal: suspend (String) -> List<String> = { emptyList() },
    esEmpleado: Boolean = false,
    vm: DuenoViewModel? = null,
    onGuardar: (nombre: String, precio: Double, categoria: String, productoId: String?, imagenUri: Uri?, codigoBarras: String, detalle: String, unidadVenta: String, onExito: () -> Unit) -> Unit,
    onEliminar: (Producto) -> Unit,
    onVolver: (() -> Unit)? = null
) {
    var categorias by remember { mutableStateOf<List<CategoriaLocal>>(emptyList()) }
    LaunchedEffect(vm) {
        vm?.localData?.collect { local ->
            categorias = local?.categorias ?: emptyList()
        }
    }
    var mostrarCategorias by remember { mutableStateOf(false) }

    if (mostrarCategorias) {
        PantallaCategorias(
            categorias = categorias,
            onGuardar = { nombre, oldNombre -> vm?.guardarCategoria(nombre, oldNombre) },
            onEliminar = { vm?.eliminarCategoria(it) },
            onVolver = { mostrarCategorias = false }
        )
        return
    }

    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    var mostrarDialog by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Producto?>(null) }
    var mostrarEscanerProducto by remember { mutableStateOf(false) }
    var codigoEscaneado by remember { mutableStateOf("") }
    var nombreEscaneado by remember { mutableStateOf("") }
    var detalleEscaneado by remember { mutableStateOf("") }
    var buscandoExterno by remember { mutableStateOf(false) }
    var busquedaExternaJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(mostrarDialogExterno) {
        if (mostrarDialogExterno) { editando = null; mostrarDialog = true }
    }
    LaunchedEffect(mostrarDialog) {
        if (!mostrarDialog && mostrarDialogExterno) onDismissDialogExterno()
    }
    var mostrarConfirmarEliminar by remember { mutableStateOf<Producto?>(null) }
    var busqueda by remember { mutableStateOf("") }
    val productosFiltrados = remember(productos, busqueda) {
        if (busqueda.isBlank()) productos
        else productos.filter { it.nombre.contains(busqueda, ignoreCase = true) }
    }

    // Agrupar por categoría: productos sin categoría van a "Otros" al final
    val secciones: List<Pair<String, List<Producto>>> = remember(productos) {
        val conCategoria = productos
            .filter { it.categoria.isNotBlank() }
            .groupBy { it.categoria }
            .entries
            .sortedBy { it.key }
            .map { it.key to it.value }
        val sinCategoria = productos.filter { it.categoria.isBlank() }
        if (sinCategoria.isEmpty()) conCategoria
        else conCategoria + ("Otros" to sinCategoria)
    }

    LaunchedEffect(Unit) {
        try { CatalogoRepository.migrarSiVacio(context) } catch (_: Exception) {}
    }

    if (mostrarEscanerProducto) {
        ScannerDialog(
            onCodigo = { code ->
                mostrarEscanerProducto = false
                val encontrado = productos.firstOrNull { it.codigoBarras == code }
                if (encontrado != null) {
                    editando = encontrado
                    mostrarDialog = true
                } else {
                    codigoEscaneado = code
                    editando = null
                    buscandoExterno = true
                    busquedaExternaJob = scope.launch {
                        val ext = try { OpenFoodFactsRepository.buscarPorCodigo(code) } catch (_: Exception) { null }
                        nombreEscaneado = ext?.nombre ?: ""
                        detalleEscaneado = ext?.detalle ?: ""
                        buscandoExterno = false
                        mostrarDialog = true
                    }
                }
            },
            onDismiss = { mostrarEscanerProducto = false }
        )
    }

    if (buscandoExterno) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Buscando producto...") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    busquedaExternaJob?.cancel()
                    buscandoExterno = false
                    codigoEscaneado = ""
                }) { Text("Cancelar") }
            }
        )
    }

    if (mostrarDialog) {
        DialogProducto(
            producto = editando,
            categorias = categorias,
            cargando = cargando,
            codigoInicial = if (editando == null) codigoEscaneado else "",
            nombreInicial = if (editando == null) nombreEscaneado else "",
            detalleInicial = if (editando == null) detalleEscaneado else "",
            onBuscarGlobal = onBuscarGlobal,
            onGuardar = { nombre, precio, categoria, imagenUri, codigoBarras, detalle, unidadVenta ->
                onGuardar(nombre, precio, categoria, editando?.id, imagenUri, codigoBarras, detalle, unidadVenta) {
                    mostrarDialog = false
                    editando = null
                    codigoEscaneado = ""
                    nombreEscaneado = ""
                    detalleEscaneado = ""
                }
            },
            onDismiss = {
                mostrarDialog = false
                editando = null
                codigoEscaneado = ""
                nombreEscaneado = ""
                detalleEscaneado = ""
            }
        )
    }

    mostrarConfirmarEliminar?.let { prod ->
        AlertDialog(
            onDismissRequest = { mostrarConfirmarEliminar = null },
            title = { Text("Eliminar producto") },
            text = { Text("¿Eliminar \"${prod.nombre}\"? No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { onEliminar(prod); mostrarConfirmarEliminar = null }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmarEliminar = null }) { Text("Cancelar") }
            }
        )
    }

    if (onVolver != null) BackHandler(onBack = onVolver)

    Column(modifier.fillMaxSize()) {
        // Header con botón agregar
        if (mostrarHeader) Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onVolver != null) {
                    IconButton(onClick = onVolver, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    Spacer(Modifier.width(4.dp))
                }
            Column {
                Text(
                    "Productos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (productos.isEmpty()) "Todavía no hay productos"
                    else "${productos.size} producto${if (productos.size != 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            } // cierre Row interno
            if (!esEmpleado) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { mostrarCategorias = true }) {
                        Text("Categorías", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedIconButton(
                        onClick = { mostrarEscanerProducto = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, "Escanear", Modifier.size(20.dp))
                    }
                    Button(
                        onClick = { editando = null; codigoEscaneado = ""; mostrarDialog = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nuevo")
                    }
                }
            }
        }

        if (productos.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Search, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    decorationBox = { inner ->
                        Box {
                            if (busqueda.isEmpty()) Text("Buscar producto", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            inner()
                        }
                    }
                )
                if (busqueda.isNotEmpty()) {
                    Icon(Icons.Default.Close, "Limpiar", Modifier.size(16.dp).clickable { busqueda = "" },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        HorizontalDivider()

        when {
            productos.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Storefront,
                            null,
                            Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (esEmpleado) "Sin productos cargados" else "Cargá los productos de tu local",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (esEmpleado) "El dueño todavía no cargó productos al catálogo."
                            else "Al anotar vas a ver los productos acá y solo tenés que tocarlos. No hace falta escribir ni el precio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!esEmpleado) {
                            Button(onClick = { editando = null; mostrarDialog = true }) {
                                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Agregar primer producto")
                            }
                        }
                    }
                }
            }

            busqueda.isNotBlank() && productosFiltrados.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(Icons.Default.SearchOff, null, Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        Text("No encontramos \"$busqueda\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center)
                        TextButton(onClick = { busqueda = "" }) { Text("Limpiar búsqueda") }
                    }
                }
            }

            // Búsqueda activa: lista plana vertical
            busqueda.isNotBlank() -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(productosFiltrados, key = { it.id }) { prod ->
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 2 }
                        ) {
                            ProductoListItem(
                                prod = prod,
                                esEmpleado = esEmpleado,
                                onEditar = { editando = prod; mostrarDialog = true },
                                onEliminar = { mostrarConfirmarEliminar = prod },
                                onGuardarPrecio = { nuevoPrecio ->
                                    onGuardar(prod.nombre, nuevoPrecio, prod.categoria, prod.id, null, prod.codigoBarras, prod.detalle, prod.unidadVenta) {}
                                }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }

            // Sin búsqueda: secciones por categoría con scroll horizontal
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    secciones.forEach { (categoria, prods) ->
                        item(key = "header_$categoria") {
                            Text(
                                categoria.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp)
                            )
                        }
                        item(key = "row_$categoria") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(prods, key = { it.id }) { prod ->
                                    ProductoCard(
                                        prod = prod,
                                        esEmpleado = esEmpleado,
                                        onEditar = { editando = prod; mostrarDialog = true },
                                        onEliminar = { onEliminar(prod) },
                                        onGuardarPrecio = { nuevoPrecio ->
                                            onGuardar(prod.nombre, nuevoPrecio, prod.categoria, prod.id, null, prod.codigoBarras, prod.detalle, prod.unidadVenta) {}
                                        }
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ProductoCard(
    prod: Producto,
    esEmpleado: Boolean = false,
    onEditar: () -> Unit,
    onEliminar: () -> Unit,
    onGuardarPrecio: (Double) -> Unit = {}
) {
    val context = LocalContext.current
    var pressed by remember { mutableStateOf(false) }
    var editandoPrecio by remember { mutableStateOf(false) }
    var mostrarEliminar by remember { mutableStateOf(false) }
    var precioTexto by remember(prod.ultimoPrecio) { mutableStateOf(if (prod.ultimoPrecio > 0) "%.0f".format(prod.ultimoPrecio) else "") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(editandoPrecio) { if (editandoPrecio) focusRequester.requestFocus() }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "scale"
    )
    Card(
        modifier = Modifier.width(140.dp).scale(scale),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().pointerInput(esEmpleado, editandoPrecio) {
                    detectTapGestures(
                        onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                        onTap = { if (!esEmpleado && !editandoPrecio) onEditar() },
                        onLongPress = { if (!esEmpleado) mostrarEliminar = true }
                    )
                }
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(90.dp)
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (prod.imagenUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(prod.imagenUrl).crossfade(true).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.AddAPhoto, null, Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    }
                }
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(prod.nombre, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (prod.detalle.isNotBlank()) {
                        Text(prod.detalle, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!esEmpleado && editandoPrecio) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("$", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            BasicTextField(
                                value = precioTexto,
                                onValueChange = { precioTexto = it.filter { c -> c.isDigit() || c == '.' } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                                    editandoPrecio = false
                                }),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                                decorationBox = { inner ->
                                    Box { if (precioTexto.isEmpty()) Text("0",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant); inner() }
                                }
                            )
                            IconButton(onClick = {
                                onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                                editandoPrecio = false
                            }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Check, "Guardar", Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else if (prod.ultimoPrecio > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("$${"%.0f".format(prod.ultimoPrecio)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                                modifier = if (!esEmpleado) Modifier.clickable { editandoPrecio = true } else Modifier)
                            if (!esEmpleado) {
                                Icon(Icons.Default.Edit, "Editar precio", Modifier.size(12.dp).clickable { editandoPrecio = true },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            }
                        }
                    } else if (!esEmpleado) {
                        Surface(onClick = onEditar, color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, null, Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer)
                                Text("Falta precio", style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            // ── Overlay de eliminar (long press) ──────────────────────────
            if (mostrarEliminar) {
                Box(
                    modifier = Modifier.matchParentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.65f))
                        .clickable { mostrarEliminar = false },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { onEliminar(); mostrarEliminar = false },
                            modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, "Eliminar",
                                Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.error)
                        }
                        Text("Eliminar", style = MaterialTheme.typography.labelSmall,
                            color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductoListItem(
    prod: Producto,
    esEmpleado: Boolean = false,
    onEditar: () -> Unit,
    onEliminar: () -> Unit,
    onGuardarPrecio: (Double) -> Unit = {}
) {
    val context = LocalContext.current
    var editandoPrecio by remember { mutableStateOf(false) }
    var precioTexto by remember(prod.ultimoPrecio) { mutableStateOf(if (prod.ultimoPrecio > 0) "%.0f".format(prod.ultimoPrecio) else "") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(editandoPrecio) { if (editandoPrecio) focusRequester.requestFocus() }
    ListItem(
        headlineContent = { Text(prod.nombre, fontWeight = FontWeight.Medium) },
        supportingContent = {
            Column {
                if (prod.detalle.isNotBlank()) {
                    Text(
                        prod.detalle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Usado ${prod.vecesUsado} ${if (prod.vecesUsado == 1) "vez" else "veces"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        leadingContent = if (prod.imagenUrl.isNotBlank()) ({
            AsyncImage(
                model = ImageRequest.Builder(context).data(prod.imagenUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
            )
        }) else ({
            Box(
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    prod.nombre.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }),
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!esEmpleado && editandoPrecio) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("$", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        BasicTextField(
                            value = precioTexto,
                            onValueChange = { precioTexto = it.filter { c -> c.isDigit() || c == '.' } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                                editandoPrecio = false
                            }),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.width(80.dp).focusRequester(focusRequester),
                            decorationBox = { inner ->
                                Box { if (precioTexto.isEmpty()) Text("0", style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant); inner() }
                            }
                        )
                        IconButton(onClick = {
                            onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                            editandoPrecio = false
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Check, "Guardar", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else if (prod.ultimoPrecio > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$${"%.0f".format(prod.ultimoPrecio)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = if (!esEmpleado) Modifier.clickable { editandoPrecio = true } else Modifier)
                        if (!esEmpleado) {
                            Icon(Icons.Default.Edit, "Editar precio",
                                Modifier.size(14.dp).clickable { editandoPrecio = true },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        }
                    }
                } else if (!esEmpleado) {
                    Surface(onClick = onEditar, color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text("Poner precio", style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        },
        modifier = if (esEmpleado) Modifier
        else Modifier
            .clickable(onClick = onEditar)
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onEliminar() })
            }
    )
}


