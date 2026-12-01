package com.kosking.app.local

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kosking.app.scanner.components.CamaraEscaner
import com.kosking.app.scanner.components.MarcaEscaner
import java.util.concurrent.atomic.AtomicBoolean

data class ItemCarritoLocal(
    val nombre: String,
    val precio: Double,
    var cantidad: Int = 1
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaEscanerLocal(
    onVolver: () -> Unit,
    vm: LocalViewModel = viewModel()
) {
    val context = LocalContext.current
    val cargando by vm.cargando.collectAsState()
    val productoEscaneado by vm.productoEscaneado.collectAsState()

    var permiso by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> permiso = granted }
    val yaDetecto = remember { AtomicBoolean(false) }
    var escaneoExitoso by remember { mutableStateOf(false) }

    // Carrito
    var carrito by remember { mutableStateOf<List<ItemCarritoLocal>>(emptyList()) }
    val total = carrito.sumOf { it.precio * it.cantidad }

    // Dialogs
    var mostrarDialogAgregar by remember { mutableStateOf(false) }
    var mostrarDialogManual by remember { mutableStateOf(false) }
    var codigoEscaneado by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        permiso = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!permiso) launcher.launch(Manifest.permission.CAMERA)
    }

    BackHandler { onVolver() }

    fun agregarAlCarrito(nombre: String, precio: Double) {
        carrito = carrito.toMutableList().also { list ->
            val idx = list.indexOfFirst { it.nombre.equals(nombre, ignoreCase = true) && it.precio == precio }
            if (idx >= 0) list[idx] = list[idx].copy(cantidad = list[idx].cantidad + 1)
            else list.add(ItemCarritoLocal(nombre, precio))
        }
        escaneoExitoso = true
    }

    fun onCodigo(codigo: String) {
        if (cargando) return
        codigoEscaneado = codigo
        vm.buscarPorCodigo(codigo) { local ->
            yaDetecto.set(true)
            if (local != null) {
                agregarAlCarrito(local.nombre, local.precio)
                yaDetecto.set(false)
            } else {
                mostrarDialogAgregar = true
            }
        }
    }

    // Diálogo: producto no encontrado → agregar al catálogo + al carrito
    if (mostrarDialogAgregar) {
        val escaneado = productoEscaneado
        if (escaneado != null) {
            var nombreD by remember { mutableStateOf(escaneado.nombreSugerido ?: "") }
            var precioD by remember { mutableStateOf("") }
            val precioValido = precioD.toDoubleOrNull()?.let { it > 0 } == true

            AlertDialog(
                onDismissRequest = { mostrarDialogAgregar = false; vm.limpiarEscaneado(); yaDetecto.set(false) },
                title = { Text("Producto no encontrado") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (escaneado.codigoBarras.isNotBlank())
                            Text("Código: ${escaneado.codigoBarras}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = nombreD,
                            onValueChange = { nombreD = it },
                            label = { Text("Nombre") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = precioD,
                            onValueChange = { precioD = it.filter { c -> c.isDigit() || c == '.' } },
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
                            val precio = precioD.toDouble()
                            vm.guardarProducto(nombreD, precio, escaneado.codigoBarras)
                            agregarAlCarrito(nombreD, precio)
                            vm.limpiarEscaneado()
                            mostrarDialogAgregar = false
                            yaDetecto.set(false)
                        },
                        enabled = nombreD.isNotBlank() && precioValido
                    ) { Text("Guardar y agregar") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        mostrarDialogAgregar = false
                        vm.limpiarEscaneado()
                        yaDetecto.set(false)
                    }) { Text("Cancelar") }
                }
            )
        } else if (cargando) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Buscando…") },
                text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } },
                confirmButton = {}
            )
        }
    }

    // Diálogo: agregar producto manual
    if (mostrarDialogManual) {
        var nombreM by remember { mutableStateOf("") }
        var precioM by remember { mutableStateOf("") }
        val precioValido = precioM.toDoubleOrNull()?.let { it > 0 } == true

        AlertDialog(
            onDismissRequest = { mostrarDialogManual = false },
            title = { Text("Agregar manual") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nombreM,
                        onValueChange = { nombreM = it },
                        label = { Text("Nombre del producto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = precioM,
                        onValueChange = { precioM = it.filter { c -> c.isDigit() || c == '.' } },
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
                        agregarAlCarrito(nombreM.trim(), precioM.toDouble())
                        mostrarDialogManual = false
                    },
                    enabled = nombreM.isNotBlank() && precioValido
                ) { Text("Agregar") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogManual = false }) { Text("Cancelar") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column(modifier = Modifier.fillMaxSize()) {

            // Área cámara
            Box(modifier = Modifier.fillMaxWidth().weight(0.38f)) {
                if (permiso) {
                    CamaraEscaner(
                        onCodigo = { onCodigo(it) },
                        isYaDetecto = { yaDetecto.get() },
                        buscandoProducto = cargando,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MarcaEscaner(escaneoExitoso = escaneoExitoso, modifier = Modifier.size(200.dp))
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, null, Modifier.size(44.dp),
                                tint = Color.White.copy(alpha = 0.4f))
                            Text("Se necesita acceso a la cámara",
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                                Text("Permitir cámara", color = Color.White)
                            }
                        }
                    }
                }
                IconButton(onClick = onVolver, modifier = Modifier.padding(4.dp).align(Alignment.TopStart)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
                }
            }

            // Panel inferior — carrito
            Surface(modifier = Modifier.fillMaxWidth().weight(0.62f), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.fillMaxSize()) {

                    // Header: total + botones
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$${"%.0f".format(total)}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        // Botón manual
                        OutlinedButton(
                            onClick = { mostrarDialogManual = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manual", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(8.dp))
                        // Limpiar carrito
                        if (carrito.isNotEmpty()) {
                            IconButton(onClick = { carrito = emptyList(); escaneoExitoso = false }) {
                                Icon(Icons.Default.DeleteSweep, "Limpiar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    HorizontalDivider()

                    if (carrito.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, null, Modifier.size(36.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                Text("Escaneá o agregá un producto",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(carrito, key = { "${it.nombre}_${it.precio}" }) { item ->
                                ListItem(
                                    headlineContent = { Text(item.nombre, style = MaterialTheme.typography.bodyMedium) },
                                    supportingContent = {
                                        Text("$${"%.0f".format(item.precio)} c/u",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    },
                                    trailingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = {
                                                    carrito = carrito.mapNotNull {
                                                        if (it === item) {
                                                            if (it.cantidad > 1) it.copy(cantidad = it.cantidad - 1) else null
                                                        } else it
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Remove, null,
                                                    Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text("${item.cantidad}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.widthIn(min = 20.dp),
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                            IconButton(
                                                onClick = {
                                                    carrito = carrito.map {
                                                        if (it === item) it.copy(cantidad = it.cantidad + 1) else it
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Add, null,
                                                    Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary)
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Text("$${"%.0f".format(item.precio * item.cantidad)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                )
                                HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
