package com.kosking.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kosking.app.modelo.Local
import com.kosking.app.modelo.diasRestantesTrial
import com.kosking.app.modelo.enTrial
import com.kosking.app.modelo.tienePlan
import com.kosking.app.modelo.trialYaUsado

@Composable
fun BannerPlan(
    local: Local?,
    esEmpleado: Boolean = false,
    onActivar: () -> Unit,
) {
    if (local == null || local.tienePlan || esEmpleado) return

    val enTrial = local.enTrial
    val dias = local.diasRestantesTrial
    val trialVencido = local.trialYaUsado && !enTrial

    val sinTrialUsado = !local.trialYaUsado && !enTrial

    // Mostrar en casos urgentes o para invitar a arrancar el trial
    val mostrar = trialVencido || (enTrial && dias <= 5) || sinTrialUsado
    if (!mostrar) return

    val (texto, esUrgente, ctaLabel) = when {
        trialVencido -> Triple("Tu prueba gratuita venció — activá el plan completo", true, "Activar")
        dias <= 1 -> Triple("Hoy vence tu prueba gratuita", true, "Activar")
        enTrial -> Triple("Te quedan $dias días de prueba gratuita", false, "Activar")
        else -> Triple("Probá Kosking Premium gratis por 30 días", false, "Probar")
    }

    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onActivar() },
        color = if (esUrgente) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (esUrgente) MaterialTheme.colorScheme.onErrorContainer
                       else MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                texto,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (esUrgente) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f)
            )
            Text(
                ctaLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (esUrgente) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}
