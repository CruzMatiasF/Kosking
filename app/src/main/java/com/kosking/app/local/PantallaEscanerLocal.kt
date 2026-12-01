package com.kosking.app.local

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kosking.app.scanner.components.CamaraEscaner
import com.kosking.app.scanner.components.MarcaEscaner
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaEscanerLocal(
    onVolver: () -> Unit,
    vm: LocalViewModel = viewModel()
) {
    val context = LocalContext.current
    val productos by vm.productos.collectAsState()
    val cargando by vm.cargando.collectAsState()
    val productoEscaneado by vm.productoEscaneado.collectAsState()

    var permiso by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> permiso = granted }
    val yaDetecto = remember { AtomicBoolean(false) }
    var escaneoExitoso by remember { mutableStateOf(false) }
    var mostrarDialogAgregar by remember { mutableStateOf(false) }
    var productoEncontrado by remember { mutableStateOf<ProductoLocal?>(null) }
    var mostrarDetalleProducto by remember { mutableStateOf<ProductoLocal?>(null) }

    LaunchedEffect(Unit) {
        permiso = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!permiso) launcher.launch(Manifest.permission.CAMERA)
    }

    BackHandler { onVolver() }

    // Cuando escanea un código → buscar en local/OpenFoodFacts
    fun onCodigo(codigo: String) {
        if (cargando) return
        vm.buscarPorCodigo(codigo) { local ->
            yaDetecto.set(true)
            if (local != null) {
                escaneoExitoso = true
                mostrarDetalleProducto = local
            } else {
                mostrarDialogAgregar = true
            }
        }
    }

    // Diálogo: producto encontrado en catálogo local
    mostrarDetalleProducto?.let { prod ->
        AlertDialog(
            onDismissRequest = { mostrarDetalleProducto = null; yaDetecto.set(false) },
            title = { Text(prod.nombre) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "$${"%.0f".format(prod.precio)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (prod.detalle.isNotBlank())
                        Text(prod.detalle, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarDetalleProducto = null; yaDetecto.set(false) }) {
                    Text("Listo")
                }
            }
        )
    }

    // Diálogo: producto no encontrado en local → ofrecer agregar (con nombre de OpenFoodFacts si lo hay)
    if (mostrarDialogAgregar) {
        val escaneado = productoEscaneado
        if (escaneado != null) {
            DialogProductoLocal(
                codigoBarrasInicial = escaneado.codigoBarras,
                nombreInicial = escaneado.nombreSugerido ?: "",
                onGuardar = { nombre, precio, detalle ->
                    vm.guardarProducto(nombre, precio, escaneado.codigoBarras, detalle)
                    vm.limpiarEscaneado()
                    mostrarDialogAgregar = false
                    yaDetecto.set(false)
                },
                onDismiss = {
                    vm.limpiarEscaneado()
                    mostrarDialogAgregar = false
                    yaDetecto.set(false)
                }
            )
        } else if (!cargando) {
            // Todavía cargando OpenFoodFacts — esperar
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Buscando producto…") },
                text = { CircularProgressIndicator() },
                confirmButton = {}
            )
        }
    }

    // Cuando llega el resultado de OpenFoodFacts y el diálogo ya está abierto pero sin datos → se cierra el loading
    LaunchedEffect(productoEscaneado) {
        if (productoEscaneado != null && mostrarDialogAgregar) {
            // Ya tiene datos — el diálogo se recompondrá con el nombre sugerido
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column(modifier = Modifier.fillMaxSize()) {

            // Área cámara
            Box(modifier = Modifier.fillMaxWidth().weight(0.5f)) {
                if (permiso) {
                    CamaraEscaner(
                        onCodigo = { onCodigo(it) },
                        isYaDetecto = { yaDetecto.get() },
                        buscandoProducto = cargando,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MarcaEscaner(escaneoExitoso = escaneoExitoso, modifier = Modifier.size(220.dp))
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

            // Panel inferior con lista de productos
            Surface(modifier = Modifier.fillMaxWidth().weight(0.5f), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tus productos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f))
                        Text("${productos.size} cargado${if (productos.size != 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    if (productos.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Inventory2, null, Modifier.size(36.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                Text("Escaneá para agregar productos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            items(productos, key = { it.id }) { prod ->
                                ListItem(
                                    headlineContent = { Text(prod.nombre, style = MaterialTheme.typography.bodyMedium) },
                                    trailingContent = {
                                        Text("$${"%.0f".format(prod.precio)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary)
                                    },
                                    leadingContent = {
                                        if (prod.codigoBarras.isNotBlank())
                                            Icon(Icons.Default.QrCode, null, Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                    }
                                )
                                HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                            }
                        }
                    }
                }
            }
        }

        if (cargando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        }
    }
}
