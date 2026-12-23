package app.live.sanctuary.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.live.sanctuary.R
import java.util.concurrent.TimeUnit

/**
 * Periodic 15-minute WorkManager watchdog tailored for Infinix XOS (Griffin / Phone Master)
 * and aggressive Android OEM process killers.
 *
 * If onboarding is complete and [LiveAccessibilityService] has been disconnected or killed,
 * posts a gentle restoration notification linking straight into the XOS Survival Center.
 */
class XosWatchdogWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val bridge = (applicationContext as? LiveServiceBridgeHost)?.serviceBridge
            ?: return Result.success()

        val prefs = runCatching { bridge.currentPreferences() }.getOrNull()
            ?: return Result.success()

        if (!prefs.onboardingCompleted) {
            return Result.success()
        }

        val health = XosHealthInspector.inspect(applicationContext)
        if (!health.accessibilityEnabled) {
            postRestoreNotification(
                title = "Restore Live Sanctuary Guard",
                bodyText = if (health.isInfinixOrTranssion) {
                    "Infinix XOS (Griffin / Phone Master) paused Live Sanctuary Guard. Tap to restore in XOS Survival Center."
                } else {
                    "Live Sanctuary Guard was disconnected by Android battery management. Tap to restore protection."
                }
            )
        } else {
            val monitorStarted = SessionMonitorService.start(applicationContext)
            if (monitorStarted) {
                cancelRestoreNotification()
            } else {
                postRestoreNotification(
                    title = "Resume Live Session Monitor",
                    bodyText = if (health.isInfinixOrTranssion) {
                        "Infinix XOS paused background session monitoring. Tap to open Live and resume your daily guard."
                    } else {
                        "Android paused background session monitoring. Tap to open Live and resume your daily guard."
                    }
                )
            }
        }

        return Result.success()
    }

    private fun postRestoreNotification(
        title: String,
        bodyText: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureWatchdogChannel()

        val launchIntent = (applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)
            ?: Intent().setClassName(applicationContext, "app.live.sanctuary.MainActivity")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_OPEN_XOS_SURVIVAL, true)
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            WATCHDOG_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, WATCHDOG_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(WATCHDOG_NOTIFICATION_ID, notification)
        }
    }

    private fun cancelRestoreNotification() {
        runCatching {
            NotificationManagerCompat.from(applicationContext).cancel(WATCHDOG_NOTIFICATION_ID)
        }
    }

    private fun ensureWatchdogChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(WATCHDOG_CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            WATCHDOG_CHANNEL_ID,
            "Sanctuary Guard Health",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts if Infinix XOS or Android pauses Live Sanctuary Guard."
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val WORK_NAME = "live_xos_watchdog_periodic"
        const val WATCHDOG_CHANNEL_ID = "live_xos_watchdog_alerts"
        const val WATCHDOG_NOTIFICATION_ID = 4102
        const val EXTRA_OPEN_XOS_SURVIVAL = "extra_open_xos_survival"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<XosWatchdogWorker>(
                15,
                TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runOnceNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<XosWatchdogWorker>().build()
            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
