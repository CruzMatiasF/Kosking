package com.kosking.app.feature.kiosco.tabs

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kosking.app.datos.CatalogoRepository
import com.kosking.app.datos.ItemCatalogo
import com.kosking.app.datos.OpenFoodFactsRepository
import com.kosking.app.modelo.CategoriaLocal
import com.kosking.app.modelo.Producto
import com.kosking.app.modelo.esPorPeso
import com.kosking.app.scanner.components.ScannerDialog
import com.kosking.app.util.filtrarDecimal
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.rememberCoroutineScope
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DialogProducto(
    producto: Producto?,
    categorias: List<CategoriaLocal>,
    cargando: Boolean,
    productosExistentes: List<Producto> = emptyList(),
    onBuscarGlobal: suspend (String) -> List<String> = { emptyList() },
    onGuardar: (nombre: String, precio: Double, categoria: String, imagenUri: Uri?, codigoBarras: String, detalle: String, unidadVenta: String) -> Unit,
    onEditarProducto: ((Producto) -> Unit)? = null,
    resultadoGuardado: Boolean? = null,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        PantallaProducto(
            producto = producto,
            categorias = categorias,
            cargando = cargando,
            productosExistentes = productosExistentes,
            onBuscarGlobal = onBuscarGlobal,
            onGuardar = onGuardar,
            onEditarProducto = onEditarProducto,
            resultadoGuardado = resultadoGuardado,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PantallaProducto(
    producto: Producto?,
    categorias: List<CategoriaLocal>,
    cargando: Boolean,
    productosExistentes: List<Producto> = emptyList(),
    onBuscarGlobal: suspend (String) -> List<String>,
    onGuardar: (nombre: String, precio: Double, categoria: String, imagenUri: Uri?, codigoBarras: String, detalle: String, unidadVenta: String) -> Unit,
    onEditarProducto: ((Producto) -> Unit)? = null,
    resultadoGuardado: Boolean? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val esEdicion = producto != null
    val scope = rememberCoroutineScope()

    var nombre by remember(producto) { mutableStateOf(producto?.nombre ?: "") }
    var precioTexto by remember(producto) { mutableStateOf(
        if (producto != null && producto.ultimoPrecio > 0)
            "%.0f".format(if (producto.esPorPeso) producto.ultimoPrecio * 10.0 else producto.ultimoPrecio)
        else ""
    ) }
    var categoria by remember(producto) { mutableStateOf(producto?.categoria ?: "") }
    var detalle by remember(producto) { mutableStateOf(producto?.detalle ?: "") }
    var codigoBarras by remember(producto) { mutableStateOf(producto?.codigoBarras ?: "") }
    var unidadVenta by remember(producto) { mutableStateOf(producto?.unidadVenta ?: "") }
    var busqueda by remember { mutableStateOf(producto?.nombre ?: "") }
    var mostrarSugerencias by remember { mutableStateOf(false) }
    var sugerencias by remember { mutableStateOf(emptyList<ItemCatalogo>()) }
    var imagenUri by remember { mutableStateOf<Uri?>(null) }
    var mostrarOpcionesImagen by remember { mutableStateOf(false) }
    var mostrarEscanerCodigo by remember { mutableStateOf(false) }
    var productoDuplicado by remember { mutableStateOf<Producto?>(null) }
    var buscandoOpenFood by remember { mutableStateOf(false) }
    var vioDeOpenFood by remember { mutableStateOf(false) }

    val pickerGaleria = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) imagenUri = uri
    }
    val pickerCamara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            // Guardamos el bitmap como archivo temporal y obtenemos su Uri
            val file = File(context.cacheDir, "producto_foto_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            imagenUri = Uri.fromFile(file)
        }
    }

    LaunchedEffect(busqueda) {
        // Si parece código de barras (8+ dígitos), buscar en OpenFoodFacts
        val esCodigo = busqueda.length >= 8 && busqueda.all { it.isDigit() }
        if (esCodigo) {
            sugerencias = emptyList()
            mostrarSugerencias = false
            delay(600) // esperar a que terminen de escribir
            if (busqueda.length < 8 || !busqueda.all { it.isDigit() }) return@LaunchedEffect
            val existente = productosExistentes.firstOrNull { it.codigoBarras == busqueda && it.id != producto?.id }
            if (existente != null) {
                productoDuplicado = existente
            } else {
                codigoBarras = busqueda
                buscandoOpenFood = true
                val ext = withTimeoutOrNull(3000) {
                    try { OpenFoodFactsRepository.buscarPorCodigo(busqueda) } catch (_: Exception) { null }
                }
                if (ext != null) {
                    nombre = ext.nombre
                    vioDeOpenFood = true
                    if (ext.detalle.isNotBlank()) detalle = ext.detalle
                    if (ext.categoria.isNotBlank()) categoria = ext.categoria
                }
                buscandoOpenFood = false
            }
            return@LaunchedEffect
        }
        if (busqueda.length < 2) { sugerencias = emptyList(); mostrarSugerencias = false; return@LaunchedEffect }
        delay(300)
        // Mostrar catálogo rápido primero
        val delCatalogo = CatalogoRepository.buscar(context, busqueda)
        if (delCatalogo.isNotEmpty()) {
            sugerencias = delCatalogo.take(10)
            mostrarSugerencias = true
        }
        // Luego OpenFoodFacts y global en paralelo
        buscandoOpenFood = true
        coroutineScope {
            val openDeferred = async {
                withTimeoutOrNull(2500) {
                    try {
                        OpenFoodFactsRepository.buscarPorTexto(busqueda).map {
                            val nombreCompleto = it.nombre + if (it.detalle.isNotBlank()) " ${it.detalle}" else ""
                            ItemCatalogo(nombreCompleto, it.categoria, it.codigoBarras)
                        }
                    } catch (e: Exception) { null }
                } ?: emptyList()
            }
            val globalDeferred = async {
                withTimeoutOrNull(2500) {
                    try { onBuscarGlobal(busqueda) } catch (e: Exception) { null }
                } ?: emptyList()
            }
            val resultadosOpen = openDeferred.await()
            val globalNombres = globalDeferred.await()

            val codigosOpen = resultadosOpen.filter { it.codigoBarras.isNotBlank() }
            // Deduplicar catálogo: primero por código (exacto), luego por nombre normalizado
            val codigosEnOpen = codigosOpen.map { it.codigoBarras }.toSet()
            val nombresNormOpen = codigosOpen.map { CatalogoRepository.normalizar(it.nombre) }.toSet()
            val catalogoFiltrado = delCatalogo.filter { item ->
                val tieneCodigo = item.codigoBarras.isNotBlank()
                if (tieneCodigo) item.codigoBarras !in codigosEnOpen
                else CatalogoRepository.normalizar(item.nombre) !in nombresNormOpen
            }
            val nombresYaCubiertos = (catalogoFiltrado + codigosOpen).map { CatalogoRepository.normalizar(it.nombre) }.toSet()
            val openSinCodigo = resultadosOpen.filter { it.codigoBarras.isBlank() && CatalogoRepository.normalizar(it.nombre) !in nombresYaCubiertos }
            val nombresFinales = (nombresYaCubiertos + openSinCodigo.map { CatalogoRepository.normalizar(it.nombre) }).toSet()
            val delGlobal = globalNombres
                .filter { CatalogoRepository.normalizar(it) !in nombresFinales }
                .map { ItemCatalogo(it, "otros kioscos") }

            sugerencias = (codigosOpen + catalogoFiltrado + openSinCodigo + delGlobal).take(10)
            mostrarSugerencias = sugerencias.isNotEmpty()
        }
        buscandoOpenFood = false
    }

    val precioDouble = run {
        val raw = precioTexto.toDoubleOrNull() ?: 0.0
        if (unidadVenta == "kg") raw / 10.0 else raw
    }
    val puedeGuardar = nombre.isNotBlank() && !cargando

    val precioOriginal = if (producto != null && producto.ultimoPrecio > 0)
        "%.0f".format(if (producto.esPorPeso) producto.ultimoPrecio * 10.0 else producto.ultimoPrecio)
    else ""
    val hayCambios = nombre != (producto?.nombre ?: "") ||
        precioTexto != precioOriginal ||
        categoria != (producto?.categoria ?: "") ||
        codigoBarras != (producto?.codigoBarras ?: "") ||
        detalle != (producto?.detalle ?: "") ||
        unidadVenta != (producto?.unidadVenta ?: "") ||
        imagenUri != null

    var mostrarDialogDescartar by remember { mutableStateOf(false) }

    BackHandler(enabled = hayCambios) { mostrarDialogDescartar = true }

    if (mostrarDialogDescartar) {
        AlertDialog(
            onDismissRequest = { mostrarDialogDescartar = false },
            title = { Text("¿Descartar cambios?") },
            text = { Text("Tenés cambios sin guardar.") },
            confirmButton = {
                Button(onClick = { onGuardar(nombre.trim(), precioDouble, categoria, imagenUri, codigoBarras.trim(), detalle.trim(), unidadVenta) }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogDescartar = false; onDismiss() }) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (mostrarOpcionesImagen) {
        AlertDialog(
            onDismissRequest = { mostrarOpcionesImagen = false },
            title = { Text("Imagen del producto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ListItem(
                        headlineContent = { Text("Elegir de galería") },
                        leadingContent = { Icon(Icons.Default.PhotoLibrary, null) },
                        modifier = Modifier.clickable { mostrarOpcionesImagen = false; pickerGaleria.launch("image/*") }
                    )
                    ListItem(
                        headlineContent = { Text("Tomar foto") },
                        leadingContent = { Icon(Icons.Default.CameraAlt, null) },
                        modifier = Modifier.clickable { mostrarOpcionesImagen = false; pickerCamara.launch(null) }
                    )
                    if (imagenUri != null || producto?.imagenUrl?.isNotBlank() == true) {
                        ListItem(
                            headlineContent = { Text("Quitar imagen", color = MaterialTheme.colorScheme.error) },
                            leadingContent = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            modifier = Modifier.clickable { mostrarOpcionesImagen = false; imagenUri = Uri.EMPTY }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarOpcionesImagen = false }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = { Text(if (esEdicion) "Editar producto" else "Nuevo producto") },
                navigationIcon = {
                    IconButton(onClick = { if (hayCambios) mostrarDialogDescartar = true else onDismiss() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cancelar")
                    }
                }
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val colorBoton = when (resultadoGuardado) {
                    true -> MaterialTheme.colorScheme.tertiary
                    false -> MaterialTheme.colorScheme.error
                    null -> MaterialTheme.colorScheme.primary
                }
                Button(
                    onClick = {
                        val nombreFinal = nombre.trim()
                        val codigoFinal = codigoBarras.trim()
                        if (vioDeOpenFood) {
                            scope.launch {
                                CatalogoRepository.guardarDesdeEscaneo(nombreFinal, categoria, codigoFinal)
                            }
                        }
                        onGuardar(nombreFinal, precioDouble, categoria, imagenUri, codigoFinal, detalle.trim(), unidadVenta)
                    },
                    enabled = puedeGuardar && resultadoGuardado == null,
                    colors = ButtonDefaults.buttonColors(containerColor = colorBoton),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (cargando) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(
                            when (resultadoGuardado) {
                                true -> "Guardado"
                                false -> "No se pudo guardar"
                                null -> "Guardar"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // ── Nombre + botón cámara ─────────────────────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { v ->
                            busqueda = v
                            nombre = v
                            sugerencias = emptyList()
                            mostrarSugerencias = v.isNotBlank() && !v.all { it.isDigit() }
                        },
                        label = { Text("Nombre del producto") },
                        placeholder = { Text("Escribí o buscá") },
                        singleLine = true,
                        trailingIcon = {
                            if (nombre.isNotBlank() || busqueda.isNotBlank()) {
                                IconButton(onClick = { nombre = ""; busqueda = ""; codigoBarras = ""; mostrarSugerencias = false; vioDeOpenFood = false }) {
                                    Icon(Icons.Default.Close, null, Modifier.size(18.dp))
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = if (mostrarSugerencias && sugerencias.isNotEmpty())
                            RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
                        else RoundedCornerShape(14.dp)
                    )
                    FilledTonalIconButton(
                        onClick = { mostrarEscanerCodigo = true },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, "Escanear", Modifier.size(22.dp))
                    }
                }
                AnimatedVisibility(visible = buscandoOpenFood) {
                    Column {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                        Text(
                            "Buscando producto...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, start = 2.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = mostrarSugerencias && sugerencias.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(4.dp),
                        shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
                    ) {
                        sugerencias.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val partes = separarNombreYTamano(item.nombre)
                                        nombre = partes.first
                                        // No actualizar busqueda: evita re-disparar LaunchedEffect
                                        if (partes.second.isNotBlank()) detalle = partes.second
                                        if (item.categoria.isNotBlank()) categoria = item.categoria
                                        if (item.codigoBarras.isNotBlank()) {
                                            codigoBarras = item.codigoBarras
                                            vioDeOpenFood = true
                                        }
                                        mostrarSugerencias = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                if (item.categoria.isNotBlank()) {
                                    Text(
                                        item.categoria,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }

            // ── Categoría ─────────────────────────────────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Categoría", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (categoria.isNotBlank()) {
                    AssistChip(
                        onClick = {},
                        label = { Text(categoria) },
                        leadingIcon = { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) },
                        trailingIcon = {
                            Icon(
                                Icons.Default.Close, "Quitar",
                                Modifier.size(14.dp).clickable { categoria = "" }
                            )
                        }
                    )
                }
                val disponiblesCat = categorias.filter { it.nombre != categoria }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(disponiblesCat, key = { it.nombre }) { cat ->
                        SuggestionChip(
                            onClick = { categoria = cat.nombre },
                            label = { Text(cat.nombre, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }

            // ── Tamaño + Precio + Unidad en la misma fila ─────────────────
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (unidadVenta != "kg") {
                    OutlinedTextField(
                        value = detalle,
                        onValueChange = { detalle = it },
                        label = { Text("Tamaño") },
                        placeholder = { Text("500ml, 1L...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    OutlinedTextField(
                        value = precioTexto,
                        onValueChange = { precioTexto = it.filtrarDecimal() },
                        label = { Text(if (unidadVenta == "kg") "Precio por kg $" else "Precio $") },
                        placeholder = { Text(if (unidadVenta == "kg") "8000" else "1500") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    if (unidadVenta == "kg") {
                        val por100g = (precioTexto.toDoubleOrNull() ?: 0.0) / 10.0
                        if (por100g > 0) {
                            Text(
                                "= ${"%.0f".format(por100g)} cada 100g",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 14.dp)
                            )
                        }
                    }
                }
                // SegmentedButton unidad
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Unidad",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = unidadVenta == "",
                            onClick = { unidadVenta = "" },
                            shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp, topEnd = 0.dp, bottomEnd = 0.dp),
                            modifier = Modifier.height(52.dp)
                        ) { Text("× 1", style = MaterialTheme.typography.labelSmall) }
                        SegmentedButton(
                            selected = unidadVenta == "kg",
                            onClick = { unidadVenta = "kg" },
                            shape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 14.dp, bottomEnd = 14.dp),
                            modifier = Modifier.height(52.dp)
                        ) { Icon(Icons.Default.Scale, contentDescription = "Balanza", modifier = Modifier.size(18.dp)) }
                    }
                }
            }

            if (mostrarEscanerCodigo) {
                ScannerDialog(
                    onCodigo = { code ->
                        mostrarEscanerCodigo = false
                        val existente = productosExistentes.firstOrNull {
                            it.codigoBarras == code && it.id != producto?.id
                        }
                        if (existente != null) {
                            productoDuplicado = existente
                        } else {
                            codigoBarras = code
                            buscandoOpenFood = true
                            scope.launch {
                                val ext = withTimeoutOrNull(3000) {
                                    try { OpenFoodFactsRepository.buscarPorCodigo(code) } catch (_: Exception) { null }
                                }
                                if (ext != null) {
                                    nombre = ext.nombre
                                    busqueda = ext.nombre
                                    mostrarSugerencias = false
                                    vioDeOpenFood = true
                                    if (ext.detalle.isNotBlank()) detalle = ext.detalle
                                    if (ext.categoria.isNotBlank()) categoria = ext.categoria
                                }
                                buscandoOpenFood = false
                            }
                        }
                    },
                    onDismiss = { mostrarEscanerCodigo = false }
                )
            }

            if (productoDuplicado != null) {
                val dup = productoDuplicado!!
                AlertDialog(
                    onDismissRequest = { productoDuplicado = null },
                    icon = { Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.tertiary) },
                    title = { Text("Producto ya existe") },
                    text = {
                        Text("Ya tenés \"${dup.nombre}${if (dup.detalle.isNotBlank()) " ${dup.detalle}" else ""}\" con ese código de barras.")
                    },
                    confirmButton = {
                        if (onEditarProducto != null) {
                            Button(onClick = {
                                productoDuplicado = null
                                onEditarProducto(dup)
                            }) { Text("Ir a ese producto") }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            codigoBarras = dup.codigoBarras
                            productoDuplicado = null
                        }) { Text("Usar igual") }
                    }
                )
            }

            // ── Foto: recuadro punteado ───────────────────────────────────
            val imagenActual = imagenUri
            val urlExistente = producto?.imagenUrl?.takeIf { it.isNotBlank() }
            val mostrarImagen = imagenActual != null && imagenActual != Uri.EMPTY
            val mostrarUrlExistente = !mostrarImagen && imagenActual != Uri.EMPTY && urlExistente != null

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (mostrarImagen || mostrarUrlExistente) 140.dp else 100.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (mostrarImagen || mostrarUrlExistente)
                            Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                        else
                            Modifier.border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                    )
                    .clickable { mostrarOpcionesImagen = true },
                contentAlignment = Alignment.Center
            ) {
                when {
                    mostrarImagen -> AsyncImage(
                        model = ImageRequest.Builder(context).data(imagenActual).crossfade(true).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    mostrarUrlExistente -> AsyncImage(
                        model = ImageRequest.Builder(context).data(urlExistente).crossfade(true).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AddAPhoto, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Tocar para agregar foto", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Opcional", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                    }
                }
                if (mostrarImagen || mostrarUrlExistente) {
                    Box(
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                            .size(28.dp).clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Edit, "Cambiar foto", Modifier.size(14.dp))
                    }
                }
            }

            // ── Código de barras ──────────────────────────────────────────
            OutlinedTextField(
                value = codigoBarras,
                onValueChange = {},
                label = { Text("Código de barras") },
                placeholder = { Text("Se carga al buscar o escanear") },
                singleLine = true,
                readOnly = true,
                leadingIcon = { Icon(Icons.Default.QrCode, null, Modifier.size(18.dp)) },
                trailingIcon = {
                    if (codigoBarras.isNotBlank()) {
                        IconButton(onClick = { codigoBarras = "" }) {
                            Icon(Icons.Default.Close, null, Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

        }
    }
}

// "Coca Cola 500ml" → Pair("Coca Cola", "500ml")
// "Arroz Gallo Largo Fino 500g" → Pair("Arroz Gallo Largo Fino", "500g")
// "Pan lactal Bimbo Blanco" → Pair("Pan lactal Bimbo Blanco", "")
private fun separarNombreYTamano(nombreCompleto: String): Pair<String, String> {
    val regex = Regex("""(\d+(?:[.,]\d+)?\s*(?:ml|ML|l|L|g|G|kg|KG|gr|GR|cc|CC|lt|LT|x\d+))$""")
    val match = regex.find(nombreCompleto.trim())
    return if (match != null) {
        val tamano = match.value.trim()
        val nombre = nombreCompleto.removeSuffix(tamano).trim()
        Pair(nombre, tamano)
    } else {
        Pair(nombreCompleto.trim(), "")
    }
}
