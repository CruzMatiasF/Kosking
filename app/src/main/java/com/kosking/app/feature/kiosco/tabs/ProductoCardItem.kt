package com.kosking.app.feature.kiosco.tabs

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kosking.app.modelo.Producto
import com.kosking.app.modelo.esPorPeso

@Composable
internal fun ProductoCard(
    prod: Producto,
    esEmpleado: Boolean = false,
    onEditar: () -> Unit,
    onEliminar: () -> Unit,
    onGuardarPrecio: (Double) -> Unit = {}
) {
    val context = LocalContext.current
    var pressed by remember { mutableStateOf(false) }
    var editandoPrecio by remember { mutableStateOf(false) }
    var mostrarEliminar by remember { mutableStateOf(false) }
    var precioTexto by remember(prod.ultimoPrecio) { mutableStateOf(if (prod.ultimoPrecio > 0) "%.0f".format(prod.ultimoPrecio) else "") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(editandoPrecio) { if (editandoPrecio) focusRequester.requestFocus() }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "scale"
    )
    Card(
        modifier = Modifier.width(140.dp).scale(scale),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().pointerInput(esEmpleado, editandoPrecio) {
                    detectTapGestures(
                        onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                        onTap = { if (!esEmpleado && !editandoPrecio) onEditar() },
                        onLongPress = { if (!esEmpleado) mostrarEliminar = true }
                    )
                }
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(90.dp)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (prod.imagenUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(prod.imagenUrl).crossfade(true).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.AddAPhoto, null, Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    }
                    if (prod.esPorPeso) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                        ) {
                            Text("⚖", style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                        }
                    }
                }
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(prod.nombre, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (prod.detalle.isNotBlank()) {
                        Text(prod.detalle, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!esEmpleado && editandoPrecio) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("$", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            BasicTextField(
                                value = precioTexto,
                                onValueChange = { precioTexto = it.filter { c -> c.isDigit() || c == '.' } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                                    editandoPrecio = false
                                }),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                                decorationBox = { inner ->
                                    Box { if (precioTexto.isEmpty()) Text("0",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant); inner() }
                                }
                            )
                            IconButton(onClick = {
                                onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                                editandoPrecio = false
                            }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Check, "Guardar", Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else if (prod.ultimoPrecio > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "$${"%.0f".format(if (prod.esPorPeso) prod.ultimoPrecio * 10 else prod.ultimoPrecio)}${if (prod.esPorPeso) "/kg" else ""}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                                modifier = if (!esEmpleado) Modifier.clickable { editandoPrecio = true } else Modifier)
                            if (!esEmpleado) {
                                Icon(Icons.Default.Edit, "Editar precio", Modifier.size(12.dp).clickable { editandoPrecio = true },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            }
                        }
                    } else if (!esEmpleado) {
                        Surface(onClick = onEditar, color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, null, Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer)
                                Text("Falta precio", style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            if (mostrarEliminar) {
                Box(
                    modifier = Modifier.matchParentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable { mostrarEliminar = false },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { onEliminar(); mostrarEliminar = false },
                            modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, "Eliminar",
                                Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.error)
                        }
                        Text("Eliminar", style = MaterialTheme.typography.labelSmall,
                            color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProductoListItem(
    prod: Producto,
    esEmpleado: Boolean = false,
    onEditar: () -> Unit,
    onEliminar: () -> Unit,
    onGuardarPrecio: (Double) -> Unit = {}
) {
    val context = LocalContext.current
    var editandoPrecio by remember { mutableStateOf(false) }
    var precioTexto by remember(prod.ultimoPrecio) { mutableStateOf(if (prod.ultimoPrecio > 0) "%.0f".format(prod.ultimoPrecio) else "") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(editandoPrecio) { if (editandoPrecio) focusRequester.requestFocus() }
    ListItem(
        headlineContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(prod.nombre, fontWeight = FontWeight.Medium)
                if (prod.esPorPeso) Text("⚖", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary)
            }
        },
        supportingContent = {
            Column {
                if (prod.detalle.isNotBlank()) {
                    Text(
                        prod.detalle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Usado ${prod.vecesUsado} ${if (prod.vecesUsado == 1) "vez" else "veces"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        leadingContent = if (prod.imagenUrl.isNotBlank()) ({
            AsyncImage(
                model = ImageRequest.Builder(context).data(prod.imagenUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
            )
        }) else ({
            Box(
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    prod.nombre.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }),
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!esEmpleado && editandoPrecio) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("$", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        BasicTextField(
                            value = precioTexto,
                            onValueChange = { precioTexto = it.filter { c -> c.isDigit() || c == '.' } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                                editandoPrecio = false
                            }),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.width(80.dp).focusRequester(focusRequester),
                            decorationBox = { inner ->
                                Box { if (precioTexto.isEmpty()) Text("0", style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant); inner() }
                            }
                        )
                        IconButton(onClick = {
                            onGuardarPrecio(precioTexto.toDoubleOrNull() ?: 0.0)
                            editandoPrecio = false
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Check, "Guardar", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else if (prod.ultimoPrecio > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "$${"%.0f".format(if (prod.esPorPeso) prod.ultimoPrecio * 10 else prod.ultimoPrecio)}${if (prod.esPorPeso) "/kg" else ""}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = if (!esEmpleado) Modifier.clickable { editandoPrecio = true } else Modifier)
                        if (!esEmpleado) {
                            Icon(Icons.Default.Edit, "Editar precio",
                                Modifier.size(14.dp).clickable { editandoPrecio = true },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        }
                    }
                } else if (!esEmpleado) {
                    Surface(onClick = onEditar, color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text("Poner precio", style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        },
        modifier = if (esEmpleado) Modifier
        else Modifier
            .clickable(onClick = onEditar)
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onEliminar() })
            }
    )
}
