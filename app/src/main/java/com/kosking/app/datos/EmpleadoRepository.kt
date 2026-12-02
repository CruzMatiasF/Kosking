package com.kosking.app.datos

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.kosking.app.modelo.Empleado
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object EmpleadoRepository : IEmpleadoRepository {

    private val db = FirebaseFirestore.getInstance()

    override fun empleadoFlowPorUid(uid: String, localId: String): Flow<Empleado?> = callbackFlow {
        val sub = db.collection("empleados")
            .whereEqualTo("uid", uid)
            .whereEqualTo("localId", localId)
            .addSnapshotListener { snap, _ ->
                trySend(snap?.toObjects(Empleado::class.java)?.firstOrNull())
            }
        awaitClose { sub.remove() }
    }

    override fun empleadosFlow(localId: String): Flow<List<Empleado>> = callbackFlow {
        val sub = db.collection("empleados")
            .whereEqualTo("localId", localId)
            .addSnapshotListener { snap, _ ->
                trySend(snap?.toObjects(Empleado::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun agregarEmpleado(empleado: Empleado) {
        val ref = db.collection("empleados").document()
        ref.set(empleado.copy(id = ref.id)).await()
    }

    override suspend fun eliminarEmpleado(empleadoId: String) {
        db.collection("empleados").document(empleadoId).delete().await()
    }

    override suspend fun actualizarCampoEmpleado(empleadoId: String, campo: String, valor: Any) {
        db.collection("empleados").document(empleadoId).update(campo, valor).await()
    }

    override suspend fun verificarCodigoEmpleado(codigo: String): Pair<String, String>? {
        val snap = db.collection("codigosEmpleado")
            .whereEqualTo("codigo", codigo)
            .get().await()
        val doc = snap.documents.firstOrNull { it.getBoolean("usado") == false } ?: return null
        val localId = doc.getString("localId")?.takeIf { it.isNotBlank() } ?: return null
        return Pair(localId, doc.id)
    }

    override suspend fun vincularEmpleado(uid: String, localId: String, codigoDocId: String, nombre: String, nombreLocal: String) {
        val empleadoRef = db.collection("empleados").document()
        val codigoRef = db.collection("codigosEmpleado").document(codigoDocId)
        val usuarioRef = db.collection("usuarios").document(uid)
        val empleado = Empleado(
            id = empleadoRef.id,
            localId = localId,
            uid = uid,
            nombre = nombre,
            codigoId = codigoDocId,
        )
        val batch = db.batch()
        batch.set(empleadoRef, empleado)
        batch.update(codigoRef, mapOf("usado" to true, "usadoPorUid" to uid))
        batch.set(usuarioRef, mapOf("empleadoLocalId" to localId, "empleadoNombreLocal" to nombreLocal), SetOptions.merge())
        batch.commit().await()
    }

    override suspend fun guardarCodigoEmpleado(localId: String, nombreLocal: String, codigo: String) {
        db.collection("codigosEmpleado").document().set(
            mapOf("localId" to localId, "nombreLocal" to nombreLocal, "codigo" to codigo, "usado" to false)
        ).await()
    }

    override suspend fun actualizarNombreEmpleadoPorUid(uid: String, localId: String, nombre: String) {
        val snap = db.collection("empleados")
            .whereEqualTo("uid", uid)
            .whereEqualTo("localId", localId)
            .get().await()
        snap.documents.forEach { it.reference.update("nombre", nombre).await() }
    }

    override suspend fun eliminarEmpleadoPorUid(uid: String, localId: String) {
        val snap = db.collection("empleados")
            .whereEqualTo("uid", uid)
            .whereEqualTo("localId", localId)
            .get().await()
        snap.documents.forEach { it.reference.delete().await() }
    }
}
