package com.kosking.app.feature.kiosco

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.util.UiEvent
import com.kosking.app.util.collectAsEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaAgregarCliente(
    onVolver: () -> Unit,
    puedeUsarFeaturesPremium: Boolean = false,
    onVerPlanes: () -> Unit = {},
    vm: ClientesViewModel = hiltViewModel()
) {
    val cargando by vm.cargando.collectAsState()
    val context = LocalContext.current

    var nombre by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }
    var limiteTexto by remember { mutableStateOf("") }
    var usarLimite by remember { mutableStateOf(false) }
    var deudaInicialTexto by remember { mutableStateOf("") }
    var mostrarDialogLimite by remember { mutableStateOf(false) }

    vm.uiEvents.collectAsEffect { event ->
        if (event is UiEvent.LimiteClientesAlcanzado) mostrarDialogLimite = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nuevo cliente") },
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre *") },
                leadingIcon = { Icon(Icons.Default.Person, null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )
            val telefonoValido = telefono.isBlank() || telefono.filter { it.isDigit() }.length >= 8
            OutlinedTextField(
                value = telefono,
                onValueChange = { new -> telefono = new.filter { it.isDigit() } },
                label = { Text("Teléfono (opcional)") },
                leadingIcon = {
                    Text(
                        "+54",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        modifier = androidx.compose.ui.Modifier.padding(start = 12.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                supportingText = {
                    if (telefono.isNotBlank() && !telefonoValido)
                        Text("Mínimo 8 dígitos — ej: 3884123456", color = MaterialTheme.colorScheme.error)
                    else
                        Text("Solo el número — ej: 3884123456")
                },
                isError = telefono.isNotBlank() && !telefonoValido
            )
            // Límite de crédito
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Límite de crédito",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !usarLimite,
                        onClick = { usarLimite = false; limiteTexto = "" },
                        label = { Text("Sin límite") },
                        leadingIcon = if (!usarLimite) {
                            { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = usarLimite,
                        onClick = { usarLimite = true },
                        label = { Text("Poner monto") },
                        leadingIcon = if (usarLimite) {
                            { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (usarLimite) {
                    OutlinedTextField(
                        value = limiteTexto,
                        onValueChange = { limiteTexto = it },
                        label = { Text("Monto límite $") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true
                    )
                }
            }

            // Deuda inicial
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                "¿Ya te debe algo?",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = deudaInicialTexto,
                onValueChange = { deudaInicialTexto = it },
                label = { Text("Deuda actual $ (opcional)") },
                leadingIcon = { Icon(Icons.Default.AttachMoney, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                supportingText = { Text("Queda anotado en el historial como deuda inicial") }
            )

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    val limite = if (usarLimite) limiteTexto.toDoubleOrNull() ?: 0.0 else 0.0
                    val deudaInicial = deudaInicialTexto.toDoubleOrNull() ?: 0.0
                    vm.agregarCliente(nombre, telefono, "", limiteCredito = limite, deudaInicial = deudaInicial, puedeUsarFeaturesPremium = puedeUsarFeaturesPremium) { onVolver() }
                },
                enabled = !cargando && nombre.isNotBlank() && telefonoValido,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (cargando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("Crear cliente")
            }
        }
    }

    if (mostrarDialogLimite) {
        AlertDialog(
            onDismissRequest = { mostrarDialogLimite = false },
            title = { Text("Límite de clientes alcanzado") },
            text = {
                Text("El plan gratuito permite hasta 5 clientes. Pasate al plan premium para agregar clientes ilimitados y acceder a todas las funciones.")
            },
            confirmButton = {
                Button(onClick = { mostrarDialogLimite = false; onVerPlanes() }) {
                    Text("Ver planes")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogLimite = false }) { Text("Ahora no") }
            }
        )
    }
}
