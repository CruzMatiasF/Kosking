package com.kosking.app.datos

import com.google.firebase.firestore.FirebaseFirestore
import com.kosking.app.modelo.Local
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object LocalRepository : ILocalRepository {

    private val db = FirebaseFirestore.getInstance()

    override fun nuevoLocalId(): String = db.collection("locales").document().id

    override suspend fun crearLocal(local: Local) {
        db.collection("locales").document(local.id).set(local).await()
    }

    /**
     * Solo toca los datos editables. No se reescribe el documento entero: así no se borran campos que
     * no están en el modelo (como purchaseToken) ni se pisan el plan y la prueba con una copia vieja.
     */
    override suspend fun actualizarLocal(local: Local) {
        db.collection("locales").document(local.id).update(
            mapOf(
                "nombre" to local.nombre,
                "direccion" to local.direccion,
                "telefono" to local.telefono,
                "categorias" to local.categorias.map { mapOf("nombre" to it.nombre) },
            )
        ).await()
    }

    override fun localFlow(localId: String): Flow<Local?> = callbackFlow {
        val sub = db.collection("locales").document(localId)
            .addSnapshotListener { snap, _ -> trySend(snap?.toObject(Local::class.java)) }
        awaitClose { sub.remove() }
    }
}
