package app.live.sanctuary.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.live.sanctuary.R
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.LivePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Calm, low-importance foreground service (`FOREGROUND_SERVICE_TYPE_SPECIAL_USE`) that:
 * 1. Polls [UsageStatsManager] every 5 seconds while the screen is interactive.
 * 2. Credits Bible app reading seconds toward the daily First-Fruits ritual.
 * 3. Credits guarded app usage seconds and enforces exact micro-session expiration.
 * 4. Keeps the ongoing sanctuary status notification updated cleanly.
 */
class SessionMonitorService : LifecycleService() {

    private var monitorJob: Job? = null
    private var lastNotificationBody: String = ""
    private var lastKnownForegroundPackage: String? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        startForegroundCompat(buildStatusNotification("Sanctuary active · Watching over your day"))
        startMonitoringLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        ensureNotificationChannel()
        if (monitorJob?.isActive != true) {
            startMonitoringLoop()
        }
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = lifecycleScope.launch(Dispatchers.Default) {
            while (isActive) {
                try {
                    tickOnce()
                } catch (_: Throwable) {
                    // Keep the monitor resilient across OEM power state transitions.
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun tickOnce() {
        val powerManager = getSystemService(PowerManager::class.java)
        if (powerManager != null && !powerManager.isInteractive) {
            lastKnownForegroundPackage = null
            return
        }

        val bridge = (application as? LiveServiceBridgeHost)?.serviceBridge ?: return
        val prefs = bridge.currentPreferences()
        val nowMs = System.currentTimeMillis()

        val foregroundPkg = detectForegroundPackage(nowMs)

        // 1. Credit Bible reading seconds when the selected Bible app is in the foreground.
        if (!foregroundPkg.isNullOrBlank() &&
            prefs.selectedBiblePackage.isNotBlank() &&
            foregroundPkg == prefs.selectedBiblePackage
        ) {
            bridge.recordBibleAppSeconds(POLL_INTERVAL_SECONDS)
        }

        // 2. Check active micro-session and enforce exact expiration.
        var activeSession = bridge.activeMicroSession()
        if (activeSession != null && !activeSession.isActive(nowMs)) {
            val expiredSession = activeSession
            bridge.clearExpiredMicroSession()
            activeSession = null

            if (foregroundPkg == expiredSession.packageName) {
                val decision = bridge.evaluateDecision(
                    packageName = expiredSession.packageName,
                    appDisplayName = expiredSession.appName
                )
                if (decision !is InterceptionDecision.Allow) {
                    bridge.launchIntervention(decision, expiredSession.packageName)
                }
            }
        }

        // 3. Credit guarded app usage seconds (only for budgeted apps).
        if (!foregroundPkg.isNullOrBlank() && foregroundPkg != packageName) {
            val guardedApps = bridge.guardedApps()
            val matchedApp = guardedApps.firstOrNull { it.packageName == foregroundPkg }
            if (matchedApp != null && matchedApp.isBudgeted) {
                val isWithinMicroSession = activeSession != null &&
                    activeSession.isActive(nowMs) &&
                    activeSession.packageName == foregroundPkg
                bridge.recordUsageSeconds(
                    packageName = foregroundPkg,
                    seconds = POLL_INTERVAL_SECONDS,
                    wasMicroSession = isWithinMicroSession
                )
            }
        }

        // 4. Refresh calm status notification text if changed.
        val notificationText = buildNotificationSummary(
            activeSession = activeSession,
            nowMs = nowMs,
            usedMinutesToday = bridge.usedMinutesToday(),
            prefs = prefs
        )
        if (notificationText != lastNotificationBody) {
            lastNotificationBody = notificationText
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, buildStatusNotification(notificationText))
        }
    }

    private fun detectForegroundPackage(nowMs: Long): String? {
        if (LiveAccessibilityService.isServiceConnected.value) {
            val liveForeground = LiveAccessibilityService.currentForegroundPackage.value
            if (!liveForeground.isNullOrBlank()) {
                lastKnownForegroundPackage = liveForeground
                return liveForeground
            }
        }

        if (!XosHealthInspector.isUsageStatsGranted(this)) return null
        val usageStatsManager = getSystemService(UsageStatsManager::class.java) ?: return null

        val windowStart = nowMs - EVENT_LOOKBACK_MS
        val events = try {
            usageStatsManager.queryEvents(windowStart, nowMs)
        } catch (_: Throwable) {
            return lastKnownForegroundPackage
        }

        val event = UsageEvents.Event()
        var currentPkg: String? = null
        var sawRelevantEvent = false

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val eventPkg = event.packageName
            if (eventPkg.isNullOrBlank()) continue

            val isResumed: Boolean
            val isPaused: Boolean
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isResumed = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                isPaused = event.eventType == UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                isResumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                @Suppress("DEPRECATION")
                isPaused = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
            }

            if (isResumed) {
                currentPkg = eventPkg
                sawRelevantEvent = true
            } else if (isPaused) {
                sawRelevantEvent = true
                if (currentPkg == eventPkg || (currentPkg == null && lastKnownForegroundPackage == eventPkg)) {
                    currentPkg = null
                }
            }
        }

        if (sawRelevantEvent) {
            lastKnownForegroundPackage = currentPkg
            return currentPkg
        }

        return lastKnownForegroundPackage
    }

    private fun buildNotificationSummary(
        activeSession: app.live.sanctuary.domain.ActiveMicroSession?,
        nowMs: Long,
        usedMinutesToday: Int,
        prefs: LivePreferences
    ): String {
        if (activeSession != null && activeSession.isActive(nowMs)) {
            val remainingSeconds = activeSession.remainingSeconds(nowMs)
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            val formatted = if (mins > 0) "${mins}m ${secs.toString().padStart(2, '0')}s" else "${secs}s"
            return "${activeSession.appName} micro-session · $formatted remaining"
        }

        val budgetMinutes = resolveEffectiveDailyBudget(prefs)
        val remainingMinutes = (budgetMinutes - usedMinutesToday).coerceAtLeast(0)
        return if (remainingMinutes > 0) {
            "Daily budget · ${remainingMinutes}m left of ${budgetMinutes}m"
        } else {
            "Daily budget reached · Reclaiming your day"
        }
    }

    private fun resolveEffectiveDailyBudget(prefs: LivePreferences): Int {
        if (!prefs.detoxRampEnabled || prefs.weeklyBudgetsMinutes.isEmpty()) {
            return prefs.manualDailyBudgetMinutes.coerceAtLeast(1)
        }
        val startDate = runCatching { LocalDate.parse(prefs.rampStartDateKey) }.getOrNull()
        val weekIndex = if (startDate != null) {
            val days = ChronoUnit.DAYS.between(startDate, LocalDate.now()).coerceAtLeast(0L)
            (days / 7L).toInt().coerceIn(0, prefs.weeklyBudgetsMinutes.lastIndex)
        } else {
            0
        }
        return prefs.weeklyBudgetsMinutes[weekIndex].coerceAtLeast(1)
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Sanctuary Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet ongoing status for active micro-sessions and daily screen budget."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildStatusNotification(body: String): Notification {
        val openAppIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent().setClassName(this, "app.live.sanctuary.MainActivity")
        openAppIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Live Sanctuary")
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "live_sanctuary_status"
        const val NOTIFICATION_ID = 4101
        const val POLL_INTERVAL_MS = 5_000L
        private const val POLL_INTERVAL_SECONDS = 5
        private const val EVENT_LOOKBACK_MS = 120_000L

        fun start(context: Context): Boolean {
            val intent = Intent(context, SessionMonitorService::class.java)
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Throwable) {
                // Android 12+ may restrict background FGS start until the user opens Live.
                false
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, SessionMonitorService::class.java))
            } catch (_: Throwable) {
                // Ignore if already stopped.
            }
        }
    }
}
