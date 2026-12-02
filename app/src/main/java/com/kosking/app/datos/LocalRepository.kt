package com.kosking.app.datos

import com.google.firebase.firestore.FirebaseFirestore
import com.kosking.app.modelo.Local
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object LocalRepository {

    private val db = FirebaseFirestore.getInstance()

    fun nuevoLocalId(): String = db.collection("locales").document().id

    suspend fun crearLocal(local: Local) {
        db.collection("locales").document(local.id).set(local).await()
    }

    suspend fun obtenerLocal(localId: String): Local? =
        db.collection("locales").document(localId).get().await()
            .toObject(Local::class.java)

    suspend fun actualizarLocal(local: Local) {
        db.collection("locales").document(local.id).set(local).await()
    }

    fun localFlow(localId: String): Flow<Local?> = callbackFlow {
        val sub = db.collection("locales").document(localId)
            .addSnapshotListener { snap, _ -> trySend(snap?.toObject(Local::class.java)) }
        awaitClose { sub.remove() }
    }
}
