package app.live.sanctuary.service

import app.live.sanctuary.domain.ActiveMicroSession
import app.live.sanctuary.domain.BlackoutScheduleModel
import app.live.sanctuary.domain.BlockedDomainModel
import app.live.sanctuary.domain.GuardedAppModel
import app.live.sanctuary.domain.InterceptionDecision
import app.live.sanctuary.domain.LivePreferences
import app.live.sanctuary.domain.SurgicalFeedKind

/**
 * Clean boundary implemented by LiveApplication so Android system services stay decoupled
 * from Room/DataStore internals and remain straightforward to test.
 */
interface LiveServiceBridge {
    suspend fun currentPreferences(): LivePreferences
    suspend fun guardedApps(): List<GuardedAppModel>
    suspend fun blackoutSchedules(): List<BlackoutScheduleModel>
    suspend fun blockedDomains(): List<BlockedDomainModel>
    suspend fun usedMinutesToday(): Int
    suspend fun opensInLastHour(packageName: String): Int
    suspend fun morningWordCompletedToday(): Boolean
    suspend fun morningBibleMinutesToday(): Int
    fun activeMicroSession(): ActiveMicroSession?
    fun isEmergencyRoomUnlockActive(): Boolean
    fun recordAppOpen(packageName: String)
    suspend fun recordUsageSeconds(packageName: String, seconds: Int, wasMicroSession: Boolean)
    suspend fun recordBibleAppSeconds(seconds: Int)
    fun clearExpiredMicroSession()
    fun launchIntervention(decision: InterceptionDecision, targetPackage: String)
    suspend fun evaluateDecision(
        packageName: String,
        appDisplayName: String,
        detectedSurgicalFeed: SurgicalFeedKind? = null,
        detectedBlockedDomain: String? = null,
        isLiveTamperScreen: Boolean = false
    ): InterceptionDecision
    fun isDeviceAdminActive(): Boolean
}

interface LiveServiceBridgeHost {
    val serviceBridge: LiveServiceBridge
}
