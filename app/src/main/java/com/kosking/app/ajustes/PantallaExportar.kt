package com.kosking.app.ajustes

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.modelo.puedeUsarFeaturesPremium
import com.kosking.app.util.CrashLogger
import com.kosking.app.util.PdfExportUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaExportar(
    clientesVm: ClientesViewModel,
    localVm: LocalViewModel,
    movimientosVm: MovimientosViewModel,
    onVolver: () -> Unit,
    onVerPlanes: () -> Unit = {},
) {
    val context = LocalContext.current
    val movimientos by movimientosVm.movimientosLocal.collectAsState()
    val clientes by clientesVm.clientes.collectAsState()
    val localData by localVm.localData.collectAsState()
    var generando by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Exportar datos") },
                windowInsets = WindowInsets(0),
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { padding ->
        if (!localData.puedeUsarFeaturesPremium) {
            Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(Icons.Default.Lock, null, Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    Text("Exportar disponible en el plan activo",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text("Genera reportes PDF del día y compártilos con un toque.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Button(onClick = onVerPlanes) { Text("Ver planes") }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "REPORTES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )

            ExportarCard(
                icono = Icons.Default.Today,
                titulo = "Resumen del día",
                descripcion = "Todos los movimientos de hoy, agrupados por cliente con totales",
                cargando = generando == "dia",
                onClick = {
                    generando = "dia"
                    scope.launch {
                        try {
                            val intent = withContext(Dispatchers.IO) {
                                PdfExportUtil.generarResumenDia(
                                    context = context,
                                    localNombre = localData?.nombre ?: "Mi local",
                                    movimientos = movimientos,
                                    clientes = clientes
                                )
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Compartir PDF"))
                        } catch (e: Exception) {
                            CrashLogger.log(e, "exportarResumenDia")
                        } finally {
                            generando = null
                        }
                    }
                }
            )

            ExportarCard(
                icono = Icons.Default.People,
                titulo = "Estado de deudas",
                descripcion = "Lista de todos los clientes con deuda, ordenados de mayor a menor",
                cargando = generando == "deudas",
                onClick = {
                    generando = "deudas"
                    scope.launch {
                        try {
                            val intent = withContext(Dispatchers.IO) {
                                PdfExportUtil.generarEstadoDeudas(
                                    context = context,
                                    localNombre = localData?.nombre ?: "Mi local",
                                    clientes = clientes
                                )
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Compartir PDF"))
                        } catch (e: Exception) {
                            CrashLogger.log(e, "exportarEstadoDeudas")
                        } finally {
                            generando = null
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ExportarCard(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    titulo: String,
    descripcion: String,
    cargando: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = !cargando
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icono, null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    descripcion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (cargando) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.PictureAsPdf, null, Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
