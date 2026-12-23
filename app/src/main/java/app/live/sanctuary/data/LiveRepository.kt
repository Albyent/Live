package app.live.sanctuary.data

import androidx.room.withTransaction
import app.live.sanctuary.data.db.BibleRitualLogEntity
import app.live.sanctuary.data.db.LiveDatabase
import app.live.sanctuary.data.db.RedirectWinEntity
import app.live.sanctuary.data.db.UsageSessionEntity
import app.live.sanctuary.data.db.toEntity
import app.live.sanctuary.data.prefs.LivePreferencesRepository
import app.live.sanctuary.data.seed.DefaultSeedData
import app.live.sanctuary.data.security.AnchorSecretStore
import app.live.sanctuary.domain.ActiveMicroSession
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.domain.AppCategory
import app.live.sanctuary.domain.BibleRitualMethod
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.BlackoutScheduleModel
import app.live.sanctuary.domain.BlockedDomainModel
import app.live.sanctuary.domain.CooldownStatus
import app.live.sanctuary.domain.DetoxRampCalculator
import app.live.sanctuary.domain.DetoxRampStatus
import app.live.sanctuary.domain.GuardedAppModel
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.InterceptionDecisionEngine
import app.live.sanctuary.domain.LiveActionModel
import app.live.sanctuary.domain.LivePreferences
import app.live.sanctuary.domain.ReclaimedLifeCalculator
import app.live.sanctuary.domain.ReclaimedLifeSummary
import app.live.sanctuary.domain.SafetyAllowlist
import app.live.sanctuary.domain.ScriptureVerseModel
import app.live.sanctuary.domain.SurgicalFeedKind
import app.live.sanctuary.domain.SystemTimeProvider
import app.live.sanctuary.domain.TimeProvider
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VaultActionResult
import app.live.sanctuary.domain.VaultCooldownModel
import app.live.sanctuary.domain.VaultMutationType
import app.live.sanctuary.domain.VaultPolicyEngine
import app.live.sanctuary.domain.VerseTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class BudgetPayload(
    val manualDailyBudgetMinutes: Int,
    val weeklyBudgetsMinutes: List<Int>? = null,
    val detoxRampEnabled: Boolean? = null
)

@Serializable
private data class SurgicalFeedPayload(val feedKindName: String)

@Serializable
private data class PackagePayload(val packageName: String)

@Serializable
private data class ScheduleIdPayload(val scheduleId: Long, val delete: Boolean = false)

@Serializable
private data class DomainPayload(val domain: String, val pathPrefix: String)

@Serializable
data class BackupGuardedApp(
    val packageName: String,
    val displayName: String,
    val category: AppCategory,
    val isBudgeted: Boolean,
    val surgicalFeedEnabled: Boolean
)

@Serializable
data class BackupBlackoutSchedule(
    val label: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysMask: Int,
    val isEnabled: Boolean,
    val kind: BlackoutKind
)

@Serializable
data class BackupBlockedDomain(
    val domain: String,
    val pathPrefix: String,
    val isEnabled: Boolean
)

@Serializable
data class BackupLiveAction(
    val title: String,
    val subtitle: String,
    val timeSlot: TimeSlot,
    val durationMinutes: Int,
    val iconKey: String,
    val isCustom: Boolean,
    val isEnabled: Boolean
)

@Serializable
data class BackupScriptureVerse(
    val reference: String,
    val text: String,
    val theme: VerseTheme,
    val isCustom: Boolean,
    val isFavorite: Boolean
)

@Serializable
data class LiveConfigBackup(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val preferences: LivePreferences,
    val guardedApps: List<BackupGuardedApp>,
    val blackoutSchedules: List<BackupBlackoutSchedule>,
    val blockedDomains: List<BackupBlockedDomain>,
    val liveActions: List<BackupLiveAction>,
    val scriptureVerses: List<BackupScriptureVerse>
)

/**
 * Single data & domain facade for the Live app, uniting Room persistence,
 * DataStore preferences, Keystore-backed anchor hashes, in-memory session state,
 * and deterministic domain engines.
 */
class LiveRepository(
    private val database: LiveDatabase,
    private val preferencesRepository: LivePreferencesRepository,
    val anchorSecretStore: AnchorSecretStore,
    val sessionCoordinator: ActiveSessionCoordinator,
    val timeProvider: TimeProvider = SystemTimeProvider
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val guardedAppDao = database.guardedAppDao()
    private val blackoutScheduleDao = database.blackoutScheduleDao()
    private val blockedDomainDao = database.blockedDomainDao()
    private val usageSessionDao = database.usageSessionDao()
    private val redirectWinDao = database.redirectWinDao()
    private val bibleRitualLogDao = database.bibleRitualLogDao()
    private val liveActionDao = database.liveActionDao()
    private val scriptureVerseDao = database.scriptureVerseDao()
    private val vaultCooldownDao = database.vaultCooldownDao()

    val preferences: Flow<LivePreferences> = preferencesRepository.preferencesFlow

    val guardedApps: Flow<List<GuardedAppModel>> =
        guardedAppDao.observeAll().map { list -> list.map { it.toDomain() } }

    val blackoutSchedules: Flow<List<BlackoutScheduleModel>> =
        blackoutScheduleDao.observeAll().map { list -> list.map { it.toDomain() } }

    val blockedDomains: Flow<List<BlockedDomainModel>> =
        blockedDomainDao.observeAll().map { list -> list.map { it.toDomain() } }

    val enabledBlockedDomains: Flow<List<BlockedDomainModel>> =
        blockedDomainDao.observeEnabled().map { list -> list.map { it.toDomain() } }

    val liveActions: Flow<List<LiveActionModel>> =
        liveActionDao.observeAll().map { list -> list.map { it.toDomain() } }

    val enabledLiveActions: Flow<List<LiveActionModel>> =
        liveActionDao.observeEnabled().map { list -> list.map { it.toDomain() } }

    val scriptureVerses: Flow<List<ScriptureVerseModel>> =
        scriptureVerseDao.observeAll().map { list -> list.map { it.toDomain() } }

    val pendingCooldowns: Flow<List<VaultCooldownModel>> =
        vaultCooldownDao.observeByStatus(CooldownStatus.PENDING)
            .map { list -> list.map { it.toDomain() } }

    val allCooldowns: Flow<List<VaultCooldownModel>> =
        vaultCooldownDao.observeAll().map { list -> list.map { it.toDomain() } }

    val activeMicroSession: StateFlow<ActiveMicroSession?> = sessionCoordinator.activeMicroSession
    val emergencyUnlockExpiresAtMs: StateFlow<Long?> = sessionCoordinator.emergencyUnlockExpiresAtMs
    val morningBibleAccruedSecondsToday: StateFlow<Int> =
        sessionCoordinator.morningBibleAccruedSecondsToday

    private val _dateSlotTicker = MutableStateFlow(
        timeProvider.todayDateKey() to timeProvider.currentTimeSlot()
    )

    fun refreshClockBoundaries() {
        val todayKey = timeProvider.todayDateKey()
        val slot = timeProvider.currentTimeSlot()
        _dateSlotTicker.value = todayKey to slot
        sessionCoordinator.refreshDateIfNeeded(todayKey)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeActionsForCurrentSlot(): Flow<List<LiveActionModel>> =
        _dateSlotTicker.flatMapLatest { (_, slot) ->
            liveActionDao.observeForSlot(slot)
                .map { list -> list.map { it.toDomain() } }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDetoxRampStatus(): Flow<DetoxRampStatus> =
        _dateSlotTicker.flatMapLatest { (_, _) ->
            preferences.map { prefs -> DetoxRampCalculator.computeStatus(prefs, timeProvider) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodayUsedMinutes(): Flow<Int> =
        _dateSlotTicker.flatMapLatest { (todayKey, _) ->
            usageSessionDao.observeTotalSecondsForDate(todayKey)
                .map { seconds -> seconds / 60 }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodayReflectionNote(): Flow<String?> =
        _dateSlotTicker.flatMapLatest { (todayKey, _) ->
            bibleRitualLogDao.observeLatestReflectionForDate(todayKey)
        }

    fun observeRecentRedirectWins(limit: Int = 20): Flow<List<RedirectWinEntity>> =
        redirectWinDao.observeRecent(limit)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeReclaimedLifeSummary(): Flow<ReclaimedLifeSummary> =
        _dateSlotTicker.flatMapLatest { (todayKey, _) ->
            val usageAndWinsFlow = combine(
                usageSessionDao.observeTotalSecondsForDate(todayKey),
                usageSessionDao.observeDailyTotals(limitDays = 365),
                redirectWinDao.observeCountForDate(todayKey),
                redirectWinDao.observeTotalCount()
            ) { todaySeconds, dailyRows, winsToday, winsTotal ->
                UsageAndWinsSnapshot(
                    usedMinutesToday = todaySeconds / 60,
                    historicalUsageByDate = dailyRows.associate { it.dateKey to (it.totalSeconds / 60) },
                    redirectWinsToday = winsToday,
                    redirectWinsTotal = winsTotal
                )
            }

            combine(
                preferences,
                usageAndWinsFlow,
                bibleRitualLogDao.observeAll(),
                morningBibleAccruedSecondsToday
            ) { prefs, usageWins, ritualLogs, accruedBibleSeconds ->
                val rampStatus = DetoxRampCalculator.computeStatus(prefs, timeProvider)
                ReclaimedLifeCalculator.computeSummary(
                    baselineMinutesPerDay = prefs.baselineDailyMinutes,
                    dailyBudgetMinutes = rampStatus.dailyBudgetMinutes,
                    usedMinutesToday = usageWins.usedMinutesToday,
                    historicalUsageByDate = usageWins.historicalUsageByDate,
                    redirectWinsToday = usageWins.redirectWinsToday,
                    redirectWinsTotal = usageWins.redirectWinsTotal,
                    bibleRituals = ritualLogs.map { it.toCalculatorEntry() },
                    bibleTargetMinutes = prefs.morningBibleTargetMinutes,
                    extraBibleMinutesToday = accruedBibleSeconds / 60,
                    timeProvider = timeProvider
                )
            }
        }

    /**
     * Idempotently seeds initial offline catalog data and sets the detox ramp start date.
     */
    suspend fun ensureSeeded() {
        if (scriptureVerseDao.count() == 0) {
            scriptureVerseDao.insertAll(DefaultSeedData.scriptureVerses)
        }
        if (liveActionDao.count() == 0) {
            liveActionDao.insertAll(DefaultSeedData.liveActions)
        }
        if (blockedDomainDao.count() == 0) {
            blockedDomainDao.insertAll(DefaultSeedData.blockedDomains)
        }
        if (blackoutScheduleDao.count() == 0) {
            blackoutScheduleDao.insertAll(DefaultSeedData.blackoutSchedules)
        }
        val currentPrefs = preferencesRepository.getCurrent()
        if (currentPrefs.rampStartDateKey.isBlank()) {
            preferencesRepository.update { it.copy(rampStartDateKey = timeProvider.todayDateKey()) }
        }
    }

    /**
     * Auto-seeds installed distracting apps from [DefaultSeedData.knownDistractingApps],
     * strictly respecting [SafetyAllowlist].
     */
    suspend fun seedInstalledDistractingApps(installedPackages: Set<String>) {
        val prefs = preferencesRepository.getCurrent()
        val matching = DefaultSeedData.knownDistractingApps.filter { candidate ->
            candidate.packageName in installedPackages &&
                !SafetyAllowlist.isImmutableSafetyPackage(
                    packageName = candidate.packageName,
                    biblePackage = prefs.selectedBiblePackage
                )
        }
        if (matching.isNotEmpty()) {
            guardedAppDao.upsertAll(matching)
        }
    }

    suspend fun getPreferences(): LivePreferences = preferencesRepository.getCurrent()

    suspend fun updatePreferencesDirect(transform: (LivePreferences) -> LivePreferences): LivePreferences =
        preferencesRepository.update(transform)

    /**
     * Evaluates an incoming foreground package / feed / browser / tamper event against
     * the live database, preferences, and in-memory session state.
     */
    suspend fun evaluateForegroundEvent(
        packageName: String,
        appDisplayName: String = packageName,
        detectedSurgicalFeed: SurgicalFeedKind? = null,
        detectedBlockedDomain: String? = null,
        isLiveTamperScreen: Boolean = false,
        launcherPackage: String? = null,
        recordOpenIfBudgeted: Boolean = false
    ): InterceptionDecision {
        val prefs = preferencesRepository.getCurrent()
        val guardedApp = guardedAppDao.getByPackage(packageName)?.toDomain()
        val schedules = blackoutScheduleDao.getAll().map { it.toDomain() }
        val todayKey = timeProvider.todayDateKey()
        val usedMinutesToday = usageSessionDao.getTotalSecondsForDate(todayKey) / 60
        val morningCompleted = bibleRitualLogDao.isMorningCompleted(todayKey)
        val bibleMinutesToday = sessionCoordinator.getMorningBibleMinutesToday(todayKey)
        val nowMs = timeProvider.nowEpochMs()

        val opensThisHour = if (recordOpenIfBudgeted && guardedApp?.isBudgeted == true) {
            sessionCoordinator.recordGuardedAppOpen(packageName, nowMs)
        } else {
            sessionCoordinator.getOpensInLastHour(packageName, nowMs).coerceAtLeast(1)
        }

        return InterceptionDecisionEngine.evaluate(
            InterceptionDecisionEngine.EvaluationInput(
                packageName = packageName,
                appDisplayName = appDisplayName,
                prefs = prefs,
                guardedApp = guardedApp,
                blackoutSchedules = schedules,
                activeMicroSession = sessionCoordinator.getActiveMicroSession(nowMs),
                usedMinutesToday = usedMinutesToday,
                opensInLastHour = opensThisHour,
                morningWordCompletedToday = morningCompleted,
                bibleMinutesToday = bibleMinutesToday,
                detectedSurgicalFeed = detectedSurgicalFeed,
                detectedBlockedDomain = detectedBlockedDomain,
                isLiveTamperScreen = isLiveTamperScreen,
                isEmergencyRoomUnlockActive = sessionCoordinator.isEmergencyRoomUnlockActive(nowMs),
                launcherPackage = launcherPackage,
                timeProvider = timeProvider
            )
        )
    }

    // ---- Guarded Apps ----

    /**
     * Adds or updates a guarded app. Refuses packages protected by [SafetyAllowlist].
     */
    suspend fun addOrUpdateGuardedApp(
        app: GuardedAppModel,
        launcherPackage: String? = null
    ): Boolean {
        val prefs = preferencesRepository.getCurrent()
        if (SafetyAllowlist.isImmutableSafetyPackage(
                packageName = app.packageName,
                biblePackage = prefs.selectedBiblePackage,
                launcherPackage = launcherPackage
            )
        ) {
            return false
        }
        guardedAppDao.upsert(app.toEntity())
        return true
    }

    suspend fun removeGuardedApp(packageName: String): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        val existing = guardedAppDao.getByPackage(packageName) ?: return VaultActionResult.APPLIED_IMMEDIATELY
        val decision = VaultPolicyEngine.evaluateLooseningAction(prefs, isLoosening = true)
        if (decision == VaultActionResult.QUEUED_FOR_COOLDOWN) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.REMOVE_GUARDED_APP,
                payloadJson = json.encodeToString(PackagePayload(packageName)),
                summary = "Remove ${existing.displayName} from guarded apps"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        guardedAppDao.deleteByPackage(packageName)
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    // ---- Budget & Detox Ramp ----

    suspend fun updateManualDailyBudget(newMinutes: Int): VaultActionResult {
        val clamped = newMinutes.coerceIn(DetoxRampCalculator.MIN_BUDGET_MINUTES, 720)
        val prefs = preferencesRepository.getCurrent()
        val result = VaultPolicyEngine.evaluateBudgetChange(
            prefs = prefs,
            currentMinutes = prefs.manualDailyBudgetMinutes,
            newMinutes = clamped
        )
        if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.RAISE_BUDGET,
                payloadJson = json.encodeToString(BudgetPayload(clamped)),
                summary = "Raise daily budget from ${prefs.manualDailyBudgetMinutes}m to ${clamped}m"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        preferencesRepository.update { it.copy(manualDailyBudgetMinutes = clamped) }
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun setDetoxRampEnabled(enabled: Boolean): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        if (prefs.detoxRampEnabled == enabled) {
            return VaultActionResult.APPLIED_IMMEDIATELY
        }
        val currentEffective = DetoxRampCalculator.computeStatus(prefs, timeProvider).dailyBudgetMinutes
        val nextEffective = DetoxRampCalculator.computeStatus(
            prefs.copy(detoxRampEnabled = enabled),
            timeProvider
        ).dailyBudgetMinutes
        val isLoosening = nextEffective > currentEffective || (!enabled && prefs.detoxRampEnabled)
        if (isLoosening && VaultPolicyEngine.shouldQueueLoosening(prefs)) {
            val summary = if (!enabled) {
                "Disable Detox Ramp (manual ${prefs.manualDailyBudgetMinutes}m/day)"
            } else {
                "Enable Detox Ramp (${currentEffective}m -> ${nextEffective}m/day)"
            }
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.RAISE_BUDGET,
                payloadJson = json.encodeToString(
                    BudgetPayload(
                        manualDailyBudgetMinutes = prefs.manualDailyBudgetMinutes,
                        weeklyBudgetsMinutes = prefs.weeklyBudgetsMinutes,
                        detoxRampEnabled = enabled
                    )
                ),
                summary = summary
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        preferencesRepository.update { it.copy(detoxRampEnabled = enabled) }
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun updateRampBudgets(
        weeklyBudgetsMinutes: List<Int>,
        manualDailyBudgetMinutes: Int
    ): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        val sanitizedManual = manualDailyBudgetMinutes.coerceIn(15, 720)
        val sanitizedWeekly = weeklyBudgetsMinutes
            .map { it.coerceIn(15, 720) }
            .ifEmpty { prefs.weeklyBudgetsMinutes.map { it.coerceIn(15, 720) } }

        val currentEffective = DetoxRampCalculator.computeStatus(prefs, timeProvider).dailyBudgetMinutes
        val nextPrefs = prefs.copy(
            weeklyBudgetsMinutes = sanitizedWeekly,
            manualDailyBudgetMinutes = sanitizedManual
        )
        val nextEffective = DetoxRampCalculator.computeStatus(nextPrefs, timeProvider).dailyBudgetMinutes

        val oldWeekly = prefs.weeklyBudgetsMinutes
        val oldFloor = oldWeekly.lastOrNull() ?: prefs.manualDailyBudgetMinutes
        val anyWeeklyTierIncreased = sanitizedWeekly.withIndex().any { (idx, minutes) ->
            val previousTier = oldWeekly.getOrElse(idx) { oldFloor }
            minutes > previousTier
        } || sanitizedWeekly.last() > oldFloor

        val isLoosening = nextEffective > currentEffective ||
            sanitizedManual > prefs.manualDailyBudgetMinutes ||
            anyWeeklyTierIncreased

        if (isLoosening && VaultPolicyEngine.shouldQueueLoosening(prefs)) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.RAISE_BUDGET,
                payloadJson = json.encodeToString(
                    BudgetPayload(
                        manualDailyBudgetMinutes = sanitizedManual,
                        weeklyBudgetsMinutes = sanitizedWeekly
                    )
                ),
                summary = "Raise detox ramp budgets (${currentEffective}m -> ${nextEffective}m/day)"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }

        preferencesRepository.update {
            it.copy(
                weeklyBudgetsMinutes = sanitizedWeekly,
                manualDailyBudgetMinutes = sanitizedManual
            )
        }
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun setSurgicalFeedEnabled(feedKind: SurgicalFeedKind, enabled: Boolean): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        val currentlyEnabled = feedKind.name !in prefs.disabledSurgicalFeeds
        val isLoosening = VaultPolicyEngine.isProtectionWeakening(currentlyEnabled, enabled)
        val result = VaultPolicyEngine.evaluateLooseningAction(prefs, isLoosening)
        if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.DISABLE_SURGICAL_FEED,
                payloadJson = json.encodeToString(SurgicalFeedPayload(feedKind.name)),
                summary = "Disable ${feedKind.displayName} surgical kill"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        preferencesRepository.update { current ->
            val updated = if (enabled) {
                current.disabledSurgicalFeeds - feedKind.name
            } else {
                current.disabledSurgicalFeeds + feedKind.name
            }
            current.copy(disabledSurgicalFeeds = updated)
        }
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    // ---- Blackout Schedules ----

    suspend fun upsertBlackoutSchedule(schedule: BlackoutScheduleModel): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        val existing = if (schedule.id != 0L) blackoutScheduleDao.getById(schedule.id) else null
        val isDisabling = existing != null &&
            VaultPolicyEngine.isProtectionWeakening(existing.isEnabled, schedule.isEnabled)
        val result = VaultPolicyEngine.evaluateLooseningAction(prefs, isLoosening = isDisabling)
        if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.DISABLE_BLACKOUT,
                payloadJson = json.encodeToString(ScheduleIdPayload(schedule.id, delete = false)),
                summary = "Disable blackout schedule \"${schedule.label}\""
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        blackoutScheduleDao.upsert(schedule.toEntity())
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun deleteBlackoutSchedule(scheduleId: Long): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        val existing = blackoutScheduleDao.getById(scheduleId) ?: return VaultActionResult.APPLIED_IMMEDIATELY
        val result = VaultPolicyEngine.evaluateLooseningAction(prefs, isLoosening = existing.isEnabled)
        if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.DISABLE_BLACKOUT,
                payloadJson = json.encodeToString(ScheduleIdPayload(scheduleId, delete = true)),
                summary = "Delete blackout schedule \"${existing.label}\""
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        blackoutScheduleDao.deleteById(scheduleId)
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    // ---- Blocked Domains ----

    suspend fun upsertBlockedDomain(domain: BlockedDomainModel): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        if (!domain.isEnabled && VaultPolicyEngine.shouldQueueLoosening(prefs)) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.REMOVE_BLOCKED_DOMAIN,
                payloadJson = json.encodeToString(DomainPayload(domain.domain.trim().lowercase(), domain.pathPrefix.trim())),
                summary = "Unblock ${domain.domain}${domain.pathPrefix}"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        blockedDomainDao.upsert(domain.toEntity())
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun removeBlockedDomain(domain: String, pathPrefix: String = ""): VaultActionResult {
        val normalizedDomain = domain.trim().lowercase()
        val normalizedPath = pathPrefix.trim()
        val prefs = preferencesRepository.getCurrent()
        if (VaultPolicyEngine.shouldQueueLoosening(prefs)) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.REMOVE_BLOCKED_DOMAIN,
                payloadJson = json.encodeToString(DomainPayload(normalizedDomain, normalizedPath)),
                summary = "Remove blocked domain $normalizedDomain$normalizedPath"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        blockedDomainDao.delete(normalizedDomain, normalizedPath)
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    // ---- Solo Vault & Core Shields ----

    suspend fun setMorningBibleGateEnabled(enabled: Boolean): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        val isLoosening = VaultPolicyEngine.isProtectionWeakening(prefs.morningBibleGateEnabled, enabled)
        val result = VaultPolicyEngine.evaluateLooseningAction(prefs, isLoosening)
        if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.DISABLE_MORNING_GATE,
                payloadJson = "{}",
                summary = "Disable Morning Word Gate"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        preferencesRepository.update { it.copy(morningBibleGateEnabled = enabled) }
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun setSettingsShieldEnabled(enabled: Boolean): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        val isLoosening = VaultPolicyEngine.isProtectionWeakening(prefs.settingsShieldEnabled, enabled)
        val result = VaultPolicyEngine.evaluateLooseningAction(prefs, isLoosening)
        if (result == VaultActionResult.QUEUED_FOR_COOLDOWN) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.DISABLE_SETTINGS_SHIELD,
                payloadJson = "{}",
                summary = "Disable Settings Tamper Shield"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        preferencesRepository.update { it.copy(settingsShieldEnabled = enabled) }
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun setVaultArmed(armed: Boolean): VaultActionResult {
        val prefs = preferencesRepository.getCurrent()
        if (armed) {
            preferencesRepository.update { it.copy(vaultArmed = true) }
            return VaultActionResult.APPLIED_IMMEDIATELY
        }
        if (VaultPolicyEngine.shouldQueueLoosening(prefs)) {
            queueCooldown(
                prefs = prefs,
                type = VaultMutationType.DISARM_VAULT,
                payloadJson = "{}",
                summary = "Disarm Solo Vault (${prefs.cooldownHours}h cooldown)"
            )
            return VaultActionResult.QUEUED_FOR_COOLDOWN
        }
        preferencesRepository.update { it.copy(vaultArmed = false) }
        return VaultActionResult.APPLIED_IMMEDIATELY
    }

    suspend fun cancelPendingCooldown(cooldownId: Long) {
        vaultCooldownDao.updateStatus(cooldownId, CooldownStatus.CANCELLED)
    }

    suspend fun applyReadyCooldown(cooldownId: Long): Boolean {
        val entity = vaultCooldownDao.getById(cooldownId) ?: return false
        val model = entity.toDomain()
        if (!VaultPolicyEngine.isCooldownReady(model, timeProvider.nowEpochMs())) {
            return false
        }
        executeMutation(model)
        vaultCooldownDao.updateStatus(cooldownId, CooldownStatus.APPLIED)
        return true
    }

    suspend fun applyReadyCooldowns(): Int {
        val nowMs = timeProvider.nowEpochMs()
        val pending = vaultCooldownDao.getByStatus(CooldownStatus.PENDING)
        var applied = 0
        for (entity in pending) {
            val model = entity.toDomain()
            if (VaultPolicyEngine.isCooldownReady(model, nowMs)) {
                executeMutation(model)
                vaultCooldownDao.updateStatus(model.id, CooldownStatus.APPLIED)
                applied++
            }
        }
        return applied
    }

    private suspend fun queueCooldown(
        prefs: LivePreferences,
        type: VaultMutationType,
        payloadJson: String,
        summary: String
    ) {
        val existingPending = vaultCooldownDao.getByStatus(CooldownStatus.PENDING)
        if (existingPending.any { it.mutationType == type && it.payloadJson == payloadJson }) {
            return
        }
        val nowMs = timeProvider.nowEpochMs()
        val unlocksAt = VaultPolicyEngine.computeUnlocksAtMs(nowMs, prefs.cooldownHours)
        vaultCooldownDao.insert(
            VaultCooldownModel(
                id = 0L,
                mutationType = type,
                payloadJson = payloadJson,
                summaryText = summary,
                requestedAtMs = nowMs,
                unlocksAtMs = unlocksAt,
                status = CooldownStatus.PENDING
            ).toEntity()
        )
    }

    private suspend fun executeMutation(cooldown: VaultCooldownModel) {
        when (cooldown.mutationType) {
            VaultMutationType.RAISE_BUDGET -> {
                val payload = runCatching {
                    json.decodeFromString<BudgetPayload>(cooldown.payloadJson)
                }.getOrNull() ?: return
                preferencesRepository.update { current ->
                    val nextWeekly = payload.weeklyBudgetsMinutes
                        ?.map { it.coerceIn(15, 720) }
                        ?.takeIf { it.isNotEmpty() }
                        ?: current.weeklyBudgetsMinutes
                    current.copy(
                        manualDailyBudgetMinutes = payload.manualDailyBudgetMinutes
                            .coerceIn(DetoxRampCalculator.MIN_BUDGET_MINUTES, 720),
                        weeklyBudgetsMinutes = nextWeekly,
                        detoxRampEnabled = payload.detoxRampEnabled ?: current.detoxRampEnabled
                    )
                }
            }
            VaultMutationType.DISABLE_SURGICAL_FEED -> {
                val payload = runCatching {
                    json.decodeFromString<SurgicalFeedPayload>(cooldown.payloadJson)
                }.getOrNull() ?: return
                preferencesRepository.update {
                    it.copy(disabledSurgicalFeeds = it.disabledSurgicalFeeds + payload.feedKindName)
                }
            }
            VaultMutationType.REMOVE_GUARDED_APP -> {
                val payload = runCatching {
                    json.decodeFromString<PackagePayload>(cooldown.payloadJson)
                }.getOrNull() ?: return
                guardedAppDao.deleteByPackage(payload.packageName)
            }
            VaultMutationType.DISABLE_BLACKOUT -> {
                val payload = runCatching {
                    json.decodeFromString<ScheduleIdPayload>(cooldown.payloadJson)
                }.getOrNull() ?: return
                if (payload.delete) {
                    blackoutScheduleDao.deleteById(payload.scheduleId)
                } else {
                    blackoutScheduleDao.setEnabled(payload.scheduleId, enabled = false)
                }
            }
            VaultMutationType.DISABLE_MORNING_GATE -> {
                preferencesRepository.update { it.copy(morningBibleGateEnabled = false) }
            }
            VaultMutationType.DISABLE_SETTINGS_SHIELD -> {
                preferencesRepository.update { it.copy(settingsShieldEnabled = false) }
            }
            VaultMutationType.DISARM_VAULT -> {
                preferencesRepository.update { it.copy(vaultArmed = false) }
            }
            VaultMutationType.REMOVE_BLOCKED_DOMAIN -> {
                val payload = runCatching {
                    json.decodeFromString<DomainPayload>(cooldown.payloadJson)
                }.getOrNull() ?: return
                blockedDomainDao.delete(payload.domain, payload.pathPrefix)
            }
        }
    }

    // ---- Usage, Redirect Wins & Bible Rituals ----

    suspend fun recordUsageSeconds(
        packageName: String,
        durationSeconds: Int,
        wasMicroSession: Boolean = true
    ) {
        if (durationSeconds <= 0) return
        usageSessionDao.insert(
            UsageSessionEntity(
                dateKey = timeProvider.todayDateKey(),
                packageName = packageName,
                startedAtMs = timeProvider.nowEpochMs(),
                durationSeconds = durationSeconds,
                wasMicroSession = wasMicroSession
            )
        )
    }

    suspend fun recordRedirectWin(
        triggerPackage: String,
        chosenActionTitle: String,
        estimatedSavedMinutes: Int = 15
    ) {
        redirectWinDao.insert(
            RedirectWinEntity(
                dateKey = timeProvider.todayDateKey(),
                timestampMs = timeProvider.nowEpochMs(),
                triggerPackage = triggerPackage,
                chosenActionTitle = chosenActionTitle,
                estimatedSavedMinutes = estimatedSavedMinutes.coerceAtLeast(1)
            )
        )
    }

    suspend fun logBibleRitual(
        isMorning: Boolean,
        method: BibleRitualMethod,
        durationMinutes: Int,
        completed: Boolean = true,
        reflectionNote: String = ""
    ) {
        bibleRitualLogDao.insert(
            BibleRitualLogEntity(
                dateKey = timeProvider.todayDateKey(),
                isMorning = isMorning,
                method = method,
                durationMinutes = durationMinutes.coerceAtLeast(1),
                completed = completed,
                completedAtMs = timeProvider.nowEpochMs(),
                reflectionNote = reflectionNote.trim()
            )
        )
    }

    // ---- Live Actions & Scripture Verses ----

    suspend fun upsertLiveAction(action: LiveActionModel): Long =
        liveActionDao.upsert(action.toEntity())

    suspend fun deleteLiveAction(actionId: Long) =
        liveActionDao.deleteById(actionId)

    suspend fun toggleVerseFavorite(verseId: Long, favorite: Boolean) =
        scriptureVerseDao.setFavorite(verseId, favorite)

    suspend fun addCustomVerse(
        reference: String,
        text: String,
        theme: VerseTheme
    ): Long = scriptureVerseDao.upsert(
        ScriptureVerseModel(
            id = 0L,
            reference = reference.trim(),
            text = text.trim(),
            theme = theme,
            isCustom = true,
            isFavorite = true
        ).toEntity()
    )

    suspend fun deleteVerse(verseId: Long) = scriptureVerseDao.deleteById(verseId)

    // ---- Physical Anchors ----

    suspend fun provisionAnchor(kind: AnchorKind): String? {
        val prefs = preferencesRepository.getCurrent()
        if (prefs.vaultArmed && anchorSecretStore.hasAnchorConfigured(kind)) {
            return null
        }
        val rawToken = anchorSecretStore.provisionAnchor(kind)
        preferencesRepository.update { current ->
            when (kind) {
                AnchorKind.ROOM -> current.copy(roomAnchorEnabled = true)
                AnchorKind.BIBLE_BOOKMARK -> current.copy(bibleBookmarkEnabled = true)
            }
        }
        return rawToken
    }

    fun verifyAnchorScan(expectedKind: AnchorKind, scannedPayload: String): Boolean =
        anchorSecretStore.verifyScannedToken(expectedKind, scannedPayload)

    fun triggerEmergencyRoomUnlockWithScan(scannedPayload: String): Boolean {
        if (!anchorSecretStore.verifyScannedToken(AnchorKind.ROOM, scannedPayload)) {
            return false
        }
        sessionCoordinator.activateEmergencyRoomUnlock()
        return true
    }

    suspend fun completeBibleRitualWithScan(
        scannedPayload: String,
        isMorning: Boolean,
        durationMinutes: Int
    ): Boolean {
        if (!anchorSecretStore.verifyScannedToken(AnchorKind.BIBLE_BOOKMARK, scannedPayload)) {
            return false
        }
        logBibleRitual(
            isMorning = isMorning,
            method = BibleRitualMethod.PHYSICAL_QR,
            durationMinutes = durationMinutes,
            completed = true
        )
        return true
    }

    // ---- Local Offline JSON Export / Import (strictly excludes anchor secret hashes) ----

    suspend fun exportConfigJson(): String {
        val prefs = preferencesRepository.getCurrent().copy(
            // Anchor flags are device-local secrets and are excluded from portable backup.
            roomAnchorEnabled = false,
            bibleBookmarkEnabled = false
        )
        val backup = LiveConfigBackup(
            schemaVersion = 1,
            exportedAtEpochMs = timeProvider.nowEpochMs(),
            preferences = prefs,
            guardedApps = guardedAppDao.getAll().map {
                BackupGuardedApp(
                    packageName = it.packageName,
                    displayName = it.displayName,
                    category = it.category,
                    isBudgeted = it.isBudgeted,
                    surgicalFeedEnabled = it.surgicalFeedEnabled
                )
            },
            blackoutSchedules = blackoutScheduleDao.getAll().map {
                BackupBlackoutSchedule(
                    label = it.label,
                    startMinuteOfDay = it.startMinuteOfDay,
                    endMinuteOfDay = it.endMinuteOfDay,
                    daysMask = it.daysMask,
                    isEnabled = it.isEnabled,
                    kind = it.kind
                )
            },
            blockedDomains = blockedDomainDao.getAll().map {
                BackupBlockedDomain(
                    domain = it.domain,
                    pathPrefix = it.pathPrefix,
                    isEnabled = it.isEnabled
                )
            },
            liveActions = liveActionDao.getAll().map {
                BackupLiveAction(
                    title = it.title,
                    subtitle = it.subtitle,
                    timeSlot = it.timeSlot,
                    durationMinutes = it.durationMinutes,
                    iconKey = it.iconKey,
                    isCustom = it.isCustom,
                    isEnabled = it.isEnabled
                )
            },
            scriptureVerses = scriptureVerseDao.getAll().map {
                BackupScriptureVerse(
                    reference = it.reference,
                    text = it.text,
                    theme = it.theme,
                    isCustom = it.isCustom,
                    isFavorite = it.isFavorite
                )
            }
        )
        return json.encodeToString(backup)
    }

    suspend fun importConfigJson(rawJson: String): Result<Unit> {
        val currentPrefs = preferencesRepository.getCurrent()
        if (currentPrefs.vaultArmed) {
            return Result.failure(IllegalStateException("Disarm Solo Vault before importing a backup."))
        }
        return runCatching {
            val backup = json.decodeFromString<LiveConfigBackup>(rawJson)
            require(backup.schemaVersion == 1) {
                "Unsupported backup schema version: ${backup.schemaVersion}"
            }

            val hasLocalRoomAnchor = anchorSecretStore.hasAnchorConfigured(AnchorKind.ROOM)
            val hasLocalBibleAnchor = anchorSecretStore.hasAnchorConfigured(AnchorKind.BIBLE_BOOKMARK)

            val sanitizedWeekly = backup.preferences.weeklyBudgetsMinutes
                .map { it.coerceIn(15, 720) }
                .ifEmpty { LivePreferences().weeklyBudgetsMinutes }

            val safePrefs = backup.preferences.copy(
                baselineDailyMinutes = backup.preferences.baselineDailyMinutes.coerceIn(60, 1440),
                manualDailyBudgetMinutes = backup.preferences.manualDailyBudgetMinutes.coerceIn(15, 720),
                weeklyBudgetsMinutes = sanitizedWeekly,
                cooldownHours = backup.preferences.cooldownHours.coerceIn(1, 168),
                morningBibleTargetMinutes = backup.preferences.morningBibleTargetMinutes.coerceIn(1, 60),
                basePauseSeconds = backup.preferences.basePauseSeconds.coerceIn(3, 45),
                morningGateStartMinute = backup.preferences.morningGateStartMinute.coerceIn(0, 1439),
                morningGateEndMinute = backup.preferences.morningGateEndMinute.coerceIn(0, 1439),
                eveningWindDownMinute = backup.preferences.eveningWindDownMinute.coerceIn(0, 1439),
                roomAnchorEnabled = hasLocalRoomAnchor,
                bibleBookmarkEnabled = hasLocalBibleAnchor
            )

            val safeGuardedApps = backup.guardedApps
                .filterNot {
                    SafetyAllowlist.isImmutableSafetyPackage(
                        packageName = it.packageName,
                        biblePackage = safePrefs.selectedBiblePackage
                    )
                }
                .map {
                    GuardedAppModel(
                        packageName = it.packageName,
                        displayName = it.displayName,
                        category = it.category,
                        isBudgeted = it.isBudgeted,
                        surgicalFeedEnabled = it.surgicalFeedEnabled
                    ).toEntity()
                }

            val safeBlackoutSchedules = backup.blackoutSchedules.map {
                BlackoutScheduleModel(
                    id = 0L,
                    label = it.label,
                    startMinuteOfDay = it.startMinuteOfDay.coerceIn(0, 1439),
                    endMinuteOfDay = it.endMinuteOfDay.coerceIn(0, 1439),
                    daysMask = it.daysMask,
                    isEnabled = it.isEnabled,
                    kind = it.kind
                ).toEntity()
            }

            val safeBlockedDomains = backup.blockedDomains.map {
                BlockedDomainModel(
                    domain = it.domain,
                    pathPrefix = it.pathPrefix,
                    isEnabled = it.isEnabled
                ).toEntity()
            }

            val safeLiveActions = backup.liveActions.map {
                LiveActionModel(
                    id = 0L,
                    title = it.title,
                    subtitle = it.subtitle,
                    timeSlot = it.timeSlot,
                    durationMinutes = it.durationMinutes.coerceIn(1, 180),
                    iconKey = it.iconKey,
                    isCustom = it.isCustom,
                    isEnabled = it.isEnabled
                ).toEntity()
            }

            val safeScriptureVerses = backup.scriptureVerses.map {
                ScriptureVerseModel(
                    id = 0L,
                    reference = it.reference,
                    text = it.text,
                    theme = it.theme,
                    isCustom = it.isCustom,
                    isFavorite = it.isFavorite
                ).toEntity()
            }

            database.withTransaction {
                guardedAppDao.deleteAll()
                if (safeGuardedApps.isNotEmpty()) {
                    guardedAppDao.upsertAll(safeGuardedApps)
                }

                blackoutScheduleDao.deleteAll()
                if (safeBlackoutSchedules.isNotEmpty()) {
                    blackoutScheduleDao.insertAll(safeBlackoutSchedules)
                }

                blockedDomainDao.deleteAll()
                if (safeBlockedDomains.isNotEmpty()) {
                    blockedDomainDao.insertAll(safeBlockedDomains)
                }

                if (safeLiveActions.isNotEmpty()) {
                    liveActionDao.deleteAll()
                    liveActionDao.insertAll(safeLiveActions)
                }

                if (safeScriptureVerses.isNotEmpty()) {
                    scriptureVerseDao.deleteAll()
                    scriptureVerseDao.insertAll(safeScriptureVerses)
                }
            }

            preferencesRepository.replaceAll(safePrefs)
        }
    }

    private data class UsageAndWinsSnapshot(
        val usedMinutesToday: Int,
        val historicalUsageByDate: Map<String, Int>,
        val redirectWinsToday: Int,
        val redirectWinsTotal: Int
    )
}
