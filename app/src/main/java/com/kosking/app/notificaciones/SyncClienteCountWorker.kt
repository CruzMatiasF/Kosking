package com.kosking.app.notificaciones

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.kosking.app.modelo.Cliente
import com.kosking.app.util.CrashLogger
import kotlinx.coroutines.tasks.await

/**
 * Recuenta los clientes activos del local y corrige el campo clienteCount
 * en Firestore. Se programa una vez al iniciar sesión para reparar contadores
 * desincronizados de versiones anteriores.
 */
class SyncClienteCountWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val db = FirebaseFirestore.getInstance()

        val prefs = applicationContext.getSharedPreferences("kosking_prefs", Context.MODE_PRIVATE)
        val localId = prefs.getString("local_id", "") ?: ""
        if (localId.isBlank()) return Result.success()

        return try {
            val snap = db.collection("clientes")
                .whereEqualTo("localId", localId)
                .get().await()
            val count = snap.size()
            db.collection("locales").document(localId)
                .update("clienteCount", count).await()
            Result.success()
        } catch (e: Exception) {
            CrashLogger.log(e, "SyncClienteCountWorker")
            Result.retry()
        }
    }
}
