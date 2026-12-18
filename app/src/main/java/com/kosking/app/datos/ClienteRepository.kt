package com.kosking.app.datos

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
        ref.set(conId).await()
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

    override suspend fun eliminarCliente(clienteId: String, localId: String) { // localId ignorado, se mantiene por compatibilidad con la interfaz
        db.collection("clientes").document(clienteId).delete().await()
    }

    override suspend fun tieneMovimientos(clienteId: String): Boolean {
        val snap = db.collection("movimientos")
            .whereEqualTo("clienteId", clienteId)
            .limit(1)
            .get().await()
        return !snap.isEmpty
    }

    override suspend fun establecerPausados(clienteIds: List<String>, pausado: Boolean) {
        // Firestore admite hasta 500 operaciones por lote.
        clienteIds.chunked(400).forEach { grupo ->
            val batch = db.batch()
            grupo.forEach { id -> batch.update(db.collection("clientes").document(id), "pausado", pausado) }
            batch.commit().await()
        }
    }

    override suspend fun estaPausado(clienteId: String): Boolean =
        db.collection("clientes").document(clienteId).get().await().getBoolean("pausado") == true
}
