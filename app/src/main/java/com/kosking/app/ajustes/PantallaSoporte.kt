package com.kosking.app.ajustes

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val EMAIL_SOPORTE = "matiasfc.info@gmail.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaSoporte(onVolver: () -> Unit) {
    val context = LocalContext.current

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Ayuda y soporte") },
                windowInsets = WindowInsets(0),
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Text(
                "CONTACTO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            SoporteCard(
                icono = Icons.Default.Email,
                titulo = "Correo electrónico",
                descripcion = EMAIL_SOPORTE,
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:$EMAIL_SOPORTE")
                        putExtra(Intent.EXTRA_SUBJECT, "Soporte Kosking")
                    }
                    try { context.startActivity(Intent.createChooser(intent, "Enviar correo")) }
                    catch (_: ActivityNotFoundException) {}
                }
            )

            Text(
                "PREGUNTAS FRECUENTES",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp)
            )

            // Preguntas agrupadas en una card (antes estaban sueltas)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                FaqItem(
                    pregunta = "¿Cómo agrego un empleado?",
                    respuesta = "Andá a Más → Mi equipo y compartí el código de acceso con tu empleado."
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                FaqItem(
                    pregunta = "¿Los datos se guardan si no hay internet?",
                    respuesta = "Sí, Kosking funciona offline y sincroniza automáticamente cuando vuelve la conexión."
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                FaqItem(
                    pregunta = "¿Cómo elimino un movimiento?",
                    respuesta = "Entrá al detalle del movimiento y usá la opción Anular. Los movimientos anulados no se borran, quedan como registro."
                )
            }
        }
    }
}

@Composable
private fun SoporteCard(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    titulo: String,
    descripcion: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        ListItem(
            headlineContent = { Text(titulo, fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text(descripcion, style = MaterialTheme.typography.bodySmall) },
            leadingContent = {
                Icon(icono, null, Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary)
            },
            trailingContent = {
                Icon(Icons.Default.ChevronRight, null, Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        )
    }
}

@Composable
private fun FaqItem(pregunta: String, respuesta: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(pregunta, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(respuesta, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
