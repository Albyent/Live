package app.live.sanctuary

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import app.live.sanctuary.data.ActiveSessionCoordinator
import app.live.sanctuary.data.LiveRepository
import app.live.sanctuary.data.db.LiveDatabase
import app.live.sanctuary.data.prefs.LivePreferencesRepository
import app.live.sanctuary.data.security.AnchorSecretStore
import app.live.sanctuary.domain.ActiveMicroSession
import app.live.sanctuary.domain.BibleRitualMethod
import app.live.sanctuary.domain.BlackoutScheduleModel
import app.live.sanctuary.domain.BlockedDomainModel
import app.live.sanctuary.domain.GuardedAppModel
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.LivePreferences
import app.live.sanctuary.domain.SurgicalFeedKind
import app.live.sanctuary.domain.SystemTimeProvider
import app.live.sanctuary.service.InstalledAppsInspector
import app.live.sanctuary.service.LiveServiceBridge
import app.live.sanctuary.service.LiveServiceBridgeHost
import app.live.sanctuary.service.SessionMonitorService
import app.live.sanctuary.service.XosHealthInspector
import app.live.sanctuary.service.XosWatchdogWorker
import app.live.sanctuary.ui.intervention.InterventionActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class LiveApplication : Application(), LiveServiceBridgeHost {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: LiveDatabase
        private set
    lateinit var preferencesRepository: LivePreferencesRepository
        private set
    lateinit var anchorSecretStore: AnchorSecretStore
        private set
    lateinit var sessionCoordinator: ActiveSessionCoordinator
        private set
    lateinit var repository: LiveRepository
        private set

    override lateinit var serviceBridge: LiveServiceBridge
        private set

    override fun onCreate() {
        super.onCreate()

        database = LiveDatabase.getInstance(this)
        preferencesRepository = LivePreferencesRepository(this)
        anchorSecretStore = AnchorSecretStore(this)
        sessionCoordinator = ActiveSessionCoordinator(SystemTimeProvider)
        repository = LiveRepository(
            database = database,
            preferencesRepository = preferencesRepository,
            anchorSecretStore = anchorSecretStore,
            sessionCoordinator = sessionCoordinator,
            timeProvider = SystemTimeProvider
        )

        serviceBridge = DefaultLiveServiceBridge()

        appScope.launch {
            // Clear any cached QR PNG cards on startup so raw anchor images never linger on disk.
            runCatching { File(cacheDir, "anchors").deleteRecursively() }

            repository.ensureSeeded()
            repository.refreshClockBoundaries()
            // Mature Vault cooldowns intentionally require explicit user confirmation in VaultScreen.

            val prefs = repository.getPreferences()
            if (prefs.onboardingCompleted) {
                XosWatchdogWorker.schedulePeriodic(this@LiveApplication)
                SessionMonitorService.start(this@LiveApplication)
            }
        }
    }

    fun resolveDefaultLauncherPackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        return runCatching {
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.packageName
        }.getOrNull()
    }

    private inner class DefaultLiveServiceBridge : LiveServiceBridge {
        override suspend fun currentPreferences(): LivePreferences = repository.getPreferences()

        override suspend fun guardedApps(): List<GuardedAppModel> = repository.guardedApps.first()

        override suspend fun blackoutSchedules(): List<BlackoutScheduleModel> =
            repository.blackoutSchedules.first()

        override suspend fun blockedDomains(): List<BlockedDomainModel> =
            repository.enabledBlockedDomains.first()

        override suspend fun usedMinutesToday(): Int {
            repository.refreshClockBoundaries()
            return repository.observeTodayUsedMinutes().first()
        }

        override suspend fun opensInLastHour(packageName: String): Int =
            sessionCoordinator.getOpensInLastHour(packageName)

        override suspend fun morningWordCompletedToday(): Boolean =
            database.bibleRitualLogDao().isMorningCompleted(SystemTimeProvider.todayDateKey())

        override suspend fun morningBibleMinutesToday(): Int =
            sessionCoordinator.getMorningBibleMinutesToday(SystemTimeProvider.todayDateKey())

        override fun activeMicroSession(): ActiveMicroSession? =
            sessionCoordinator.getActiveMicroSession()

        override fun isEmergencyRoomUnlockActive(): Boolean =
            sessionCoordinator.isEmergencyRoomUnlockActive()

        override fun recordAppOpen(packageName: String) {
            sessionCoordinator.recordGuardedAppOpen(packageName)
        }

        override suspend fun recordUsageSeconds(
            packageName: String,
            seconds: Int,
            wasMicroSession: Boolean
        ) {
            repository.refreshClockBoundaries()
            repository.recordUsageSeconds(packageName, seconds, wasMicroSession)
        }

        override suspend fun recordBibleAppSeconds(seconds: Int) {
            repository.refreshClockBoundaries()
            val todayKey = SystemTimeProvider.todayDateKey()
            val totalSeconds = sessionCoordinator.addMorningBibleSeconds(seconds, todayKey)
            val prefs = repository.getPreferences()
            val targetSeconds = prefs.morningBibleTargetMinutes.coerceAtLeast(1) * 60
            val alreadyCompleted = database.bibleRitualLogDao().isMorningCompleted(todayKey)
            if (!alreadyCompleted && totalSeconds >= targetSeconds) {
                repository.logBibleRitual(
                    isMorning = true,
                    method = BibleRitualMethod.BIBLE_APP,
                    durationMinutes = (totalSeconds / 60).coerceAtLeast(prefs.morningBibleTargetMinutes),
                    completed = true
                )
            }
        }

        override fun clearExpiredMicroSession() {
            val current = sessionCoordinator.activeMicroSession.value ?: return
            if (!current.isActive(SystemTimeProvider.nowEpochMs())) {
                sessionCoordinator.clearMicroSession()
            }
        }

        override fun launchIntervention(decision: InterceptionDecision, targetPackage: String) {
            if (decision is InterceptionDecision.Allow) return
            val intent = InterventionActivity.buildIntent(
                context = this@LiveApplication,
                decision = decision,
                targetPackage = targetPackage
            )
            runCatching { startActivity(intent) }
        }

        override suspend fun evaluateDecision(
            packageName: String,
            appDisplayName: String,
            detectedSurgicalFeed: SurgicalFeedKind?,
            detectedBlockedDomain: String?,
            isLiveTamperScreen: Boolean
        ): InterceptionDecision {
            repository.refreshClockBoundaries()
            val resolvedName = appDisplayName.takeIf { it.isNotBlank() && it != packageName }
                ?: runCatching {
                    val info = packageManager.getApplicationInfo(packageName, 0)
                    packageManager.getApplicationLabel(info)?.toString()
                }.getOrNull()
                ?: InstalledAppsInspector.KNOWN_BIBLE_PACKAGES[packageName]
                ?: packageName

            return repository.evaluateForegroundEvent(
                packageName = packageName,
                appDisplayName = resolvedName,
                detectedSurgicalFeed = detectedSurgicalFeed,
                detectedBlockedDomain = detectedBlockedDomain,
                isLiveTamperScreen = isLiveTamperScreen,
                launcherPackage = resolveDefaultLauncherPackage(),
                recordOpenIfBudgeted = false
            )
        }

        override fun isDeviceAdminActive(): Boolean =
            XosHealthInspector.isDeviceAdminActive(this@LiveApplication)
    }
}
