package app.live.sanctuary.domain

/**
 * Evaluates Solo Vault anti-impulse rules:
 * - Stricter changes apply immediately.
 * - Looser changes queue for a cooldown period when the Solo Vault is armed.
 */
object VaultPolicyEngine {

    private const val MILLIS_PER_MINUTE: Long = 60_000L
    private const val MILLIS_PER_HOUR: Long = 3_600_000L

    fun isBudgetLoosening(currentMinutes: Int, newMinutes: Int): Boolean =
        newMinutes > currentMinutes

    fun isPauseLoosening(currentSeconds: Int, newSeconds: Int): Boolean =
        newSeconds < currentSeconds

    fun isMorningTargetLoosening(currentMinutes: Int, newMinutes: Int): Boolean =
        newMinutes < currentMinutes

    fun isProtectionWeakening(currentlyEnabled: Boolean, nextEnabled: Boolean): Boolean =
        currentlyEnabled && !nextEnabled

    fun shouldQueueLoosening(prefs: LivePreferences): Boolean =
        prefs.vaultArmed && prefs.cooldownHours > 0

    fun evaluateBudgetChange(
        prefs: LivePreferences,
        currentMinutes: Int,
        newMinutes: Int
    ): VaultActionResult {
        return if (isBudgetLoosening(currentMinutes, newMinutes) && shouldQueueLoosening(prefs)) {
            VaultActionResult.QUEUED_FOR_COOLDOWN
        } else {
            VaultActionResult.APPLIED_IMMEDIATELY
        }
    }

    fun evaluateLooseningAction(
        prefs: LivePreferences,
        isLoosening: Boolean
    ): VaultActionResult {
        return if (isLoosening && shouldQueueLoosening(prefs)) {
            VaultActionResult.QUEUED_FOR_COOLDOWN
        } else {
            VaultActionResult.APPLIED_IMMEDIATELY
        }
    }

    fun computeUnlocksAtMs(nowMs: Long, cooldownHours: Int): Long =
        nowMs + cooldownHours.coerceAtLeast(0).toLong() * MILLIS_PER_HOUR

    fun isCooldownReady(cooldown: VaultCooldownModel, nowMs: Long): Boolean =
        cooldown.status == CooldownStatus.PENDING && nowMs >= cooldown.unlocksAtMs

    fun remainingCooldownMs(cooldown: VaultCooldownModel, nowMs: Long): Long =
        (cooldown.unlocksAtMs - nowMs).coerceAtLeast(0L)

    fun remainingCooldownText(cooldown: VaultCooldownModel, nowMs: Long): String {
        return when (cooldown.status) {
            CooldownStatus.APPLIED -> "Applied"
            CooldownStatus.CANCELLED -> "Cancelled"
            CooldownStatus.PENDING -> {
                val remainingMs = remainingCooldownMs(cooldown, nowMs)
                if (remainingMs <= 0L) {
                    "Ready to apply"
                } else {
                    val totalMinutes = (remainingMs + MILLIS_PER_MINUTE - 1L) / MILLIS_PER_MINUTE
                    val hours = totalMinutes / 60L
                    val minutes = totalMinutes % 60L
                    when {
                        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m remaining"
                        hours > 0L -> "${hours}h remaining"
                        else -> "${minutes}m remaining"
                    }
                }
            }
        }
    }
}
