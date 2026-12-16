package com.kosking.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun ConfirmarSalidaDialog(
    titulo: String = "¿Salir sin confirmar?",
    textoCancelar: String = "Cancelar",
    onSalir: () -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = { Text("Tenés productos en el carrito que no fueron confirmados. Si salís, se van a perder.") },
        confirmButton = {
            TextButton(onClick = onSalir) {
                Text("Salir", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text(textoCancelar) }
        }
    )
}
