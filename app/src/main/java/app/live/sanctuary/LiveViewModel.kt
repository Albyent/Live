package app.live.sanctuary

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.live.sanctuary.anchor.QrCodeGenerator
import app.live.sanctuary.data.LiveRepository
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.domain.BibleRitualMethod
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.BlackoutScheduleModel
import app.live.sanctuary.domain.BlockedDomainModel
import app.live.sanctuary.domain.GuardedAppModel
import app.live.sanctuary.domain.LiveActionModel
import app.live.sanctuary.domain.ScriptureVerseModel
import app.live.sanctuary.domain.SurgicalFeedKind
import app.live.sanctuary.domain.SystemTimeProvider
import app.live.sanctuary.domain.ThemePreference
import app.live.sanctuary.domain.TimeProvider
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VaultActionResult
import app.live.sanctuary.domain.VaultPolicyEngine
import app.live.sanctuary.domain.VerseTheme
import app.live.sanctuary.domain.XosHealthStatus
import app.live.sanctuary.service.InstalledAppsInspector
import app.live.sanctuary.service.LiveDeviceAdminReceiver
import app.live.sanctuary.service.SessionMonitorService
import app.live.sanctuary.service.XosHealthInspector
import app.live.sanctuary.service.XosWatchdogWorker
import app.live.sanctuary.ui.state.InstalledAppOption
import app.live.sanctuary.ui.state.LiveUiActions
import app.live.sanctuary.ui.state.LiveUiState
import app.live.sanctuary.ui.state.XosPermissionTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface LiveSideEffect {
    data class OpenQrScanner(val anchorKind: AnchorKind) : LiveSideEffect
    data class ShareQrCard(val uri: Uri, val title: String) : LiveSideEffect
    data class OpenPermissionTarget(val target: XosPermissionTarget) : LiveSideEffect
    data class LaunchPackage(val packageName: String, val displayName: String) : LiveSideEffect
    data class RequestExportBackup(val suggestedFileName: String) : LiveSideEffect
    data object RequestImportBackup : LiveSideEffect
}

class LiveViewModel(application: Application) : AndroidViewModel(application), LiveUiActions {

    private val liveApp: LiveApplication = application as LiveApplication
    private val repository: LiveRepository = liveApp.repository

    private val _xosHealth = MutableStateFlow(XosHealthInspector.inspect(application))
    private val _installedApps = MutableStateFlow<List<InstalledAppOption>>(emptyList())
    private val _bannerState = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val _roomAnchorConfigured = MutableStateFlow(
        repository.anchorSecretStore.hasAnchorConfigured(AnchorKind.ROOM)
    )
    private val _bibleBookmarkConfigured = MutableStateFlow(
        repository.anchorSecretStore.hasAnchorConfigured(AnchorKind.BIBLE_BOOKMARK)
    )

    // Wall-clock backed physical Bible timer (survives screen sleep & tab switches)
    private var physicalTimerStartedAtElapsedMs: Long? = null
    private var physicalTimerAccumulatedSeconds: Int = 0
    private var physicalTimerJob: Job? = null
    private val _physicalTimerState = MutableStateFlow(false to 0)

    private var lastUndoAction: (suspend () -> Unit)? = null

    private val _sideEffects = MutableSharedFlow<LiveSideEffect>(extraBufferCapacity = 8)
    val sideEffects: SharedFlow<LiveSideEffect> = _sideEffects.asSharedFlow()

    private val coreDataFlow = combine(
        repository.preferences,
        repository.observeDetoxRampStatus(),
        repository.observeReclaimedLifeSummary(),
        repository.guardedApps,
        repository.blackoutSchedules
    ) { prefs, ramp, summary, guarded, schedules ->
        CoreDataBundle(prefs, ramp, summary, guarded, schedules)
    }

    private val secondaryDataFlow = combine(
        repository.blockedDomains,
        repository.liveActions,
        repository.scriptureVerses,
        repository.pendingCooldowns,
        repository.activeMicroSession
    ) { domains, actions, verses, cooldowns, activeSession ->
        SecondaryDataBundle(domains, actions, verses, cooldowns, activeSession)
    }

    private val reflectionAndTimerFlow = combine(
        repository.observeTodayReflectionNote(),
        _physicalTimerState,
        _roomAnchorConfigured,
        _bibleBookmarkConfigured
    ) { reflectionNote, timerPair, roomAnchor, bibleAnchor ->
        ReflectionAndTimerBundle(
            reflectionNote = reflectionNote.orEmpty(),
            timerRunning = timerPair.first,
            elapsedSeconds = timerPair.second,
            roomAnchor = roomAnchor,
            bibleAnchor = bibleAnchor
        )
    }

    private val deviceStateFlow = combine(
        _xosHealth,
        _installedApps,
        _bannerState,
        reflectionAndTimerFlow
    ) { health, installed, bannerPair, extra ->
        DeviceStateBundle(
            health = health,
            installed = installed,
            banner = bannerPair.first,
            undoLabel = bannerPair.second,
            reflectionNote = extra.reflectionNote,
            timerRunning = extra.timerRunning,
            elapsedSeconds = extra.elapsedSeconds,
            roomAnchor = extra.roomAnchor,
            bibleAnchor = extra.bibleAnchor
        )
    }

    val uiState: StateFlow<LiveUiState> = combine(
        coreDataFlow,
        secondaryDataFlow,
        deviceStateFlow
    ) { core, secondary, device ->
        val slot = SystemTimeProvider.currentTimeSlot()
        val dailyVerse = pickDailyVerse(secondary.verses, slot)
        LiveUiState(
            isLoading = false,
            preferences = core.prefs,
            rampStatus = core.ramp,
            reclaimedSummary = core.summary,
            xosHealth = device.health,
            guardedApps = core.guarded,
            installedApps = device.installed,
            blackoutSchedules = core.schedules,
            blockedDomains = secondary.domains,
            liveActions = secondary.actions,
            verses = secondary.verses,
            pendingCooldowns = secondary.cooldowns,
            activeMicroSession = secondary.activeSession,
            dailyVerse = dailyVerse,
            bannerMessage = device.banner,
            roomAnchorConfigured = device.roomAnchor || core.prefs.roomAnchorEnabled,
            bibleBookmarkConfigured = device.bibleAnchor || core.prefs.bibleBookmarkEnabled,
            todayReflectionNote = device.reflectionNote,
            physicalBibleTimerRunning = device.timerRunning,
            physicalBibleElapsedSeconds = device.elapsedSeconds,
            undoActionLabel = device.undoLabel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LiveUiState(
            isLoading = true,
            xosHealth = _xosHealth.value
        )
    )

    init {
        refreshInstalledApps()
        refreshXosHealth()
    }

    fun refreshXosHealth() {
        repository.refreshClockBoundaries()
        _xosHealth.value = XosHealthInspector.inspect(liveApp)
        _roomAnchorConfigured.value = repository.anchorSecretStore.hasAnchorConfigured(AnchorKind.ROOM)
        _bibleBookmarkConfigured.value = repository.anchorSecretStore.hasAnchorConfigured(AnchorKind.BIBLE_BOOKMARK)
        syncPhysicalBibleTimerReadout()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = InstalledAppsInspector.queryLaunchableApps(liveApp).map { info ->
                InstalledAppOption(
                    packageName = info.packageName,
                    displayName = info.displayName,
                    isSuggestedSocial = info.isHighRiskDoomscrollApp,
                    isSuggestedBible = info.isDetectedBibleApp
                )
            }
            _installedApps.value = apps
        }
    }

    suspend fun exportBackupJsonNow(): String = repository.exportConfigJson()

    fun reportExportBackupResult(success: Boolean) {
        showBanner(
            if (success) "Offline Sanctuary backup saved."
            else "Could not save backup file."
        )
    }

    fun reportMissingApp(displayName: String) {
        showBanner("$displayName isn't installed on this phone. Pick an installed Bible app or use Physical Bible.")
    }

    fun handleQrOrNfcAnchorScanned(expectedKind: AnchorKind?, rawPayload: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val kind = expectedKind ?: QrCodeGenerator.parseAnchorPayload(rawPayload)?.kind
            when (kind) {
                AnchorKind.BIBLE_BOOKMARK -> {
                    val targetMinutes = repository.getPreferences().morningBibleTargetMinutes
                    val isEvening = SystemTimeProvider.currentTimeSlot() == TimeSlot.EVENING
                    val verified = repository.completeBibleRitualWithScan(
                        scannedPayload = rawPayload,
                        isMorning = !isEvening,
                        durationMinutes = targetMinutes
                    )
                    showBanner(
                        if (verified) {
                            if (isEvening) "Evening Word logged via Bible Bookmark."
                            else "Morning Word complete — your day is open."
                        } else {
                            "That QR/tag did not match your saved Bible Bookmark."
                        }
                    )
                }

                AnchorKind.ROOM -> {
                    val unlocked = repository.triggerEmergencyRoomUnlockWithScan(rawPayload)
                    showBanner(
                        if (unlocked) {
                            "Room Anchor verified — 15-minute calm emergency window active."
                        } else {
                            "That QR/tag did not match your saved Room Anchor."
                        }
                    )
                }

                null -> showBanner("Unrecognized Sanctuary Anchor code.")
            }
        }
    }

    fun handleImportedBackupJson(rawJson: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.importConfigJson(rawJson)
            showBanner(
                if (result.isSuccess) {
                    "Offline Sanctuary backup restored."
                } else {
                    result.exceptionOrNull()?.message
                        ?: "Could not restore backup: invalid format."
                }
            )
        }
    }

    // ---- LiveUiActions ----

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
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeeded()
            val installedMap = _installedApps.value.associateBy { it.packageName }
            val launcherPkg = liveApp.resolveDefaultLauncherPackage()
            val sanitizedWeekly = weeklyBudgetsMinutes.ifEmpty { listOf(180, 120, 60, 30) }

            repository.updatePreferencesDirect { current ->
                current.copy(
                    onboardingCompleted = true,
                    baselineDailyMinutes = baselineDailyMinutes.coerceIn(60, 1440),
                    detoxRampEnabled = enableDetoxRamp,
                    rampStartDateKey = SystemTimeProvider.todayDateKey(),
                    weeklyBudgetsMinutes = sanitizedWeekly,
                    manualDailyBudgetMinutes = if (enableDetoxRamp) sanitizedWeekly.first() else 90,
                    morningBibleGateEnabled = morningBibleGateEnabled,
                    morningBibleTargetMinutes = morningBibleTargetMinutes.coerceIn(1, 60),
                    selectedBiblePackage = selectedBiblePackage,
                    selectedBibleAppName = selectedBibleAppName,
                    vaultArmed = armVaultNow
                )
            }

            for (pkg in selectedGuardedPackages) {
                val appOption = installedMap[pkg]
                repository.addOrUpdateGuardedApp(
                    app = GuardedAppModel(
                        packageName = pkg,
                        displayName = appOption?.displayName ?: pkg,
                        category = InstalledAppsInspector.classifyPackage(pkg),
                        isBudgeted = true,
                        surgicalFeedEnabled = true
                    ),
                    launcherPackage = launcherPkg
                )
            }

            XosWatchdogWorker.schedulePeriodic(liveApp)
            SessionMonitorService.start(liveApp)
            refreshXosHealth()
            showBanner("Welcome to Live. Your Sanctuary is active.")
        }
    }

    override fun onToggleSurgicalFeed(feedKind: SurgicalFeedKind, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.setSurgicalFeedEnabled(feedKind, enabled)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault: disabling ${feedKind.displayName} queued for cooldown.")
            } else {
                showBanner("${feedKind.displayName} ${if (enabled) "enabled" else "disabled"}.")
            }
        }
    }

    override fun onToggleBrowserGuard(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = repository.getPreferences()
            if (!enabled && VaultPolicyEngine.shouldQueueLoosening(prefs)) {
                showBanner("Solo Vault is armed — disarm Vault first to disable Browser Guard.")
                return@launch
            }
            repository.updatePreferencesDirect { it.copy(browserGuardEnabled = enabled) }
            showBanner("Browser Loophole Guard ${if (enabled) "enabled" else "paused"}.")
        }
    }

    override fun onAddBlockedDomain(domain: String, pathPrefix: String) {
        val cleaned = domain.trim().lowercase()
        if (cleaned.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertBlockedDomain(
                BlockedDomainModel(
                    domain = cleaned,
                    pathPrefix = pathPrefix.trim(),
                    isEnabled = true
                )
            )
            showBanner("Added $cleaned${pathPrefix.trim()} to Browser Guard.")
        }
    }

    override fun onRemoveBlockedDomain(domain: String, pathPrefix: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val removed = uiState.value.blockedDomains.firstOrNull {
                it.domain.equals(domain, ignoreCase = true) &&
                    it.pathPrefix.equals(pathPrefix, ignoreCase = true)
            }
            val result = repository.removeBlockedDomain(domain = domain, pathPrefix = pathPrefix)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault: unblocking $domain$pathPrefix queued for cooldown.")
            } else {
                if (removed != null) {
                    showUndoBanner("Removed $domain$pathPrefix.") {
                        repository.upsertBlockedDomain(removed)
                    }
                } else {
                    showBanner("Removed $domain$pathPrefix from Browser Guard.")
                }
            }
        }
    }

    override fun onToggleGuardedApp(packageName: String, displayName: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (enabled) {
                val added = repository.addOrUpdateGuardedApp(
                    app = GuardedAppModel(
                        packageName = packageName,
                        displayName = displayName,
                        category = InstalledAppsInspector.classifyPackage(packageName),
                        isBudgeted = true,
                        surgicalFeedEnabled = true
                    ),
                    launcherPackage = liveApp.resolveDefaultLauncherPackage()
                )
                if (!added) {
                    showBanner("$displayName is protected by the Safety Allowlist and stays always accessible.")
                } else {
                    showBanner("Added $displayName to your shared daytime budget.")
                }
            } else {
                val result = repository.removeGuardedApp(packageName)
                if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                    showBanner("Solo Vault: removing $displayName queued for cooldown.")
                } else {
                    showBanner("Removed $displayName from guarded apps.")
                }
            }
        }
    }

    override fun onSetDetoxRampEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.setDetoxRampEnabled(enabled)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault: budget-loosening mode change queued for cooldown.")
            } else {
                showBanner(if (enabled) "Detox Ramp active." else "Switched to manual daily budget.")
            }
        }
    }

    override fun onUpdateRampBudgets(
        weeklyBudgetsMinutes: List<Int>,
        manualDailyBudgetMinutes: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.updateRampBudgets(weeklyBudgetsMinutes, manualDailyBudgetMinutes)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                val hours = repository.getPreferences().cooldownHours
                showBanner("Solo Vault: raising your scroll budget queued for a ${hours}h cooldown.")
            } else {
                showBanner("Daily scroll budget tightened.")
            }
        }
    }

    override fun onToggleBlackoutSchedule(scheduleId: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = uiState.value.blackoutSchedules.firstOrNull { it.id == scheduleId } ?: return@launch
            val result = repository.upsertBlackoutSchedule(existing.copy(isEnabled = enabled))
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault: disabling \"${existing.label}\" queued for cooldown.")
            } else {
                showBanner("\"${existing.label}\" ${if (enabled) "enabled" else "paused"}.")
            }
        }
    }

    override fun onAddBlackoutSchedule(
        label: String,
        kind: BlackoutKind,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int
    ) {
        if (label.isBlank() || startMinuteOfDay == endMinuteOfDay) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertBlackoutSchedule(
                BlackoutScheduleModel(
                    id = 0L,
                    label = label.trim(),
                    startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
                    endMinuteOfDay = endMinuteOfDay.coerceIn(0, 1439),
                    daysMask = TimeProvider.ALL_DAYS_MASK,
                    isEnabled = true,
                    kind = kind
                )
            )
            showBanner("Added blackout schedule \"${label.trim()}\".")
        }
    }

    override fun onDeleteBlackoutSchedule(scheduleId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = uiState.value.blackoutSchedules.firstOrNull { it.id == scheduleId }
            val result = repository.deleteBlackoutSchedule(scheduleId)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault: deleting active blackout queued for cooldown.")
            } else if (existing != null) {
                showUndoBanner("Removed \"${existing.label}\".") {
                    repository.upsertBlackoutSchedule(existing.copy(id = 0L))
                }
            } else {
                showBanner("Blackout schedule removed.")
            }
        }
    }

    override fun onLaunchBibleApp() {
        val prefs = uiState.value.preferences
        _sideEffects.tryEmit(
            LiveSideEffect.LaunchPackage(
                packageName = prefs.selectedBiblePackage,
                displayName = prefs.selectedBibleAppName
            )
        )
    }

    override fun onSelectBibleApp(packageName: String, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreferencesDirect {
                it.copy(
                    selectedBiblePackage = packageName,
                    selectedBibleAppName = displayName
                )
            }
            showBanner("Bible app set to $displayName (always allowlisted).")
        }
    }

    override fun onToggleMorningBibleGate(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.setMorningBibleGateEnabled(enabled)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault: disabling Morning Word Gate queued for cooldown.")
            } else {
                showBanner("Morning Word Gate ${if (enabled) "enabled" else "paused"}.")
            }
        }
    }

    override fun onSetMorningBibleTargetMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 60)
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = repository.getPreferences()
            if (VaultPolicyEngine.isMorningTargetLoosening(prefs.morningBibleTargetMinutes, clamped) &&
                VaultPolicyEngine.shouldQueueLoosening(prefs)
            ) {
                showBanner("Solo Vault: lowering your Morning Word target requires disarming Vault first.")
                return@launch
            }
            repository.updatePreferencesDirect { it.copy(morningBibleTargetMinutes = clamped) }
            showBanner("Morning Word goal set to ${clamped} minutes.")
        }
    }

    override fun onStartPhysicalBibleTimedReading(minutes: Int) {
        if (physicalTimerStartedAtElapsedMs == null) {
            onTogglePhysicalBibleTimer()
        }
        showBanner("Quiet physical Bible timer running (${minutes}m goal). Feel free to turn off your screen.")
    }

    override fun onTogglePhysicalBibleTimer() {
        val startedAt = physicalTimerStartedAtElapsedMs
        if (startedAt == null) {
            physicalTimerStartedAtElapsedMs = SystemClock.elapsedRealtime()
            syncPhysicalBibleTimerReadout()
            physicalTimerJob?.cancel()
            physicalTimerJob = viewModelScope.launch {
                while (isActive && physicalTimerStartedAtElapsedMs != null) {
                    syncPhysicalBibleTimerReadout()
                    delay(1_000L)
                }
            }
        } else {
            val deltaSeconds = ((SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L) / 1000L).toInt()
            physicalTimerAccumulatedSeconds += deltaSeconds
            physicalTimerStartedAtElapsedMs = null
            physicalTimerJob?.cancel()
            physicalTimerJob = null
            _physicalTimerState.value = false to physicalTimerAccumulatedSeconds
        }
    }

    override fun onResetPhysicalBibleTimer() {
        physicalTimerJob?.cancel()
        physicalTimerJob = null
        physicalTimerStartedAtElapsedMs = null
        physicalTimerAccumulatedSeconds = 0
        _physicalTimerState.value = false to 0
    }

    private fun syncPhysicalBibleTimerReadout() {
        val startedAt = physicalTimerStartedAtElapsedMs
        if (startedAt == null) {
            _physicalTimerState.value = false to physicalTimerAccumulatedSeconds
        } else {
            val deltaSeconds = ((SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L) / 1000L).toInt()
            _physicalTimerState.value = true to (physicalTimerAccumulatedSeconds + deltaSeconds)
        }
    }

    override fun onCompleteWordRitual(
        isEvening: Boolean,
        method: BibleRitualMethod,
        minutesSpent: Int,
        reflectionNote: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.refreshClockBoundaries()
            repository.logBibleRitual(
                isMorning = !isEvening,
                method = method,
                durationMinutes = minutesSpent.coerceAtLeast(1),
                completed = true,
                reflectionNote = reflectionNote
            )
            if (method == BibleRitualMethod.PHYSICAL_TIMER) {
                onResetPhysicalBibleTimer()
            }
            showBanner(
                if (isEvening) "Evening Scripture & prayer saved. Rest in peace tonight."
                else "Morning Word complete — go live your day well."
            )
        }
    }

    override fun onRequestQrScan(anchorKind: AnchorKind) {
        _sideEffects.tryEmit(LiveSideEffect.OpenQrScanner(anchorKind))
    }

    override fun onLogRedirectWin(action: LiveActionModel) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.refreshClockBoundaries()
            repository.recordRedirectWin(
                triggerPackage = "sanctuary.manual",
                chosenActionTitle = action.title,
                estimatedSavedMinutes = action.durationMinutes.coerceAtLeast(5)
            )
            showBanner("Redirect Win logged: ${action.title}")
        }
    }

    override fun onAddLiveAction(
        title: String,
        subtitle: String,
        timeSlot: TimeSlot,
        durationMinutes: Int,
        iconKey: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertLiveAction(
                LiveActionModel(
                    id = 0L,
                    title = title.trim(),
                    subtitle = subtitle.trim().ifBlank { "A grounded offline reset." },
                    timeSlot = timeSlot,
                    durationMinutes = durationMinutes.coerceIn(1, 180),
                    iconKey = iconKey,
                    isCustom = true,
                    isEnabled = true
                )
            )
            showBanner("Added \"${title.trim()}\" to Live Instead.")
        }
    }

    override fun onToggleLiveAction(actionId: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = uiState.value.liveActions.firstOrNull { it.id == actionId } ?: return@launch
            repository.upsertLiveAction(existing.copy(isEnabled = enabled))
        }
    }

    override fun onDeleteLiveAction(actionId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = uiState.value.liveActions.firstOrNull { it.id == actionId }
            repository.deleteLiveAction(actionId)
            if (existing != null) {
                showUndoBanner("Removed \"${existing.title}\".") {
                    repository.upsertLiveAction(existing.copy(id = 0L))
                }
            } else {
                showBanner("Action removed.")
            }
        }
    }

    override fun onAddScriptureVerse(reference: String, text: String, theme: VerseTheme) {
        if (reference.isBlank() || text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.addCustomVerse(reference = reference, text = text, theme = theme)
            showBanner("Added $reference to your Scripture pauses.")
        }
    }

    override fun onDeleteScriptureVerse(verseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = uiState.value.verses.firstOrNull { it.id == verseId } ?: return@launch
            if (!existing.isCustom) return@launch
            repository.deleteVerse(verseId)
            showUndoBanner("Removed ${existing.reference}.") {
                repository.addCustomVerse(existing.reference, existing.text, existing.theme)
            }
        }
    }

    override fun onToggleFavoriteVerse(verseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = uiState.value.verses.firstOrNull { it.id == verseId } ?: return@launch
            repository.toggleVerseFavorite(verseId, !existing.isFavorite)
        }
    }

    override fun onSetVaultArmed(armed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.setVaultArmed(armed)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault disarm queued for ${uiState.value.preferences.cooldownHours}h cooldown.")
            } else {
                showBanner(
                    if (armed) "Solo Vault armed. Rule loosening now requires a 24h cooldown."
                    else "Solo Vault disarmed."
                )
            }
        }
    }

    override fun onToggleSettingsShield(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.setSettingsShieldEnabled(enabled)
            if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
                showBanner("Solo Vault: disabling Settings Shield queued for cooldown.")
            } else {
                showBanner("Settings Tamper Shield ${if (enabled) "enabled" else "disabled"}.")
            }
        }
    }

    override fun onToggleDeviceAdmin() {
        val isActive = XosHealthInspector.isDeviceAdminActive(liveApp)
        if (isActive) {
            if (uiState.value.preferences.vaultArmed) {
                showBanner("Solo Vault is armed — disarm Vault before removing Uninstall Protection.")
                return
            }
            val dpm = liveApp.getSystemService(DevicePolicyManager::class.java)
            val component = ComponentName(liveApp, LiveDeviceAdminReceiver::class.java)
            runCatching { dpm?.removeActiveAdmin(component) }
            refreshXosHealth()
            showBanner("Uninstall Protection disabled.")
        } else {
            _sideEffects.tryEmit(LiveSideEffect.OpenPermissionTarget(XosPermissionTarget.DEVICE_ADMIN))
        }
    }

    override fun onCancelCooldown(cooldownId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.cancelPendingCooldown(cooldownId)
            showBanner("Cooldown cancelled — keeping your stronger commitment.")
        }
    }

    override fun onApplyMatureCooldown(cooldownId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val applied = repository.applyReadyCooldown(cooldownId)
            showBanner(
                if (applied) "Cooldown complete — change applied."
                else "This cooldown hasn't finished yet."
            )
        }
    }

    override fun onGenerateAndShareAnchorQr(anchorKind: AnchorKind) {
        viewModelScope.launch(Dispatchers.IO) {
            val rawToken = repository.provisionAnchor(anchorKind)
            if (rawToken == null) {
                showBanner("Solo Vault is armed — disarm Vault before regenerating a paired anchor.")
                return@launch
            }
            val cardUri = QrCodeGenerator.saveSanctuaryCardToCache(
                context = liveApp,
                kind = anchorKind,
                token = rawToken
            )
            refreshXosHealth()
            val title = when (anchorKind) {
                AnchorKind.ROOM -> "Print or Save Room Anchor QR"
                AnchorKind.BIBLE_BOOKMARK -> "Print or Save Physical Bible Bookmark QR"
            }
            _sideEffects.tryEmit(LiveSideEffect.ShareQrCard(cardUri, title))
        }
    }

    override fun onOpenXosPermission(target: XosPermissionTarget) {
        _sideEffects.tryEmit(LiveSideEffect.OpenPermissionTarget(target))
    }

    override fun onSetThemePreference(preference: ThemePreference) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreferencesDirect { it.copy(themePreference = preference) }
        }
    }

    override fun onExportBackup() {
        val fileName = "live-sanctuary-backup-${SystemTimeProvider.todayDateKey()}.json"
        _sideEffects.tryEmit(LiveSideEffect.RequestExportBackup(fileName))
    }

    override fun onImportBackup() {
        if (uiState.value.preferences.vaultArmed) {
            showBanner("Solo Vault is armed — disarm Vault before importing a backup.")
            return
        }
        _sideEffects.tryEmit(LiveSideEffect.RequestImportBackup)
    }

    override fun onUndoLastDelete() {
        val undoOp = lastUndoAction ?: return
        lastUndoAction = null
        viewModelScope.launch(Dispatchers.IO) {
            undoOp()
            showBanner("Restored.")
        }
    }

    override fun onDismissBanner() {
        _bannerState.value = null to null
    }

    private fun showBanner(message: String) {
        lastUndoAction = null
        _bannerState.value = message to null
    }

    private fun showUndoBanner(message: String, onUndo: suspend () -> Unit) {
        lastUndoAction = onUndo
        _bannerState.value = message to "Undo"
    }

    private fun pickDailyVerse(
        verses: List<ScriptureVerseModel>,
        slot: TimeSlot
    ): ScriptureVerseModel? {
        if (verses.isEmpty()) return null
        val preferredTheme = when (slot) {
            TimeSlot.MORNING -> VerseTheme.MORNING
            TimeSlot.EVENING -> VerseTheme.EVENING
            else -> VerseTheme.TIME
        }
        val themed = verses.filter { it.theme == preferredTheme || it.isFavorite }
        val pool = themed.ifEmpty { verses }
        val dayIndex = SystemTimeProvider.todayDate().dayOfYear
        return pool[dayIndex % pool.size]
    }

    private data class CoreDataBundle(
        val prefs: app.live.sanctuary.domain.LivePreferences,
        val ramp: app.live.sanctuary.domain.DetoxRampStatus,
        val summary: app.live.sanctuary.domain.ReclaimedLifeSummary,
        val guarded: List<GuardedAppModel>,
        val schedules: List<BlackoutScheduleModel>
    )

    private data class SecondaryDataBundle(
        val domains: List<BlockedDomainModel>,
        val actions: List<LiveActionModel>,
        val verses: List<ScriptureVerseModel>,
        val cooldowns: List<app.live.sanctuary.domain.VaultCooldownModel>,
        val activeSession: app.live.sanctuary.domain.ActiveMicroSession?
    )

    private data class ReflectionAndTimerBundle(
        val reflectionNote: String,
        val timerRunning: Boolean,
        val elapsedSeconds: Int,
        val roomAnchor: Boolean,
        val bibleAnchor: Boolean
    )

    private data class DeviceStateBundle(
        val health: XosHealthStatus,
        val installed: List<InstalledAppOption>,
        val banner: String?,
        val undoLabel: String?,
        val reflectionNote: String,
        val timerRunning: Boolean,
        val elapsedSeconds: Int,
        val roomAnchor: Boolean,
        val bibleAnchor: Boolean
    )
}
