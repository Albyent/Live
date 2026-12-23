package app.live.sanctuary.ui.state

import app.live.sanctuary.domain.ActiveMicroSession
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.domain.AppCategory
import app.live.sanctuary.domain.BibleRitualMethod
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.BlackoutScheduleModel
import app.live.sanctuary.domain.BlockedDomainModel
import app.live.sanctuary.domain.CooldownStatus
import app.live.sanctuary.domain.DetoxRampStatus
import app.live.sanctuary.domain.GuardedAppModel
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.LiveActionModel
import app.live.sanctuary.domain.LivePreferences
import app.live.sanctuary.domain.ReclaimedLifeSummary
import app.live.sanctuary.domain.ScriptureVerseModel
import app.live.sanctuary.domain.SurgicalFeedKind
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.domain.TimeProvider
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VaultCooldownModel
import app.live.sanctuary.domain.VaultMutationType
import app.live.sanctuary.domain.VerseTheme
import app.live.sanctuary.domain.XosHealthStatus

data class InstalledAppOption(
    val packageName: String,
    val displayName: String,
    val isSuggestedSocial: Boolean,
    val isSuggestedBible: Boolean
)

enum class XosPermissionTarget {
    RESTRICTED_SETTINGS,
    ACCESSIBILITY,
    USAGE_ACCESS,
    OVERLAY,
    BATTERY_UNRESTRICTED,
    AUTO_START,
    BATTERY_LAB,
    NOTIFICATIONS,
    DEVICE_ADMIN
}

data class LiveUiState(
    val isLoading: Boolean = false,
    val preferences: LivePreferences = LivePreferences(),
    val rampStatus: DetoxRampStatus = DetoxRampStatus(
        isRampEnabled = true,
        currentWeek = 1,
        totalWeeks = 4,
        dailyBudgetMinutes = 180,
        nextWeekBudgetMinutes = 120,
        daysUntilNextStep = 5,
        floorMinutes = 30
    ),
    val reclaimedSummary: ReclaimedLifeSummary = ReclaimedLifeSummary(
        baselineMinutesPerDay = 720,
        usedMinutesToday = 0,
        dailyBudgetMinutes = 180,
        reclaimedMinutesToday = 0,
        reclaimedHoursTotal = 0.0,
        redirectWinsToday = 0,
        redirectWinsTotal = 0,
        morningWordCompletedToday = false,
        eveningWordCompletedToday = false,
        morningWordStreak = 0,
        eveningWordStreak = 0,
        bibleMinutesToday = 0,
        bibleTargetMinutes = 5
    ),
    val xosHealth: XosHealthStatus = XosHealthStatus(
        accessibilityEnabled = false,
        usageStatsGranted = false,
        overlayGranted = false,
        batteryUnrestricted = false,
        notificationsGranted = false,
        deviceAdminEnabled = false,
        manufacturer = "Infinix",
        isInfinixOrTranssion = true
    ),
    val guardedApps: List<GuardedAppModel> = emptyList(),
    val installedApps: List<InstalledAppOption> = emptyList(),
    val blackoutSchedules: List<BlackoutScheduleModel> = emptyList(),
    val blockedDomains: List<BlockedDomainModel> = emptyList(),
    val liveActions: List<LiveActionModel> = emptyList(),
    val verses: List<ScriptureVerseModel> = emptyList(),
    val pendingCooldowns: List<VaultCooldownModel> = emptyList(),
    val activeMicroSession: ActiveMicroSession? = null,
    val dailyVerse: ScriptureVerseModel? = null,
    val bannerMessage: String? = null,
    val roomAnchorConfigured: Boolean = false,
    val bibleBookmarkConfigured: Boolean = false,
    val todayReflectionNote: String = "",
    val physicalBibleTimerRunning: Boolean = false,
    val physicalBibleElapsedSeconds: Int = 0,
    val undoActionLabel: String? = null
)

interface LiveUiActions {
    fun onCompleteOnboarding(
        baselineDailyMinutes: Int,
        selectedGuardedPackages: Set<String>,
        enableDetoxRamp: Boolean,
        weeklyBudgetsMinutes: List<Int>,
        morningBibleGateEnabled: Boolean,
        morningBibleTargetMinutes: Int,
        selectedBiblePackage: String,
        selectedBibleAppName: String,
        armVaultNow: Boolean
    )

    // Shield — Tier 1, 2, 3
    fun onToggleSurgicalFeed(feedKind: SurgicalFeedKind, enabled: Boolean)
    fun onToggleBrowserGuard(enabled: Boolean)
    fun onAddBlockedDomain(domain: String, pathPrefix: String)
    fun onRemoveBlockedDomain(domain: String, pathPrefix: String = "")
    fun onToggleGuardedApp(packageName: String, displayName: String, enabled: Boolean)
    fun onSetDetoxRampEnabled(enabled: Boolean)
    fun onUpdateRampBudgets(weeklyBudgetsMinutes: List<Int>, manualDailyBudgetMinutes: Int)
    fun onToggleBlackoutSchedule(scheduleId: Long, enabled: Boolean)
    fun onAddBlackoutSchedule(
        label: String,
        kind: BlackoutKind,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int
    )
    fun onDeleteBlackoutSchedule(scheduleId: Long)

    // Word & Life
    fun onLaunchBibleApp()
    fun onSelectBibleApp(packageName: String, displayName: String)
    fun onToggleMorningBibleGate(enabled: Boolean)
    fun onSetMorningBibleTargetMinutes(minutes: Int)
    fun onStartPhysicalBibleTimedReading(minutes: Int)
    fun onTogglePhysicalBibleTimer()
    fun onResetPhysicalBibleTimer()
    fun onCompleteWordRitual(
        isEvening: Boolean,
        method: BibleRitualMethod,
        minutesSpent: Int,
        reflectionNote: String
    )
    fun onRequestQrScan(anchorKind: AnchorKind)
    fun onLogRedirectWin(action: LiveActionModel)
    fun onAddLiveAction(
        title: String,
        subtitle: String,
        timeSlot: TimeSlot,
        durationMinutes: Int,
        iconKey: String
    )
    fun onToggleLiveAction(actionId: Long, enabled: Boolean)
    fun onDeleteLiveAction(actionId: Long)
    fun onAddScriptureVerse(reference: String, text: String, theme: VerseTheme)
    fun onDeleteScriptureVerse(verseId: Long)
    fun onToggleFavoriteVerse(verseId: Long)

    // Vault, Physical Anchors, XOS & Theme
    fun onSetVaultArmed(armed: Boolean)
    fun onToggleSettingsShield(enabled: Boolean)
    fun onToggleDeviceAdmin()
    fun onCancelCooldown(cooldownId: Long)
    fun onApplyMatureCooldown(cooldownId: Long)
    fun onGenerateAndShareAnchorQr(anchorKind: AnchorKind)
    fun onOpenXosPermission(target: XosPermissionTarget)
    fun onSetThemePreference(preference: ThemePreference)
    fun onExportBackup()
    fun onImportBackup()
    fun onUndoLastDelete()
    fun onDismissBanner()
}

object NoOpLiveUiActions : LiveUiActions {
    override fun onCompleteOnboarding(
        baselineDailyMinutes: Int,
        selectedGuardedPackages: Set<String>,
        enableDetoxRamp: Boolean,
        weeklyBudgetsMinutes: List<Int>,
        morningBibleGateEnabled: Boolean,
        morningBibleTargetMinutes: Int,
        selectedBiblePackage: String,
        selectedBibleAppName: String,
        armVaultNow: Boolean
    ) = Unit

    override fun onToggleSurgicalFeed(feedKind: SurgicalFeedKind, enabled: Boolean) = Unit
    override fun onToggleBrowserGuard(enabled: Boolean) = Unit
    override fun onAddBlockedDomain(domain: String, pathPrefix: String) = Unit
    override fun onRemoveBlockedDomain(domain: String, pathPrefix: String) = Unit
    override fun onToggleGuardedApp(packageName: String, displayName: String, enabled: Boolean) = Unit
    override fun onSetDetoxRampEnabled(enabled: Boolean) = Unit
    override fun onUpdateRampBudgets(weeklyBudgetsMinutes: List<Int>, manualDailyBudgetMinutes: Int) = Unit
    override fun onToggleBlackoutSchedule(scheduleId: Long, enabled: Boolean) = Unit
    override fun onAddBlackoutSchedule(
        label: String,
        kind: BlackoutKind,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int
    ) = Unit
    override fun onDeleteBlackoutSchedule(scheduleId: Long) = Unit
    override fun onLaunchBibleApp() = Unit
    override fun onSelectBibleApp(packageName: String, displayName: String) = Unit
    override fun onToggleMorningBibleGate(enabled: Boolean) = Unit
    override fun onSetMorningBibleTargetMinutes(minutes: Int) = Unit
    override fun onStartPhysicalBibleTimedReading(minutes: Int) = Unit
    override fun onTogglePhysicalBibleTimer() = Unit
    override fun onResetPhysicalBibleTimer() = Unit
    override fun onCompleteWordRitual(
        isEvening: Boolean,
        method: BibleRitualMethod,
        minutesSpent: Int,
        reflectionNote: String
    ) = Unit
    override fun onRequestQrScan(anchorKind: AnchorKind) = Unit
    override fun onLogRedirectWin(action: LiveActionModel) = Unit
    override fun onAddLiveAction(
        title: String,
        subtitle: String,
        timeSlot: TimeSlot,
        durationMinutes: Int,
        iconKey: String
    ) = Unit
    override fun onToggleLiveAction(actionId: Long, enabled: Boolean) = Unit
    override fun onDeleteLiveAction(actionId: Long) = Unit
    override fun onAddScriptureVerse(reference: String, text: String, theme: VerseTheme) = Unit
    override fun onDeleteScriptureVerse(verseId: Long) = Unit
    override fun onToggleFavoriteVerse(verseId: Long) = Unit
    override fun onSetVaultArmed(armed: Boolean) = Unit
    override fun onToggleSettingsShield(enabled: Boolean) = Unit
    override fun onToggleDeviceAdmin() = Unit
    override fun onCancelCooldown(cooldownId: Long) = Unit
    override fun onApplyMatureCooldown(cooldownId: Long) = Unit
    override fun onGenerateAndShareAnchorQr(anchorKind: AnchorKind) = Unit
    override fun onOpenXosPermission(target: XosPermissionTarget) = Unit
    override fun onSetThemePreference(preference: ThemePreference) = Unit
    override fun onExportBackup() = Unit
    override fun onImportBackup() = Unit
    override fun onUndoLastDelete() = Unit
    override fun onDismissBanner() = Unit
}

object PreviewFixtures {
    private val sampleVerses = listOf(
        ScriptureVerseModel(
            id = 1L,
            reference = "Psalm 90:12",
            text = "Teach us to number our days, that we may gain a heart of wisdom.",
            theme = VerseTheme.TIME,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseModel(
            id = 2L,
            reference = "Psalm 143:8",
            text = "Let the morning bring me word of your unfailing love, for I have put my trust in you.",
            theme = VerseTheme.MORNING,
            isCustom = false,
            isFavorite = true
        ),
        ScriptureVerseModel(
            id = 3L,
            reference = "1 Corinthians 6:12",
            text = "I have the right to do anything, you say—but not everything is beneficial. I will not be mastered by anything.",
            theme = VerseTheme.SELF_CONTROL,
            isCustom = false,
            isFavorite = false
        ),
        ScriptureVerseModel(
            id = 4L,
            reference = "Psalm 4:8",
            text = "In peace I will lie down and sleep, for you alone, Lord, make me dwell in safety.",
            theme = VerseTheme.EVENING,
            isCustom = false,
            isFavorite = false
        )
    )

    private val sampleLiveActions = listOf(
        LiveActionModel(
            id = 1L,
            title = "Step outside for 5 minutes",
            subtitle = "Feel natural light and breathe deeply without your phone.",
            timeSlot = TimeSlot.MORNING,
            durationMinutes = 5,
            iconKey = "sun",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionModel(
            id = 2L,
            title = "Drink a full glass of water",
            subtitle = "Reset your nervous system in sixty quiet seconds.",
            timeSlot = TimeSlot.ANY,
            durationMinutes = 2,
            iconKey = "water",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionModel(
            id = 3L,
            title = "Read one Psalm aloud",
            subtitle = "Open paper pages or your Bible app slowly.",
            timeSlot = TimeSlot.MORNING,
            durationMinutes = 5,
            iconKey = "bible",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionModel(
            id = 4L,
            title = "Short walk around the block",
            subtitle = "Leave the phone on the desk and let your mind settle.",
            timeSlot = TimeSlot.DAYTIME,
            durationMinutes = 10,
            iconKey = "walk",
            isCustom = false,
            isEnabled = true
        ),
        LiveActionModel(
            id = 5L,
            title = "Write 3 lines of gratitude",
            subtitle = "Close the evening with a calm, thankful heart.",
            timeSlot = TimeSlot.EVENING,
            durationMinutes = 5,
            iconKey = "journal",
            isCustom = true,
            isEnabled = true
        )
    )

    private val sampleInstalledApps = listOf(
        InstalledAppOption("com.google.android.youtube", "YouTube", isSuggestedSocial = true, isSuggestedBible = false),
        InstalledAppOption("com.instagram.android", "Instagram", isSuggestedSocial = true, isSuggestedBible = false),
        InstalledAppOption("com.zhiliaoapp.musically", "TikTok", isSuggestedSocial = true, isSuggestedBible = false),
        InstalledAppOption("com.facebook.katana", "Facebook", isSuggestedSocial = true, isSuggestedBible = false),
        InstalledAppOption("com.twitter.android", "X", isSuggestedSocial = true, isSuggestedBible = false),
        InstalledAppOption("com.reddit.frontpage", "Reddit", isSuggestedSocial = true, isSuggestedBible = false),
        InstalledAppOption("com.sirma.mobile.bible.android", "Bible (YouVersion)", isSuggestedSocial = false, isSuggestedBible = true),
        InstalledAppOption("org.jw.jwlibrary.mobile", "Olive Tree Bible", isSuggestedSocial = false, isSuggestedBible = true)
    )

    val sampleUiState = LiveUiState(
        isLoading = false,
        preferences = LivePreferences(
            onboardingCompleted = true,
            baselineDailyMinutes = 720,
            detoxRampEnabled = true,
            rampStartDateKey = "2026-12-10",
            weeklyBudgetsMinutes = listOf(180, 120, 60, 30),
            manualDailyBudgetMinutes = 90,
            basePauseSeconds = 10,
            browserGuardEnabled = true,
            morningBibleGateEnabled = true,
            morningBibleTargetMinutes = 5,
            morningGateStartMinute = 5 * 60,
            morningGateEndMinute = 12 * 60,
            eveningWindDownMinute = 22 * 60,
            selectedBiblePackage = "com.sirma.mobile.bible.android",
            selectedBibleAppName = "Bible (YouVersion)",
            vaultArmed = true,
            settingsShieldEnabled = true,
            cooldownHours = 24,
            roomAnchorEnabled = true,
            bibleBookmarkEnabled = true,
            themePreference = ThemePreference.SYSTEM,
            disabledSurgicalFeeds = emptySet()
        ),
        rampStatus = DetoxRampStatus(
            isRampEnabled = true,
            currentWeek = 2,
            totalWeeks = 4,
            dailyBudgetMinutes = 120,
            nextWeekBudgetMinutes = 60,
            daysUntilNextStep = 4,
            floorMinutes = 30
        ),
        reclaimedSummary = ReclaimedLifeSummary(
            baselineMinutesPerDay = 720,
            usedMinutesToday = 42,
            dailyBudgetMinutes = 120,
            reclaimedMinutesToday = 678,
            reclaimedHoursTotal = 74.5,
            redirectWinsToday = 6,
            redirectWinsTotal = 84,
            morningWordCompletedToday = true,
            eveningWordCompletedToday = false,
            morningWordStreak = 9,
            eveningWordStreak = 6,
            bibleMinutesToday = 7,
            bibleTargetMinutes = 5
        ),
        xosHealth = XosHealthStatus(
            accessibilityEnabled = true,
            usageStatsGranted = true,
            overlayGranted = true,
            batteryUnrestricted = false,
            notificationsGranted = true,
            deviceAdminEnabled = false,
            manufacturer = "Infinix",
            isInfinixOrTranssion = true
        ),
        guardedApps = listOf(
            GuardedAppModel("com.google.android.youtube", "YouTube", AppCategory.VIDEO, true, true),
            GuardedAppModel("com.instagram.android", "Instagram", AppCategory.SOCIAL, true, true),
            GuardedAppModel("com.zhiliaoapp.musically", "TikTok", AppCategory.SHORT_FORM, true, true),
            GuardedAppModel("com.facebook.katana", "Facebook", AppCategory.SOCIAL, true, true)
        ),
        installedApps = sampleInstalledApps,
        blackoutSchedules = listOf(
            BlackoutScheduleModel(
                id = 1L,
                label = "Evening Rest & Wind-Down",
                startMinuteOfDay = 22 * 60,
                endMinuteOfDay = 6 * 60,
                daysMask = TimeProvider.ALL_DAYS_MASK,
                isEnabled = true,
                kind = BlackoutKind.BEDTIME
            ),
            BlackoutScheduleModel(
                id = 2L,
                label = "Deep Morning Focus",
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 11 * 60 + 30,
                daysMask = TimeProvider.ALL_DAYS_MASK,
                isEnabled = true,
                kind = BlackoutKind.FOCUS
            )
        ),
        blockedDomains = listOf(
            BlockedDomainModel("m.youtube.com", "/shorts", true),
            BlockedDomainModel("instagram.com", "/reels", true),
            BlockedDomainModel("tiktok.com", "", true)
        ),
        liveActions = sampleLiveActions,
        verses = sampleVerses,
        pendingCooldowns = listOf(
            VaultCooldownModel(
                id = 1L,
                mutationType = VaultMutationType.RAISE_BUDGET,
                payloadJson = "{}",
                summaryText = "Raise Week 2 daily budget from 2h to 2h 30m",
                requestedAtMs = 1_766_500_000_000L,
                unlocksAtMs = 1_766_500_000_000L + 21L * 3_600_000L,
                status = CooldownStatus.PENDING
            )
        ),
        activeMicroSession = null,
        dailyVerse = sampleVerses.first(),
        bannerMessage = null,
        roomAnchorConfigured = true,
        bibleBookmarkConfigured = true
    )

    val sampleOnboardingUiState = sampleUiState.copy(
        preferences = sampleUiState.preferences.copy(
            onboardingCompleted = false,
            vaultArmed = false
        ),
        xosHealth = XosHealthStatus(
            accessibilityEnabled = true,
            usageStatsGranted = true,
            overlayGranted = false,
            batteryUnrestricted = false,
            notificationsGranted = true,
            deviceAdminEnabled = false,
            manufacturer = "Infinix",
            isInfinixOrTranssion = true
        )
    )

    val samplePauseDecision = InterceptionDecision.ShowMindfulPause(
        packageName = "com.instagram.android",
        appName = "Instagram",
        pauseSeconds = 12,
        opensThisHour = 3,
        remainingBudgetMinutes = 38
    )

    val sampleMorningGateDecision = InterceptionDecision.BlockMorningBibleGate(
        appName = "YouTube",
        targetMinutes = 5,
        completedMinutes = 2,
        biblePackage = "com.sirma.mobile.bible.android",
        bibleAppName = "Bible (YouVersion)"
    )

    val sampleBlackoutDecision = InterceptionDecision.BlockHardBlackout(
        appName = "TikTok",
        scheduleLabel = "Evening Rest & Wind-Down",
        kind = BlackoutKind.BEDTIME,
        endsAtMinuteOfDay = 6 * 60,
        allowRoomAnchorOverride = true
    )
}
