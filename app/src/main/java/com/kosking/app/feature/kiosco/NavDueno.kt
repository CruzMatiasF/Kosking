package com.kosking.app.feature.kiosco

sealed class NavDueno {
    object Panel : NavDueno()
    object Productos : NavDueno()
    object Clientes : NavDueno()
    object AgregarCliente : NavDueno()
    data class DetalleCliente(val id: String) : NavDueno()
    data class DetalleMovimiento(val id: String, val clienteId: String? = null) : NavDueno()
    object HistorialVentas : NavDueno()
}
