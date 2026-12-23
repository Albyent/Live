package app.live.sanctuary.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.SurgicalFeedKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Core low-power Accessibility Service powering Live's surgical interception:
 * - Solo Vault Settings Shield (bounces only Live tamper screens)
 * - Surgical short-form feed exit (YouTube Shorts, Instagram Reels/Explore, etc.)
 * - Browser URL loophole guard
 * - Morning Bible gate, hard blackouts, daily budget enforcement, and mindful pause
 *
 * Strictly offline and privacy-preserving: screen nodes are inspected ephemerally in RAM
 * with strict node/time bounds and are never logged or persisted.
 */
class LiveAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val appLabelCache = ConcurrentHashMap<String, String>()

    @Volatile
    private var lastForegroundPackage: String? = null

    @Volatile
    private var activeEvaluationJob: Job? = null

    @Volatile
    private var lastContentCheckElapsedMs: Long = 0L

    @Volatile
    private var lastBackActionElapsedMs: Long = 0L

    @Volatile
    private var lastInterventionElapsedMs: Long = 0L

    @Volatile
    private var lastInterventionPackage: String? = null

    @Volatile
    private var lastSurgicalToastElapsedMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isServiceConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Never intercept Android SystemUI overlays/notifications.
        if (pkg == SYSTEM_UI_PACKAGE) return

        val bridge = (application as? LiveServiceBridgeHost)?.serviceBridge
        val eventType = event.eventType

        // Track genuine foreground app switches (including Live itself) so returning to a
        // guarded app after InterventionActivity registers a fresh entry, stale in-flight
        // evaluations are cancelled immediately, and SessionMonitorService sees live state.
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (pkg != _currentForegroundPackage.value) {
                activeEvaluationJob?.cancel()
                activeEvaluationJob = null
            }
            _currentForegroundPackage.value = pkg
            if (pkg != lastForegroundPackage) {
                lastForegroundPackage = pkg
                if (pkg != packageName) {
                    bridge?.recordAppOpen(pkg)
                }
            }
        }

        // Never intercept Live itself.
        if (pkg == packageName) return
        if (bridge == null) return

        val nowElapsed = SystemClock.elapsedRealtime()

        // Throttle high-frequency content/scroll events to preserve battery on Dimensity 8020.
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        ) {
            if (nowElapsed - lastContentCheckElapsedMs < CONTENT_CHANGED_THROTTLE_MS) {
                return
            }
            lastContentCheckElapsedMs = nowElapsed
        }

        // Capture ephemeral AccessibilityNodeInfo signals synchronously before switching threads
        // so nodes cannot become detached/stale across coroutine suspension points.
        val rootNode = try {
            rootInActiveWindow
        } catch (_: Throwable) {
            null
        }

        var isLiveTamper = false
        var extractedRawUrl: String? = null
        var detectedFeed: SurgicalFeedKind? = null

        if (rootNode != null) {
            try {
                when {
                    SettingsTamperGuard.isSettingsOrInstallerPackage(pkg) -> {
                        if (XosHealthInspector.inspect(this).coreHealthy) {
                            val texts = SettingsTamperGuard.collectVisibleTexts(rootNode)
                            isLiveTamper = SettingsTamperGuard.isLiveTamperScreen(pkg, texts)
                        }
                    }

                    BrowserUrlGuard.isSupportedBrowser(pkg) -> {
                        extractedRawUrl = BrowserUrlGuard.extractUrlFromNode(pkg, rootNode)
                    }

                    SurgicalFeedDetector.isSupportedPackage(pkg) -> {
                        detectedFeed = SurgicalFeedDetector.detect(pkg, rootNode)
                    }
                }
            } finally {
                safeRecycleRoot(rootNode)
            }
        }

        activeEvaluationJob?.cancel()
        activeEvaluationJob = serviceScope.launch {
            try {
                val blockedDomain = if (!extractedRawUrl.isNullOrBlank()) {
                    val rules = bridge.blockedDomains()
                    BrowserUrlGuard.findBlockedDomain(extractedRawUrl, rules)
                } else {
                    null
                }

                val appDisplayName = resolveAppDisplayName(pkg)
                val decision = bridge.evaluateDecision(
                    packageName = pkg,
                    appDisplayName = appDisplayName,
                    detectedSurgicalFeed = detectedFeed,
                    detectedBlockedDomain = blockedDomain,
                    isLiveTamperScreen = isLiveTamper
                )

                if (!isActive || pkg != currentForegroundPackage.value) {
                    return@launch
                }

                if (decision is InterceptionDecision.ShowMindfulPause ||
                    decision is InterceptionDecision.ShowBudgetExhausted
                ) {
                    val activeSession = bridge.activeMicroSession()
                    if (activeSession != null &&
                        activeSession.packageName == pkg &&
                        activeSession.isActive(System.currentTimeMillis())
                    ) {
                        return@launch
                    }
                }

                handleDecision(bridge, decision, pkg)
            } catch (_: Throwable) {
                // Never crash the Accessibility Service process on unexpected runtime issues.
            }
        }
    }

    private fun handleDecision(
        bridge: LiveServiceBridge,
        decision: InterceptionDecision,
        targetPackage: String
    ) {
        when (decision) {
            is InterceptionDecision.Allow -> Unit

            is InterceptionDecision.BounceSettingsTamper -> {
                performDebouncedBack()
                launchDebouncedIntervention(bridge, decision, targetPackage)
            }

            is InterceptionDecision.KillSurgicalFeed -> {
                val backedOut = performDebouncedBack()
                if (backedOut) {
                    showQuietSurgicalToast(decision.feedKind)
                }
            }

            is InterceptionDecision.BlockBrowserLoophole -> {
                performDebouncedBack()
                launchDebouncedIntervention(bridge, decision, targetPackage)
            }

            is InterceptionDecision.BlockMorningBibleGate,
            is InterceptionDecision.BlockHardBlackout,
            is InterceptionDecision.ShowBudgetExhausted,
            is InterceptionDecision.ShowMindfulPause -> {
                launchDebouncedIntervention(bridge, decision, targetPackage)
            }
        }
    }

    private fun performDebouncedBack(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackActionElapsedMs < BACK_ACTION_DEBOUNCE_MS) {
            return false
        }
        lastBackActionElapsedMs = now
        return try {
            performGlobalAction(GLOBAL_ACTION_BACK)
        } catch (_: Throwable) {
            false
        }
    }

    private fun launchDebouncedIntervention(
        bridge: LiveServiceBridge,
        decision: InterceptionDecision,
        targetPackage: String
    ) {
        val now = SystemClock.elapsedRealtime()
        if (targetPackage == lastInterventionPackage &&
            now - lastInterventionElapsedMs < INTERVENTION_DEBOUNCE_MS
        ) {
            return
        }
        lastInterventionPackage = targetPackage
        lastInterventionElapsedMs = now
        mainHandler.post {
            try {
                val isBounceDecision = decision is InterceptionDecision.BounceSettingsTamper ||
                    decision is InterceptionDecision.BlockBrowserLoophole
                if (!isBounceDecision && targetPackage != currentForegroundPackage.value) {
                    return@post
                }
                bridge.launchIntervention(decision, targetPackage)
            } catch (_: Throwable) {
                // Ignore if activity launch is momentarily restricted.
            }
        }
    }

    private fun showQuietSurgicalToast(feedKind: SurgicalFeedKind) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSurgicalToastElapsedMs < SURGICAL_TOAST_COOLDOWN_MS) return
        lastSurgicalToastElapsedMs = now
        mainHandler.post {
            try {
                Toast.makeText(
                    applicationContext,
                    "${feedKind.displayName} paused — stay intentional",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (_: Throwable) {
                // Ignore toast failure on restricted background contexts.
            }
        }
    }

    private fun resolveAppDisplayName(pkg: String): String {
        return appLabelCache.computeIfAbsent(pkg) { key ->
            try {
                val appInfo = packageManager.getApplicationInfo(key, 0)
                packageManager.getApplicationLabel(appInfo)?.toString()?.takeIf { it.isNotBlank() }
                    ?: key
            } catch (_: Throwable) {
                key
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun safeRecycleRoot(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle()
            } catch (_: Throwable) {
                // Already recycled or detached.
            }
        }
    }

    override fun onInterrupt() {
        activeEvaluationJob?.cancel()
        activeEvaluationJob = null
        lastForegroundPackage = null
        _currentForegroundPackage.value = null
    }

    override fun onUnbind(intent: Intent?): Boolean {
        activeEvaluationJob?.cancel()
        activeEvaluationJob = null
        lastForegroundPackage = null
        _currentForegroundPackage.value = null
        _isServiceConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        activeEvaluationJob?.cancel()
        activeEvaluationJob = null
        lastForegroundPackage = null
        _currentForegroundPackage.value = null
        _isServiceConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private const val CONTENT_CHANGED_THROTTLE_MS = 150L
        private const val BACK_ACTION_DEBOUNCE_MS = 650L
        private const val INTERVENTION_DEBOUNCE_MS = 900L
        private const val SURGICAL_TOAST_COOLDOWN_MS = 4_000L

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _currentForegroundPackage = MutableStateFlow<String?>(null)
        val currentForegroundPackage: StateFlow<String?> = _currentForegroundPackage.asStateFlow()
    }
}
