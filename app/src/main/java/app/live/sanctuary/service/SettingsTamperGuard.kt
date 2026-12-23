package app.live.sanctuary.service

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import java.util.ArrayDeque

/**
 * Surgical anti-tamper detector for Solo Vault Settings Shield.
 *
 * CRITICAL SAFETY INVARIANT:
 * Returns `true` ONLY when:
 * 1. [packageName] is Android Settings, PackageInstaller, or Transsion/Infinix Settings/Phone Master, AND
 * 2. The screen is NOT a Device Admin activation prompt, AND
 * 3. The screen explicitly references Live (`Live`, `Live Sanctuary Guard`,
 *    `Live Solo Vault Protection`, `app.live.sanctuary`), AND
 * 4. The screen displays an explicit destructive tamper control (`force stop`, `uninstall`,
 *    `uninstall updates`, `deactivate`, `remove active admin`, `turn off`, `stop service`,
 *    `use live sanctuary guard`, etc.).
 *
 * Normal Settings screens (Wi-Fi, Bluetooth, Display, Battery, Sound, Live Caption, Live Wallpaper,
 * top-level Accessibility service lists, Device Admin activation dialogs, or any other app's
 * App Info screen) MUST always return `false`.
 */
object SettingsTamperGuard {

    val SETTINGS_AND_INSTALLER_PACKAGES: Set<String> = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.transsion.phonemaster",
        "com.transsion.settings"
    )

    private val SENSITIVE_TAMPER_PHRASES: Set<String> = setOf(
        "force stop",
        "uninstall",
        "uninstall updates",
        "deactivate",
        "remove active admin",
        "turn off",
        "stop service",
        "use live sanctuary guard",
        "use live",
        "stop live",
        "disable",
        "do you want to uninstall"
    )

    /**
     * Exact single-word destructive action labels (e.g., an Accessibility "Stop" confirmation
     * button) that are matched only by full-label equality so generic words never false-trigger.
     */
    private val EXACT_TAMPER_BUTTON_LABELS: Set<String> = setOf(
        "stop"
    )

    /**
     * Known Android system features containing the word "live" that must never be
     * confused with the Live Sanctuary app.
     */
    private val SYSTEM_LIVE_FALSE_POSITIVES: Set<String> = setOf(
        "live caption",
        "live transcribe",
        "live wallpaper",
        "live wallpapers",
        "live display",
        "live translate",
        "live space",
        "live photo"
    )

    fun isSettingsOrInstallerPackage(packageName: String): Boolean {
        return packageName in SETTINGS_AND_INSTALLER_PACKAGES
    }

    /**
     * Pure testable tamper detector.
     */
    fun isLiveTamperScreen(
        packageName: String,
        visibleTexts: List<String>,
        appLabels: Set<String> = setOf(
            "Live",
            "Live Sanctuary Guard",
            "Live Solo Vault Protection",
            "app.live.sanctuary"
        )
    ): Boolean {
        if (!isSettingsOrInstallerPackage(packageName)) return false
        if (visibleTexts.isEmpty() || appLabels.isEmpty()) return false

        val normalizedTexts = visibleTexts
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        if (normalizedTexts.isEmpty()) return false

        // Filter out known Android system "Live ..." feature labels before matching.
        val sanitizedTexts = normalizedTexts.filterNot { text ->
            SYSTEM_LIVE_FALSE_POSITIVES.any { fp -> text.contains(fp) }
        }

        if (sanitizedTexts.isEmpty()) return false

        // Never block Device Admin activation prompts when the user is opting into protection.
        val hasDeactivateOrRemove = sanitizedTexts.any { text ->
            text.contains("deactivate") || text.contains("remove")
        }
        val isActivationDialog = !hasDeactivateOrRemove && sanitizedTexts.any { text ->
            text == "activate" ||
                text.contains("activate this device admin") ||
                text.contains("activate device admin") ||
                text.contains("activate this device administrator")
        }
        if (isActivationDialog) return false

        val normalizedLabels = buildEffectiveLabels(appLabels)
        val referencesLive = sanitizedTexts.any { text ->
            matchesAnyAppLabel(text, normalizedLabels)
        }
        if (!referencesLive) return false

        val hasTamperAction = sanitizedTexts.any { text ->
            text in EXACT_TAMPER_BUTTON_LABELS ||
                SENSITIVE_TAMPER_PHRASES.any { phrase -> text.contains(phrase) }
        }

        return hasTamperAction
    }

    private fun buildEffectiveLabels(appLabels: Set<String>): Set<String> {
        val result = HashSet<String>(appLabels.size + 2)
        for (label in appLabels) {
            val normalized = label.trim().lowercase()
            if (normalized.isNotEmpty()) {
                result.add(normalized)
            }
        }
        if ("app.live.sanctuary" in result) {
            result.add("app.live.sanctuary.debug")
        }
        if ("live" in result || "live sanctuary guard" in result) {
            result.add("live solo vault protection")
        }
        return result
    }

    private fun matchesAnyAppLabel(text: String, normalizedLabels: Set<String>): Boolean {
        for (label in normalizedLabels) {
            if (label == "live") {
                if (matchesShortLiveLabel(text)) return true
            } else {
                if (text == label || text.contains(label)) return true
            }
        }
        return false
    }

    private fun matchesShortLiveLabel(text: String): Boolean {
        if (text == "live") return true
        // Explicit phrases where "Live" is the app name in Settings / PackageInstaller dialogs.
        val exactAppPhrases = listOf(
            "use live",
            "stop live",
            "uninstall live",
            "deactivate live",
            "disable live",
            "turn off live",
            "force stop live",
            "live sanctuary",
            "live solo vault"
        )
        if (exactAppPhrases.any { text.contains(it) }) return true

        // Match "live" followed by version/punctuation like "live (1.0.0)" or "live - installed".
        if (text.startsWith("live ") && (text.contains("1.") || text.contains("version") || text.contains("installed"))) {
            return true
        }
        return false
    }

    /**
     * Bounded iterative BFS collector for visible text labels and content descriptions
     * on Settings/PackageInstaller screens. Never logs or persists collected text.
     */
    fun collectVisibleTexts(
        rootNode: AccessibilityNodeInfo?,
        maxNodes: Int = 140
    ): List<String> {
        if (rootNode == null || maxNodes <= 0) return emptyList()

        val collected = ArrayList<String>(32)
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Boolean>>()
        queue.addLast(rootNode to false)

        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val (node, shouldRecycle) = queue.removeFirst()
            visited++
            try {
                node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { txt ->
                    collected.add(if (txt.length > 120) txt.substring(0, 120) else txt)
                }
                node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { desc ->
                    collected.add(if (desc.length > 120) desc.substring(0, 120) else desc)
                }

                if (visited + queue.size < maxNodes) {
                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        if (visited + queue.size >= maxNodes) break
                        val child = try {
                            node.getChild(i)
                        } catch (_: Throwable) {
                            null
                        }
                        if (child != null) {
                            queue.addLast(child to true)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Detached or stale node; ignore safely.
            } finally {
                if (shouldRecycle) {
                    safeRecycle(node)
                }
            }
        }

        while (queue.isNotEmpty()) {
            val (node, shouldRecycle) = queue.removeFirst()
            if (shouldRecycle) {
                safeRecycle(node)
            }
        }

        return collected
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle()
            } catch (_: Throwable) {
                // Already recycled or detached.
            }
        }
    }
}
