package app.live.sanctuary.data

import app.live.sanctuary.domain.ActiveMicroSession
import app.live.sanctuary.domain.SystemTimeProvider
import app.live.sanctuary.domain.TimeProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe in-memory coordinator for live runtime state shared between
 * the Accessibility interception service, foreground monitor, and UI:
 * - Active intentional micro-session
 * - Rolling 60-minute guarded app open counter per package
 * - Temporary emergency Room Anchor override window (default 15 minutes)
 * - Accrued morning Bible app reading seconds for the current calendar day
 */
class ActiveSessionCoordinator(
    private val timeProvider: TimeProvider = SystemTimeProvider
) {
    private val lock = Any()

    private val _activeMicroSession = MutableStateFlow<ActiveMicroSession?>(null)
    val activeMicroSession: StateFlow<ActiveMicroSession?> = _activeMicroSession.asStateFlow()

    private val _emergencyUnlockExpiresAtMs = MutableStateFlow<Long?>(null)
    val emergencyUnlockExpiresAtMs: StateFlow<Long?> = _emergencyUnlockExpiresAtMs.asStateFlow()

    private val _morningBibleAccruedSecondsToday = MutableStateFlow(0)
    val morningBibleAccruedSecondsToday: StateFlow<Int> = _morningBibleAccruedSecondsToday.asStateFlow()

    private val hourlyOpensByPackage: MutableMap<String, ArrayDeque<Long>> = HashMap()
    private var bibleProgressDateKey: String = timeProvider.todayDateKey()

    fun startMicroSession(
        packageName: String,
        appName: String,
        durationMinutes: Int,
        nowMs: Long = timeProvider.nowEpochMs()
    ): ActiveMicroSession = synchronized(lock) {
        val safeMinutes = durationMinutes.coerceIn(1, 60)
        val session = ActiveMicroSession(
            packageName = packageName,
            appName = appName,
            startedAtMs = nowMs,
            expiresAtMs = nowMs + safeMinutes * 60_000L,
            durationMinutes = safeMinutes
        )
        _activeMicroSession.value = session
        session
    }

    fun getActiveMicroSession(nowMs: Long = timeProvider.nowEpochMs()): ActiveMicroSession? =
        synchronized(lock) {
            val current = _activeMicroSession.value ?: return null
            if (!current.isActive(nowMs)) {
                _activeMicroSession.value = null
                null
            } else {
                current
            }
        }

    fun clearMicroSession() = synchronized(lock) {
        _activeMicroSession.value = null
    }

    /**
     * Records a new open attempt for [packageName] and returns the total number of
     * opens within the rolling 60-minute window (1-based).
     */
    fun recordGuardedAppOpen(
        packageName: String,
        nowMs: Long = timeProvider.nowEpochMs()
    ): Int = synchronized(lock) {
        val deque = hourlyOpensByPackage.getOrPut(packageName) { ArrayDeque() }
        pruneOldOpens(deque, nowMs)
        deque.addLast(nowMs)
        deque.size
    }

    /**
     * Returns the number of opens recorded for [packageName] in the last 60 minutes.
     */
    fun getOpensInLastHour(
        packageName: String,
        nowMs: Long = timeProvider.nowEpochMs()
    ): Int = synchronized(lock) {
        val deque = hourlyOpensByPackage[packageName] ?: return 0
        pruneOldOpens(deque, nowMs)
        if (deque.isEmpty()) {
            hourlyOpensByPackage.remove(packageName)
            0
        } else {
            deque.size
        }
    }

    /**
     * Grants a temporary Room Anchor emergency override window (defaults to 15 minutes).
     */
    fun activateEmergencyRoomUnlock(
        durationMinutes: Int = DEFAULT_EMERGENCY_UNLOCK_MINUTES,
        nowMs: Long = timeProvider.nowEpochMs()
    ): Long = synchronized(lock) {
        val expiresAt = nowMs + durationMinutes.coerceIn(1, 60) * 60_000L
        _emergencyUnlockExpiresAtMs.value = expiresAt
        expiresAt
    }

    fun isEmergencyRoomUnlockActive(nowMs: Long = timeProvider.nowEpochMs()): Boolean =
        synchronized(lock) {
            val expiresAt = _emergencyUnlockExpiresAtMs.value ?: return false
            if (nowMs >= expiresAt) {
                _emergencyUnlockExpiresAtMs.value = null
                false
            } else {
                true
            }
        }

    fun emergencyUnlockRemainingSeconds(nowMs: Long = timeProvider.nowEpochMs()): Int =
        synchronized(lock) {
            val expiresAt = _emergencyUnlockExpiresAtMs.value ?: return 0
            if (nowMs >= expiresAt) {
                _emergencyUnlockExpiresAtMs.value = null
                0
            } else {
                ((expiresAt - nowMs) / 1000L).toInt()
            }
        }

    fun clearEmergencyRoomUnlock() = synchronized(lock) {
        _emergencyUnlockExpiresAtMs.value = null
    }

    /**
     * Adds accrued Bible app foreground seconds for today, resetting automatically on date rollover.
     */
    fun addMorningBibleSeconds(
        deltaSeconds: Int,
        dateKey: String = timeProvider.todayDateKey()
    ): Int = synchronized(lock) {
        ensureBibleDateKey(dateKey)
        if (deltaSeconds <= 0) return _morningBibleAccruedSecondsToday.value
        val updated = _morningBibleAccruedSecondsToday.value + deltaSeconds
        _morningBibleAccruedSecondsToday.value = updated
        updated
    }

    fun getMorningBibleSecondsToday(dateKey: String = timeProvider.todayDateKey()): Int =
        synchronized(lock) {
            ensureBibleDateKey(dateKey)
            _morningBibleAccruedSecondsToday.value
        }

    fun getMorningBibleMinutesToday(dateKey: String = timeProvider.todayDateKey()): Int =
        getMorningBibleSecondsToday(dateKey) / 60

    fun resetMorningBibleProgress(dateKey: String = timeProvider.todayDateKey()) = synchronized(lock) {
        bibleProgressDateKey = dateKey
        _morningBibleAccruedSecondsToday.value = 0
    }

    fun refreshDateIfNeeded(todayDateKey: String = timeProvider.todayDateKey()) = synchronized(lock) {
        ensureBibleDateKey(todayDateKey)
    }

    private fun ensureBibleDateKey(dateKey: String) {
        if (bibleProgressDateKey != dateKey) {
            bibleProgressDateKey = dateKey
            _morningBibleAccruedSecondsToday.value = 0
        }
    }

    private fun pruneOldOpens(deque: ArrayDeque<Long>, nowMs: Long) {
        val cutoff = nowMs - ONE_HOUR_MS
        while (deque.isNotEmpty() && deque.first() < cutoff) {
            deque.removeFirst()
        }
    }

    companion object {
        const val DEFAULT_EMERGENCY_UNLOCK_MINUTES: Int = 15
        private const val ONE_HOUR_MS: Long = 3_600_000L
    }
}
