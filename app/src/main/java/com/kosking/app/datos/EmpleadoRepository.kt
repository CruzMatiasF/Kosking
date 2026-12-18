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

    override suspend fun eliminarEmpleado(empleadoId: String) {
        db.collection("empleados").document(empleadoId).delete().await()
    }

    override suspend fun actualizarCampoEmpleado(empleadoId: String, campo: String, valor: Any) {
        db.collection("empleados").document(empleadoId).update(campo, valor).await()
    }

    override suspend fun verificarCodigoEmpleado(codigo: String): Triple<String, String, String>? {
        // El código es el id del documento: se consulta con get (las reglas no dejan listar los códigos).
        val id = codigo.trim().uppercase()
        if (id.isEmpty() || "/" in id) return null
        val doc = db.collection("codigosEmpleado").document(id).get().await()
        val expiryMs = 60L * 60 * 1000
        val vigente = doc.exists() && doc.getBoolean("usado") == false &&
            (doc.getLong("creadoEn")?.let { System.currentTimeMillis() - it < expiryMs } ?: true)
        if (!vigente) return null
        val localId = doc.getString("localId")?.takeIf { it.isNotBlank() } ?: return null
        val nombreLocal = doc.getString("nombreLocal") ?: ""
        return Triple(localId, doc.id, nombreLocal)
    }

    override suspend fun vincularEmpleado(uid: String, localId: String, codigoDocId: String, nombre: String, nombreLocal: String) {
        // Id fijo: las reglas reconocen al empleado por este documento.
        val empleadoRef = db.collection("empleados").document("${localId}_$uid")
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
        batch.delete(codigoRef)
        batch.set(usuarioRef, mapOf("empleadoLocalId" to localId, "empleadoNombreLocal" to nombreLocal), SetOptions.merge())
        batch.commit().await()
    }

    override suspend fun desvincularEmpleado(empleado: com.kosking.app.modelo.Empleado) {
        val empleadoRef = db.collection("empleados").document(empleado.id)
        val usuarioRef = db.collection("usuarios").document(empleado.uid)
        val batch = db.batch()
        batch.delete(empleadoRef)
        batch.set(usuarioRef, mapOf("empleadoLocalId" to "", "empleadoNombreLocal" to ""), SetOptions.merge())
        batch.commit().await()
    }

    override suspend fun guardarCodigoEmpleado(localId: String, nombreLocal: String, codigo: String) {
        val nuevoRef = db.collection("codigosEmpleado").document(codigo)
        // El código es el id del documento: si ya existe (de cualquier local) hay que generar otro.
        if (nuevoRef.get().await().exists()) throw CodigoEnUsoException()
        val viejos = db.collection("codigosEmpleado")
            .whereEqualTo("localId", localId)
            .get().await()
        val batch = db.batch()
        viejos.documents.forEach { batch.delete(it.reference) }
        batch.set(nuevoRef, mapOf(
            "localId" to localId,
            "nombreLocal" to nombreLocal,
            "codigo" to codigo,
            "usado" to false,
            "creadoEn" to System.currentTimeMillis(),
        ))
        batch.commit().await()
    }

    override suspend fun eliminarEmpleadoPorUid(uid: String, localId: String) {
        val snap = db.collection("empleados")
            .whereEqualTo("uid", uid)
            .whereEqualTo("localId", localId)
            .get().await()
        val usuarioRef = db.collection("usuarios").document(uid)
        val batch = db.batch()
        snap.documents.forEach { batch.delete(it.reference) }
        batch.set(usuarioRef, mapOf("empleadoLocalId" to "", "empleadoNombreLocal" to ""), SetOptions.merge())
        batch.commit().await()
    }
}

/** El código generado ya lo usa otro documento: hay que generar uno nuevo. */
class CodigoEnUsoException : Exception()
