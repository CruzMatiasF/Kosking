package com.kosking.app.datos

import com.kosking.app.modelo.Local
import kotlinx.coroutines.flow.Flow

interface ILocalRepository {
    fun nuevoLocalId(): String
    suspend fun crearLocal(local: Local)
    suspend fun obtenerLocal(localId: String): Local?
    suspend fun actualizarLocal(local: Local)
    fun localFlow(localId: String): Flow<Local?>
}
