package com.kosking.app.home

import android.content.Intent
import androidx.compose.foundation.background
import com.kosking.app.datos.SesionState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun TabMas(
    sesion: SesionState,
    onCerrarSesion: () -> Unit,
    onConfigurarPerfil: () -> Unit,
    onAbrirPerfil: () -> Unit = {},
    onConfiguracion: () -> Unit,
    onApariencia: () -> Unit = {},
    onExportar: () -> Unit = {},
    onMiEquipo: () -> Unit = {},
    onMiPlan: () -> Unit = {},
    onSoporte: () -> Unit = {},
    onAcercaDe: () -> Unit,
) {
    val estaLogueado = sesion.estaLogueado
    val nombreUsuario = sesion.nombre
    val esDueno = sesion is SesionState.Dueno
    val esEmpleado = sesion is SesionState.Empleado
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        // ── PERFIL / CUENTA ──────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAbrirPerfil)
                .padding(vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier.size(52.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    nombreUsuario.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(nombreUsuario.ifBlank { "Mi cuenta" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text(
                    when {
                        esDueno -> "Dueño de local"
                        esEmpleado -> "Empleado"
                        else -> "Sin local asignado"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (estaLogueado) {

            // ── MI LOCAL (solo dueño) ────────────────────────────────
            if (esDueno) {
                Spacer(Modifier.height(4.dp))
                SeccionHeader("MI LOCAL")
                Card(modifier = Modifier.fillMaxWidth()) {
                    MasItem(Icons.Default.Settings, "Ajustes del local",
                        "Nombre, dirección, teléfono, empleados", onConfiguracion)
                    HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                    MasItem(Icons.Default.Groups, "Mi Equipo",
                        "Empleados, accesos y actividad", onMiEquipo)
                    HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                    MasItem(Icons.Default.PictureAsPdf, "Exportar datos",
                        "Generá PDFs del resumen del día o historial", onExportar)
                    HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                    MasItem(Icons.Default.Star, "Mi plan",
                        "Gratis, prueba o plan premium", onMiPlan)
                }
            }

            // ── PREFERENCIAS ─────────────────────────────────────────
            Spacer(Modifier.height(4.dp))
            SeccionHeader("PREFERENCIAS")
            Card(modifier = Modifier.fillMaxWidth()) {
                MasItem(Icons.Default.Palette, "Apariencia",
                    "Tema claro, oscuro o según el sistema", onApariencia)
            }

            // ── APP ──────────────────────────────────────────────────
            Spacer(Modifier.height(4.dp))
            SeccionHeader("APP")
            Card(modifier = Modifier.fillMaxWidth()) {
                MasItem(Icons.AutoMirrored.Filled.HelpOutline, "Ayuda y soporte",
                    "WhatsApp, correo y preguntas frecuentes", onSoporte)
                HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                MasItem(Icons.Default.Info, "Acerca de Kosking",
                    "Versión y créditos", onAcercaDe)
                HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                MasItem(
                    icono = Icons.Default.Share,
                    titulo = "Compartir con un amigo",
                    subtitulo = "Recomendá Kosking",
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT,
                                "¡Usá Kosking para manejar los fiaditos de tu local! Es gratis para empezar. Buscalo como \"Kosking\" en Play Store 📱")
                        }
                        context.startActivity(Intent.createChooser(intent, "Compartir Kosking"))
                    }
                )
            }

            // ── CERRAR SESIÓN ─────────────────────────────────────────
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onCerrarSesion,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Cerrar sesión")
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SeccionHeader(titulo: String) {
    Text(
        titulo,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
    )
}

@Composable
private fun MasItem(
    icono: ImageVector,
    titulo: String,
    subtitulo: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(titulo, style = MaterialTheme.typography.bodyMedium) },
        supportingContent = {
            Text(subtitulo, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        leadingContent = {
            Icon(icono, null, Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary)
        },
        trailingContent = {
            Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}
