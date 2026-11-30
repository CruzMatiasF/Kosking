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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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
internal fun BannerBloqueado() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Lock, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Column {
                Text("Cliente bloqueado", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text("No se pueden anotar nuevos cargos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f))
            }
        }

        // Habilitado (solo dueño)
        if (!esEmpleado && onToggleHabilitado != null) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (cliente.habilitado) Icons.Default.LockOpen else Icons.Default.Lock,
                        null, Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        if (cliente.habilitado) "Habilitado" else "Bloqueado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = cliente.habilitado, onCheckedChange = onToggleHabilitado)
                }
            }
        }
    }
}

@Composable
internal fun SeccionDatosCliente(
    cliente: Cliente,
    onGuardarNombre: (String) -> Unit,
    onGuardarTelefono: (String) -> Unit,
    onGuardarDomicilio: (String) -> Unit
) {
    var editandoNombre by remember(cliente.id) { mutableStateOf(false) }
    var editandoTelefono by remember(cliente.id) { mutableStateOf(false) }
    var editandoDomicilio by remember(cliente.id) { mutableStateOf(false) }
    var nombreTexto by remember(cliente.nombre) { mutableStateOf(cliente.nombre) }
    var telefonoTexto by remember(cliente.telefono) { mutableStateOf(cliente.telefono) }
    var domicilioTexto by remember(cliente.domicilio) { mutableStateOf(cliente.domicilio) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Nombre
        CardInline(
            editando = editandoNombre,
            icono = Icons.Default.Person,
            textoLectura = cliente.nombre,
            onClickEditar = { editandoNombre = true }
        ) {
            CampoInline(
                value = nombreTexto,
                onValueChange = { nombreTexto = it },
                label = "Nombre",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onGuardar = { if (nombreTexto.isNotBlank()) { onGuardarNombre(nombreTexto.trim()); editandoNombre = false } },
                onCancelar = { nombreTexto = cliente.nombre; editandoNombre = false }
            )
        }
        // Teléfono
        CardInline(
            editando = editandoTelefono,
            icono = Icons.Default.Phone,
            textoLectura = cliente.telefono.ifBlank { "Sin teléfono" },
            textoVacio = cliente.telefono.isBlank(),
            onClickEditar = { editandoTelefono = true }
        ) {
            CampoInline(
                value = telefonoTexto,
                onValueChange = { telefonoTexto = it },
                label = "Teléfono",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                onGuardar = { onGuardarTelefono(telefonoTexto.trim()); editandoTelefono = false },
                onCancelar = { telefonoTexto = cliente.telefono; editandoTelefono = false }
            )
        }
        // Domicilio
        CardInline(
            editando = editandoDomicilio,
            icono = Icons.Default.Home,
            textoLectura = cliente.domicilio.ifBlank { "Sin domicilio" },
            textoVacio = cliente.domicilio.isBlank(),
            onClickEditar = { editandoDomicilio = true }
        ) {
            CampoInline(
                value = domicilioTexto,
                onValueChange = { domicilioTexto = it },
                label = "Domicilio",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                onGuardar = { onGuardarDomicilio(domicilioTexto.trim()); editandoDomicilio = false },
                onCancelar = { domicilioTexto = cliente.domicilio; editandoDomicilio = false }
            )
        }
    }
}

@Composable
private fun CardInline(
    editando: Boolean,
    icono: ImageVector,
    textoLectura: String,
    textoVacio: Boolean = false,
    onClickEditar: () -> Unit,
    contenidoEdicion: @Composable () -> Unit
) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        if (editando) {
            contenidoEdicion()
        } else {
            Row(
                modifier = Modifier.clickable(onClick = onClickEditar).fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icono, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    textoLectura,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (textoVacio) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.Edit, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun CampoInline(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onGuardar: () -> Unit,
    onCancelar: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = keyboardOptions,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onGuardar) { Icon(Icons.Default.Check, "Guardar") }
        IconButton(onClick = onCancelar) { Icon(Icons.Default.Close, "Cancelar") }
    }
}

@Composable
internal fun SeccionInfoCliente(
    cliente: Cliente,
    esEmpleado: Boolean,
    onGuardarLimite: ((Double) -> Unit)? = null,
    onGuardarNota: ((String, Boolean) -> Unit)? = null,
    onToggleHabilitado: ((Boolean) -> Unit)? = null
) {
    val tieneNota = cliente.notaInterna.isNotBlank()
    val tieneLimite = cliente.limiteCredito > 0

    if (esEmpleado && !tieneNota && !tieneLimite) return

    var editandoLimite by remember(cliente.id) { mutableStateOf(false) }
    var editandoNota by remember(cliente.id) { mutableStateOf(false) }
    var limiteTexto by remember(cliente.limiteCredito) {
        mutableStateOf(if (tieneLimite) "%.0f".format(cliente.limiteCredito) else "")
    }
    var notaTexto by remember(cliente.notaInterna) { mutableStateOf(cliente.notaInterna) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ── Límite ────────────────────────────────────────────────────────────
        if (!esEmpleado || tieneLimite) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (editandoLimite) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = limiteTexto,
                            onValueChange = { limiteTexto = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Límite \$") },
                            placeholder = { Text("Sin límite") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            onGuardarLimite?.invoke(limiteTexto.toDoubleOrNull() ?: 0.0)
                            editandoLimite = false
                        }) { Icon(Icons.Default.Check, "Guardar") }
                        IconButton(onClick = {
                            limiteTexto = if (tieneLimite) "%.0f".format(cliente.limiteCredito) else ""
                            editandoLimite = false
                        }) { Icon(Icons.Default.Close, "Cancelar") }
                    }
                } else {
                    Row(
                        modifier = (if (!esEmpleado) Modifier.clickable { editandoLimite = true } else Modifier)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.CreditCard, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (tieneLimite) "Límite: $${"%.0f".format(cliente.limiteCredito)}" else "Sin límite de crédito",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (tieneLimite) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.weight(1f)
                        )
                        if (!esEmpleado) Icon(Icons.Default.Edit, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }

        // ── Nota interna ──────────────────────────────────────────────────────
        if (!esEmpleado || tieneNota) {
            val esAlerta = tieneNota && cliente.alertaEmpleado
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (!editandoNota && esAlerta) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (editandoNota) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = notaTexto,
                            onValueChange = { notaTexto = it },
                            label = { Text("Nota interna") },
                            placeholder = { Text("Ej: No anotarle a los hijos") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = {
                                notaTexto = cliente.notaInterna
                                editandoNota = false
                            }) { Text("Cancelar") }
                            TextButton(onClick = {
                                val trimmed = notaTexto.trim()
                                onGuardarNota?.invoke(trimmed, trimmed.isNotBlank())
                                editandoNota = false
                            }) { Text("Guardar", fontWeight = FontWeight.SemiBold) }
                        }
                    }
                } else {
                    Row(
                        modifier = (if (!esEmpleado) Modifier.clickable { editandoNota = true } else Modifier)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (esAlerta) Icons.Default.Warning else Icons.Default.StickyNote2,
                            null,
                            Modifier.size(16.dp).padding(top = 1.dp),
                            tint = if (esAlerta) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (tieneNota) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (esAlerta) Text("ALERTA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, letterSpacing = 0.8.sp)
                                Text(
                                    cliente.notaInterna,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (esAlerta) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            Text("Sin nota interna", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
                        }
                        if (!esEmpleado) Icon(Icons.Default.Edit, null, Modifier.size(14.dp).padding(top = 1.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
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

