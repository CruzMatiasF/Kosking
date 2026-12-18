package com.kosking.app.perfil

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.kosking.app.autenticacion.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrivacidad(
    onVolver: () -> Unit,
    onPoliticaPrivacidad: () -> Unit = {},
    onCuentaEliminada: () -> Unit = {},
    vm: AuthViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val cargando by vm.cargando.collectAsState()
    val mensajeError by vm.error.collectAsState()

    var mostrarDialogoEliminar by remember { mutableStateOf(false) }

    if (cargando) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Eliminando tu cuenta") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text("Esto puede tardar unos segundos. No cierres la app.")
                }
            },
            confirmButton = {}
        )
    }

    if (mostrarDialogoEliminar) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoEliminar = false },
            icon = { Icon(Icons.Default.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Eliminar cuenta") },
            text = {
                Text(
                    "Si sos dueño, se borran tu cuenta, tu local y todos sus datos (clientes, movimientos y productos), y tus empleados quedan desvinculados. " +
                        "Si sos empleado, se borran tu cuenta y tu vínculo con el local; lo que anotaste queda en el historial del local.\n\n" +
                        "Para confirmar vas a tener que elegir tu cuenta de Google. Si tenés una suscripción activa, cancelala desde Google Play: eliminar la cuenta no la cancela.\n\n" +
                        "Esta acción no se puede deshacer.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        mostrarDialogoEliminar = false
                        vm.eliminarCuenta(context) { onCuentaEliminada() }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoEliminar = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    mensajeError?.let {
        AlertDialog(
            onDismissRequest = { vm.limpiarError() },
            title = { Text("Error") },
            text = { Text(it) },
            confirmButton = {
                TextButton(onClick = { vm.limpiarError() }) { Text("OK") }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Privacidad") },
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
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp)
        ) {
            // Cada opción en su card (estilo de la pantalla "Más")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
            ListItem(
                headlineContent = { Text("Política de privacidad", fontWeight = FontWeight.Medium) },
                supportingContent = { Text("Cómo usamos y protegemos tus datos") },
                leadingContent = {
                    Icon(Icons.Default.PrivacyTip, null,
                        Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                },
                trailingContent = {
                    Icon(Icons.Default.ChevronRight, null,
                        Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                modifier = Modifier.clickable(onClick = onPoliticaPrivacidad)
            )
            } // Card

            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
            ListItem(
                headlineContent = {
                    Text("Eliminar cuenta", fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error)
                },
                supportingContent = {
                    Text("Elimina tu cuenta y todos tus datos permanentemente",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                leadingContent = {
                    Icon(Icons.Default.DeleteForever, null,
                        Modifier.size(22.dp), tint = MaterialTheme.colorScheme.error)
                },
                modifier = Modifier.clickable(enabled = !cargando) { mostrarDialogoEliminar = true }
            )
            } // Card
        }
    }
}
