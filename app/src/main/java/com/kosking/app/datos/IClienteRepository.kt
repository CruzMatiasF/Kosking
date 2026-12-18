package com.kosking.app.datos

import com.kosking.app.modelo.Cliente
import kotlinx.coroutines.flow.Flow

interface IClienteRepository {
    fun clientesFlow(localId: String): Flow<List<Cliente>>
    suspend fun agregarCliente(cliente: Cliente): String
    suspend fun actualizarCliente(cliente: Cliente)
    suspend fun eliminarCliente(clienteId: String, localId: String = "")
    suspend fun tieneMovimientos(clienteId: String): Boolean
    suspend fun establecerPausados(clienteIds: List<String>, pausado: Boolean)
    suspend fun estaPausado(clienteId: String): Boolean
}
