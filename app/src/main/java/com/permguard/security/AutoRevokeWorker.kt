package com.permguard.security

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Worker en segundo plano que revisa periódicamente si hay apps abusando de permisos
 * cuando están inactivas y los revoca automáticamente.
 */
class AutoRevokeWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "PermGuardAutoRevokeWork"
        private const val CHANNEL_ID = "permguard_security_alerts"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<AutoRevokeWorker>(
                15, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }

    override suspend fun doWork(): Result {
        val manager = PermissionManager(appContext)
        manager.init()
        // Breve espera para conectar el binder si Shizuku está vivo
        kotlinx.coroutines.delay(1000L)
        manager.scanApps()
        val alerts = manager.auditAndRevokeBackgroundAbusers()
        manager.destroy()

        if (alerts.isNotEmpty()) {
            notifyAbuseAlerts(alerts)
        }

        return Result.success()
    }

    private fun notifyAbuseAlerts(alerts: List<SensorAbuseAlert>) {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "PermGuard Alertas de Seguridad",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones cuando una app intenta usar sensores en segundo plano"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }

        // Crear una notificación detallada
        val summary = alerts.take(3).joinToString("; ") {
            "${it.appName} (${it.permission.displayName})"
        }
        val detailText = if (alerts.size > 3) "$summary y ${alerts.size - 3} más." else "$summary."

        val notif = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("🚨 ¡Alerta! Intento de espionaje en segundo plano")
            .setContentText("Detectado y bloqueado: $detailText")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Se detectó acceso no autorizado mientras no estabas usando las apps:\n$detailText\n\n🛡️ PermGuard revocó el acceso automáticamente.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        nm.notify(1001, notif)
    }
}
