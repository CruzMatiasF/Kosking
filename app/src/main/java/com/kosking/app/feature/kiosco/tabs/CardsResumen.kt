package com.kosking.app.feature.kiosco.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.Local
import com.kosking.app.ui.theme.Verde

@Composable
internal fun CardsResumenDueno(
    localData: Local?,
    totalDeuda: Double,
    ventasHoy: Double = 0.0,
    clientesConDeuda: List<Cliente>,
    clientesAlDia: Int = 0,
    onAnotar: () -> Unit,
    onVender: () -> Unit = {},
    onAbrirProductos: () -> Unit,
    esEmpleado: Boolean = false,
    puedeVerDeuda: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (localData != null && localData.nombre.isNotBlank()) {
            Text(
                localData.nombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp)
            )
            if (localData.direccion.isNotBlank()) {
                Text(
                    localData.direccion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
        } else {
            Spacer(Modifier.height(4.dp))
        }

        CardDeudaTotal(
            totalDeuda = totalDeuda,
            ventasHoy = ventasHoy,
            clientesConDeuda = clientesConDeuda,
            clientesAlDia = clientesAlDia,
            onAnotar = onAnotar,
            onVender = onVender,
            onAbrirProductos = onAbrirProductos,
            esEmpleado = esEmpleado,
            puedeVerDeuda = puedeVerDeuda,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun CardDeudaTotal(
    totalDeuda: Double,
    ventasHoy: Double = 0.0,
    clientesConDeuda: List<Cliente>,
    clientesAlDia: Int = 0,
    onAnotar: () -> Unit,
    onVender: () -> Unit = {},
    onAbrirProductos: () -> Unit,
    esEmpleado: Boolean = false,
    puedeVerDeuda: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (esEmpleado && !puedeVerDeuda) {
        Card(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            // Alto según contenido (antes era fijo de 220dp y quedaba un hueco)
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Tu turno hoy",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ventasHoy > 0) {
                    Text(
                        "\$${"%.0f".format(ventasHoy)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Verde
                    )
                } else {
                    Text(
                        "\$0",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    if (ventasHoy > 0) "vendido en este turno" else "todavía nada vendido hoy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    AtajoBtn(Icons.Default.ShoppingCart, "Vender", onVender, primary = true)
                    AtajoBtn(Icons.Default.Edit, "Anotar", onAnotar)
                    AtajoBtn(Icons.Default.Storefront, "Productos", onAbrirProductos)
                }
            }
        }
    } else {
        Card(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            // Alto según contenido (antes era fijo de 220dp y quedaba un hueco)
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Te deben en total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ventasHoy > 0) {
                        Text(
                            "Vendido hoy \$${"%.0f".format(ventasHoy)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Verde
                        )
                    }
                }
                Text(
                    "$${"%.0f".format(totalDeuda)}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (totalDeuda > 0) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                )
                val resumenClientes = buildString {
                    if (clientesConDeuda.isNotEmpty()) append("${clientesConDeuda.size} deben")
                    if (clientesAlDia > 0) append(" · $clientesAlDia al día")
                }
                if (resumenClientes.isNotBlank()) {
                    Text(
                        resumenClientes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    AtajoBtn(Icons.Default.ShoppingCart, "Vender", onVender, primary = true)
                    AtajoBtn(Icons.Default.Edit, "Anotar", onAnotar)
                    AtajoBtn(Icons.Default.Storefront, "Productos", onAbrirProductos)
                }
            }
        }
    }
}


@Composable
private fun RowScope.AtajoBtn(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false
) {
    val bgColor = if (primary) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant
    val iconColor = if (primary) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        // Los 3 atajos ocupan el mismo ancho y el toque queda redondeado
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
        ) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = iconColor
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

