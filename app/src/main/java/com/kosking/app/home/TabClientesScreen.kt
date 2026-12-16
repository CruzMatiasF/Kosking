package com.kosking.app.home

import androidx.compose.runtime.*
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.feature.kiosco.tabs.TabClientes
import com.kosking.app.modelo.puedeUsarFeaturesPremium

@Composable
fun TabClientesScreen(
    clientesVm: ClientesViewModel,
    movimientosVm: MovimientosViewModel,
    localVm: LocalViewModel,
    esEmpleado: Boolean,
    onVerCliente: (String) -> Unit,
    onAgregarCliente: () -> Unit,
    onActivarPlan: () -> Unit = {},
) {
    val clientes by clientesVm.clientes.collectAsState()
    val movimientos by movimientosVm.movimientosLocal.collectAsState()
    val cargandoInicial by localVm.cargandoInicial.collectAsState()
    val localData by localVm.localData.collectAsState()

    TabClientes(
        clientes = clientes,
        movimientos = movimientos,
        cargandoInicial = cargandoInicial,
        onVerCliente = onVerCliente,
        onAgregarCliente = if (esEmpleado) { {} } else onAgregarCliente,
        nombreLocal = localData?.nombre ?: "",
        esEmpleado = esEmpleado,
        puedeUsarFeaturesPremium = localData.puedeUsarFeaturesPremium,
        onActivarPlan = onActivarPlan,
    )
}
