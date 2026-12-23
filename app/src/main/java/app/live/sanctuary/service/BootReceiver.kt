package app.live.sanctuary.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Restores the periodic XOS watchdog and foreground session monitor after device reboot
 * or app update whenever onboarding has been completed.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in HANDLED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(BOOT_TIMEOUT_MS) {
                    runCatching {
                        XosWatchdogWorker.schedulePeriodic(appContext)
                    }

                    val bridge = (appContext as? LiveServiceBridgeHost)?.serviceBridge
                    val onboardingCompleted = runCatching {
                        bridge?.currentPreferences()?.onboardingCompleted == true
                    }.getOrDefault(false)

                    if (onboardingCompleted) {
                        SessionMonitorService.start(appContext)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val BOOT_TIMEOUT_MS = 8_000L

        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
