package app.live.sanctuary.ui.intervention

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.live.sanctuary.LiveApplication
import app.live.sanctuary.MainActivity
import app.live.sanctuary.anchor.NfcAnchorHandler
import app.live.sanctuary.anchor.QrCodeGenerator
import app.live.sanctuary.anchor.QrScannerSheet
import app.live.sanctuary.data.seed.DefaultSeedData
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.LiveActionModel
import app.live.sanctuary.domain.ScriptureVerseModel
import app.live.sanctuary.domain.SurgicalFeedKind
import app.live.sanctuary.domain.SystemTimeProvider
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VerseTheme
import app.live.sanctuary.ui.theme.LiveTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen Warm Calm Sanctuary intervention surface launched by LiveAccessibilityService
 * or SessionMonitorService when an urge, morning gate, blackout, or browser loophole is caught.
 *
 * SAFETY & ANTI-BYPASS:
 * - Pressing Back ALWAYS routes cleanly to the Home Launcher instead of revealing the blocked app.
 * - Omits android:noHistory="true" so first-time Camera permission dialogs for QR anchor scans
 *   complete cleanly; finishes in onStop() only when not mid-QR scan.
 */
class InterventionActivity : ComponentActivity() {

    private var decisionState by mutableStateOf<InterceptionDecision>(InterceptionDecision.Allow)
    private var targetPackageState by mutableStateOf("")
    private var verseState by mutableStateOf(fallbackVerse())
    private var actionsState by mutableStateOf<List<LiveActionModel>>(emptyList())
    private var themePrefState by mutableStateOf(ThemePreference.SYSTEM)
    private var activeQrScanKind by mutableStateOf<AnchorKind?>(null)
    private var errorMessageState by mutableStateOf<String?>(null)

    private val liveApp: LiveApplication
        get() = application as LiveApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        parseIntentAndLoad(intent)

        setContent {
            BackHandler(enabled = true) {
                returnToHomeLauncher()
            }

            LiveTheme(themePreference = themePrefState) {
                InterventionScreen(
                    decision = decisionState,
                    verse = verseState,
                    suggestedActions = actionsState,
                    errorMessage = errorMessageState,
                    onReturnHome = { returnToHomeLauncher() },
                    onSelectLiveAction = { action ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            liveApp.repository.recordRedirectWin(
                                triggerPackage = targetPackageState.ifBlank { "intercepted" },
                                chosenActionTitle = action.title,
                                estimatedSavedMinutes = action.durationMinutes.coerceAtLeast(10)
                            )
                            withContext(Dispatchers.Main) {
                                returnToHomeLauncher()
                            }
                        }
                    },
                    onContinueWithMicroSession = { durationMinutes ->
                        val pkg = targetPackageState
                        val appName = (decisionState as? InterceptionDecision.ShowMindfulPause)?.appName ?: pkg
                        if (pkg.isNotBlank() && durationMinutes > 0) {
                            liveApp.sessionCoordinator.startMicroSession(
                                packageName = pkg,
                                appName = appName,
                                durationMinutes = durationMinutes
                            )
                            val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
                            if (launchIntent != null) {
                                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { startActivity(launchIntent) }
                            }
                        }
                        finishAndRemoveTask()
                    },
                    onOpenBibleApp = {
                        val biblePkg = (decisionState as? InterceptionDecision.BlockMorningBibleGate)?.biblePackage
                            ?: "com.sirma.mobile.bible.android"
                        val launchIntent = packageManager.getLaunchIntentForPackage(biblePkg)
                        if (launchIntent != null) {
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { startActivity(launchIntent) }
                            finishAndRemoveTask()
                        } else {
                            openPhysicalBibleInMainApp()
                        }
                    },
                    onScanBibleBookmarkQr = {
                        errorMessageState = null
                        activeQrScanKind = AnchorKind.BIBLE_BOOKMARK
                    },
                    onStartPhysicalBibleReading = {
                        openPhysicalBibleInMainApp()
                    },
                    onScanRoomAnchorQr = {
                        errorMessageState = null
                        activeQrScanKind = AnchorKind.ROOM
                    }
                )

                val scanKind = activeQrScanKind
                if (scanKind != null) {
                    QrScannerSheet(
                        expectedKind = scanKind,
                        title = when (scanKind) {
                            AnchorKind.ROOM -> "Scan Room Anchor QR"
                            AnchorKind.BIBLE_BOOKMARK -> "Scan Bible Bookmark QR"
                        },
                        subtitle = when (scanKind) {
                            AnchorKind.ROOM -> "Scan your physical Room Anchor for a 15-minute emergency override."
                            AnchorKind.BIBLE_BOOKMARK -> "Scan the bookmark inside your physical Bible to complete Morning Word."
                        },
                        onQrScanned = { rawValue ->
                            activeQrScanKind = null
                            handleAnchorScan(scanKind, rawValue)
                        },
                        onDismiss = { activeQrScanKind = null }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        NfcAnchorHandler.enableForegroundDispatch(this)
    }

    override fun onPause() {
        NfcAnchorHandler.disableForegroundDispatch(this)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // Keep activity alive while the QR scanner sheet or Camera permission dialog is open.
        if (activeQrScanKind == null && !isChangingConfigurations) {
            finishAndRemoveTask()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val nfcAnchor = NfcAnchorHandler.extractAnchorFromIntent(intent)
        if (nfcAnchor != null) {
            val payload = QrCodeGenerator.buildAnchorPayload(nfcAnchor.kind, nfcAnchor.token)
            handleAnchorScan(nfcAnchor.kind, payload)
        } else {
            parseIntentAndLoad(intent)
        }
    }

    private fun handleAnchorScan(kind: AnchorKind, rawPayload: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            when (kind) {
                AnchorKind.ROOM -> {
                    val ok = liveApp.repository.triggerEmergencyRoomUnlockWithScan(rawPayload)
                    withContext(Dispatchers.Main) {
                        if (ok) {
                            finishAndRemoveTask()
                        } else {
                            errorMessageState = "That code didn't match your saved Room Anchor. Try your printed card."
                        }
                    }
                }
                AnchorKind.BIBLE_BOOKMARK -> {
                    val targetMin = liveApp.repository.getPreferences().morningBibleTargetMinutes
                    val ok = liveApp.repository.completeBibleRitualWithScan(
                        scannedPayload = rawPayload,
                        isMorning = SystemTimeProvider.currentTimeSlot() != TimeSlot.EVENING,
                        durationMinutes = targetMin
                    )
                    withContext(Dispatchers.Main) {
                        if (ok) {
                            finishAndRemoveTask()
                        } else {
                            errorMessageState = "That code didn't match your saved Bible Bookmark."
                        }
                    }
                }
            }
        }
    }

    private fun parseIntentAndLoad(intent: Intent) {
        targetPackageState = intent.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        decisionState = deserializeDecision(intent)
        errorMessageState = null

        lifecycleScope.launch(Dispatchers.IO) {
            liveApp.repository.refreshClockBoundaries()
            val prefs = liveApp.repository.getPreferences()
            val allVerses = liveApp.repository.scriptureVerses.first()
            val slotActions = liveApp.repository.observeActionsForCurrentSlot().first()
                .ifEmpty { liveApp.repository.enabledLiveActions.first() }

            val desiredTheme = when (decisionState) {
                is InterceptionDecision.BlockMorningBibleGate -> VerseTheme.MORNING
                is InterceptionDecision.BlockHardBlackout -> {
                    if ((decisionState as InterceptionDecision.BlockHardBlackout).kind == BlackoutKind.BEDTIME) {
                        VerseTheme.EVENING
                    } else {
                        VerseTheme.PRESENCE
                    }
                }
                else -> when (SystemTimeProvider.currentTimeSlot()) {
                    TimeSlot.MORNING -> VerseTheme.MORNING
                    TimeSlot.EVENING -> VerseTheme.EVENING
                    else -> VerseTheme.SELF_CONTROL
                }
            }

            val candidates = allVerses.filter { it.theme == desiredTheme }
                .ifEmpty { allVerses }
            val chosenVerse = if (candidates.isNotEmpty()) {
                candidates[(System.currentTimeMillis() / 1000L).toInt().mod(candidates.size)]
            } else {
                fallbackVerse()
            }

            withContext(Dispatchers.Main) {
                themePrefState = prefs.themePreference
                verseState = chosenVerse
                actionsState = slotActions.take(4)
            }
        }
    }

    private fun returnToHomeLauncher() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finishAndRemoveTask()
    }

    private fun openPhysicalBibleInMainApp() {
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_PHYSICAL_BIBLE, true)
        }
        runCatching { startActivity(mainIntent) }
        finishAndRemoveTask()
    }

    private fun fallbackVerse(): ScriptureVerseModel {
        val seed = DefaultSeedData.scriptureVerses.first()
        return ScriptureVerseModel(
            id = 0L,
            reference = seed.reference,
            text = seed.text,
            theme = seed.theme,
            isCustom = false,
            isFavorite = false
        )
    }

    companion object {
        private const val EXTRA_DECISION_TYPE = "extra_decision_type"
        private const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        private const val EXTRA_APP_NAME = "extra_app_name"
        private const val EXTRA_PAUSE_SECONDS = "extra_pause_seconds"
        private const val EXTRA_OPENS_THIS_HOUR = "extra_opens_this_hour"
        private const val EXTRA_REMAINING_BUDGET = "extra_remaining_budget"
        private const val EXTRA_USED_MINUTES = "extra_used_minutes"
        private const val EXTRA_BUDGET_MINUTES = "extra_budget_minutes"
        private const val EXTRA_TARGET_MINUTES = "extra_target_minutes"
        private const val EXTRA_COMPLETED_MINUTES = "extra_completed_minutes"
        private const val EXTRA_BIBLE_PACKAGE = "extra_bible_package"
        private const val EXTRA_BIBLE_NAME = "extra_bible_name"
        private const val EXTRA_SCHEDULE_LABEL = "extra_schedule_label"
        private const val EXTRA_BLACKOUT_KIND = "extra_blackout_kind"
        private const val EXTRA_ENDS_AT_MINUTE = "extra_ends_at_minute"
        private const val EXTRA_ALLOW_ROOM_ANCHOR = "extra_allow_room_anchor"
        private const val EXTRA_FEED_KIND = "extra_feed_kind"
        private const val EXTRA_DOMAIN = "extra_domain"
        private const val EXTRA_TAMPER_REASON = "extra_tamper_reason"

        fun buildIntent(
            context: Context,
            decision: InterceptionDecision,
            targetPackage: String
        ): Intent = Intent(context, InterventionActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(EXTRA_TARGET_PACKAGE, targetPackage)
            when (decision) {
                is InterceptionDecision.ShowMindfulPause -> {
                    putExtra(EXTRA_DECISION_TYPE, "PAUSE")
                    putExtra(EXTRA_APP_NAME, decision.appName)
                    putExtra(EXTRA_PAUSE_SECONDS, decision.pauseSeconds)
                    putExtra(EXTRA_OPENS_THIS_HOUR, decision.opensThisHour)
                    putExtra(EXTRA_REMAINING_BUDGET, decision.remainingBudgetMinutes)
                }
                is InterceptionDecision.BlockMorningBibleGate -> {
                    putExtra(EXTRA_DECISION_TYPE, "MORNING_GATE")
                    putExtra(EXTRA_APP_NAME, decision.appName)
                    putExtra(EXTRA_TARGET_MINUTES, decision.targetMinutes)
                    putExtra(EXTRA_COMPLETED_MINUTES, decision.completedMinutes)
                    putExtra(EXTRA_BIBLE_PACKAGE, decision.biblePackage)
                    putExtra(EXTRA_BIBLE_NAME, decision.bibleAppName)
                }
                is InterceptionDecision.BlockHardBlackout -> {
                    putExtra(EXTRA_DECISION_TYPE, "BLACKOUT")
                    putExtra(EXTRA_APP_NAME, decision.appName)
                    putExtra(EXTRA_SCHEDULE_LABEL, decision.scheduleLabel)
                    putExtra(EXTRA_BLACKOUT_KIND, decision.kind.name)
                    putExtra(EXTRA_ENDS_AT_MINUTE, decision.endsAtMinuteOfDay)
                    putExtra(EXTRA_ALLOW_ROOM_ANCHOR, decision.allowRoomAnchorOverride)
                }
                is InterceptionDecision.ShowBudgetExhausted -> {
                    putExtra(EXTRA_DECISION_TYPE, "BUDGET_EXHAUSTED")
                    putExtra(EXTRA_APP_NAME, decision.appName)
                    putExtra(EXTRA_USED_MINUTES, decision.usedMinutes)
                    putExtra(EXTRA_BUDGET_MINUTES, decision.budgetMinutes)
                }
                is InterceptionDecision.KillSurgicalFeed -> {
                    putExtra(EXTRA_DECISION_TYPE, "SURGICAL_FEED")
                    putExtra(EXTRA_APP_NAME, decision.appName)
                    putExtra(EXTRA_FEED_KIND, decision.feedKind.name)
                }
                is InterceptionDecision.BlockBrowserLoophole -> {
                    putExtra(EXTRA_DECISION_TYPE, "BROWSER_LOOPHOLE")
                    putExtra(EXTRA_DOMAIN, decision.domain)
                }
                is InterceptionDecision.BounceSettingsTamper -> {
                    putExtra(EXTRA_DECISION_TYPE, "SETTINGS_TAMPER")
                    putExtra(EXTRA_TAMPER_REASON, decision.reason)
                }
                InterceptionDecision.Allow -> {
                    putExtra(EXTRA_DECISION_TYPE, "ALLOW")
                }
            }
        }

        private fun deserializeDecision(intent: Intent): InterceptionDecision {
            val targetPkg = intent.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
            val appName = intent.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { targetPkg }
            return when (intent.getStringExtra(EXTRA_DECISION_TYPE)) {
                "PAUSE" -> InterceptionDecision.ShowMindfulPause(
                    packageName = targetPkg,
                    appName = appName,
                    pauseSeconds = intent.getIntExtra(EXTRA_PAUSE_SECONDS, 5),
                    opensThisHour = intent.getIntExtra(EXTRA_OPENS_THIS_HOUR, 1),
                    remainingBudgetMinutes = intent.getIntExtra(EXTRA_REMAINING_BUDGET, 15)
                )
                "MORNING_GATE" -> InterceptionDecision.BlockMorningBibleGate(
                    appName = appName,
                    targetMinutes = intent.getIntExtra(EXTRA_TARGET_MINUTES, 5),
                    completedMinutes = intent.getIntExtra(EXTRA_COMPLETED_MINUTES, 0),
                    biblePackage = intent.getStringExtra(EXTRA_BIBLE_PACKAGE)
                        ?: "com.sirma.mobile.bible.android",
                    bibleAppName = intent.getStringExtra(EXTRA_BIBLE_NAME) ?: "Bible"
                )
                "BLACKOUT" -> InterceptionDecision.BlockHardBlackout(
                    appName = appName,
                    scheduleLabel = intent.getStringExtra(EXTRA_SCHEDULE_LABEL) ?: "Sanctuary Blackout",
                    kind = runCatching {
                        BlackoutKind.valueOf(intent.getStringExtra(EXTRA_BLACKOUT_KIND) ?: "BEDTIME")
                    }.getOrDefault(BlackoutKind.BEDTIME),
                    endsAtMinuteOfDay = intent.getIntExtra(EXTRA_ENDS_AT_MINUTE, 7 * 60),
                    allowRoomAnchorOverride = intent.getBooleanExtra(EXTRA_ALLOW_ROOM_ANCHOR, false)
                )
                "BUDGET_EXHAUSTED" -> InterceptionDecision.ShowBudgetExhausted(
                    appName = appName,
                    usedMinutes = intent.getIntExtra(EXTRA_USED_MINUTES, 60),
                    budgetMinutes = intent.getIntExtra(EXTRA_BUDGET_MINUTES, 60)
                )
                "SURGICAL_FEED" -> InterceptionDecision.KillSurgicalFeed(
                    appName = appName,
                    feedKind = runCatching {
                        SurgicalFeedKind.valueOf(intent.getStringExtra(EXTRA_FEED_KIND) ?: "YOUTUBE_SHORTS")
                    }.getOrDefault(SurgicalFeedKind.YOUTUBE_SHORTS)
                )
                "BROWSER_LOOPHOLE" -> InterceptionDecision.BlockBrowserLoophole(
                    domain = intent.getStringExtra(EXTRA_DOMAIN) ?: "social feed",
                    browserPackage = targetPkg
                )
                "SETTINGS_TAMPER" -> InterceptionDecision.BounceSettingsTamper(
                    reason = intent.getStringExtra(EXTRA_TAMPER_REASON)
                        ?: "Solo Vault protection is active."
                )
                else -> InterceptionDecision.Allow
            }
        }
    }
}
