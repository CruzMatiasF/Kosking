package com.kosking.app.datos

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.Venta
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object MovimientoRepository : IMovimientoRepository {

    private val db = FirebaseFirestore.getInstance()

    override fun movimientosLocalFlow(localId: String, diasAtras: Int): Flow<List<Movimiento>> = callbackFlow {
        val desdeTs = Timestamp(System.currentTimeMillis() / 1000 - diasAtras * 86400L, 0)
        val sub = db.collection("movimientos")
            .whereEqualTo("localId", localId)
            .whereGreaterThan("fecha", desdeTs)
            .orderBy("fecha", Query.Direction.DESCENDING)
            .limit(1500)
            .addSnapshotListener { snap, _ ->
                trySend(snap?.toObjects(Movimiento::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun obtenerMovimiento(id: String): Movimiento? =
        db.collection("movimientos").document(id).get().await()
            .toObject(Movimiento::class.java)

    override fun movimientosClienteFlow(clienteId: String): Flow<List<Movimiento>> = callbackFlow {
        val sub = db.collection("movimientos")
            .whereEqualTo("clienteId", clienteId)
            .orderBy("fecha", Query.Direction.DESCENDING)
            .limit(1000)
            .addSnapshotListener { snap, error ->
                if (error != null) return@addSnapshotListener
                trySend(snap?.toObjects(Movimiento::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun agregarMovimientos(movimientos: List<Movimiento>) {
        if (movimientos.isEmpty()) return
        val clienteId = movimientos.first().clienteId
        val tipo = movimientos.first().tipo
        val total = movimientos.sumOf { it.monto }
        val delta = if (tipo == "cargo") total else -total
        val batch = db.batch()
        movimientos.forEach { mov ->
            val ref = db.collection("movimientos").document()
            batch.set(ref, mov.copy(id = ref.id))
        }
        val clienteRef = db.collection("clientes").document(clienteId)
        batch.update(clienteRef, "deudaTotal", FieldValue.increment(delta))
        batch.commit().await()
    }

    override suspend fun registrarVenta(venta: Venta) {
        val ref = db.collection("ventas").document()
        ref.set(venta.copy(id = ref.id)).await()
    }

    override fun ventasLocalFlow(localId: String, diasAtras: Int): Flow<List<Venta>> = callbackFlow {
        val desdeTs = Timestamp(System.currentTimeMillis() / 1000 - diasAtras * 86400L, 0)
        val sub = db.collection("ventas")
            .whereEqualTo("localId", localId)
            .whereGreaterThan("fecha", desdeTs)
            .orderBy("fecha", Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                trySend(snap?.toObjects(Venta::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun anularMovimiento(movimientoId: String, clienteId: String, monto: Double, tipo: String, motivo: String) {
        val delta = if (tipo == "cargo") -monto else monto
        val batch = db.batch()
        batch.update(db.collection("movimientos").document(movimientoId), "anulado", true, "motivoAnulacion", motivo)
        batch.update(db.collection("clientes").document(clienteId), "deudaTotal", FieldValue.increment(delta))
        batch.commit().await()
    }

    override suspend fun corregirMontoMovimiento(movimientoId: String, clienteId: String, montoViejo: Double, montoNuevo: Double, tipo: String) {
        val delta = if (tipo == "cargo") montoNuevo - montoViejo else montoViejo - montoNuevo
        val batch = db.batch()
        batch.update(db.collection("movimientos").document(movimientoId), "monto", montoNuevo)
        batch.update(db.collection("clientes").document(clienteId), "deudaTotal", FieldValue.increment(delta))
        batch.commit().await()
    }

    override suspend fun marcarDisputado(movimientoId: String, disputado: Boolean) {
        db.collection("movimientos").document(movimientoId)
            .update("disputado", disputado).await()
    }

    suspend fun recalcularDeuda(clienteId: String) {
        val movs = db.collection("movimientos")
            .whereEqualTo("clienteId", clienteId)
            .whereEqualTo("anulado", false)
            .get().await()
            .toObjects(Movimiento::class.java)
        val deudaReal = movs.sumOf { if (it.tipo == "cargo") it.monto else -it.monto }
            .coerceAtLeast(0.0)
        db.collection("clientes").document(clienteId)
            .update("deudaTotal", deudaReal).await()
    }
}
