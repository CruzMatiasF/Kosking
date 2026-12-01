package com.kosking.app.empleado

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kosking.app.local.LocalViewModel
import com.kosking.app.datos.FiadoRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaIngresarCodigo(
    onEmpleadoVerificado: () -> Unit,
    onVolver: () -> Unit,
    vm: EmpleadoViewModel = viewModel(),
    localVm: LocalViewModel = viewModel()
) {
    val context = LocalContext.current
    val cargando by vm.cargando.collectAsState()
    val error by vm.error.collectAsState()
    var codigo by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    // Estado para el diálogo de sync de productos locales
    var mostrarDialogSync by remember { mutableStateOf(false) }
    var cantProductosLocal by remember { mutableStateOf(0) }
    val localId by vm.localId.collectAsState()

    // Después de verificar exitosamente: check productos locales
    fun onVerificadoConSync() {
        scope.launch {
            val cant = localVm.obtenerTodosParaSync().size
            if (cant > 0) {
                cantProductosLocal = cant
                mostrarDialogSync = true
            } else {
                onEmpleadoVerificado()
            }
        }
    }

    if (mostrarDialogSync) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Importar productos al kiosco") },
            text = {
                Text("Tenés $cantProductosLocal producto${if (cantProductosLocal != 1) "s" else ""} cargado${if (cantProductosLocal != 1) "s" else ""} en modo local. ¿Querés importarlos al kiosco del dueño?")
            },
            confirmButton = {
                Button(onClick = {
                    mostrarDialogSync = false
                    scope.launch {
                        val productos = localVm.obtenerTodosParaSync()
                        try {
                            productos.forEach { prod ->
                                FiadoRepository.upsertProducto(
                                    localId = localId,
                                    nombre = prod.nombre,
                                    precio = prod.precio,
                                    detalle = prod.detalle,
                                    codigoBarras = prod.codigoBarras
                                )
                            }
                            localVm.eliminarTodosLocal()
                        } catch (_: Exception) {}
                        onEmpleadoVerificado()
                    }
                }) { Text("Importar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    mostrarDialogSync = false
                    onEmpleadoVerificado()
                }) { Text("No, descartar") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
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
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Groups,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Text(
                "Unirte a un local",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "El dueño del local te tiene que haber enviado un código de 6 caracteres por WhatsApp o email.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(40.dp))

            OutlinedTextField(
                value = codigo,
                onValueChange = { if (it.length <= 6) codigo = it.uppercase() },
                label = { Text("Código de invitación") },
                placeholder = { Text("Ej: AB3X7K") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                ),
                isError = error != null
            )

            if (error != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { vm.verificarCodigo(codigo) { onVerificadoConSync() } },
                enabled = !cargando && codigo.length == 6,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (cargando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("Unirme al local", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(16.dp))

            TextButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Hola, necesito el código de Kosking para unirme a tu local 🏪")
                    }
                    context.startActivity(Intent.createChooser(intent, "Pedir código por"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("No tengo código — pedirlo al dueño",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
