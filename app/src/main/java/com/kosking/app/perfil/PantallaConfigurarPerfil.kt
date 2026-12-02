package com.kosking.app.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.kosking.app.datos.UsuarioRepository
import com.kosking.app.modelo.Usuario
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaConfigurarPerfil(
    nombreActual: String,
    emailActual: String,
    usuario: Usuario? = null,
    onVolver: () -> Unit
) {
    var nombre by remember { mutableStateOf(nombreActual) }
    var telefono by remember { mutableStateOf(usuario?.telefono ?: "") }
    var dni by remember { mutableStateOf(usuario?.dni ?: "") }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val rolTexto = when (usuario?.rol) {
        "dueno" -> "Dueño de local"
        "empleado" -> "Empleado"
        else -> "Cuenta personal"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Información personal") },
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
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (nombre.isNotBlank()) {
                    Text(
                        nombre.first().uppercase(),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        Icons.Default.Person, null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Campos editables
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "TU CUENTA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )

                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it; error = "" },
                    label = { Text("Nombre de usuario") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = error.isNotBlank()
                )

                OutlinedTextField(
                    value = emailActual,
                    onValueChange = {},
                    label = { Text("Correo electrónico") },
                    singleLine = true,
                    enabled = false,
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

                OutlinedTextField(
                    value = dni,
                    onValueChange = { dni = it },
                    label = { Text("DNI") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rolTexto,
                    onValueChange = {},
                    label = { Text("Rol de la cuenta") },
                    singleLine = true,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error.isNotBlank()) {
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Button(
                onClick = {
                    if (nombre.isBlank()) { error = "El nombre no puede estar vacío"; return@Button }
                    guardando = true
                    scope.launch {
                        try {
                            val auth = FirebaseAuth.getInstance()
                            val uid = auth.currentUser?.uid
                            if (uid != null) {
                                UsuarioRepository.actualizarDatosPersonales(uid, nombre.trim(), telefono.trim(), dni.trim())
                                auth.currentUser?.updateProfile(
                                    userProfileChangeRequest { displayName = nombre.trim() }
                                )
                            }
                            onVolver()
                        } catch (e: Exception) {
                            error = "No se pudo guardar. Intentá de nuevo."
                        } finally {
                            guardando = false
                        }
                    }
                },
                enabled = !guardando && nombre.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (guardando) {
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
