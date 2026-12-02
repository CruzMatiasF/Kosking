package com.kosking.app.datos

import com.kosking.app.modelo.Usuario

interface IUsuarioRepository {
    suspend fun guardarUsuario(usuario: Usuario)
    suspend fun guardarFcmToken(uid: String, token: String)
    suspend fun obtenerUsuario(uid: String): Usuario?
    suspend fun actualizarLocalIdUsuario(uid: String, localId: String)
    suspend fun actualizarDatosPersonales(uid: String, nombre: String, telefono: String, dni: String)
    suspend fun guardarEmpleoEnUsuario(uid: String, localId: String, nombreLocal: String)
    suspend fun limpiarEmpleoEnUsuario(uid: String)
    suspend fun obtenerEmpleoDeUsuario(uid: String): Pair<String, String>?
}
