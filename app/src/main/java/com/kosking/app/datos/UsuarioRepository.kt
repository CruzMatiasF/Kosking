package com.kosking.app.datos

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.kosking.app.modelo.Usuario
import kotlinx.coroutines.tasks.await

object UsuarioRepository : IUsuarioRepository {

    private val db = FirebaseFirestore.getInstance()

    override suspend fun guardarUsuario(usuario: Usuario) {
        db.collection("usuarios").document(usuario.uid).set(usuario).await()
    }

    override suspend fun guardarFcmToken(uid: String, token: String) {
        db.collection("usuarios").document(uid).update("fcmToken", token).await()
    }

    override suspend fun obtenerUsuario(uid: String): Usuario? =
        db.collection("usuarios").document(uid).get().await()
            .toObject(Usuario::class.java)

    override suspend fun actualizarLocalIdUsuario(uid: String, localId: String) {
        db.collection("usuarios").document(uid).update("localId", localId).await()
    }

    override suspend fun actualizarDatosPersonales(uid: String, nombre: String, telefono: String, dni: String) {
        db.collection("usuarios").document(uid)
            .update("nombre", nombre, "telefono", telefono, "dni", dni).await()
    }

    override suspend fun guardarEmpleoEnUsuario(uid: String, localId: String, nombreLocal: String) {
        db.collection("usuarios").document(uid)
            .set(mapOf("empleadoLocalId" to localId, "empleadoNombreLocal" to nombreLocal), SetOptions.merge()).await()
    }

    override suspend fun limpiarEmpleoEnUsuario(uid: String) {
        db.collection("usuarios").document(uid)
            .set(mapOf("empleadoLocalId" to "", "empleadoNombreLocal" to ""), SetOptions.merge()).await()
    }

    override suspend fun obtenerEmpleoDeUsuario(uid: String): Pair<String, String>? {
        val doc = db.collection("usuarios").document(uid).get().await()
        val localId = doc.getString("empleadoLocalId") ?: ""
        val nombreLocal = doc.getString("empleadoNombreLocal") ?: ""
        return if (localId.isNotBlank()) Pair(localId, nombreLocal) else null
    }
}
