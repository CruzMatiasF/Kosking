package com.kosking.app

import android.app.Application
import androidx.work.*
import com.kosking.app.notificaciones.ResumenNocturnoWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.Calendar
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class KoskingApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        programarResumenNocturno()
    }

    private fun programarResumenNocturno() {
        val ahora = Calendar.getInstance()
        val objetivo = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 22)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(ahora)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val demoraMilis = objetivo.timeInMillis - ahora.timeInMillis

        val request = PeriodicWorkRequestBuilder<ResumenNocturnoWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(demoraMilis, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "resumen_nocturno",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
