package app.live.sanctuary.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPolicyEngineTest {

    @Test
    fun `stricter budget changes apply immediately while loosening queues when vault armed`() {
        val armedPrefs = LivePreferences(vaultArmed = true, cooldownHours = 24)
        val disarmedPrefs = LivePreferences(vaultArmed = false, cooldownHours = 24)

        assertTrue(VaultPolicyEngine.isBudgetLoosening(60, 90))
        assertFalse(VaultPolicyEngine.isBudgetLoosening(60, 45))
        assertFalse(VaultPolicyEngine.isBudgetLoosening(60, 60))

        assertEquals(
            VaultActionResult.APPLIED_IMMEDIATELY,
            VaultPolicyEngine.evaluateBudgetChange(armedPrefs, currentMinutes = 60, newMinutes = 45)
        )
        assertEquals(
            VaultActionResult.QUEUED_FOR_COOLDOWN,
            VaultPolicyEngine.evaluateBudgetChange(armedPrefs, currentMinutes = 60, newMinutes = 90)
        )
        assertEquals(
            VaultActionResult.APPLIED_IMMEDIATELY,
            VaultPolicyEngine.evaluateBudgetChange(disarmedPrefs, currentMinutes = 60, newMinutes = 90)
        )
    }

    @Test
    fun `shouldQueueLoosening requires vault armed and positive cooldown hours`() {
        assertTrue(VaultPolicyEngine.shouldQueueLoosening(LivePreferences(vaultArmed = true, cooldownHours = 24)))
        assertFalse(VaultPolicyEngine.shouldQueueLoosening(LivePreferences(vaultArmed = false, cooldownHours = 24)))
        assertFalse(VaultPolicyEngine.shouldQueueLoosening(LivePreferences(vaultArmed = true, cooldownHours = 0)))
    }

    @Test
    fun `cooldown readiness and remaining time formatting`() {
        val requestedAt = 1_000_000L
        val unlocksAt = VaultPolicyEngine.computeUnlocksAtMs(requestedAt, cooldownHours = 24)
        assertEquals(requestedAt + 24L * 3_600_000L, unlocksAt)

        val pending = VaultCooldownModel(
            id = 1L,
            mutationType = VaultMutationType.RAISE_BUDGET,
            payloadJson = """{"manualDailyBudgetMinutes":120}""",
            summaryText = "Raise daily budget",
            requestedAtMs = requestedAt,
            unlocksAtMs = unlocksAt,
            status = CooldownStatus.PENDING
        )

        assertFalse(VaultPolicyEngine.isCooldownReady(pending, unlocksAt - 1L))
        assertTrue(VaultPolicyEngine.isCooldownReady(pending, unlocksAt))
        assertTrue(VaultPolicyEngine.isCooldownReady(pending, unlocksAt + 5_000L))

        assertEquals(
            "24h remaining",
            VaultPolicyEngine.remainingCooldownText(pending, requestedAt)
        )
        assertEquals(
            "2h 30m remaining",
            VaultPolicyEngine.remainingCooldownText(pending, unlocksAt - (2 * 60 + 30) * 60_000L)
        )
        assertEquals(
            "1m remaining",
            VaultPolicyEngine.remainingCooldownText(pending, unlocksAt - 15_000L)
        )
        assertEquals(
            "Ready to apply",
            VaultPolicyEngine.remainingCooldownText(pending, unlocksAt)
        )

        val applied = pending.copy(status = CooldownStatus.APPLIED)
        val cancelled = pending.copy(status = CooldownStatus.CANCELLED)
        assertFalse(VaultPolicyEngine.isCooldownReady(applied, unlocksAt + 10_000L))
        assertEquals("Applied", VaultPolicyEngine.remainingCooldownText(applied, unlocksAt))
        assertEquals("Cancelled", VaultPolicyEngine.remainingCooldownText(cancelled, unlocksAt))
    }
}
