package com.kosking.app.home

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kosking.app.datos.SesionState
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.EquipoViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.feature.kiosco.PanelDuenoEmbedido
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabLocalScreen(
    sesion: SesionState,
    localVm: LocalViewModel,
    clientesVm: ClientesViewModel,
    equipoVm: EquipoViewModel,
    movimientosVm: MovimientosViewModel,
    productosVm: ProductosViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    onVerClientes: () -> Unit,
    onAbrirAgregarCliente: () -> Unit,
    onAbrirDetalleCliente: (String) -> Unit,
    onAbrirDetalleMovimiento: (String) -> Unit,
    onAbrirProductos: () -> Unit,
    onAbrirNotificaciones: () -> Unit,
    onVerCuaderno: () -> Unit,
    onVerTodasVentas: () -> Unit,
    onCerrarSesionEmpleado: () -> Unit,
    onRegistrarse: () -> Unit,
    onIniciarSesion: () -> Unit,
    onAbrirPerfil: () -> Unit,
    onActivarPlan: () -> Unit = {},
) {
    val estaLogueado = sesion.estaLogueado
    val esDueno = sesion is SesionState.Dueno
    val esEmpleado = sesion is SesionState.Empleado
    val puedeVerDeuda = if (sesion is SesionState.Empleado) sesion.puedeVerDeuda else true
    val sinRolMsg = "Primero creá tu local para acceder a esta sección"

    var mostrarPerfilSheet by remember { mutableStateOf(false) }

    if (mostrarPerfilSheet) {
        PerfilSheet(
            sesion = sesion,
            onDismiss = { mostrarPerfilSheet = false },
            onConfigurarPerfil = { mostrarPerfilSheet = false; onAbrirPerfil() }
        )
    }

    when {
        sesion is SesionState.Cargando -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        sesion.tienePanel -> PanelDuenoEmbedido(
            localVm = localVm,
            clientesVm = clientesVm,
            equipoVm = equipoVm,
            movimientosVm = movimientosVm,
            productosVm = productosVm,
            esEmpleado = esEmpleado,
            puedeVerDeuda = puedeVerDeuda,
            onCerrarSesionEmpleado = if (esEmpleado) onCerrarSesionEmpleado else { {} },
            onVerClientes = onVerClientes,
            onAbrirAgregarCliente = if (esEmpleado) { {} } else onAbrirAgregarCliente,
            onAbrirDetalleCliente = onAbrirDetalleCliente,
            onAbrirDetalleMovimiento = onAbrirDetalleMovimiento,
            onAbrirProductos = onAbrirProductos,
            onAbrirPerfil = { mostrarPerfilSheet = true },
            onAbrirNotificaciones = onAbrirNotificaciones,
            onVerCuaderno = onVerCuaderno,
            onVerTodasVentas = onVerTodasVentas,
            onActivarPlan = onActivarPlan
        )
        !estaLogueado -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Text("👋", style = MaterialTheme.typography.displayMedium)
                    Text(
                        "Bienvenido a Kosking",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Creá tu cuenta para empezar a usar la app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onRegistrarse, modifier = Modifier.fillMaxWidth()) {
                        Text("Crear cuenta")
                    }
                    TextButton(onClick = onIniciarSesion) {
                        Text("Ya tengo cuenta — Iniciar sesión")
                    }
                }
            }
        }
        else -> {
            // sinRol: panel con navegación bloqueada hasta crear local
            Column(modifier = Modifier.fillMaxSize()) {
                PanelDuenoEmbedido(
                    localVm = localVm,
                    clientesVm = clientesVm,
                    equipoVm = equipoVm,
                    movimientosVm = movimientosVm,
                    productosVm = productosVm,
                    onVerClientes = { scope.launch { snackbarHostState.showSnackbar(sinRolMsg) } },
                    onAbrirAgregarCliente = { scope.launch { snackbarHostState.showSnackbar(sinRolMsg) } },
                    onAbrirDetalleCliente = {},
                    onAbrirDetalleMovimiento = {},
                    onAbrirProductos = onAbrirProductos,
                    onAbrirPerfil = { mostrarPerfilSheet = true },
                    onAbrirNotificaciones = onAbrirNotificaciones,
                    onVerCuaderno = { scope.launch { snackbarHostState.showSnackbar(sinRolMsg) } },
                    onVerTodasVentas = { scope.launch { snackbarHostState.showSnackbar(sinRolMsg) } }
                )
            }
        }
    }
}
