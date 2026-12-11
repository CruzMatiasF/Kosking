package com.kosking.app.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.scanner.PantallaExitoAnotacion
import com.kosking.app.util.CrashLogger
import com.kosking.app.util.PdfExportUtil
import java.text.SimpleDateFormat
import java.util.*

@Composable
internal fun TabCuaderno(
    movimientosVm: MovimientosViewModel,
    clientes: List<Cliente>,
    nombreLocal: String = "",
    puedeUsarFeaturesPremium: Boolean = false,
    onVerCliente: (String) -> Unit = {},
    onVerPlanes: () -> Unit = {},
) {
    val movimientosLocal by movimientosVm.movimientosLocal.collectAsState()
    var visitaParaCompartir by remember { mutableStateOf<VisitaAgrupada?>(null) }

    visitaParaCompartir?.let { visita ->
        val clientesMap2 = remember(clientes) { clientes.associateBy { it.id } }
        val nombreClienteOverlay = clientesMap2[visita.clienteId]?.nombre ?: "Cliente"
        PantallaExitoAnotacion(
            nombreCliente = nombreClienteOverlay,
            nombreLocal = nombreLocal.ifBlank { "Mi local" },
            items = visita.movimientos.map { mov ->
                ItemAnotado(
                    nombre = mov.producto.ifBlank { "Anotación" },
                    precio = if (mov.cantidad > 0) mov.monto / mov.cantidad else mov.monto,
                    cantidad = mov.cantidad.coerceAtLeast(1)
                )
            },
            tipo = TipoMovimiento.CARGO,
            onListo = { visitaParaCompartir = null }
        )
        return
    }


    val inicioMes = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val hace7Dias = remember { System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000 }
    val fechaMinima = if (puedeUsarFeaturesPremium) inicioMes else hace7Dias
    val hayMovsAnteriores = remember(movimientosLocal) {
        !puedeUsarFeaturesPremium && movimientosLocal.any {
            !it.anulado && it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO &&
            it.fecha.toDate().time < hace7Dias && it.fecha.toDate().time >= inicioMes
        }
    }

    val clientesMap = remember(clientes) { clientes.associateBy { it.id } }
    val fmtHora    = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val fmtDiaLong = remember { SimpleDateFormat("EEEE d 'de' MMMM", Locale.forLanguageTag("es-AR")) }

    // Solo días con movimientos de fiado, más reciente primero
    val paginas = remember(movimientosLocal, fechaMinima) {
        val cal = Calendar.getInstance()
        movimientosLocal
            .filter { !it.anulado && it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO && it.fecha.toDate().time >= fechaMinima }
            .groupBy { mov ->
                cal.time = mov.fecha.toDate()
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            .entries
            .sortedByDescending { it.key }
            .map { (diaMs, movs) ->
                // Agrupar por grupoId: movimientos sin grupoId son grupos individuales
                val visitas = movs
                    .groupBy { mov -> mov.grupoId.ifBlank { mov.id } }
                    .values
                    .map { grupo ->
                        // Hora = el movimiento más reciente del grupo
                        val horaMs = grupo.maxOf { it.fecha.seconds }
                        VisitaAgrupada(
                            clienteId = grupo.first().clienteId,
                            movimientos = grupo.sortedBy { it.producto },
                            horaMs = horaMs,
                            total = grupo.sumOf { it.monto },
                            anotadoPor = grupo.first().anotadoPorNombre
                        )
                    }
                    .sortedByDescending { it.horaMs }
                PaginaDia(
                    diaMs = diaMs,
                    titulo = fmtDiaLong.format(Date(diaMs)).replaceFirstChar { it.uppercase() },
                    visitas = visitas
                )
            }
    }

    val totalMesAnotado = remember(movimientosLocal) {
        movimientosLocal.sumOf { mov ->
            if (!mov.anulado && mov.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO && mov.fecha.toDate().time >= inicioMes) mov.monto else 0.0
        }
    }

    if (paginas.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            Text(
                "Cuaderno",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )
            HorizontalDivider()
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook, null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                    Text(
                        if (puedeUsarFeaturesPremium) "Sin movimientos este mes" else "Sin movimientos en los últimos 7 días",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Cuando anotes a un cliente aparece acá el registro del día",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    var empleadoFiltro by remember { mutableStateOf("") }

    val pagerState = rememberPagerState(pageCount = { paginas.size })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Si Firestore actualiza paginas y el índice actual queda fuera de rango, volver al último válido
    LaunchedEffect(paginas.size) {
        if (paginas.isNotEmpty() && pagerState.currentPage >= paginas.size) {
            pagerState.scrollToPage(paginas.lastIndex)
        }
    }

    // Limpiar filtro de empleado al cambiar de día
    LaunchedEffect(pagerState.currentPage) { empleadoFiltro = "" }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Cuaderno",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
        )
        HorizontalDivider()
        // Resumen del mes
        val clientesDistintosMes = remember(movimientosLocal) {
            movimientosLocal
                .filter { !it.anulado && it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO && it.fecha.toDate().time >= inicioMes }
                .map { it.clienteId }.distinct().size
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Anotado en el mes", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f))
                        Text("$${"%.0f".format(totalMesAnotado)}",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Clientes distintos", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f))
                        Text("$clientesDistintosMes",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        HorizontalDivider()

        // Navegación de páginas
        val paginaActual = paginas.getOrNull(pagerState.currentPage) ?: return@Column
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                enabled = pagerState.currentPage < paginas.lastIndex
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Día anterior", Modifier.size(20.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    paginaActual.titulo,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${pagerState.currentPage + 1} / ${paginas.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                enabled = pagerState.currentPage > 0
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, "Día siguiente", Modifier.size(20.dp))
            }
            if (puedeUsarFeaturesPremium) {
                IconButton(onClick = {
                    scope.launch {
                        try {
                            val movsDia = paginas.getOrNull(pagerState.currentPage)?.visitas
                                ?.flatMap { it.movimientos } ?: emptyList()
                            val intent = withContext(Dispatchers.IO) {
                                PdfExportUtil.generarCuadernoDia(
                                    context = context,
                                    localNombre = nombreLocal.ifBlank { "Mi local" },
                                    tituloDia = paginaActual.titulo,
                                    movimientos = movsDia,
                                    clientes = clientes
                                )
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Compartir PDF"))
                        } catch (e: Exception) {
                            CrashLogger.log(e, "exportarCuadernoDia")
                        }
                    }
                }) {
                    Icon(Icons.Default.PictureAsPdf, "Exportar PDF del día", Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Banner de historial limitado (solo cuando está en el último día disponible)
        if (hayMovsAnteriores && pagerState.currentPage == paginas.lastIndex) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onVerPlanes() },
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, null, Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(
                        "El cuaderno del plan gratuito muestra los últimos 7 días. Activá premium para ver el mes completo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HorizontalDivider()

        // Chips de filtro por empleado (solo si hay más de uno en la página actual)
        val paginaActualEmpleados = remember(pagerState.currentPage, paginas) {
            paginas.getOrNull(pagerState.currentPage)
                ?.visitas
                ?.map { it.anotadoPor }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.sorted()
                ?: emptyList()
        }
        if (paginaActualEmpleados.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = empleadoFiltro.isEmpty(),
                    onClick = { empleadoFiltro = "" },
                    label = { Text("Todos") }
                )
                paginaActualEmpleados.forEach { emp ->
                    FilterChip(
                        selected = empleadoFiltro == emp,
                        onClick = { empleadoFiltro = if (empleadoFiltro == emp) "" else emp },
                        label = { Text(emp) }
                    )
                }
            }
            HorizontalDivider()
        }

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { pageIndex ->
            val pagina = paginas.getOrNull(pageIndex) ?: return@HorizontalPager
            val visitasFiltradas = if (empleadoFiltro.isEmpty()) pagina.visitas
                                   else pagina.visitas.filter { it.anotadoPor == empleadoFiltro }
            val anotadoDia = visitasFiltradas.sumOf { it.total }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Resumen compacto del día
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${visitasFiltradas.size} anotaciones · $${"%.0f".format(anotadoDia)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Visitas agrupadas
                items(visitasFiltradas, key = { it.movimientos.firstOrNull()?.id ?: "${it.clienteId}_${it.horaMs}" }) { visita ->
                    val nombreCliente = clientesMap[visita.clienteId]?.nombre ?: "Cliente"
                    val productosResumen = visita.movimientos.joinToString(" · ") { mov ->
                        buildString {
                            if (mov.producto.isNotBlank()) append(mov.producto) else append("Cargo")
                            if (mov.cantidad > 1) append(" ×${mov.cantidad}")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onVerCliente(visita.clienteId) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        // Izquierda: nombre + badge + productos
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    nombreCliente,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                // Badge quién anotó
                                val esEmpleado = visita.anotadoPor.isNotBlank()
                                Surface(
                                    color = if (esEmpleado) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        if (esEmpleado) visita.anotadoPor else "dueño",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (esEmpleado) MaterialTheme.colorScheme.onSecondaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                productosResumen,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }

                        // Derecha: share + monto + hora
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = { visitaParaCompartir = visita },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = "Compartir comprobante",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "-$${"%.0f".format(visita.total)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    fmtHora.format(Date(visita.horaMs * 1000)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

private data class VisitaAgrupada(
    val clienteId: String,
    val movimientos: List<Movimiento>,
    val horaMs: Long,
    val total: Double,
    val anotadoPor: String = ""
)

private data class PaginaDia(
    val diaMs: Long,
    val titulo: String,
    val visitas: List<VisitaAgrupada>
)

@Composable
private fun ResumenTile(
    label: String,
    monto: Double,
    color: androidx.compose.ui.graphics.Color,
    onColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(color = color, shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = onColor.copy(alpha = 0.7f))
            Text(
                "$${"%.0f".format(monto)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = onColor
            )
        }
    }
}
