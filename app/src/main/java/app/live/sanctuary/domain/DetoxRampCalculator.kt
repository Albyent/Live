package app.live.sanctuary.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Computes progressive weekly detox budgets and escalating mindful pause durations.
 */
object DetoxRampCalculator {

    const val MIN_BUDGET_MINUTES: Int = 5
    const val MIN_PAUSE_SECONDS: Int = 3
    const val MAX_PAUSE_SECONDS: Int = 45

    fun computeStatus(
        prefs: LivePreferences,
        timeProvider: TimeProvider = SystemTimeProvider
    ): DetoxRampStatus {
        val sanitizedWeekly = prefs.weeklyBudgetsMinutes
            .filter { it > 0 }
            .map { it.coerceAtLeast(MIN_BUDGET_MINUTES) }

        if (!prefs.detoxRampEnabled || sanitizedWeekly.isEmpty()) {
            val manualBudget = prefs.manualDailyBudgetMinutes.coerceAtLeast(MIN_BUDGET_MINUTES)
            return DetoxRampStatus(
                isRampEnabled = false,
                currentWeek = 1,
                totalWeeks = 1,
                dailyBudgetMinutes = manualBudget,
                nextWeekBudgetMinutes = null,
                daysUntilNextStep = 0,
                floorMinutes = manualBudget
            )
        }

        val today = timeProvider.todayDate()
        val startDate = parseStartDateOrDefault(prefs.rampStartDateKey, today)
        val elapsedDays = ChronoUnit.DAYS.between(startDate, today).coerceAtLeast(0L).toInt()

        val weekIndex = (elapsedDays / 7).coerceIn(0, sanitizedWeekly.lastIndex)
        val currentWeek = weekIndex + 1
        val dailyBudget = sanitizedWeekly[weekIndex]
        val nextWeekBudget = sanitizedWeekly.getOrNull(weekIndex + 1)
        val daysUntilNextStep = if (nextWeekBudget != null) {
            7 - (elapsedDays % 7)
        } else {
            0
        }

        return DetoxRampStatus(
            isRampEnabled = true,
            currentWeek = currentWeek,
            totalWeeks = sanitizedWeekly.size,
            dailyBudgetMinutes = dailyBudget,
            nextWeekBudgetMinutes = nextWeekBudget,
            daysUntilNextStep = daysUntilNextStep,
            floorMinutes = sanitizedWeekly.last()
        )
    }

    /**
     * Scales the mindful pause duration based on repeated opens within the last hour:
     * 1st open (<=1): 1x, 2nd: 2x, 3rd: 3x, 4th: 5x, 5th+: 6x.
     * Result is bounded between [MIN_PAUSE_SECONDS] (3s) and [MAX_PAUSE_SECONDS] (45s).
     */
    fun computeEscalatingPauseSeconds(
        basePauseSeconds: Int,
        opensInLastHour: Int
    ): Int {
        val safeBase = basePauseSeconds.coerceAtLeast(MIN_PAUSE_SECONDS)
        val multiplier = when (opensInLastHour) {
            in Int.MIN_VALUE..1 -> 1
            2 -> 2
            3 -> 3
            4 -> 5
            else -> 6
        }
        return (safeBase * multiplier).coerceIn(MIN_PAUSE_SECONDS, MAX_PAUSE_SECONDS)
    }

    private fun parseStartDateOrDefault(dateKey: String, fallback: LocalDate): LocalDate {
        if (dateKey.isBlank()) return fallback
        return runCatching { LocalDate.parse(dateKey.trim()) }.getOrDefault(fallback)
    }
}
