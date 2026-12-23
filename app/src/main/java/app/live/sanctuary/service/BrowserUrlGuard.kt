package app.live.sanctuary.service

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import app.live.sanctuary.domain.BlockedDomainModel
import java.util.ArrayDeque

/**
 * Browser URL loophole guard.
 *
 * Matches browser address-bar URLs against [BlockedDomainModel] rules (including
 * optional path prefixes such as `youtube.com/shorts` without blocking `youtube.com/watch`),
 * and extracts URLs ephemerally from major Android browsers without ever logging or persisting them.
 */
object BrowserUrlGuard {

    private val BROWSER_URL_BAR_IDS: Map<String, List<String>> = mapOf(
        "com.android.chrome" to listOf("url_bar"),
        "com.chrome.beta" to listOf("url_bar"),
        "com.chrome.dev" to listOf("url_bar"),
        "com.chrome.canary" to listOf("url_bar"),
        "com.brave.browser" to listOf("url_bar"),
        "com.brave.browser_beta" to listOf("url_bar"),
        "com.microsoft.emmx" to listOf("url_bar", "location_bar_edit_text"),
        "org.mozilla.firefox" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
        "org.mozilla.firefox_beta" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
        "org.mozilla.fenix" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
        "org.mozilla.focus" to listOf("mozac_browser_toolbar_url_view", "display_url"),
        "com.opera.browser" to listOf("url_field", "url_bar", "address_bar"),
        "com.opera.mini.native" to listOf("url_field", "url_bar", "address_bar"),
        "com.opera.gx" to listOf("url_field", "url_bar"),
        "com.sec.android.app.sbrowser" to listOf("location_bar_edit_text"),
        "com.kiwibrowser.browser" to listOf("url_bar"),
        "com.vivaldi.browser" to listOf("url_bar"),
        "com.duckduckgo.mobile.android" to listOf("omnibarTextInput", "url_bar"),
        "com.transsion.phoenix" to listOf("url_bar", "address_bar", "location_bar_edit_text")
    )

    private val FALLBACK_URL_BAR_SUFFIXES: Set<String> = setOf(
        "url_bar",
        "mozac_browser_toolbar_url_view",
        "location_bar_edit_text",
        "url_field",
        "omnibartextinput",
        "address_bar"
    )

    private val STRIPPABLE_HOST_PREFIXES = listOf("www.", "m.", "mobile.", "touch.", "amp.")

    val SUPPORTED_BROWSER_PACKAGES: Set<String> = BROWSER_URL_BAR_IDS.keys

    fun isSupportedBrowser(packageName: String): Boolean = packageName in SUPPORTED_BROWSER_PACKAGES

    /**
     * Pure testable URL matcher.
     *
     * Returns the matched rule identifier (e.g. `"youtube.com/shorts"` or `"instagram.com"`)
     * if [rawUrl] matches an enabled entry in [blockedDomains], or `null` if allowed.
     */
    fun findBlockedDomain(
        rawUrl: String,
        blockedDomains: List<BlockedDomainModel>
    ): String? {
        if (rawUrl.isBlank() || blockedDomains.isEmpty()) return null

        val parsed = parseNormalizedUrl(rawUrl) ?: return null
        val urlHost = parsed.host
        val urlPath = parsed.path

        for (rule in blockedDomains) {
            if (!rule.isEnabled) continue
            val ruleHost = normalizeRuleDomain(rule.domain)
            if (ruleHost.isEmpty()) continue

            if (!hostMatches(urlHost, ruleHost)) continue

            val normalizedPrefix = normalizePathPrefix(rule.pathPrefix)
            if (normalizedPrefix.isEmpty()) {
                return ruleHost
            }

            if (pathMatchesPrefix(urlPath, normalizedPrefix)) {
                return "$ruleHost$normalizedPrefix"
            }
        }
        return null
    }

    private data class ParsedUrl(
        val host: String,
        val path: String
    )

    private fun parseNormalizedUrl(rawUrl: String): ParsedUrl? {
        var candidate = rawUrl.trim()
        if (candidate.isEmpty() || candidate.contains(' ')) return null

        // Strip URL scheme if present (e.g., https://, http://, view-source:https://)
        val schemeIdx = candidate.indexOf("://")
        if (schemeIdx >= 0) {
            candidate = candidate.substring(schemeIdx + 3)
        } else if (candidate.startsWith("about:", ignoreCase = true) ||
            candidate.startsWith("chrome:", ignoreCase = true) ||
            candidate.startsWith("file:", ignoreCase = true) ||
            candidate.startsWith("javascript:", ignoreCase = true)
        ) {
            return null
        }

        // Remove fragment and query string before splitting host & path.
        val hashIdx = candidate.indexOf('#')
        if (hashIdx >= 0) candidate = candidate.substring(0, hashIdx)
        val queryIdx = candidate.indexOf('?')
        if (queryIdx >= 0) candidate = candidate.substring(0, queryIdx)

        val slashIdx = candidate.indexOf('/')
        val authority = if (slashIdx >= 0) candidate.substring(0, slashIdx) else candidate
        val rawPath = if (slashIdx >= 0) candidate.substring(slashIdx) else "/"

        // Strip optional userinfo (user:pass@host) and port (:443).
        var hostPart = authority.substringAfterLast('@')
        val colonIdx = hostPart.indexOf(':')
        if (colonIdx >= 0) {
            hostPart = hostPart.substring(0, colonIdx)
        }

        hostPart = hostPart.trim().trimEnd('.').lowercase()
        if (hostPart.isEmpty() || !hostPart.contains('.')) return null

        val cleanHost = stripCommonSubdomainPrefixes(hostPart)
        val cleanPath = normalizeUrlPath(rawPath)

        return ParsedUrl(host = cleanHost, path = cleanPath)
    }

    private fun normalizeRuleDomain(rawDomain: String): String {
        var cleaned = rawDomain.trim().lowercase()
        val schemeIdx = cleaned.indexOf("://")
        if (schemeIdx >= 0) cleaned = cleaned.substring(schemeIdx + 3)
        cleaned = cleaned.substringBefore('/').substringBefore('?').substringBefore('#')
        cleaned = cleaned.substringAfterLast('@').substringBefore(':').trimEnd('.')
        return stripCommonSubdomainPrefixes(cleaned)
    }

    private fun stripCommonSubdomainPrefixes(host: String): String {
        var current = host
        var changed = true
        while (changed) {
            changed = false
            for (prefix in STRIPPABLE_HOST_PREFIXES) {
                if (current.startsWith(prefix) && current.length > prefix.length) {
                    val remainder = current.substring(prefix.length)
                    if (remainder.contains('.')) {
                        current = remainder
                        changed = true
                        break
                    }
                }
            }
        }
        return current
    }

    private fun hostMatches(urlHost: String, ruleHost: String): Boolean {
        return urlHost == ruleHost || urlHost.endsWith(".$ruleHost")
    }

    private fun normalizePathPrefix(rawPrefix: String): String {
        val trimmed = rawPrefix.trim().lowercase()
        if (trimmed.isEmpty() || trimmed == "/") return ""
        val withLeadingSlash = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        return withLeadingSlash.trimEnd('/')
    }

    private fun normalizeUrlPath(rawPath: String): String {
        val trimmed = rawPath.trim().lowercase()
        if (trimmed.isEmpty()) return "/"
        val withLeading = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        return if (withLeading.length > 1) withLeading.trimEnd('/') else withLeading
    }

    private fun pathMatchesPrefix(urlPath: String, normalizedPrefix: String): Boolean {
        return urlPath == normalizedPrefix || urlPath.startsWith("$normalizedPrefix/")
    }

    /**
     * Ephemerally extracts the current URL bar text from a supported Android browser.
     * Never logs or persists the returned URL.
     */
    fun extractUrlFromNode(
        packageName: String,
        rootNode: AccessibilityNodeInfo?
    ): String? {
        if (rootNode == null || !isSupportedBrowser(packageName)) return null

        val preferredIds = BROWSER_URL_BAR_IDS[packageName].orEmpty()
        for (id in preferredIds) {
            val fullId = "$packageName:id/$id"
            val matches = try {
                rootNode.findAccessibilityNodeInfosByViewId(fullId)
            } catch (_: Throwable) {
                null
            }
            if (!matches.isNullOrEmpty()) {
                var extracted: String? = null
                for (node in matches) {
                    try {
                        if (extracted == null) {
                            val candidate = node.text?.toString()?.trim()
                            if (!candidate.isNullOrEmpty()) {
                                extracted = candidate
                            }
                        }
                    } catch (_: Throwable) {
                        // Ignore stale node.
                    } finally {
                        safeRecycle(node)
                    }
                }
                if (!extracted.isNullOrEmpty()) return extracted
            }
        }

        // Bounded fallback scan for custom browser builds or variant resource IDs.
        return fallbackScanUrlBar(rootNode, maxNodes = 60)
    }

    private fun fallbackScanUrlBar(
        rootNode: AccessibilityNodeInfo,
        maxNodes: Int
    ): String? {
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Boolean>>()
        queue.addLast(rootNode to false)

        var visited = 0
        var foundUrl: String? = null

        while (queue.isNotEmpty() && visited < maxNodes && foundUrl == null) {
            val (node, shouldRecycle) = queue.removeFirst()
            visited++
            try {
                val id = node.viewIdResourceName?.substringAfterLast('/')?.lowercase()
                if (id != null && id in FALLBACK_URL_BAR_SUFFIXES) {
                    val candidate = node.text?.toString()?.trim()
                    if (!candidate.isNullOrEmpty()) {
                        foundUrl = candidate
                    }
                }

                if (foundUrl == null && visited + queue.size < maxNodes) {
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
                // Ignore stale node.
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

        return foundUrl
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
