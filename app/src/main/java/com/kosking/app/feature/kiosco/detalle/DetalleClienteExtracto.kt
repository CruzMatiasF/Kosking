package com.kosking.app.feature.kiosco.detalle

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.quienAnoto
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val fmtHora  = SimpleDateFormat("HH:mm", Locale.getDefault())
private val fmtCorto = SimpleDateFormat("d MMM", Locale.getDefault())
private val fmtLargo = SimpleDateFormat("d MMM yyyy", Locale.getDefault())

data class VisitaExtracto(
    val fecha: Date,
    val tipo: com.kosking.app.modelo.TipoMovimiento,
    val conceptos: List<String>,
    val monto: Double,
    val saldoAcumulado: Double,
    val anotadoPor: String = "",
    val movimientoIds: List<String> = emptyList(),
    val tachado: Boolean = false
)

fun construirExtracto(movimientos: List<Movimiento>, duenoUid: String = ""): List<VisitaExtracto> {
    val fmtKey = SimpleDateFormat("HH:mm_ddMMyyyy", Locale.getDefault())
    var saldo = 0.0
    val entradas = movimientos
        .filter { !it.anulado }
        .sortedBy { it.fecha.toDate() }
        .groupBy { mov -> mov.grupoId.ifBlank { fmtKey.format(mov.fecha.toDate()) } }
        .entries
        .sortedBy { (_, movs) -> movs.first().fecha.toDate() }
        .map { (_, movs) ->
            val mov0 = movs.first()
            val totalCargo = movs.filter { it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO }.sumOf { it.monto }
            val totalPago = movs.filter { it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.PAGO }.sumOf { it.monto }
            saldo += totalCargo - totalPago
            val esTodoPago = movs.all { it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.PAGO }
            val conceptos = if (esTodoPago) {
                listOf("Pago recibido")
            } else {
                movs.filter { it.tipoEnum != com.kosking.app.modelo.TipoMovimiento.PAGO }
                    .map { it.producto.ifBlank { "Anotación" } }
            }
            VisitaExtracto(
                fecha = mov0.fecha.toDate(),
                tipo = if (esTodoPago) com.kosking.app.modelo.TipoMovimiento.PAGO else com.kosking.app.modelo.TipoMovimiento.CARGO,
                conceptos = conceptos,
                monto = if (esTodoPago) totalPago else totalCargo,
                saldoAcumulado = saldo,
                anotadoPor = mov0.quienAnoto(duenoUid),
                movimientoIds = movs.map { it.id }
            )
        }

    // Un cargo queda tachado si existe algún pago que ocurrió en igual o posterior fecha
    val fechaUltimoPago = entradas.filter { it.tipo == com.kosking.app.modelo.TipoMovimiento.PAGO }.maxOfOrNull { it.fecha.time }
    val resultado = if (fechaUltimoPago != null) {
        entradas.map { e ->
            if (e.tipo == com.kosking.app.modelo.TipoMovimiento.CARGO && e.fecha.time <= fechaUltimoPago) e.copy(tachado = true)
            else e
        }
    } else entradas

    return resultado.reversed()
}

private fun formatearFechaExtracto(fecha: Date): String {
    val hoy = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val ayer = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val anioActual = Calendar.getInstance().get(Calendar.YEAR)
    val anioFecha = Calendar.getInstance().apply { time = fecha }.get(Calendar.YEAR)

    return when {
        fecha.time >= hoy.timeInMillis  -> "Hoy · ${fmtHora.format(fecha)}"
        fecha.time >= ayer.timeInMillis -> "Ayer · ${fmtHora.format(fecha)}"
        anioFecha < anioActual          -> fmtLargo.format(fecha)
        else                            -> fmtCorto.format(fecha)
    }
}

@Composable
fun FilaExtracto(
    visita: VisitaExtracto,
    onClick: () -> Unit,
    onCompartir: (() -> Unit)? = null,
) {
    val esCargo = visita.tipo != com.kosking.app.modelo.TipoMovimiento.PAGO
    val tachado = visita.tachado
    val conceptoStr = visita.conceptos.joinToString(", ")

    val iconBg = when {
        tachado -> MaterialTheme.colorScheme.surfaceVariant
        esCargo -> MaterialTheme.colorScheme.errorContainer
        else    -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val iconTint = when {
        tachado -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        esCargo -> MaterialTheme.colorScheme.error
        else    -> MaterialTheme.colorScheme.tertiary
    }
    val textColor = if (tachado) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.onSurface
    val montoColor = when {
        tachado -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        esCargo -> MaterialTheme.colorScheme.error
        else    -> MaterialTheme.colorScheme.tertiary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(color = iconBg, shape = RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (esCargo) Icons.Default.Add else Icons.Default.Remove,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = iconTint
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                conceptoStr,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = textColor,
                textDecoration = if (tachado) TextDecoration.LineThrough else TextDecoration.None
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    formatearFechaExtracto(visita.fecha),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (tachado) 0.4f else 1f)
                )
                if (visita.anotadoPor.isNotBlank()) {
                    Text("·", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (tachado) 0.4f else 1f))
                    Text(
                        visita.anotadoPor,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (tachado) 0.4f else 1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${if (esCargo) "+" else "-"}$${"%,.0f".format(visita.monto)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = montoColor,
                    fontSize = 15.sp,
                    textDecoration = if (tachado) TextDecoration.LineThrough else TextDecoration.None
                )
                if (!esCargo && visita.saldoAcumulado > 0) {
                    Text(
                        "Saldo $${ "%,.0f".format(visita.saldoAcumulado) }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (onCompartir != null) {
                IconButton(onClick = onCompartir, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = "Compartir comprobante",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}
