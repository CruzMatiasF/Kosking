package com.kosking.app.feature.kiosco.detalle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kosking.app.modelo.Cliente

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PantallaEditarCliente(
    cliente: Cliente,
    movimientosCargados: Boolean,
    sinMovimientos: Boolean,
    onGuardar: (Cliente) -> Unit,
    onEliminar: () -> Unit,
    onVolver: () -> Unit
) {
    var nombre by remember { mutableStateOf(cliente.nombre) }
    var telefono by remember { mutableStateOf(cliente.telefono) }
    var domicilio by remember { mutableStateOf(cliente.domicilio) }
    var limiteTexto by remember {
        mutableStateOf(if (cliente.limiteCredito > 0) "%.0f".format(cliente.limiteCredito) else "")
    }
    var nota by remember { mutableStateOf(cliente.notaInterna) }
    var alerta by remember { mutableStateOf(cliente.alertaEmpleado) }
    var habilitado by remember { mutableStateOf(cliente.habilitado) }

    BackHandler(onBack = onVolver)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar cliente") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            onGuardar(
                                cliente.copy(
                                    nombre = nombre.trim(),
                                    telefono = telefono.trim(),
                                    domicilio = domicilio.trim(),
                                    limiteCredito = limiteTexto.toDoubleOrNull() ?: 0.0,
                                    notaInterna = nota.trim(),
                                    alertaEmpleado = alerta,
                                    habilitado = habilitado
                                )
                            )
                        },
                        enabled = nombre.isNotBlank()
                    ) {
                        Text("Guardar", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SeccionLabel("DATOS")
            }
            item {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
            item {
                OutlinedTextField(
                    value = telefono,
                    onValueChange = { telefono = it },
                    label = { Text("Teléfono") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
            item {
                OutlinedTextField(
                    value = domicilio,
                    onValueChange = { domicilio = it },
                    label = { Text("Domicilio") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }

            item {
                SeccionLabel("CONFIGURACIÓN", topPadding = 8.dp)
            }
            item {
                OutlinedTextField(
                    value = limiteTexto,
                    onValueChange = { limiteTexto = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Límite de crédito \$") },
                    placeholder = { Text("Sin límite") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
            item {
                OutlinedTextField(
                    value = nota,
                    onValueChange = { nota = it },
                    label = { Text("Nota interna") },
                    placeholder = { Text("Ej: No anotarle a los hijos") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Mostrar como alerta") },
                    supportingContent = {
                        Text(
                            "El empleado ve un aviso antes de anotar",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingContent = {
                        Switch(checked = alerta, onCheckedChange = { alerta = it })
                    }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Cliente habilitado") },
                    supportingContent = {
                        Text(
                            if (habilitado) "Puede anotar nuevos cargos"
                            else "No puede anotar nuevos cargos",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingContent = {
                        Switch(checked = habilitado, onCheckedChange = { habilitado = it })
                    }
                )
            }

            if (movimientosCargados && sinMovimientos) {
                item {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = onEliminar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Eliminar cliente")
                    }
                }
            }
        }
    }
}

@Composable
private fun SeccionLabel(texto: String, topPadding: androidx.compose.ui.unit.Dp = 0.dp) {
    Text(
        texto,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = 0.dp)
    )
}
