package app.live.sanctuary.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.live.sanctuary.domain.AppCategory

/**
 * Local representation of an installed launchable app on this device.
 */
data class InstalledAppInfo(
    val packageName: String,
    val displayName: String,
    val category: AppCategory,
    val isDetectedBibleApp: Boolean,
    val isHighRiskDoomscrollApp: Boolean
)

/**
 * Queries installed launchable apps strictly on-device via [PackageManager], auto-detecting
 * Bible apps for the Morning First-Fruits ritual and common high-risk doomscrolling apps.
 */
object InstalledAppsInspector {

    val KNOWN_BIBLE_PACKAGES: Map<String, String> = mapOf(
        "com.sirma.mobile.bible.android" to "Bible (YouVersion)",
        "org.blueletterbible.blb" to "Blue Letter Bible",
        "com.olivetree.bible" to "Olive Tree Bible",
        "io.dwellapp.dwell" to "Dwell Audio Bible",
        "com.logos.androidlogos" to "Logos Bible",
        "com.biblegateway.android" to "Bible Gateway",
        "org.crossway.esv" to "ESV Bible",
        "com.faithcomesbyhearing.android.bibleis" to "Bible.is",
        "net.bible.android.activity" to "AndBible"
    )

    val KNOWN_HIGH_RISK_APPS: Map<String, AppCategory> = mapOf(
        "com.google.android.youtube" to AppCategory.VIDEO,
        "com.instagram.android" to AppCategory.SOCIAL,
        "com.zhiliaoapp.musically" to AppCategory.SHORT_FORM,
        "com.ss.android.ugc.trill" to AppCategory.SHORT_FORM,
        "com.facebook.katana" to AppCategory.SOCIAL,
        "com.twitter.android" to AppCategory.SOCIAL,
        "com.reddit.frontpage" to AppCategory.SOCIAL,
        "com.snapchat.android" to AppCategory.SHORT_FORM,
        "com.instagram.barcelona" to AppCategory.SOCIAL, // Threads
        "tv.twitch.android.app" to AppCategory.VIDEO,
        "com.pinterest" to AppCategory.SOCIAL
    )

    fun isKnownBiblePackage(packageName: String): Boolean = packageName in KNOWN_BIBLE_PACKAGES

    fun isKnownHighRiskPackage(packageName: String): Boolean = packageName in KNOWN_HIGH_RISK_APPS

    fun classifyPackage(packageName: String): AppCategory {
        if (packageName in KNOWN_BIBLE_PACKAGES) return AppCategory.BIBLE
        KNOWN_HIGH_RISK_APPS[packageName]?.let { return it }
        if (BrowserUrlGuard.isSupportedBrowser(packageName)) return AppCategory.BROWSER
        return AppCategory.OTHER
    }

    /**
     * Returns all launchable apps installed on the device (excluding Live itself),
     * deduplicated by package name and sorted alphabetically by display name.
     */
    @Suppress("DEPRECATION")
    fun queryLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                pm.queryIntentActivities(launcherIntent, 0)
            }
        } catch (_: Throwable) {
            emptyList()
        }

        val seenPackages = HashSet<String>()
        val results = ArrayList<InstalledAppInfo>(resolved.size)

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val label = runCatching {
                info.loadLabel(pm)?.toString()?.trim()
            }.getOrNull().takeUnless { it.isNullOrBlank() } ?: pkg

            val isBible = isKnownBiblePackage(pkg) ||
                label.contains("bible", ignoreCase = true)
            val isHighRisk = isKnownHighRiskPackage(pkg)
            val category = if (isBible) AppCategory.BIBLE else classifyPackage(pkg)

            results.add(
                InstalledAppInfo(
                    packageName = pkg,
                    displayName = label,
                    category = category,
                    isDetectedBibleApp = isBible,
                    isHighRiskDoomscrollApp = isHighRisk
                )
            )
        }

        return results.sortedBy { it.displayName.lowercase() }
    }

    fun detectInstalledBibleApps(context: Context): List<InstalledAppInfo> {
        return queryLaunchableApps(context).filter { it.isDetectedBibleApp }
    }

    fun detectHighRiskApps(context: Context): List<InstalledAppInfo> {
        return queryLaunchableApps(context).filter { it.isHighRiskDoomscrollApp }
    }
}
