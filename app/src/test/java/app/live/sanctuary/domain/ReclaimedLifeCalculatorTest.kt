package app.live.sanctuary.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReclaimedLifeCalculatorTest {

    private fun clockForDate(date: LocalDate): TimeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long =
            date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()

        override fun zoneId(): ZoneId = ZoneId.of("UTC")
    }

    @Test
    fun `computes reclaimed minutes today and total hours without double counting today`() {
        val today = LocalDate.of(2026, 6, 10)
        val summary = ReclaimedLifeCalculator.computeSummary(
            baselineMinutesPerDay = 300,
            dailyBudgetMinutes = 60,
            usedMinutesToday = 60, // reclaimed today = 240m = 4.0h
            historicalUsageByDate = mapOf(
                "2026-06-08" to 120, // reclaimed = 180m = 3.0h
                "2026-06-09" to 360, // over baseline -> clamped to 0m
                "2026-06-10" to 999  // stale today value must be superseded by live usedMinutesToday
            ),
            redirectWinsToday = 4,
            redirectWinsTotal = 19,
            bibleRituals = listOf(
                ReclaimedLifeCalculator.BibleRitualEntry("2026-06-08", isMorning = true, durationMinutes = 5, completed = true),
                ReclaimedLifeCalculator.BibleRitualEntry("2026-06-09", isMorning = true, durationMinutes = 10, completed = true),
                ReclaimedLifeCalculator.BibleRitualEntry("2026-06-10", isMorning = true, durationMinutes = 6, completed = true),
                ReclaimedLifeCalculator.BibleRitualEntry("2026-06-09", isMorning = false, durationMinutes = 5, completed = true)
            ),
            bibleTargetMinutes = 5,
            timeProvider = clockForDate(today)
        )

        assertEquals(240, summary.reclaimedMinutesToday)
        assertEquals(7.0, summary.reclaimedHoursTotal, 0.001)
        assertEquals(4, summary.redirectWinsToday)
        assertEquals(19, summary.redirectWinsTotal)
        assertTrue(summary.morningWordCompletedToday)
        assertFalse(summary.eveningWordCompletedToday)
        assertEquals(3, summary.morningWordStreak)
        assertEquals(1, summary.eveningWordStreak) // Grace-preserved from yesterday
        assertEquals(6, summary.bibleMinutesToday)
    }

    @Test
    fun `reclaimed minutes never go negative when usage exceeds baseline`() {
        val today = LocalDate.of(2026, 6, 10)
        val summary = ReclaimedLifeCalculator.computeSummary(
            baselineMinutesPerDay = 120,
            dailyBudgetMinutes = 60,
            usedMinutesToday = 200,
            historicalUsageByDate = emptyMap(),
            redirectWinsToday = 0,
            redirectWinsTotal = 0,
            bibleRituals = emptyList(),
            bibleTargetMinutes = 5,
            extraBibleMinutesToday = 3,
            timeProvider = clockForDate(today)
        )

        assertEquals(0, summary.reclaimedMinutesToday)
        assertEquals(0.0, summary.reclaimedHoursTotal, 0.001)
        assertEquals(3, summary.bibleMinutesToday)
    }

    @Test
    fun `streak breaks after missing yesterday and ignores malformed dates`() {
        val today = LocalDate.of(2026, 6, 10)

        assertEquals(
            0,
            ReclaimedLifeCalculator.computeConsecutiveStreak(
                setOf("2026-06-07", "2026-06-08", "invalid-date"),
                today
            )
        )

        assertEquals(
            1,
            ReclaimedLifeCalculator.computeConsecutiveStreak(
                setOf("2026-06-08", "2026-06-10"),
                today
            )
        )

        assertEquals(
            2,
            ReclaimedLifeCalculator.computeConsecutiveStreak(
                setOf("2026-06-08", "2026-06-09"),
                today
            )
        )
    }
}
