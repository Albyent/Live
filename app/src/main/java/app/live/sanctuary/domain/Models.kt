package app.live.sanctuary.domain

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Injectable clock abstraction so every policy, ramp, rollover, and cooldown rule
 * is 100% deterministic and unit-testable.
 */
interface TimeProvider {
    fun nowEpochMs(): Long
    fun zoneId(): ZoneId = ZoneId.systemDefault()

    fun todayDate(): LocalDate = Instant.ofEpochMilli(nowEpochMs()).atZone(zoneId()).toLocalDate()
    fun todayDateKey(): String = todayDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
    fun currentLocalTime(): LocalTime = Instant.ofEpochMilli(nowEpochMs()).atZone(zoneId()).toLocalTime()
    fun currentMinuteOfDay(): Int = currentLocalTime().let { it.hour * 60 + it.minute }
    fun currentDayOfWeekBit(): Int {
        val dow = todayDate().dayOfWeek
        return dayOfWeekBit(dow)
    }

    fun currentTimeSlot(): TimeSlot {
        val hour = currentLocalTime().hour
        return when (hour) {
            in 4..10 -> TimeSlot.MORNING
            in 11..18 -> TimeSlot.DAYTIME
            else -> TimeSlot.EVENING
        }
    }

    companion object {
        fun dayOfWeekBit(dow: DayOfWeek): Int = 1 shl (dow.value - 1) // Mon=1 .. Sun=64
        const val ALL_DAYS_MASK: Int = 0b1111111
    }
}

object SystemTimeProvider : TimeProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
}

enum class AppCategory {
    SHORT_FORM,
    SOCIAL,
    VIDEO,
    NEWS,
    BROWSER,
    BIBLE,
    UTILITY,
    OTHER
}

enum class BlackoutKind {
    BEDTIME,
    MORNING,
    FOCUS
}

enum class TimeSlot {
    MORNING,
    DAYTIME,
    EVENING,
    ANY
}

enum class VerseTheme {
    MORNING,
    EVENING,
    ANXIETY,
    SELF_CONTROL,
    TIME,
    PRESENCE
}

enum class BibleRitualMethod {
    BIBLE_APP,
    PHYSICAL_QR,
    PHYSICAL_TIMER
}

enum class VaultMutationType {
    RAISE_BUDGET,
    DISABLE_SURGICAL_FEED,
    REMOVE_GUARDED_APP,
    DISABLE_BLACKOUT,
    DISABLE_MORNING_GATE,
    DISABLE_SETTINGS_SHIELD,
    DISARM_VAULT,
    REMOVE_BLOCKED_DOMAIN
}

enum class CooldownStatus {
    PENDING,
    APPLIED,
    CANCELLED
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AnchorKind {
    ROOM,
    BIBLE_BOOKMARK
}

enum class SurgicalFeedKind(
    val displayName: String,
    val description: String,
    val targetPackage: String
) {
    YOUTUBE_SHORTS("YouTube Shorts", "Exit vertical Shorts while keeping search & long videos", "com.google.android.youtube"),
    INSTAGRAM_REELS("Instagram Reels", "Exit Reels tab & viewer while keeping DMs usable", "com.instagram.android"),
    INSTAGRAM_EXPLORE("Instagram Explore", "Exit infinite Explore discovery grid", "com.instagram.android"),
    FACEBOOK_REELS("Facebook Reels", "Exit Reels player while keeping Messenger/Groups", "com.facebook.katana"),
    TIKTOK_FEED("TikTok Feed", "Intercept infinite For You scroll", "com.zhiliaoapp.musically"),
    SNAPCHAT_SPOTLIGHT("Snapchat Spotlight", "Exit Spotlight & Discover feeds", "com.snapchat.android"),
    REDDIT_FEED("Reddit Feed", "Curb infinite Reddit scroll", "com.reddit.frontpage"),
    X_FEED("X / Twitter Feed", "Curb infinite For You timeline", "com.twitter.android")
}

@Serializable
data class LivePreferences(
    val onboardingCompleted: Boolean = false,
    val baselineDailyMinutes: Int = 720, // 12 hours/day baseline
    val detoxRampEnabled: Boolean = true,
    val rampStartDateKey: String = "",
    val weeklyBudgetsMinutes: List<Int> = listOf(180, 120, 60, 30),
    val manualDailyBudgetMinutes: Int = 90,
    val basePauseSeconds: Int = 5,
    val browserGuardEnabled: Boolean = true,
    val morningBibleGateEnabled: Boolean = true,
    val morningBibleTargetMinutes: Int = 5,
    val morningGateStartMinute: Int = 5 * 60, // 05:00
    val morningGateEndMinute: Int = 12 * 60,  // 12:00
    val eveningWindDownMinute: Int = 22 * 60, // 22:00
    val selectedBiblePackage: String = "com.sirma.mobile.bible.android",
    val selectedBibleAppName: String = "Bible (YouVersion)",
    val vaultArmed: Boolean = false,
    val settingsShieldEnabled: Boolean = true,
    val cooldownHours: Int = 24,
    val roomAnchorEnabled: Boolean = false,
    val bibleBookmarkEnabled: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val disabledSurgicalFeeds: Set<String> = emptySet()
)

data class ActiveMicroSession(
    val packageName: String,
    val appName: String,
    val startedAtMs: Long,
    val expiresAtMs: Long,
    val durationMinutes: Int
) {
    fun remainingSeconds(nowMs: Long): Int =
        ((expiresAtMs - nowMs).coerceAtLeast(0L) / 1000L).toInt()

    fun isActive(nowMs: Long): Boolean = nowMs < expiresAtMs
}

data class DetoxRampStatus(
    val isRampEnabled: Boolean,
    val currentWeek: Int,
    val totalWeeks: Int,
    val dailyBudgetMinutes: Int,
    val nextWeekBudgetMinutes: Int?,
    val daysUntilNextStep: Int,
    val floorMinutes: Int
)

data class ReclaimedLifeSummary(
    val baselineMinutesPerDay: Int,
    val usedMinutesToday: Int,
    val dailyBudgetMinutes: Int,
    val reclaimedMinutesToday: Int,
    val reclaimedHoursTotal: Double,
    val redirectWinsToday: Int,
    val redirectWinsTotal: Int,
    val morningWordCompletedToday: Boolean,
    val eveningWordCompletedToday: Boolean,
    val morningWordStreak: Int,
    val eveningWordStreak: Int,
    val bibleMinutesToday: Int,
    val bibleTargetMinutes: Int
)

data class XosHealthStatus(
    val accessibilityEnabled: Boolean,
    val usageStatsGranted: Boolean,
    val overlayGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val notificationsGranted: Boolean,
    val deviceAdminEnabled: Boolean,
    val manufacturer: String,
    val isInfinixOrTranssion: Boolean
) {
    val coreHealthy: Boolean
        get() = accessibilityEnabled && usageStatsGranted && overlayGranted && batteryUnrestricted
}

sealed interface InterceptionDecision {
    data object Allow : InterceptionDecision

    data class BounceSettingsTamper(
        val reason: String
    ) : InterceptionDecision

    data class BlockMorningBibleGate(
        val appName: String,
        val targetMinutes: Int,
        val completedMinutes: Int,
        val biblePackage: String,
        val bibleAppName: String
    ) : InterceptionDecision

    data class BlockHardBlackout(
        val appName: String,
        val scheduleLabel: String,
        val kind: BlackoutKind,
        val endsAtMinuteOfDay: Int,
        val allowRoomAnchorOverride: Boolean
    ) : InterceptionDecision

    data class KillSurgicalFeed(
        val appName: String,
        val feedKind: SurgicalFeedKind
    ) : InterceptionDecision

    data class BlockBrowserLoophole(
        val domain: String,
        val browserPackage: String
    ) : InterceptionDecision

    data class ShowBudgetExhausted(
        val appName: String,
        val usedMinutes: Int,
        val budgetMinutes: Int
    ) : InterceptionDecision

    data class ShowMindfulPause(
        val packageName: String,
        val appName: String,
        val pauseSeconds: Int,
        val opensThisHour: Int,
        val remainingBudgetMinutes: Int
    ) : InterceptionDecision
}

enum class VaultActionResult {
    APPLIED_IMMEDIATELY,
    QUEUED_FOR_COOLDOWN
}

data class GuardedAppModel(
    val packageName: String,
    val displayName: String,
    val category: AppCategory,
    val isBudgeted: Boolean,
    val surgicalFeedEnabled: Boolean
)

data class BlackoutScheduleModel(
    val id: Long,
    val label: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysMask: Int,
    val isEnabled: Boolean,
    val kind: BlackoutKind
)

data class BlockedDomainModel(
    val domain: String,
    val pathPrefix: String,
    val isEnabled: Boolean
)

data class LiveActionModel(
    val id: Long,
    val title: String,
    val subtitle: String,
    val timeSlot: TimeSlot,
    val durationMinutes: Int,
    val iconKey: String,
    val isCustom: Boolean,
    val isEnabled: Boolean
)

data class ScriptureVerseModel(
    val id: Long,
    val reference: String,
    val text: String,
    val theme: VerseTheme,
    val isCustom: Boolean,
    val isFavorite: Boolean
)

data class VaultCooldownModel(
    val id: Long,
    val mutationType: VaultMutationType,
    val payloadJson: String,
    val summaryText: String,
    val requestedAtMs: Long,
    val unlocksAtMs: Long,
    val status: CooldownStatus
)
