package com.kosking.app.feature.kiosco.tabs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.Venta
import com.kosking.app.ui.theme.Verde
import java.text.SimpleDateFormat
import java.util.Date

internal fun LazyListScope.seccionHoy(
    ventas: List<Venta> = emptyList(),
    onVerCuaderno: () -> Unit = {},
    onVerTodasVentas: () -> Unit = {},
    onCompartirVenta: ((Venta) -> Unit)? = null,
    esEmpleado: Boolean = false
) {
    item {
        Text(
            "Ventas del día",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
        )
        // Contenido agrupado en una card, igual que "Para empezar"
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
        if (ventas.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.ShoppingCart, null, Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                Text("Sin ventas hoy", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (esEmpleado) "Usá el Escáner para registrar una venta."
                    else "Usá el Escáner o el botón Vender.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val fmtHora = remember { SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
            ventas.take(3).forEach { venta ->
                val resumenItems = venta.items.take(3).joinToString(", ")
                    .let { if (venta.items.size > 3) "$it…" else it }
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    headlineContent = {
                        Text("$${"%.0f".format(venta.total)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Verde)
                    },
                    supportingContent = if (resumenItems.isNotBlank()) {
                        { Text(resumenItems, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                    } else null,
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onCompartirVenta != null) {
                                IconButton(
                                    onClick = { onCompartirVenta(venta) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Share,
                                        contentDescription = "Compartir comprobante",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(fmtHora.format(venta.fecha.toDate()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
        TextButton(
            onClick = onVerTodasVentas,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            val label = if (ventas.size > 3) "Ver todos (${ventas.size})" else "Ver historial"
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
        } // Card
    }
}

internal fun LazyListScope.seccionAcuerdosVencidos(
    clientesVencidos: List<Cliente>,
    hoy: Date,
    fmtCompromiso: SimpleDateFormat,
    onRegistrarPago: (Cliente) -> Unit,
    onAbrirDetalleCliente: (String) -> Unit
) {
    if (clientesVencidos.isEmpty()) return

    item {
        var expandido by remember { mutableStateOf(false) }
        val MAX = 3
        val visibles = if (expandido) clientesVencidos else clientesVencidos.take(MAX)
        val restantes = clientesVencidos.size - MAX

        Column(modifier = Modifier.padding(horizontal = 16.dp).padding(top = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Acuerdos vencidos · ${clientesVencidos.size}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibles.forEach { cliente ->
                    val diasVencido = run {
                        val diff = hoy.time - cliente.fechaCompromiso!!.toDate().time
                        (diff / 86_400_000L).toInt().coerceAtLeast(1)
                    }
                    Surface(
                        onClick = { onAbrirDetalleCliente(cliente.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        cliente.nombre,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "Prometió el ${fmtCompromiso.format(cliente.fechaCompromiso!!.toDate())} · hace $diasVencido ${if (diasVencido == 1) "día" else "días"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    "$${"%.0f".format(cliente.deudaTotal)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onRegistrarPago(cliente) },
                                    modifier = Modifier.weight(1f).height(34.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Cobrar", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                if (!expandido && restantes > 0) {
                    TextButton(
                        onClick = { expandido = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ver $restantes más", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (expandido && clientesVencidos.size > MAX) {
                    TextButton(
                        onClick = { expandido = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ver menos", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

