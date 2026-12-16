package com.kosking.app.ajustes

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.kosking.app.billing.BillingResult2
import com.kosking.app.billing.BillingViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.modelo.diasRestantesTrial
import com.kosking.app.modelo.enTrial
import com.kosking.app.modelo.tienePlan
import com.kosking.app.modelo.trialYaUsado

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaMiPlan(
    onVolver: () -> Unit,
    localVm: LocalViewModel,
    billingVm: BillingViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val estado by billingVm.estado.collectAsState()
    val localData by localVm.localData.collectAsState()
    var iniciandoTrial by remember { mutableStateOf(false) }

    val tienePlan = localData.tienePlan
    val enTrial = localData.enTrial
    val trialYaUsado = localData.trialYaUsado
    val diasRestantes = localData.diasRestantesTrial

    LaunchedEffect(Unit) {
        billingVm.setOnPurchaseConfirmed { purchaseToken ->
            localVm.activarPlan(purchaseToken)
        }
    }

    LaunchedEffect(estado) {
        if (estado is BillingResult2.CompraExitosa) {
            billingVm.resetEstado()
            onVolver()
        }
    }

    LaunchedEffect(enTrial) {
        if (iniciandoTrial && enTrial) onVolver()
    }

    if (estado is BillingResult2.Error) {
        AlertDialog(
            onDismissRequest = { billingVm.resetEstado() },
            title = { Text("Error") },
            text = { Text((estado as BillingResult2.Error).mensaje) },
            confirmButton = {
                TextButton(onClick = { billingVm.resetEstado() }) { Text("Aceptar") }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Mi plan") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                windowInsets = WindowInsets(0)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // ── Banner de estado actual ──────────────────────────────────────
            when {
                tienePlan -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Plan activo", fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("Tenés acceso completo. Gestioná tu suscripción desde Google Play.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
                enTrial -> {
                    val urgente = diasRestantes <= 5
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (urgente) MaterialTheme.colorScheme.errorContainer
                                else MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.HourglassBottom, null)
                            Column {
                                Text(
                                    if (diasRestantes <= 1) "Hoy vence tu prueba gratuita"
                                    else "Prueba gratuita · $diasRestantes días restantes",
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Activá el plan para no perder el acceso.",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                trialYaUsado -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, null,
                                tint = MaterialTheme.colorScheme.onErrorContainer)
                            Column {
                                Text("Tu prueba gratuita venció",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer)
                                Text("Activá el plan para volver a usar todas las funciones.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
                else -> {
                    Spacer(Modifier.height(8.dp))
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Probá todo gratis por 30 días",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Sin tarjeta. Sin compromiso. Cancelás cuando querés.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            // ── Cards con scroll horizontal ──────────────────────────────────
            val pagerState = rememberPagerState(pageCount = { 2 })

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().height(480.dp)
            ) { page ->
            when (page) {
            0 -> {
                // Tarjeta Premium
                Card(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // ── Contenido ─────────────────────────────────────────
                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("PREMIUM",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary)
                                if (!tienePlan) {
                                    Surface(
                                        shape = RoundedCornerShape(50.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(if (!trialYaUsado) "30 DÍAS GRATIS" else "RECOMENDADO",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Todo lo del gratis, más:",
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                            if (!tienePlan && !trialYaUsado) {
                                Text("Probalo gratis · después suscripción mensual",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                            } else if (!tienePlan) {
                                Text("Suscripción mensual · precio confirmado en Google Play",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                            }
                            Spacer(Modifier.height(16.dp))
                            FilaMiPlan(Icons.Default.People, "Clientes ilimitados", onPrimary = true)
                            FilaMiPlan(Icons.Default.Receipt, "Historial completo sin límites", onPrimary = true)
                            FilaMiPlan(Icons.AutoMirrored.Filled.MenuBook, "Cuaderno del mes completo", onPrimary = true)
                            FilaMiPlan(Icons.Default.QrCodeScanner, "Escáner de código de barras", onPrimary = true)
                            FilaMiPlan(Icons.Default.Groups, "Equipo ilimitado de empleados", onPrimary = true)
                            FilaMiPlan(Icons.AutoMirrored.Filled.Chat, "WhatsApp con clientes", onPrimary = true)
                            FilaMiPlan(Icons.Default.PictureAsPdf, "Exportar reportes PDF", onPrimary = true)
                        }

                        // ── Acciones (siempre al fondo) ───────────────────────
                        Column {
                            when {
                                tienePlan -> {
                                    Button(onClick = {}, enabled = false,
                                        modifier = Modifier.fillMaxWidth().height(52.dp),
                                        shape = RoundedCornerShape(14.dp)) {
                                        Text("Plan activo")
                                    }
                                }
                                enTrial || trialYaUsado -> {
                                    Button(
                                        onClick = { billingVm.iniciarCompra(context as Activity) },
                                        enabled = estado !is BillingResult2.Cargando,
                                        modifier = Modifier.fillMaxWidth().height(52.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (estado is BillingResult2.Cargando) {
                                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Icon(Icons.Default.Star, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (enTrial) "Activar plan · no pierdas el acceso"
                                                else "Activar plan premium",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = { iniciandoTrial = true; localVm.iniciarTrial() },
                                        enabled = !iniciandoTrial,
                                        modifier = Modifier.fillMaxWidth().height(52.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (iniciandoTrial) {
                                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Text("Probá 30 días gratis",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { billingVm.iniciarCompra(context as Activity) },
                                        enabled = estado !is BillingResult2.Cargando,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text("Activar directamente sin prueba",
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            if (!tienePlan) {
                                Spacer(Modifier.height(8.dp))
                                Text("Pago seguro a través de Google Play. Cancelás cuando querés.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }

            } // page 0
            else -> {
                // Tarjeta Gratis
                Card(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // ── Contenido ─────────────────────────────────────────
                        Column {
                            Text("GRATIS", style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text("$0 / mes · para siempre",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            FilaMiPlan(Icons.Default.People, "Hasta 5 clientes")
                            FilaMiPlan(Icons.Default.Edit, "Anotar fiaditos")
                            FilaMiPlan(Icons.Default.AttachMoney, "Registrar pagos")
                            FilaMiPlan(Icons.Default.Receipt, "Historial últimos 30 días")
                            FilaMiPlan(Icons.AutoMirrored.Filled.MenuBook, "Cuaderno últimos 7 días")
                        }

                        // ── Acciones (siempre al fondo) ───────────────────────
                        Column {
                            OutlinedButton(
                                onClick = {},
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                enabled = false
                            ) {
                                Text(if (tienePlan) "Plan básico" else "Tu plan actual")
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Sin tarjeta requerida · disponible siempre.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center,
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            } // else page 1
            } // when(page)
            } // HorizontalPager

            // Dots indicador
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(2) { i ->
                    Box(
                        modifier = Modifier
                            .size(if (i == pagerState.currentPage) 20.dp else 6.dp, 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (i == pagerState.currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
            } // Column
        }
    }
}

@Composable
private fun FilaMiPlan(
    icon: ImageVector,
    texto: String,
    onPrimary: Boolean = false,
) {
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.CheckCircle, null,
            modifier = Modifier.size(18.dp),
            tint = if (onPrimary) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        Text(texto,
            style = MaterialTheme.typography.bodyMedium,
            color = if (onPrimary) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
