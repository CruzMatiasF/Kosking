package com.kosking.app.dueno.local

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kosking.app.datos.PreferenciasRepository
import com.kosking.app.modelo.Local

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaConfigurarLocal(
    localData: Local,
    cargando: Boolean = false,
    onGuardar: (nombre: String, direccion: String, telefono: String) -> Unit,
    onVolver: () -> Unit
) {
    val context = LocalContext.current
    var nombre by remember(localData) { mutableStateOf(localData.nombre) }
    var direccion by remember(localData) { mutableStateOf(localData.direccion) }
    var telefono by remember(localData) { mutableStateOf(localData.telefono) }
    var empleadosVerDeuda by remember { mutableStateOf(PreferenciasRepository.getEmpleadosVerDeuda(context)) }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = { Text("Ajustes del local") },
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "DATOS DEL LOCAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre del local") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = direccion,
                onValueChange = { direccion = it },
                label = { Text("Dirección") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = telefono,
                onValueChange = { telefono = it },
                label = { Text("Teléfono") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            Text(
                "NEGOCIO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Empleados ven deuda total", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Permitir que tus empleados vean el monto total adeudado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = empleadosVerDeuda,
                    onCheckedChange = { empleadosVerDeuda = it; PreferenciasRepository.setEmpleadosVerDeuda(context, it) }
                )
            }

            HorizontalDivider()

            Button(
                onClick = { onGuardar(nombre.trim(), direccion.trim(), telefono.trim()) },
                enabled = !cargando && nombre.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (cargando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Guardar cambios")
            }
        }
    }
}
