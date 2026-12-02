package com.kosking.app.datos

import com.google.firebase.firestore.FirebaseFirestore
import com.kosking.app.modelo.Usuario
import kotlinx.coroutines.tasks.await

object UsuarioRepository {

    private val db = FirebaseFirestore.getInstance()

    suspend fun guardarUsuario(usuario: Usuario) {
        db.collection("usuarios").document(usuario.uid).set(usuario).await()
    }

    suspend fun guardarFcmToken(uid: String, token: String) {
        db.collection("usuarios").document(uid).update("fcmToken", token).await()
    }

    suspend fun obtenerUsuario(uid: String): Usuario? =
        db.collection("usuarios").document(uid).get().await()
            .toObject(Usuario::class.java)

    suspend fun actualizarLocalIdUsuario(uid: String, localId: String) {
        db.collection("usuarios").document(uid).update("localId", localId).await()
    }

    suspend fun actualizarDatosPersonales(uid: String, nombre: String, telefono: String, dni: String) {
        db.collection("usuarios").document(uid)
            .update("nombre", nombre, "telefono", telefono, "dni", dni).await()
    }

    suspend fun guardarEmpleoEnUsuario(uid: String, localId: String, nombreLocal: String) {
        db.collection("usuarios").document(uid)
            .update("empleadoLocalId", localId, "empleadoNombreLocal", nombreLocal).await()
    }

    suspend fun limpiarEmpleoEnUsuario(uid: String) {
        db.collection("usuarios").document(uid)
            .update("empleadoLocalId", "", "empleadoNombreLocal", "").await()
    }

    suspend fun obtenerEmpleoDeUsuario(uid: String): Pair<String, String>? {
        val doc = db.collection("usuarios").document(uid).get().await()
        val localId = doc.getString("empleadoLocalId") ?: ""
        val nombreLocal = doc.getString("empleadoNombreLocal") ?: ""
        return if (localId.isNotBlank()) Pair(localId, nombreLocal) else null
    }
}
