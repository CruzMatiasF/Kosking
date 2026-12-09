package com.kosking.app.feature.kiosco

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.EquipoViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.util.UiEvent
import com.kosking.app.util.collectAsEffect
import com.kosking.app.feature.kiosco.tabs.PanelInicio
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.modelo.Venta
import com.kosking.app.scanner.PantallaExitoAnotacion
import com.kosking.app.ui.components.BannerOffline
import com.kosking.app.ui.components.BannerPlan
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelDuenoEmbedido(
    localVm: LocalViewModel,
    clientesVm: ClientesViewModel,
    equipoVm: EquipoViewModel,
    movimientosVm: MovimientosViewModel,
    productosVm: ProductosViewModel,
    onVerClientes: () -> Unit = {},
    onAbrirAgregarCliente: () -> Unit = {},
    onAbrirDetalleCliente: (String) -> Unit = {},
    onAbrirDetalleMovimiento: (String) -> Unit = {},
    onAbrirProductos: () -> Unit = {},
    esEmpleado: Boolean = false,
    puedeVerDeuda: Boolean = true,
    onCerrarSesionEmpleado: () -> Unit = {},
    onAbrirPerfil: () -> Unit = {},
    onAbrirNotificaciones: () -> Unit = {},
    onVerCuaderno: () -> Unit = {},
    onVerTodasVentas: () -> Unit = {},
    onActivarPlan: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {}
) {
    val clientes by clientesVm.clientes.collectAsState()
    val movimientosLocal by movimientosVm.movimientosLocal.collectAsState()
    val ventasHoy by movimientosVm.ventasHoy.collectAsState()
    val ventasLocal by movimientosVm.ventasLocal.collectAsState()
    val productos by productosVm.productos.collectAsState()
    val empleados by equipoVm.empleados.collectAsState()
    val totalDeuda by clientesVm.totalDeuda.collectAsState()
    val sobreLimite by clientesVm.sobreLimite.collectAsState()
    val localData by localVm.localData.collectAsState()
    val localId by localVm.localId.collectAsState()
    val cargando by movimientosVm.cargando.collectAsState()

    val clientesConDeuda = remember(clientes) {
        clientes.filter { it.deudaTotal > 0 }.sortedByDescending { it.deudaTotal }
    }

    val ventasDeHoy = remember(ventasLocal) {
        val inicioDia = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        ventasLocal
            .filter { it.fecha.toDate().time >= inicioDia }
            .sortedByDescending { it.fecha.seconds }
    }

    val context = LocalContext.current

    var modoManual by remember { mutableStateOf<ModoManual?>(null) }

    // Solo para dueños: el widget no debe exponer datos del teléfono del empleado
    if (!esEmpleado) {
        LaunchedEffect(totalDeuda, clientesConDeuda.size, localId, localData?.nombre) {
            context.getSharedPreferences("kosking_prefs", Context.MODE_PRIVATE).edit()
                .putFloat("total_deuda", totalDeuda.toFloat())
                .putInt("clientes_con_deuda", clientesConDeuda.size)
                .putLong("prefs_timestamp", System.currentTimeMillis())
                .also { if (localId.isNotBlank()) it.putString("local_id", localId) }
                .also { localData?.nombre?.let { n -> if (n.isNotBlank()) it.putString("nombre_local", n) } }
                .apply()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    data class UltimoAnotado(val cliente: Cliente, val monto: Double, val descripcion: String, val tipo: String, val items: List<Triple<String, Double, Int>> = emptyList())
    var ultimoAnotado by remember { mutableStateOf<UltimoAnotado?>(null) }

    localVm.uiEvents.collectAsEffect { event ->
        if (event is UiEvent.Snackbar) snackbarHostState.showSnackbar(event.mensaje)
    }
    clientesVm.uiEvents.collectAsEffect { event ->
        if (event is UiEvent.Snackbar) snackbarHostState.showSnackbar(event.mensaje)
    }
    equipoVm.uiEvents.collectAsEffect { event ->
        if (event is UiEvent.Snackbar) snackbarHostState.showSnackbar(event.mensaje)
    }

    var ventaParaCompartir by remember { mutableStateOf<Venta?>(null) }
    ventaParaCompartir?.let { venta ->
        val itemsTicket = listOf(ItemAnotado(
            nombre = if (venta.items.isNotEmpty()) venta.items.joinToString(", ") else "Venta",
            precio = venta.total,
            cantidad = 1
        ))
        PantallaExitoAnotacion(
            nombreCliente = "",
            nombreLocal = localData?.nombre ?: "",
            items = itemsTicket,
            tipo = TipoMovimiento.VENTA,
            onListo = { ventaParaCompartir = null }
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        bottomBar = bottomBar,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                snackbar = { data ->
                    Snackbar(
                        action = {
                            TextButton(onClick = { data.performAction() }) {
                                Text(data.visuals.actionLabel ?: "Avisar", color = MaterialTheme.colorScheme.inversePrimary)
                            }
                        },
                        dismissAction = {
                            TextButton(onClick = { data.dismiss() }) {
                                Text("No", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    ) { Text(data.visuals.message) }
                }
            )
        }
    ) { scaffoldPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(scaffoldPadding)) {
            BannerOffline()
            BannerPlan(local = localData, esEmpleado = esEmpleado, onActivar = onActivarPlan)
            PanelInicio(
                clientes = clientes,
                movimientosLocal = movimientosLocal,
                ventasHoy = ventasHoy,
                ventasDeHoy = ventasDeHoy,
                totalDeuda = totalDeuda,
                clientesConDeuda = clientesConDeuda,
                localData = localData,
                sobreLimite = sobreLimite,
                onVerClientes = onVerClientes,
                onAbrirDetalleCliente = onAbrirDetalleCliente,
                onAbrirDetalleMovimiento = onAbrirDetalleMovimiento,
                onAnotar = { modoManual = ModoManual.ANOTAR },
                onVender = { modoManual = ModoManual.VENDER },
                onRegistrarPago = { cliente -> onAbrirDetalleCliente(cliente.id) },
                puedeVerDeuda = puedeVerDeuda,
                onAbrirProductos = onAbrirProductos,
                esEmpleado = esEmpleado,
                onAbrirPerfil = onAbrirPerfil,
                onAbrirNotificaciones = onAbrirNotificaciones,
                onAgregarCliente = onAbrirAgregarCliente,
                onVerCuaderno = onVerCuaderno,
                onVerTodasVentas = onVerTodasVentas,
                onCompartirVenta = { venta -> ventaParaCompartir = venta }
            )
        }
    }

    // Pantalla manual (Vender o Anotar)
    modoManual?.let { modo ->
        PantallaManual(
            modoInicial = modo,
            productos = productos,
            categorias = localData?.categorias ?: emptyList(),
            nombreLocal = localData?.nombre ?: "",
            clientes = clientes,
            cargando = cargando,
            onConfirmarVenta = { items, onExito, onError ->
                movimientosVm.registrarVenta(items = items, productos = productosVm.productos.value, onError = onError, onExito = onExito)
            },
            onConfirmarAnotacion = { clienteId, items, onExito, onError ->
                movimientosVm.agregarMovimientos(
                    clienteId = clienteId,
                    items = items.map { item ->
                        val nombre = if (item.gramos > 0) "${item.nombre} ${item.gramos}g" else item.nombre
                        Triple(nombre, item.precio * item.cantidad, item.cantidad)
                    },
                    tipo = com.kosking.app.modelo.TipoMovimiento.CARGO.valor,
                    productos = productosVm.productos.value,
                    onExito = onExito,
                    onError = onError
                )
            },
            onDismiss = { modoManual = null }
        )
    }


}

