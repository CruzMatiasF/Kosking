package com.kosking.app.datos

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.modelo.Venta
import com.kosking.app.util.CrashLogger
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
            .addSnapshotListener { snap, error ->
                if (error != null) { CrashLogger.log(error, "movimientosLocalFlow"); return@addSnapshotListener }
                trySend(snap?.toObjects(Movimiento::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun obtenerMovimiento(id: String): Movimiento? =
        db.collection("movimientos").document(id).get().await()
            .toObject(Movimiento::class.java)

    override fun movimientosClienteFlow(localId: String, clienteId: String): Flow<List<Movimiento>> = callbackFlow {
        val desde180dias = Timestamp(System.currentTimeMillis() / 1000 - 180 * 86400L, 0)
        val sub = db.collection("movimientos")
            // localId va en la consulta porque las reglas lo exigen para autorizar la lectura
            .whereEqualTo("localId", localId)
            .whereEqualTo("clienteId", clienteId)
            .whereGreaterThan("fecha", desde180dias)
            .orderBy("fecha", Query.Direction.DESCENDING)
            .limit(1000)
            .addSnapshotListener { snap, error ->
                if (error != null) { CrashLogger.log(error, "movimientosClienteFlow"); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.toObjects(Movimiento::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun agregarMovimientos(movimientos: List<Movimiento>) {
        if (movimientos.isEmpty()) return
        val clienteId = movimientos.first().clienteId
        val tipoEnum = movimientos.first().tipoEnum
        val total = movimientos.sumOf { it.monto }
        val delta = deltaAgregado(tipoEnum, total)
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
                if (err != null) { CrashLogger.log(err, "ventasLocalFlow"); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.toObjects(Venta::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun anularMovimiento(movimientoId: String, clienteId: String, monto: Double, tipo: TipoMovimiento, motivo: String) {
        val delta = deltaAnulacion(tipo, monto)
        val batch = db.batch()
        batch.update(db.collection("movimientos").document(movimientoId), "anulado", true, "motivoAnulacion", motivo)
        batch.update(db.collection("clientes").document(clienteId), "deudaTotal", FieldValue.increment(delta))
        batch.commit().await()
    }

    override suspend fun corregirMontoMovimiento(movimientoId: String, clienteId: String, montoViejo: Double, montoNuevo: Double, tipo: TipoMovimiento) {
        val delta = deltaCorreccion(tipo, montoViejo, montoNuevo)
        val batch = db.batch()
        batch.update(db.collection("movimientos").document(movimientoId), "monto", montoNuevo)
        batch.update(db.collection("clientes").document(clienteId), "deudaTotal", FieldValue.increment(delta))
        batch.commit().await()
    }

    override suspend fun marcarDisputado(movimientoId: String, disputado: Boolean) {
        db.collection("movimientos").document(movimientoId)
            .update("disputado", disputado).await()
    }

}
