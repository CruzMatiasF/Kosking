package com.kosking.app.feature.kiosco.detalle

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kosking.app.modelo.Cliente
import com.kosking.app.ui.theme.Verde

@Composable
internal fun HeroCliente(cliente: Cliente) {
    val sinDeuda = cliente.deudaTotal <= 0

    val bgColor = if (sinDeuda) MaterialTheme.colorScheme.tertiaryContainer
                  else MaterialTheme.colorScheme.errorContainer
    val onBgColor = if (sinDeuda) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onErrorContainer

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
    ) {
        Text(
            "Deuda total",
            style = MaterialTheme.typography.labelSmall,
            color = onBgColor.copy(alpha = 0.65f),
            letterSpacing = 0.8.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "$${"%.0f".format(cliente.deudaTotal)}",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = onBgColor
            )
        }

        if (cliente.limiteCredito > 0) {
            Spacer(Modifier.height(8.dp))
            val progreso = (cliente.deudaTotal / cliente.limiteCredito).coerceIn(0.0, 1.0).toFloat()
            val superado = cliente.deudaTotal > cliente.limiteCredito
            LinearProgressIndicator(
                progress = { progreso },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                color = if (superado) MaterialTheme.colorScheme.error else Verde,
                trackColor = onBgColor.copy(alpha = 0.15f)
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (superado) "Superó el límite" else "${"%.0f".format(progreso * 100)}% usado",
                    style = MaterialTheme.typography.labelSmall,
                    color = onBgColor.copy(alpha = 0.65f)
                )
                Text(
                    "Límite $${"%.0f".format(cliente.limiteCredito)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = onBgColor.copy(alpha = 0.65f)
                )
            }
        }

        if (cliente.domicilio.isNotBlank() || cliente.telefono.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cliente.domicilio.isNotBlank()) InfoChip(Icons.Default.Home, cliente.domicilio, onBgColor)
                if (cliente.telefono.isNotBlank()) InfoChip(Icons.Default.Phone, cliente.telefono, onBgColor)
            }
        }
    }
}

@Composable
internal fun SeccionInfoCliente(
    cliente: Cliente,
    esEmpleado: Boolean,
    onGuardarLimite: ((Double) -> Unit)? = null,
    onGuardarNota: ((String, Boolean) -> Unit)? = null
) {
    val tieneNota = cliente.notaInterna.isNotBlank()
    val tieneLimite = cliente.limiteCredito > 0

    if (esEmpleado && !tieneNota && !tieneLimite) return

    var mostrarDialogLimite by remember { mutableStateOf(false) }
    var mostrarDialogNota by remember { mutableStateOf(false) }

    if (mostrarDialogLimite && onGuardarLimite != null) {
        DialogEditarLimite(
            limiteActual = cliente.limiteCredito,
            onGuardar = { onGuardarLimite(it); mostrarDialogLimite = false },
            onDismiss = { mostrarDialogLimite = false }
        )
    }

    if (mostrarDialogNota && onGuardarNota != null) {
        DialogEditarNota(
            notaActual = cliente.notaInterna,
            alertaActual = cliente.alertaEmpleado,
            onGuardar = { nota, alerta -> onGuardarNota(nota, alerta); mostrarDialogNota = false },
            onDismiss = { mostrarDialogNota = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!esEmpleado || tieneLimite) {
            val clickModifier = if (!esEmpleado && onGuardarLimite != null)
                Modifier.clickable { mostrarDialogLimite = true } else Modifier
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = clickModifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.CreditCard, null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        if (tieneLimite) "Límite de crédito: $${"%.0f".format(cliente.limiteCredito)}"
                        else "Sin límite de crédito",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tieneLimite) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                    if (!esEmpleado) {
                        Icon(
                            Icons.Default.Edit, null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }

        if (!esEmpleado || tieneNota) {
            val esAlerta = tieneNota && cliente.alertaEmpleado
            val clickModifier = if (!esEmpleado && onGuardarNota != null)
                Modifier.clickable { mostrarDialogNota = true } else Modifier
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (esAlerta) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = clickModifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (esAlerta) Icons.Default.Warning else Icons.Default.StickyNote2,
                        null,
                        modifier = Modifier.size(16.dp).padding(top = 1.dp),
                        tint = if (esAlerta) MaterialTheme.colorScheme.error
                               else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tieneNota) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (esAlerta) {
                                Text(
                                    "ALERTA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            Text(
                                cliente.notaInterna,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (esAlerta) MaterialTheme.colorScheme.onErrorContainer
                                        else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Text(
                            "Sin nota interna",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!esEmpleado) {
                        Icon(
                            Icons.Default.Edit, null,
                            modifier = Modifier.size(14.dp).padding(top = 1.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogEditarLimite(
    limiteActual: Double,
    onGuardar: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var texto by remember { mutableStateOf(if (limiteActual > 0) "%.0f".format(limiteActual) else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Límite de crédito") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Límite \$") },
                placeholder = { Text("Sin límite") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(texto.toDoubleOrNull() ?: 0.0) }) {
                Text("Guardar", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun DialogEditarNota(
    notaActual: String,
    alertaActual: Boolean,
    onGuardar: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var nota by remember { mutableStateOf(notaActual) }
    var alerta by remember { mutableStateOf(alertaActual) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nota interna") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nota,
                    onValueChange = { nota = it },
                    label = { Text("Nota") },
                    placeholder = { Text("Ej: No anotarle a los hijos") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mostrar como alerta", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "El empleado ve un aviso al anotar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = alerta, onCheckedChange = { alerta = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(nota.trim(), alerta) }) {
                Text("Guardar", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun InfoChip(icon: ImageVector, texto: String, onBgColor: Color) {
    Row(
        modifier = Modifier
            .background(
                color = onBgColor.copy(alpha = 0.12f),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, Modifier.size(13.dp), tint = onBgColor.copy(alpha = 0.7f))
        Text(texto, style = MaterialTheme.typography.labelSmall, color = onBgColor.copy(alpha = 0.9f))
    }
}

