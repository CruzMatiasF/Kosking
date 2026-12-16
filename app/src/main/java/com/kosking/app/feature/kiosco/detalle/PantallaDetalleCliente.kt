package com.kosking.app.feature.kiosco.detalle

import android.content.Intent
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.util.UiEvent
import com.kosking.app.util.collectAsEffect
import com.kosking.app.util.filtrarDecimal
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import com.kosking.app.util.PdfExportUtil
import com.kosking.app.util.WhatsAppUtil
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.kosking.app.util.CrashLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaDetalleCliente(
    clienteId: String,
    onVolver: () -> Unit,
    onVerMovimiento: (String) -> Unit = {},
    vm: ClientesViewModel,
    movimientosVm: MovimientosViewModel,
    productosVm: ProductosViewModel,
    esEmpleado: Boolean = false,
    puedeVerDeuda: Boolean = true,
    nombreLocal: String = "",
    puedeUsarFeaturesPremium: Boolean = false,
    duenoUid: String = "",
) {
    LaunchedEffect(clienteId) { movimientosVm.seleccionarCliente(clienteId) }

    val movimientos by movimientosVm.movimientosDetalle.collectAsState()
    val clientes by vm.clientes.collectAsState()
    val cliente = clientes.find { it.id == clienteId }
    var error by remember { mutableStateOf<String?>(null) }
    movimientosVm.uiEvents.collectAsEffect { event ->
        if (event is UiEvent.Snackbar) error = event.mensaje
    }
    vm.uiEvents.collectAsEffect { event ->
        if (event is UiEvent.Snackbar) error = event.mensaje
    }
    val context = LocalContext.current

    val detalleLoaded by movimientosVm.detalleLoaded.collectAsState()

    var extracto by remember(clienteId) { mutableStateOf(emptyList<VisitaExtracto>()) }
    var movimientosCargados by remember(clienteId) { mutableStateOf(false) }

    // Solo actualizar extracto con datos reales del cliente correcto (nunca con lista vacía inicial)
    val hace30Dias = remember { System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000 }
    val hayMovsAntiguos = remember(movimientos) {
        movimientos.any { it.fecha.toDate().time < hace30Dias }
    }

    LaunchedEffect(clienteId, movimientos, duenoUid) {
        if (movimientos.isNotEmpty() && movimientos.first().clienteId == clienteId) {
            val movsFiltrados = if (puedeUsarFeaturesPremium) movimientos
                else movimientos.filter { it.fecha.toDate().time >= hace30Dias }
            extracto = withContext(Dispatchers.Default) { construirExtracto(movsFiltrados, duenoUid) }
        }
    }
    // Marcar como cargado cuando Firestore confirma (aunque el cliente no tenga movimientos)
    LaunchedEffect(detalleLoaded) {
        if (detalleLoaded) movimientosCargados = true
    }
    val scope = rememberCoroutineScope()

    var mostrarConfirmarEliminar by remember { mutableStateOf(false) }
    var mostrarCobrar by remember { mutableStateOf(false) }
    var editandoNombre by remember(clienteId) { mutableStateOf(false) }
    var nombreTexto by remember(cliente?.nombre) { mutableStateOf(cliente?.nombre ?: "") }
    if (mostrarConfirmarEliminar && cliente != null) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmarEliminar = false },
            title = { Text("Eliminar cliente") },
            text = { Text("¿Seguro que querés eliminar a ${cliente.nombre}? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        mostrarConfirmarEliminar = false
                        vm.eliminarCliente(cliente) { onVolver() }
                    }
                ) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmarEliminar = false }) { Text("Cancelar") }
            }
        )
    }

    if (mostrarCobrar && cliente != null && cliente.deudaTotal > 0) {
        DialogCobrar(
            deudaTotal = cliente.deudaTotal,
            onConfirmar = { monto ->
                movimientosVm.agregarMovimientos(
                    clienteId = clienteId,
                    items = listOf(Triple("Pago", monto, 1)),
                    tipo = com.kosking.app.modelo.TipoMovimiento.PAGO.valor,
                    productos = productosVm.productos.value,
                    onExito = { mostrarCobrar = false; com.kosking.app.util.KoskingAnalytics.cobroRegistrado() },
                    onError = { mostrarCobrar = false }
                )
            },
            onDismiss = { mostrarCobrar = false }
        )
    }

    error?.let {
        if (it.isNotBlank()) {
            AlertDialog(
                onDismissRequest = { error = null },
                title = { Text("No se puede eliminar") },
                text = { Text(it) },
                confirmButton = {
                    TextButton(onClick = { error = null }) { Text("Entendido") }
                }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                    Spacer(Modifier.weight(1f))
                    if (cliente != null && !esEmpleado) {
                        if (cliente.deudaTotal > 0) {
                            Button(
                                onClick = { mostrarCobrar = true },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(40.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Payments, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cobrar", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        if (puedeUsarFeaturesPremium && cliente.telefono.isNotBlank() && cliente.deudaTotal > 0) {
                            IconButton(onClick = {
                                val mensaje = "Hola ${cliente.nombre}, te recordamos que tenés una deuda de *\$${"%.0f".format(cliente.deudaTotal)}* en $nombreLocal."
                                WhatsAppUtil.abrirWhatsApp(context, cliente.telefono, mensaje)
                            }) {
                                Icon(Icons.Default.Chat, "Enviar recordatorio por WhatsApp")
                            }
                        }
                        if (puedeUsarFeaturesPremium && movimientos.isNotEmpty()) {
                            IconButton(onClick = {
                                scope.launch {
                                    try {
                                        val intent = withContext(Dispatchers.IO) {
                                            PdfExportUtil.generarHistorialCliente(
                                                context = context,
                                                localNombre = nombreLocal.ifBlank { "Mi local" },
                                                cliente = cliente,
                                                movimientos = movimientos
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Compartir historial"))
                                    } catch (e: Exception) {
                                        CrashLogger.log(e, "compartirPDFCliente")
                                    }
                                }
                            }) {
                                Icon(Icons.Default.PictureAsPdf, "Compartir PDF")
                            }
                        }
                    }
                }
                if (!esEmpleado && editandoNombre) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = nombreTexto,
                            onValueChange = { nombreTexto = it },
                            label = { Text("Nombre") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (nombreTexto.isNotBlank()) {
                                cliente?.let { vm.actualizarCliente(it.copy(nombre = nombreTexto.trim())) }
                            }
                            editandoNombre = false
                        }) { Icon(Icons.Default.Check, "Guardar") }
                        IconButton(onClick = { nombreTexto = cliente?.nombre ?: ""; editandoNombre = false }) {
                            Icon(Icons.Default.Close, "Cancelar")
                        }
                    }
                } else {
                    Text(
                        text = cliente?.nombre ?: "",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
                            .then(if (!esEmpleado && cliente != null) Modifier.clickable { editandoNombre = true; nombreTexto = cliente.nombre } else Modifier)
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            cliente?.let {
                if (!esEmpleado || puedeVerDeuda) {
                    item {
                        HeroCliente(
                            cliente = it,
                            onGuardarTelefono = if (!esEmpleado) ({ t -> vm.actualizarCliente(it.copy(telefono = t)) }) else null,
                            onGuardarDomicilio = if (!esEmpleado) ({ d -> vm.actualizarCliente(it.copy(domicilio = d)) }) else null
                        )
                    }
                }
                if (!it.habilitado && esEmpleado) {
                    item { BannerBloqueado() }
                }
                item {
                    SeccionInfoCliente(
                        cliente = it,
                        esEmpleado = esEmpleado,
                        onGuardarLimite = if (!esEmpleado) ({ nuevo -> vm.actualizarCliente(it.copy(limiteCredito = nuevo)) }) else null,
                        onGuardarNota = if (!esEmpleado) ({ nota, alerta -> vm.actualizarCliente(it.copy(notaInterna = nota, alertaEmpleado = alerta)) }) else null,
                        onToggleHabilitado = if (!esEmpleado) ({ hab -> vm.actualizarCliente(it.copy(habilitado = hab)) }) else null
                    )
                }
            }


            if (!esEmpleado && movimientosCargados && movimientos.isEmpty()) {
                item {
                    TextButton(
                        onClick = { mostrarConfirmarEliminar = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Eliminar cliente")
                    }
                }
            }

            if (extracto.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Sin movimientos todavía",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!esEmpleado) {
                            Text("Anotale algo desde la pantalla principal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                item {
                    Text(
                        "Historial",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
                    )
                }
                items(extracto, key = { "ext_${it.fecha.time}_${it.conceptos.firstOrNull()}" }) { visita ->
                    FilaExtracto(
                        visita = visita,
                        onClick = { visita.movimientoIds.firstOrNull()?.let(onVerMovimiento) }
                    )
                }
                if (!puedeUsarFeaturesPremium && hayMovsAntiguos) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Historial de los últimos 30 días",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        "Activá el plan para ver el historial completo.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                                    )
                                }
                            }
                        }
                    }
                }
                if (movimientos.size >= 1000) {
                    item {
                        Text(
                            "Mostrando los últimos 1.000 movimientos. Exportá el PDF para ver el historial completo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 16.dp)
                        )
                    }
                }
            }
        }
    } // end Scaffold

    } // end Box
}

@Composable
private fun DialogCobrar(
    deudaTotal: Double,
    onConfirmar: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var texto by remember { mutableStateOf("%.0f".format(deudaTotal)) }
    val monto = texto.toDoubleOrNull() ?: 0.0
    val saldaTotal = monto >= deudaTotal

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar pago") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Deuda actual: ${"$"}${"%.0f".format(deudaTotal)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it.filtrarDecimal() },
                    label = { Text("Monto cobrado $") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (saldaTotal) {
                    Text(
                        "Salda la deuda completa",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (monto > 0) {
                    Text(
                        "Queda ${"$"}${"%.0f".format(deudaTotal - monto)} pendiente",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmar(monto) },
                enabled = monto > 0
            ) { Text("Confirmar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

