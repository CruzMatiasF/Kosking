package com.kosking.app.feature.kiosco

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.modelo.Venta
import com.kosking.app.scanner.PantallaExitoAnotacion
import com.kosking.app.ui.theme.Verde
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaHistorialVentas(
    ventas: List<Venta>,
    nombreLocal: String = "",
    onVolver: () -> Unit
) {
    val limite90Dias = remember {
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -90) }.timeInMillis
    }

    val fmtHora    = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val fmtDiaLong = remember { SimpleDateFormat("EEEE d 'de' MMMM", Locale.forLanguageTag("es-AR")) }

    val ventasPorDia = remember(ventas) {
        val cal = Calendar.getInstance()

        fun dayKey(timeMs: Long): Long {
            cal.timeInMillis = timeMs
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        ventas
            .filter { it.fecha.toDate().time >= limite90Dias }
            .groupBy { dayKey(it.fecha.toDate().time) }
            .entries
            .sortedByDescending { it.key }
            .map { (diaMs, lista) -> diaMs to lista.sortedByDescending { it.fecha.toDate().time } }
    }

    var ventaParaCompartir by remember { mutableStateOf<Venta?>(null) }
    ventaParaCompartir?.let { venta ->
        val itemsTicket = listOf(ItemAnotado(
            nombre = if (venta.items.isNotEmpty()) venta.items.joinToString(", ") else "Venta",
            precio = venta.total,
            cantidad = 1
        ))
        PantallaExitoAnotacion(
            nombreCliente = "",
            nombreLocal = nombreLocal,
            items = itemsTicket,
            tipo = TipoMovimiento.VENTA,
            onListo = { ventaParaCompartir = null }
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = { Text("Historial de ventas", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                windowInsets = WindowInsets(0.dp)
            )
        }
    ) { padding ->
        if (ventasPorDia.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        Icons.Default.ShoppingCart, null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                    Text(
                        "Sin ventas en los últimos 90 días",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Scaffold
        }

        val pagerState = rememberPagerState(pageCount = { ventasPorDia.size })
        val scope = rememberCoroutineScope()
        val (diaMs, _) = ventasPorDia[pagerState.currentPage]

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    fmtDiaLong.format(Date(diaMs)).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "${pagerState.currentPage + 1} / ${ventasPorDia.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { pageIndex ->
                val (_, ventasDia) = ventasPorDia[pageIndex]
                val totalDia = ventasDia.sumOf { it.total }
                val cantVentas = ventasDia.size

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "$cantVentas venta${if (cantVentas != 1) "s" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (totalDia > 0) Text(
                                "$${"%.0f".format(totalDia)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Verde
                            )
                        }
                        HorizontalDivider()
                    }

                    items(ventasDia, key = { "v_${it.id}" }) { venta ->
                        val resumenItems = venta.items.take(3).joinToString(", ")
                            .let { if (venta.items.size > 3) "$it…" else it }
                        ListItem(
                            leadingContent = {
                                Icon(
                                    Icons.Default.ShoppingCart, null,
                                    Modifier.size(18.dp), tint = Verde
                                )
                            },
                            headlineContent = {
                                Text(
                                    "$${"%.0f".format(venta.total)}",
                                    fontWeight = FontWeight.SemiBold,
                                    color = Verde
                                )
                            },
                            supportingContent = if (resumenItems.isNotBlank()) {
                                {
                                    Text(
                                        resumenItems,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else null,
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { ventaParaCompartir = venta },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Share,
                                            contentDescription = "Compartir",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        fmtHora.format(venta.fecha.toDate()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    enabled = pagerState.currentPage < ventasPorDia.lastIndex
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Día anterior")
                }
                Text(
                    "Cambiar día",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                    enabled = pagerState.currentPage > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Día siguiente")
                }
            }
        }
    }
}
