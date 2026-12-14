package com.kosking.app.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kosking.app.datos.CatalogoRepository
import com.kosking.app.modelo.CategoriaLocal
import com.kosking.app.scanner.components.ScannerDialog
import kotlinx.coroutines.launch

private val CATEGORIAS_ADMIN = listOf(
    "Gaseosas", "Aguas", "Jugos", "Infusiones", "Lácteos",
    "Golosinas", "Alfajores", "Galletitas", "Snacks", "Cigarrillos",
    "Almacén", "Panificados", "Panadería", "Fiambres y quesos",
    "Higiene", "Limpieza", "Varios"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaAdminCatalogo(
    onVolver: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var codigo by remember { mutableStateOf("") }
    var nombre by remember { mutableStateOf("") }
    var categoria by remember { mutableStateOf("") }
    var mostrarScanner by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var mensajeEstado by remember { mutableStateOf<String?>(null) }
    var expandirCategoria by remember { mutableStateOf(false) }

    fun limpiar() {
        codigo = ""
        nombre = ""
        categoria = ""
        mensajeEstado = null
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Catálogo — Admin") },
                windowInsets = WindowInsets(0),
                navigationIcon = {
                    IconButton(onClick = onVolver) {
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Código de barras
            OutlinedTextField(
                value = codigo,
                onValueChange = { codigo = it.filter { c -> c.isDigit() } },
                label = { Text("Código de barras") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { mostrarScanner = true }) {
                        Icon(Icons.Default.QrCodeScanner, "Escanear")
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            )

            // Nombre
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre del producto") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            // Categoría
            ExposedDropdownMenuBox(
                expanded = expandirCategoria,
                onExpandedChange = { expandirCategoria = it }
            ) {
                OutlinedTextField(
                    value = categoria,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Categoría") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandirCategoria) },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = expandirCategoria,
                    onDismissRequest = { expandirCategoria = false }
                ) {
                    CATEGORIAS_ADMIN.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = { categoria = cat; expandirCategoria = false }
                        )
                    }
                }
            }

            // Estado
            mensajeEstado?.let { msg ->
                val esError = msg.startsWith("Error") || msg.startsWith("Ya existe")
                Text(
                    msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (esError) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            // Botones
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { limpiar() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Limpiar")
                }
                Button(
                    onClick = {
                        val nombreTrim = nombre.trim()
                        if (nombreTrim.isBlank()) { mensajeEstado = "El nombre es obligatorio"; return@Button }
                        if (categoria.isBlank()) { mensajeEstado = "Elegí una categoría"; return@Button }
                        scope.launch {
                            guardando = true
                            mensajeEstado = null
                            try {
                                val codigoTrim = codigo.trim()
                                // Verificar si ya existe
                                if (codigoTrim.isNotBlank()) {
                                    val existente = CatalogoRepository.buscarPorCodigo(codigoTrim)
                                    if (existente != null) {
                                        mensajeEstado = "Ya existe: ${existente.nombre}"
                                        guardando = false
                                        return@launch
                                    }
                                }
                                CatalogoRepository.guardarProductoAdmin(nombreTrim, categoria, codigoTrim)
                                mensajeEstado = "✓ Guardado"
                                limpiar()
                                mensajeEstado = "✓ Guardado"
                            } catch (e: Exception) {
                                mensajeEstado = "Error al guardar"
                            } finally {
                                guardando = false
                            }
                        }
                    },
                    enabled = nombre.isNotBlank() && categoria.isNotBlank() && !guardando,
                    modifier = Modifier.weight(1f)
                ) {
                    if (guardando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text("Guardar")
                }
            }
        }
    }

    if (mostrarScanner) {
        ScannerDialog(
            onCodigo = { code ->
                mostrarScanner = false
                codigo = code
            },
            onDismiss = { mostrarScanner = false }
        )
    }
}
