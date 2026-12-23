package app.live.sanctuary.domain

import java.time.LocalDate

/**
 * Pure calculator for reclaimed time, redirect wins, and Bible ritual streaks.
 */
object ReclaimedLifeCalculator {

    data class BibleRitualEntry(
        val dateKey: String,
        val isMorning: Boolean,
        val durationMinutes: Int,
        val completed: Boolean
    )

    fun computeSummary(
        baselineMinutesPerDay: Int,
        dailyBudgetMinutes: Int,
        usedMinutesToday: Int,
        historicalUsageByDate: Map<String, Int>,
        redirectWinsToday: Int,
        redirectWinsTotal: Int,
        bibleRituals: List<BibleRitualEntry>,
        bibleTargetMinutes: Int,
        extraBibleMinutesToday: Int = 0,
        timeProvider: TimeProvider = SystemTimeProvider
    ): ReclaimedLifeSummary {
        val safeBaseline = baselineMinutesPerDay.coerceAtLeast(0)
        val safeUsedToday = usedMinutesToday.coerceAtLeast(0)
        val today = timeProvider.todayDate()
        val todayKey = timeProvider.todayDateKey()

        val reclaimedToday = (safeBaseline - safeUsedToday).coerceAtLeast(0)

        // Merge today's live usage with historical day totals without double-counting today.
        val combinedUsageByDate = LinkedHashMap<String, Int>(historicalUsageByDate.size + 1)
        for ((dateKey, minutes) in historicalUsageByDate) {
            combinedUsageByDate[dateKey] = minutes.coerceAtLeast(0)
        }
        combinedUsageByDate[todayKey] = safeUsedToday

        val totalReclaimedMinutes = combinedUsageByDate.values.sumOf { used ->
            (safeBaseline - used).coerceAtLeast(0).toLong()
        }
        val totalReclaimedHours = totalReclaimedMinutes / 60.0

        val completedMorningDates = bibleRituals
            .asSequence()
            .filter { it.isMorning && it.completed }
            .map { it.dateKey }
            .toSet()

        val completedEveningDates = bibleRituals
            .asSequence()
            .filter { !it.isMorning && it.completed }
            .map { it.dateKey }
            .toSet()

        val morningCompletedToday = todayKey in completedMorningDates
        val eveningCompletedToday = todayKey in completedEveningDates

        val loggedBibleMinutesToday = bibleRituals
            .asSequence()
            .filter { it.dateKey == todayKey }
            .sumOf { it.durationMinutes.coerceAtLeast(0) }

        val bibleMinutesToday = maxOf(loggedBibleMinutesToday, extraBibleMinutesToday.coerceAtLeast(0))

        return ReclaimedLifeSummary(
            baselineMinutesPerDay = safeBaseline,
            usedMinutesToday = safeUsedToday,
            dailyBudgetMinutes = dailyBudgetMinutes.coerceAtLeast(0),
            reclaimedMinutesToday = reclaimedToday,
            reclaimedHoursTotal = totalReclaimedHours,
            redirectWinsToday = redirectWinsToday.coerceAtLeast(0),
            redirectWinsTotal = maxOf(redirectWinsTotal.coerceAtLeast(0), redirectWinsToday.coerceAtLeast(0)),
            morningWordCompletedToday = morningCompletedToday,
            eveningWordCompletedToday = eveningCompletedToday,
            morningWordStreak = computeConsecutiveStreak(completedMorningDates, today),
            eveningWordStreak = computeConsecutiveStreak(completedEveningDates, today),
            bibleMinutesToday = bibleMinutesToday,
            bibleTargetMinutes = bibleTargetMinutes.coerceAtLeast(1)
        )
    }

    /**
     * Computes a consecutive day streak anchored at [today].
     * If [today] is completed, counts backwards from [today].
     * If [today] is not yet completed, counts backwards from yesterday so an in-progress day
     * does not prematurely break the streak.
     */
    fun computeConsecutiveStreak(
        completedDateKeys: Set<String>,
        today: LocalDate
    ): Int {
        if (completedDateKeys.isEmpty()) return 0

        val completedDates = completedDateKeys.mapNotNull { key ->
            runCatching { LocalDate.parse(key.trim()) }.getOrNull()
        }.toSet()

        var cursor = when {
            today in completedDates -> today
            today.minusDays(1) in completedDates -> today.minusDays(1)
            else -> return 0
        }

        var streak = 0
        while (cursor in completedDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
