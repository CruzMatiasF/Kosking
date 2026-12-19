package com.kosking.app.feature.kiosco.tabs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.LIMITE_CLIENTES_GRATIS
import com.kosking.app.modelo.Movimiento
import java.util.Calendar

@Composable
fun TabClientes(
    clientes: List<Cliente>,
    movimientos: List<Movimiento> = emptyList(),
    cargandoInicial: Boolean = false,
    modifier: Modifier = Modifier,
    onVerCliente: (String) -> Unit,
    onAgregarCliente: () -> Unit,
    nombreLocal: String = "",
    esEmpleado: Boolean = false,
    puedeUsarFeaturesPremium: Boolean = true,
    onVolver: (() -> Unit)? = null,
    onEliminarCliente: ((Cliente) -> Unit)? = null,
    onActivarPlan: () -> Unit = {}
) {
    if (onVolver != null) BackHandler(onBack = onVolver)
    var busqueda by rememberSaveable { mutableStateOf("") }
    var orden by rememberSaveable { mutableStateOf("deuda") }
    var vistaLista by rememberSaveable { mutableStateOf(false) }

    val ultimaVisita = remember(movimientos) {
        movimientos.filter { !it.anulado }
            .groupBy { it.clienteId }
            .mapValues { (_, movs) -> movs.maxByOrNull { it.fecha.toDate() }?.fecha?.toDate() }
    }

    val clientesFiltrados = remember(clientes, busqueda, orden, ultimaVisita) {
        clientes
            .filter { c -> busqueda.isBlank() || c.nombre.contains(busqueda, ignoreCase = true) }
            .sortedWith(when (orden) {
                "nombre" -> compareBy { it.nombre }
                "visita" -> compareByDescending { ultimaVisita[it.id]?.time ?: 0L }
                else -> compareByDescending { it.deudaTotal }
            })
    }

    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onVolver != null) {
                IconButton(onClick = onVolver) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
            } else {
                Spacer(Modifier.width(16.dp))
            }
            Text(
                "Clientes",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { vistaLista = !vistaLista }) {
                Icon(
                    if (vistaLista) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                    contentDescription = "Cambiar vista",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        BarraFiltrosClientes(
            busqueda = busqueda,
            orden = orden,
            onBusquedaChange = { busqueda = it },
            onOrdenChange = { orden = it },
        )

        if (cargandoInicial && clientes.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (clientesFiltrados.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    if (clientes.isEmpty()) {
                        // Estado vacío: título claro, ayuda en gris y botón con la forma estándar
                        Icon(
                            Icons.Default.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Text(
                            "Todavía no hay clientes",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!esEmpleado) {
                            Text(
                                "Agregá tu primer cliente para empezar a anotar",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = onAgregarCliente,
                                modifier = Modifier.height(48.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.PersonAdd, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Agregar cliente", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Icon(
                            Icons.Default.SearchOff,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Text(
                            if (busqueda.isNotEmpty()) "No encontramos \"$busqueda\""
                            else "Sin clientes en este filtro",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (busqueda.isNotEmpty()) {
                            TextButton(onClick = { busqueda = "" }) { Text("Limpiar búsqueda") }
                        }
                    }
                }
            }
        } else if (vistaLista) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                lazyItems(clientesFiltrados, key = { it.id }) { cliente ->
                    ListItem(
                        headlineContent = { Text(cliente.nombre, fontWeight = FontWeight.Medium) },
                        supportingContent = {
                            val dias = remember(ultimaVisita, cliente.id) {
                                val uv = ultimaVisita[cliente.id] ?: return@remember null
                                val hoy = Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                }
                                val dia = Calendar.getInstance().apply {
                                    time = uv
                                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                }
                                ((hoy.timeInMillis - dia.timeInMillis) / 86_400_000L).toInt()
                            }
                            val visitaTxt = when {
                                dias == null -> "Sin movimientos"
                                dias == 0 -> "Hoy"
                                dias == 1 -> "Ayer"
                                else -> "Hace $dias días"
                            }
                            Text(
                                if (cliente.deudaTotal > 0) "$${"%.0f".format(cliente.deudaTotal)} · $visitaTxt"
                                else visitaTxt,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (cliente.deudaTotal > 0) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = if (cliente.deudaTotal > 0) ({
                            Text(
                                "$${"%.0f".format(cliente.deudaTotal)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }) else null,
                        modifier = Modifier.clickable { onVerCliente(cliente.id) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                }
                lazyItems(listOf(Unit)) { Spacer(Modifier.height(80.dp)) }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(clientesFiltrados, key = { it.id }) { cliente ->
                    CardCliente(
                        cliente = cliente,
                        ultimaVisitaDate = ultimaVisita[cliente.id],
                        onVerCliente = onVerCliente,
                        onEliminar = if (onEliminarCliente != null) ({ onEliminarCliente(cliente) }) else null
                    )
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    } // end Column
    if (!esEmpleado) {
        var mostrarDialogLimite by remember { mutableStateOf(false) }
        if (mostrarDialogLimite) {
            AlertDialog(
                onDismissRequest = { mostrarDialogLimite = false },
                icon = { Icon(Icons.Default.Star, null) },
                title = { Text("Límite de clientes alcanzado") },
                text = { Text("El plan gratis permite hasta $LIMITE_CLIENTES_GRATIS clientes con fiado. Pasá a Premium para tener clientes ilimitados y sumar empleados.") },
                confirmButton = {
                    TextButton(onClick = { mostrarDialogLimite = false; onActivarPlan() }) {
                        Text("Ver planes")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { mostrarDialogLimite = false }) { Text("Cerrar") }
                }
            )
        }
        val cantActivos = clientes.count { !it.pausado }
        val limiteAlcanzado = !puedeUsarFeaturesPremium && cantActivos >= LIMITE_CLIENTES_GRATIS
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            if (!puedeUsarFeaturesPremium && cantActivos in 1..LIMITE_CLIENTES_GRATIS) {
                Surface(
                    color = if (limiteAlcanzado) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Text(
                        "$cantActivos de $LIMITE_CLIENTES_GRATIS clientes",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (limiteAlcanzado) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            FloatingActionButton(
                onClick = {
                    if (limiteAlcanzado) {
                        com.kosking.app.util.KoskingAnalytics.limiteClientesAlcanzado()
                        mostrarDialogLimite = true
                    } else onAgregarCliente()
                }
            ) {
                Icon(Icons.Default.PersonAdd, "Agregar cliente")
            }
        }
    }
    } // end Box
}

