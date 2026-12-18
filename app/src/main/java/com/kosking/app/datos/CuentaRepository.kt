package com.kosking.app.datos

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

object CuentaRepository : ICuentaRepository {

    private val db = FirebaseFirestore.getInstance()

    private const val TAMANO_LOTE = 400L

    override suspend fun eliminarDatosDueno(uid: String, localId: String) {
        // Habilita el borrado: las reglas solo permiten borrar datos de un local marcado así.
        db.collection("locales").document(localId).update("eliminando", true).await()

        desvincularEmpleados(localId)

        for (coleccion in listOf("movimientos", "ventas", "clientes", "productos", "codigosEmpleado")) {
            borrarPorLocalId(coleccion, localId)
        }

        db.collection("locales").document(localId).delete().await()
        eliminarDatosUsuario(uid)
    }

    override suspend fun eliminarDatosEmpleado(uid: String, localId: String) {
        val empleados = db.collection("empleados")
            .whereEqualTo("uid", uid)
            .whereEqualTo("localId", localId)
            .get().await()
        val batch = db.batch()
        empleados.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
        eliminarDatosUsuario(uid)
    }

    override suspend fun eliminarDatosUsuario(uid: String) {
        // Productos creados antes de tener local usan el uid como localId.
        borrarPorLocalId("productos", uid)
        db.collection("usuarios").document(uid).delete().await()
    }

    private suspend fun desvincularEmpleados(localId: String) {
        val empleados = db.collection("empleados")
            .whereEqualTo("localId", localId)
            .get().await()
        for (doc in empleados.documents) {
            val empleadoUid = doc.getString("uid")
            doc.reference.delete().await()
            if (!empleadoUid.isNullOrBlank()) {
                // Si el empleado ya estaba desvinculado, las reglas lo rechazan: no es un error.
                try {
                    db.collection("usuarios").document(empleadoUid).set(
                        mapOf("empleadoLocalId" to "", "empleadoNombreLocal" to ""),
                        SetOptions.merge()
                    ).await()
                } catch (_: Exception) { }
            }
        }
    }

    private suspend fun borrarPorLocalId(coleccion: String, localId: String) {
        while (true) {
            val lote = db.collection(coleccion)
                .whereEqualTo("localId", localId)
                .limit(TAMANO_LOTE)
                .get().await()
            if (lote.isEmpty) return
            val batch = db.batch()
            lote.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }
}
