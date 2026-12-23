package app.live.sanctuary.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import app.live.sanctuary.domain.XosHealthStatus

/**
 * Inspects all Android & Infinix XOS survival permissions and builds safe, crash-proof
 * settings deep links with automatic fallback to standard App Details settings.
 */
object XosHealthInspector {

    private val TRANSSION_OEM_MARKERS = setOf("infinix", "tecno", "itel", "transsion")

    fun inspect(context: Context): XosHealthStatus {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val brand = Build.BRAND.orEmpty()
        val isTranssion = TRANSSION_OEM_MARKERS.any { marker ->
            manufacturer.contains(marker, ignoreCase = true) ||
                brand.contains(marker, ignoreCase = true)
        }

        val accessibilityActive = isAccessibilitySettingEnabled(context) &&
            LiveAccessibilityService.isServiceConnected.value

        return XosHealthStatus(
            accessibilityEnabled = accessibilityActive,
            usageStatsGranted = isUsageStatsGranted(context),
            overlayGranted = isOverlayGranted(context),
            batteryUnrestricted = isBatteryUnrestricted(context),
            notificationsGranted = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            deviceAdminEnabled = isDeviceAdminActive(context),
            manufacturer = manufacturer,
            isInfinixOrTranssion = isTranssion
        )
    }

    /**
     * Checks whether Live's Accessibility Service is toggled ON in Android settings
     * (even if an OEM killer later disconnected the live process).
     */
    fun isAccessibilitySettingEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(context, LiveAccessibilityService::class.java)
        val expectedFlat = expectedComponent.flattenToString()
        val expectedShort = expectedComponent.flattenToShortString()

        val enabledSetting = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull()

        if (!enabledSetting.isNullOrBlank()) {
            val enabledEntries = enabledSetting.split(':')
            if (enabledEntries.any {
                    it.equals(expectedFlat, ignoreCase = true) ||
                        it.equals(expectedShort, ignoreCase = true)
                }
            ) {
                return true
            }
        }

        val accessibilityManager = context.getSystemService(AccessibilityManager::class.java)
        val runningServices = runCatching {
            accessibilityManager?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        }.getOrNull().orEmpty()

        return runningServices.any { info ->
            val serviceInfo = info.resolveInfo?.serviceInfo
            serviceInfo != null &&
                serviceInfo.packageName == context.packageName &&
                serviceInfo.name == LiveAccessibilityService::class.java.name
        }
    }

    @Suppress("DEPRECATION")
    fun isUsageStatsGranted(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isOverlayGranted(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun isBatteryUnrestricted(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        val adminComponent = ComponentName(context, LiveDeviceAdminReceiver::class.java)
        return dpm.isAdminActive(adminComponent)
    }

    fun buildAccessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun buildUsageAccessSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun buildOverlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
    }

    @SuppressLint("BatteryLife")
    fun buildBatteryOptimizationIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun buildBatteryOptimizationListIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    }

    /**
     * Opens Live's App Info screen (used on Android 13–15 to tap the 3-dot menu
     * -> "Allow restricted settings" for sideloaded APKs, and as universal fallback).
     */
    fun buildAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun buildNotificationSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    }

    fun buildDeviceAdminEnableIntent(context: Context): Intent {
        val component = ComponentName(context, LiveDeviceAdminReceiver::class.java)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Optional uninstall confirmation shield for Solo Vault. Requests zero wipe or device-lock permissions."
            )
        }
    }

    /**
     * Ordered deep-link candidates for Infinix / Tecno / Itel XOS Phone Master
     * (Auto-Start Management & Power Marathon / Griffin allowlisting).
     */
    fun buildInfinixPhoneMasterIntents(context: Context): List<Intent> {
        val candidates = mutableListOf<Intent>()

        val componentPairs = listOf(
            "com.transsion.phonemaster" to "com.cyin.himgr.autostart.AutoStartActivity",
            "com.transsion.phonemaster" to "com.transsion.phonemaster.autostart.AutoStartActivity",
            "com.transsion.phonemaster" to "com.cyin.himgr.MainActivity",
            "com.transsion.powercenter" to "com.transsion.powercenter.MainActivity",
            "com.transsion.mobilebutler" to "com.transsion.mobilebutler.MainActivity"
        )
        for ((pkg, cls) in componentPairs) {
            candidates.add(Intent().setComponent(ComponentName(pkg, cls)))
        }

        context.packageManager.getLaunchIntentForPackage("com.transsion.phonemaster")?.let {
            candidates.add(it)
        }
        context.packageManager.getLaunchIntentForPackage("com.transsion.powercenter")?.let {
            candidates.add(it)
        }
        candidates.add(buildAppDetailsIntent(context))
        return candidates
    }

    fun openSafely(
        context: Context,
        intent: Intent,
        fallback: Intent = buildAppDetailsIntent(context)
    ): Boolean {
        if (tryStartActivity(context, intent)) return true
        return tryStartActivity(context, fallback)
    }

    fun openInfinixPhoneMasterSafely(context: Context): Boolean {
        for (candidate in buildInfinixPhoneMasterIntents(context)) {
            if (tryStartActivity(context, candidate)) return true
        }
        return tryStartActivity(context, buildAppDetailsIntent(context))
    }

    fun openBatterySettingsSafely(context: Context): Boolean {
        if (tryStartActivity(context, buildBatteryOptimizationIntent(context))) return true
        if (tryStartActivity(context, buildBatteryOptimizationListIntent())) return true
        return tryStartActivity(context, buildAppDetailsIntent(context))
    }

    fun openAppInfoForRestrictedSettingsSafely(context: Context): Boolean {
        return tryStartActivity(context, buildAppDetailsIntent(context))
    }

    fun openUsageAccessSafely(context: Context): Boolean {
        val targeted = buildUsageAccessSettingsIntent(context)
        val generic = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        if (tryStartActivity(context, targeted)) return true
        if (tryStartActivity(context, generic)) return true
        return tryStartActivity(context, buildAppDetailsIntent(context))
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            val launchIntent = Intent(intent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(launchIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }
}
