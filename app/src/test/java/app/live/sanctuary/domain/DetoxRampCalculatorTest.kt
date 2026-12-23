package app.live.sanctuary.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DetoxRampCalculatorTest {

    private fun clockForDate(date: LocalDate): TimeProvider = object : TimeProvider {
        override fun nowEpochMs(): Long =
            date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()

        override fun zoneId(): ZoneId = ZoneId.of("UTC")
    }

    @Test
    fun `computes week 1 through week 4 and clamps at floor`() {
        val start = LocalDate.of(2026, 1, 1)
        val prefs = LivePreferences(
            detoxRampEnabled = true,
            rampStartDateKey = "2026-01-01",
            weeklyBudgetsMinutes = listOf(180, 120, 60, 30)
        )

        // Day 0 -> Week 1, 7 days until step down
        val day0 = DetoxRampCalculator.computeStatus(prefs, clockForDate(start))
        assertTrue(day0.isRampEnabled)
        assertEquals(1, day0.currentWeek)
        assertEquals(4, day0.totalWeeks)
        assertEquals(180, day0.dailyBudgetMinutes)
        assertEquals(120, day0.nextWeekBudgetMinutes)
        assertEquals(7, day0.daysUntilNextStep)
        assertEquals(30, day0.floorMinutes)

        // Day 5 -> Week 1, 2 days until step down
        val day5 = DetoxRampCalculator.computeStatus(prefs, clockForDate(start.plusDays(5)))
        assertEquals(1, day5.currentWeek)
        assertEquals(180, day5.dailyBudgetMinutes)
        assertEquals(2, day5.daysUntilNextStep)

        // Day 7 -> Week 2
        val day7 = DetoxRampCalculator.computeStatus(prefs, clockForDate(start.plusDays(7)))
        assertEquals(2, day7.currentWeek)
        assertEquals(120, day7.dailyBudgetMinutes)
        assertEquals(60, day7.nextWeekBudgetMinutes)
        assertEquals(7, day7.daysUntilNextStep)

        // Day 14 -> Week 3
        val day14 = DetoxRampCalculator.computeStatus(prefs, clockForDate(start.plusDays(14)))
        assertEquals(3, day14.currentWeek)
        assertEquals(60, day14.dailyBudgetMinutes)
        assertEquals(30, day14.nextWeekBudgetMinutes)

        // Day 21 -> Week 4 (floor reached)
        val day21 = DetoxRampCalculator.computeStatus(prefs, clockForDate(start.plusDays(21)))
        assertEquals(4, day21.currentWeek)
        assertEquals(30, day21.dailyBudgetMinutes)
        assertNull(day21.nextWeekBudgetMinutes)
        assertEquals(0, day21.daysUntilNextStep)

        // Day 90 -> remains clamped at week 4 floor
        val day90 = DetoxRampCalculator.computeStatus(prefs, clockForDate(start.plusDays(90)))
        assertEquals(4, day90.currentWeek)
        assertEquals(30, day90.dailyBudgetMinutes)
        assertNull(day90.nextWeekBudgetMinutes)
        assertEquals(0, day90.daysUntilNextStep)
    }

    @Test
    fun `defaults blank or invalid start date to today`() {
        val today = LocalDate.of(2026, 3, 15)
        val blankPrefs = LivePreferences(detoxRampEnabled = true, rampStartDateKey = "")
        val invalidPrefs = LivePreferences(detoxRampEnabled = true, rampStartDateKey = "not-a-date")

        val s1 = DetoxRampCalculator.computeStatus(blankPrefs, clockForDate(today))
        val s2 = DetoxRampCalculator.computeStatus(invalidPrefs, clockForDate(today))

        assertEquals(1, s1.currentWeek)
        assertEquals(180, s1.dailyBudgetMinutes)
        assertEquals(7, s1.daysUntilNextStep)

        assertEquals(1, s2.currentWeek)
        assertEquals(180, s2.dailyBudgetMinutes)
        assertEquals(7, s2.daysUntilNextStep)
    }

    @Test
    fun `future start date clamps elapsed days to zero`() {
        val today = LocalDate.of(2026, 3, 1)
        val prefs = LivePreferences(detoxRampEnabled = true, rampStartDateKey = "2026-04-01")

        val status = DetoxRampCalculator.computeStatus(prefs, clockForDate(today))
        assertEquals(1, status.currentWeek)
        assertEquals(180, status.dailyBudgetMinutes)
        assertEquals(7, status.daysUntilNextStep)
    }

    @Test
    fun `uses manual daily budget when ramp disabled or empty`() {
        val clock = clockForDate(LocalDate.of(2026, 3, 1))
        val disabled = LivePreferences(detoxRampEnabled = false, manualDailyBudgetMinutes = 75)
        val emptyList = LivePreferences(
            detoxRampEnabled = true,
            weeklyBudgetsMinutes = emptyList(),
            manualDailyBudgetMinutes = 45
        )

        val s1 = DetoxRampCalculator.computeStatus(disabled, clock)
        assertFalse(s1.isRampEnabled)
        assertEquals(75, s1.dailyBudgetMinutes)
        assertNull(s1.nextWeekBudgetMinutes)
        assertEquals(0, s1.daysUntilNextStep)

        val s2 = DetoxRampCalculator.computeStatus(emptyList, clock)
        assertFalse(s2.isRampEnabled)
        assertEquals(45, s2.dailyBudgetMinutes)
    }

    @Test
    fun `escalating pause scales 1x 2x 3x 5x 6x with min 3s and max 45s`() {
        assertEquals(5, DetoxRampCalculator.computeEscalatingPauseSeconds(5, 0))
        assertEquals(5, DetoxRampCalculator.computeEscalatingPauseSeconds(5, 1))
        assertEquals(10, DetoxRampCalculator.computeEscalatingPauseSeconds(5, 2))
        assertEquals(15, DetoxRampCalculator.computeEscalatingPauseSeconds(5, 3))
        assertEquals(25, DetoxRampCalculator.computeEscalatingPauseSeconds(5, 4))
        assertEquals(30, DetoxRampCalculator.computeEscalatingPauseSeconds(5, 5))
        assertEquals(30, DetoxRampCalculator.computeEscalatingPauseSeconds(5, 9))

        // Cap at 45s
        assertEquals(45, DetoxRampCalculator.computeEscalatingPauseSeconds(10, 4))
        assertEquals(45, DetoxRampCalculator.computeEscalatingPauseSeconds(10, 5))

        // Minimum 3s
        assertEquals(3, DetoxRampCalculator.computeEscalatingPauseSeconds(1, 1))
        assertEquals(3, DetoxRampCalculator.computeEscalatingPauseSeconds(0, 0))
    }
}
