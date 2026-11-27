package com.kosking.app.feature.kiosco

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.Producto
import kotlinx.coroutines.delay

@Composable
internal fun ZonaProductos(
    productos: List<Producto>,
    busquedaProducto: String,
    productosFiltrados: List<Producto>,
    carrito: List<ItemCarrito>,
    productosGlobales: List<String> = emptyList(),
    onBusquedaChange: (String) -> Unit,
    onToggleCarrito: (Producto) -> Unit,
    onQuitarUno: (Producto) -> Unit,
    onSetCantidad: (Producto, Int) -> Unit,
    onUsarProductoGlobal: (Producto) -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = busquedaProducto,
            onValueChange = onBusquedaChange,
            placeholder = { Text("Buscar producto…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (busquedaProducto.isNotEmpty()) {
                    IconButton(onClick = { onBusquedaChange("") }) {
                        Icon(Icons.Default.Close, null)
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Search
            )
        )

        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
            items(productosFiltrados) { prod ->
                val cantidad = carrito.find { it.producto.id == prod.id }?.cantidad ?: 0
                FilaProductoAnotar(
                    prod = prod,
                    cantidad = cantidad,
                    onAgregar = { onToggleCarrito(prod) },
                    onQuitar = { onQuitarUno(prod) },
                    onSetCantidad = { n -> onSetCantidad(prod, n) }
                )
            }

            if (productosGlobales.isNotEmpty()) {
                item {
                    Text(
                        "TAMBIÉN EN OTROS LOCALES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
                    )
                }
                items(productosGlobales) { nombre ->
                    val prodTemp = Producto(id = "global_$nombre", nombre = nombre)
                    val cantidad = carrito.find { it.producto.id == prodTemp.id }?.cantidad ?: 0
                    FilaProductoAnotar(
                        prod = prodTemp,
                        cantidad = cantidad,
                        esGlobal = true,
                        onAgregar = { onUsarProductoGlobal(prodTemp) },
                        onQuitar = { onQuitarUno(prodTemp) },
                        onSetCantidad = { n -> onSetCantidad(prodTemp, n) }
                    )
                }
            }

        }
    }
}

@Composable
internal fun ZonaResumen(
    superaLimite: Boolean,
    limiteCredito: Double,
    carrito: List<ItemCarrito>,
    totalCarrito: Double,
    pedirConfirmSinPrecio: Boolean,
    cargando: Boolean,
    puedeGuardar: Boolean,
    clienteSeleccionado: Cliente?,
    onPedirConfirmSinPrecioChange: (Boolean) -> Unit,
    buildItems: () -> List<Triple<String, Double, Int>>,
    onGuardar: (clienteId: String, items: List<Triple<String, Double, Int>>, tipo: String) -> Unit
) {
    val hayProductosSinPrecio = carrito.any { it.producto.ultimoPrecio <= 0 }

    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {

        // Warning: supera límite de crédito
        if (superaLimite) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Warning, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text(
                        "Supera el límite de crédito ($${"%.0f".format(limiteCredito)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // Warning: productos sin precio
        if (hayProductosSinPrecio) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Warning, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(
                        "Algunos productos no tienen precio y no suman al total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Resumen del carrito
        if (carrito.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                carrito.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text("${item.cantidad}× ${item.producto.nombre}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        if (item.producto.ultimoPrecio > 0) {
                            Text("$${"%.0f".format(item.producto.ultimoPrecio * item.cantidad)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        } else {
                            Text("sin precio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("Total", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("$${"%.0f".format(totalCarrito)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Diálogo confirmación sin precio
        if (pedirConfirmSinPrecio) {
            AlertDialog(
                onDismissRequest = { onPedirConfirmSinPrecioChange(false) },
                title = { Text("Productos sin precio") },
                text = { Text("Hay productos sin precio asignado. Se guardarán pero no sumarán al total de la deuda. ¿Continuar igual?") },
                confirmButton = {
                    TextButton(onClick = {
                        onPedirConfirmSinPrecioChange(false)
                        clienteSeleccionado?.let { onGuardar(it.id, buildItems(), "cargo") }
                    }) { Text("Guardar igual") }
                },
                dismissButton = {
                    TextButton(onClick = { onPedirConfirmSinPrecioChange(false) }) { Text("Cancelar") }
                }
            )
        }

        // Botón guardar
        val haptic = LocalHapticFeedback.current
        var exito by remember { mutableStateOf(false) }
        val prevCargando = remember { mutableStateOf(false) }
        LaunchedEffect(cargando) {
            if (prevCargando.value && !cargando) {
                exito = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                delay(600)
                exito = false
            }
            prevCargando.value = cargando
        }
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (hayProductosSinPrecio) {
                    onPedirConfirmSinPrecioChange(true)
                } else {
                    clienteSeleccionado?.let { onGuardar(it.id, buildItems(), "cargo") }
                }
            },
            enabled = puedeGuardar,
            colors = if (exito) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                     else ButtonDefaults.buttonColors(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(52.dp)
        ) {
            when {
                exito -> Icon(Icons.Default.Check, null, Modifier.size(22.dp))
                cargando -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else -> Text(
                    if (totalCarrito > 0) "Anotar $${"%.0f".format(totalCarrito)}" else "Anotar",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
