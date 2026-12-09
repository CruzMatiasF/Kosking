package com.kosking.app.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kosking.app.datos.SesionState
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.EquipoViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.feature.kiosco.PanelDuenoEmbedido

@Composable
fun TabInicioScreen(
    sesion: SesionState,
    localVm: LocalViewModel,
    clientesVm: ClientesViewModel,
    equipoVm: EquipoViewModel,
    movimientosVm: MovimientosViewModel,
    productosVm: ProductosViewModel,
    onVerClientes: () -> Unit,
    onAbrirAgregarCliente: () -> Unit,
    onAbrirDetalleCliente: (String) -> Unit,
    onAbrirDetalleMovimiento: (String) -> Unit,
    onAbrirProductos: () -> Unit,
    onAbrirNotificaciones: () -> Unit,
    onVerCuaderno: () -> Unit,
    onVerTodasVentas: () -> Unit,
    onCerrarSesionEmpleado: () -> Unit,
    onAbrirPerfil: () -> Unit,
    onActivarPlan: () -> Unit = {},
) {
    val esEmpleado = sesion is SesionState.Empleado
    val puedeVerDeuda = (sesion as? SesionState.Empleado)?.puedeVerDeuda ?: true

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
            onAbrirPerfil = onAbrirPerfil,
            onAbrirNotificaciones = onAbrirNotificaciones,
            onVerCuaderno = onVerCuaderno,
            onVerTodasVentas = onVerTodasVentas,
            onActivarPlan = onActivarPlan,
        )
        else -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}
