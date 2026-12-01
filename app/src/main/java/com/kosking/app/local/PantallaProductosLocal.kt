package com.kosking.app.local

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaProductosLocal(
    onVolver: () -> Unit,
    vm: LocalViewModel = viewModel()
) {
    val productos by vm.productos.collectAsState()
    var mostrarAgregar by remember { mutableStateOf(false) }
    var productoEditar by remember { mutableStateOf<ProductoLocal?>(null) }
    var busqueda by remember { mutableStateOf("") }

    val productosFiltrados = remember(productos, busqueda) {
        if (busqueda.isBlank()) productos
        else productos.filter { it.nombre.contains(busqueda, ignoreCase = true) }
    }

    if (mostrarAgregar || productoEditar != null) {
        DialogProductoLocal(
            productoInicial = productoEditar,
            onGuardar = { nombre, precio, detalle ->
                if (productoEditar != null) {
                    vm.actualizarProducto(productoEditar!!, nombre, precio, detalle)
                } else {
                    vm.guardarProducto(nombre, precio, detalle = detalle)
                }
                mostrarAgregar = false
                productoEditar = null
            },
            onDismiss = { mostrarAgregar = false; productoEditar = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis productos") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { mostrarAgregar = true }) {
                Icon(Icons.Default.Add, "Agregar producto")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (productos.isNotEmpty()) {
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    placeholder = { Text("Buscar producto…") },
                    leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (busqueda.isNotEmpty()) IconButton(onClick = { busqueda = "" }) {
                            Icon(Icons.Default.Close, null, Modifier.size(16.dp))
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (productosFiltrados.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(Icons.Default.Inventory2, null, Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        Text("Sin productos todavía",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Agregá productos con el botón + para después escanearlos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(productosFiltrados, key = { it.id }) { producto ->
                        ListItem(
                            headlineContent = {
                                Text(producto.nombre, fontWeight = FontWeight.Medium)
                            },
                            supportingContent = {
                                if (producto.detalle.isNotBlank())
                                    Text(producto.detalle, style = MaterialTheme.typography.bodySmall)
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "$${"%.0f".format(producto.precio)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(onClick = { productoEditar = producto }) {
                                        Icon(Icons.Default.Edit, "Editar",
                                            Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { vm.eliminarProducto(producto) }) {
                                        Icon(Icons.Default.DeleteOutline, "Eliminar",
                                            Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            },
                            leadingContent = {
                                if (producto.codigoBarras.isNotBlank()) {
                                    Icon(Icons.Default.QrCode, null, Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                }
                            },
                            modifier = Modifier
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun DialogProductoLocal(
    productoInicial: ProductoLocal? = null,
    codigoBarrasInicial: String = "",
    nombreInicial: String = "",
    onGuardar: (nombre: String, precio: Double, detalle: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nombre by remember { mutableStateOf(productoInicial?.nombre ?: nombreInicial) }
    var precio by remember { mutableStateOf(productoInicial?.precio?.let { "%.0f".format(it) } ?: "") }
    var detalle by remember { mutableStateOf(productoInicial?.detalle ?: "") }

    val precioValido = precio.toDoubleOrNull()?.let { it > 0 } == true
    val formularioValido = nombre.isNotBlank() && precioValido

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (productoInicial != null) "Editar producto" else "Agregar producto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (codigoBarrasInicial.isNotBlank()) {
                    Text("Código: $codigoBarrasInicial",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = precio,
                    onValueChange = { precio = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Precio $") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = detalle,
                    onValueChange = { detalle = it },
                    label = { Text("Detalle (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGuardar(nombre, precio.toDouble(), detalle) },
                enabled = formularioValido
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
