package com.kosking.app.datos

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.kosking.app.modelo.Cliente
import com.kosking.app.util.CrashLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object ClienteRepository : IClienteRepository {

    private val db = FirebaseFirestore.getInstance()

    override fun clientesFlow(localId: String): Flow<List<Cliente>> = callbackFlow {
        val sub = db.collection("clientes")
            .whereEqualTo("localId", localId)
            .addSnapshotListener { snap, error ->
                if (error != null) { CrashLogger.log(error, "clientesFlow"); return@addSnapshotListener }
                trySend(snap?.toObjects(Cliente::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun agregarCliente(cliente: Cliente): String {
        val ref = db.collection("clientes").document()
        val conId = cliente.copy(id = ref.id)
        val batch = db.batch()
        batch.set(ref, conId)
        batch.update(db.collection("locales").document(cliente.localId), "clienteCount", FieldValue.increment(1))
        batch.commit().await()
        return ref.id
    }

    override suspend fun actualizarCliente(cliente: Cliente) {
        db.collection("clientes").document(cliente.id).update(
            mapOf(
                "nombre" to cliente.nombre,
                "telefono" to cliente.telefono,
                "domicilio" to cliente.domicilio,
                "habilitado" to cliente.habilitado,
                "limiteCredito" to cliente.limiteCredito,
                "fechaPago" to cliente.fechaPago,
                "notaInterna" to cliente.notaInterna,
                "alertaEmpleado" to cliente.alertaEmpleado,
                "fechaCompromiso" to cliente.fechaCompromiso
            )
        ).await()
    }

    override suspend fun eliminarCliente(clienteId: String, localId: String) {
        val batch = db.batch()
        batch.delete(db.collection("clientes").document(clienteId))
        if (localId.isNotBlank()) {
            batch.update(db.collection("locales").document(localId), "clienteCount", FieldValue.increment(-1))
        }
        batch.commit().await()
    }

    override suspend fun tieneMovimientos(clienteId: String): Boolean {
        val snap = db.collection("movimientos")
            .whereEqualTo("clienteId", clienteId)
            .limit(1)
            .get().await()
        return !snap.isEmpty
    }
}
