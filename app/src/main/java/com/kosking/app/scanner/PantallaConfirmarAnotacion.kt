package com.kosking.app.scanner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.ItemAnotado

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaConfirmar(
    cliente: Cliente?,
    clientes: List<Cliente> = emptyList(),
    busquedaCliente: String = "",
    onBusquedaChanged: (String) -> Unit = {},
    onClienteSeleccionado: (Cliente) -> Unit = {},
    onLimpiarCliente: () -> Unit = {},
    items: List<ItemAnotado>,
    tipo: com.kosking.app.modelo.TipoMovimiento,
    cargando: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
    onTipoChanged: (com.kosking.app.modelo.TipoMovimiento) -> Unit = {}
) {
    var tipoActual by remember { mutableStateOf(tipo) }
    val total = items.sumOf { it.precio * it.cantidad }
    val esCargo = tipoActual == com.kosking.app.modelo.TipoMovimiento.CARGO
    val itemsSinPrecio = items.filter { it.precio == 0.0 }
    val clientesFiltrados = remember(clientes, busquedaCliente) {
        if (busquedaCliente.isBlank()) emptyList()
        else clientes.filter { it.nombre.contains(busquedaCliente, ignoreCase = true) }.take(5)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Confirmar", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onCancelar) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                        }
                    }
                )
                val modos = listOf(
                    com.kosking.app.modelo.TipoMovimiento.VENTA to "Vender",
                    com.kosking.app.modelo.TipoMovimiento.CARGO to "Anotar"
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp)
                ) {
                    modos.forEachIndexed { index, (t, label) ->
                        SegmentedButton(
                            selected = tipoActual == t,
                            onClick = {
                                tipoActual = t
                                onTipoChanged(t)
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modos.size),
                            label = {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (tipoActual == t) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
                HorizontalDivider()
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (itemsSinPrecio.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                if (itemsSinPrecio.size == 1)
                                    "\"${itemsSinPrecio.first().nombre}\" no tiene precio"
                                else
                                    "${itemsSinPrecio.size} productos sin precio",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Button(
                    onClick = onConfirmar,
                    enabled = !cargando && (!esCargo || cliente != null),
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    if (cargando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        when {
                            esCargo && cliente != null -> "Anotar \$${total.toInt()} a ${cliente.nombre}"
                            esCargo -> "Anotar · elegí un cliente"
                            else -> "Registrar venta · \$${total.toInt()}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onCancelar, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelar")
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
        // ── Búsqueda de cliente (modo Anotar) ──
        if (esCargo) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (cliente == null) {
                    OutlinedTextField(
                        value = busquedaCliente,
                        onValueChange = onBusquedaChanged,
                        placeholder = { Text("¿A quién anotamos?") },
                        leadingIcon = { Icon(Icons.Default.Person, null, Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (busquedaCliente.isNotBlank())
                                IconButton(onClick = { onBusquedaChanged("") }) {
                                    Icon(Icons.Default.Clear, null, Modifier.size(16.dp))
                                }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = MaterialTheme.shapes.medium
                    )
                    if (clientesFiltrados.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 68.dp)
                                .zIndex(10f)
                                .shadow(8.dp, RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 4.dp
                        ) {
                            Column {
                                clientesFiltrados.forEach { c ->
                                    ListItem(
                                        headlineContent = { Text(c.nombre, fontWeight = FontWeight.Medium) },
                                        supportingContent = {
                                            if (c.deudaTotal > 0)
                                                Text(
                                                    "Debe \$${c.deudaTotal.toInt()}",
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                        },
                                        modifier = Modifier.clickable { onClienteSeleccionado(c) }
                                    )
                                    if (c != clientesFiltrados.last()) HorizontalDivider()
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Person, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            cliente.nombre,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onLimpiarCliente() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, null, Modifier.size(16.dp))
                        }
                    }
                }
            }
            HorizontalDivider()
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Encabezado cliente / total
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        if (esCargo) Icons.Default.Person else Icons.Default.ShoppingCart,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        if (cliente != null) {
                            Text(
                                cliente.nombre,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (cliente.deudaTotal > 0) {
                                Text(
                                    "Debe \$${cliente.deudaTotal.toInt()} · quedará \$${(cliente.deudaTotal + total).toInt()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                "Venta en efectivo",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        "\$${total.toInt()}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider()
            }

            // Lista de productos
            items(items) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.nombre,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        if (item.gramos > 0) {
                            Text(
                                "${item.gramos}g",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (item.cantidad > 1) {
                            Text(
                                "x${item.cantidad}  ·  \$${item.precio.toInt()} c/u",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        if (item.precio == 0.0) "Sin precio" else "\$${(item.precio * item.cantidad).toInt()}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.precio == 0.0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurface
                    )
                }
                if (item != items.last()) HorizontalDivider(thickness = 0.5.dp)
            }
        }
        } // end Column
    }
}
