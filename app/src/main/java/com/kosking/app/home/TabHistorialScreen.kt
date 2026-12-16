package com.kosking.app.home

import androidx.compose.runtime.*
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.modelo.puedeUsarFeaturesPremium

@Composable
fun TabCuadernoScreen(
    movimientosVm: MovimientosViewModel,
    clientesVm: ClientesViewModel,
    localVm: LocalViewModel,
    onVerCliente: (String) -> Unit,
    onVerPlanes: () -> Unit = {},
) {
    val clientes by clientesVm.clientes.collectAsState()
    val localData by localVm.localData.collectAsState()

    TabCuaderno(
        movimientosVm = movimientosVm,
        clientes = clientes,
        nombreLocal = localData?.nombre ?: "",
        puedeUsarFeaturesPremium = localData.puedeUsarFeaturesPremium,
        onVerCliente = onVerCliente,
        onVerPlanes = onVerPlanes,
        duenoUid = localData?.duenoUid ?: "",
    )
}
