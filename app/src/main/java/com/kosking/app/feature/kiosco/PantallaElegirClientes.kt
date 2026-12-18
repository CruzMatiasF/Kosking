package com.kosking.app.feature.kiosco

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.LIMITE_CLIENTES_GRATIS

/**
 * Se muestra cuando el plan gratis tiene más clientes de los que permite (por ejemplo, al terminar la prueba).
 * El kiosco elige con cuáles sigue fiando. Los demás quedan en pausa: se ven y se les cobra, pero no se les anota más.
 */
@Composable
fun PantallaElegirClientes(
    clientes: List<Cliente>,
    cargando: Boolean,
    onConfirmar: (Set<String>) -> Unit,
    onVerPlanes: () -> Unit,
) {
    var elegidos by remember { mutableStateOf(setOf<String>()) }
    val ordenados = remember(clientes) { clientes.sortedByDescending { it.deudaTotal } }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(
                        "Elegí tus $LIMITE_CLIENTES_GRATIS clientes",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "El plan gratis permite fiar a $LIMITE_CLIENTES_GRATIS clientes. Elegí con cuáles seguís. " +
                            "Los demás quedan en pausa: no pierden nada, los ves y les cobrás lo que deben.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(ordenados, key = { it.id }) { cliente ->
                        val marcado = cliente.id in elegidos
                        val puedeMarcar = marcado || elegidos.size < LIMITE_CLIENTES_GRATIS
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (marcado) MaterialTheme.colorScheme.primaryContainer
                                                 else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = puedeMarcar) {
                                    elegidos = if (marcado) elegidos - cliente.id else elegidos + cliente.id
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = marcado,
                                    enabled = puedeMarcar,
                                    onCheckedChange = {
                                        elegidos = if (marcado) elegidos - cliente.id else elegidos + cliente.id
                                    }
                                )
                                Text(
                                    cliente.nombre,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (cliente.deudaTotal > 0) {
                                    Text(
                                        "$${"%.0f".format(cliente.deudaTotal)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onConfirmar(elegidos) },
                        enabled = !cargando && elegidos.size == LIMITE_CLIENTES_GRATIS,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (cargando) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text(
                                "Confirmar (${elegidos.size} de $LIMITE_CLIENTES_GRATIS)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onVerPlanes,
                        enabled = !cargando,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Prefiero fiar a todos: ver planes")
                    }
                }
            }
        }
    }
}
