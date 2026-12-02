package com.kosking.app.datos

import com.kosking.app.modelo.Usuario
import kotlinx.coroutines.flow.Flow

interface IUsuarioRepository {
    fun empleadoLocalIdFlow(uid: String): Flow<String>
    suspend fun guardarUsuario(usuario: Usuario)
    suspend fun guardarFcmToken(uid: String, token: String)
    suspend fun obtenerUsuario(uid: String): Usuario?
    suspend fun actualizarLocalIdUsuario(uid: String, localId: String)
    suspend fun actualizarDatosPersonales(uid: String, nombre: String, telefono: String, dni: String)
    suspend fun limpiarEmpleoEnUsuario(uid: String)
    suspend fun obtenerEmpleoDeUsuario(uid: String): Pair<String, String>?
}
