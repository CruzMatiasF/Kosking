package com.kosking.app.notificaciones

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.kosking.app.MainActivity
import com.kosking.app.R
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.Local
import com.kosking.app.modelo.puedeUsarFeaturesPremium
import kotlinx.coroutines.tasks.await
import java.util.Date

class ResumenNocturnoWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()

        val db = FirebaseFirestore.getInstance()
        val localId = db.collection("usuarios").document(uid)
            .get().await().getString("localId") ?: return Result.success()

        // El resumen nocturno es parte de Premium (plan pago o prueba activa).
        val local = db.collection("locales").document(localId).get().await().toObject(Local::class.java)
        if (!local.puedeUsarFeaturesPremium) return Result.success()

        val clientes = db.collection("clientes")
            .whereEqualTo("localId", localId)
            .whereGreaterThan("deudaTotal", 0.0)
            .get().await()
            .toObjects(Cliente::class.java)

        if (clientes.isEmpty()) return Result.success()

        val total = clientes.sumOf { it.deudaTotal }
        val vencidos = clientes.count {
            it.fechaCompromiso?.toDate()?.before(Date()) == true
        }

        mostrarNotificacion(applicationContext, clientes.size, total, vencidos)
        return Result.success()
    }

    private fun mostrarNotificacion(
        context: Context,
        cantidad: Int,
        total: Double,
        vencidos: Int,
    ) {
        val channelId = "kosking_resumen"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Los canales existen desde Android 8; en versiones anteriores no hacen falta
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Resumen diario", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Resumen nocturno de deudas" }
            )
        }

        val intent = Intent(context, MainActivity::class.java)
            .apply { flags = Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titulo = "$cantidad cliente${if (cantidad != 1) "s" else ""} te deben"
        val cuerpo = buildString {
            append("Total: \$${"%.0f".format(total)}")
            if (vencidos > 0) append(" · $vencidos con compromiso vencido")
        }

        manager.notify(
            1001,
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(titulo)
                .setContentText(cuerpo)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
        )
    }
}
