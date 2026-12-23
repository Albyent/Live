package app.live.sanctuary.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.live.sanctuary.domain.AppCategory
import app.live.sanctuary.domain.BibleRitualMethod
import app.live.sanctuary.domain.BlackoutKind
import app.live.sanctuary.domain.BlackoutScheduleModel
import app.live.sanctuary.domain.BlockedDomainModel
import app.live.sanctuary.domain.CooldownStatus
import app.live.sanctuary.domain.GuardedAppModel
import app.live.sanctuary.domain.LiveActionModel
import app.live.sanctuary.domain.ReclaimedLifeCalculator
import app.live.sanctuary.domain.ScriptureVerseModel
import app.live.sanctuary.domain.TimeSlot
import app.live.sanctuary.domain.VaultCooldownModel
import app.live.sanctuary.domain.VaultMutationType
import app.live.sanctuary.domain.VerseTheme

@Entity(tableName = "guarded_apps")
data class GuardedAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val category: AppCategory,
    val isBudgeted: Boolean,
    val surgicalFeedEnabled: Boolean
) {
    fun toDomain(): GuardedAppModel = GuardedAppModel(
        packageName = packageName,
        displayName = displayName,
        category = category,
        isBudgeted = isBudgeted,
        surgicalFeedEnabled = surgicalFeedEnabled
    )
}

fun GuardedAppModel.toEntity(): GuardedAppEntity = GuardedAppEntity(
    packageName = packageName,
    displayName = displayName,
    category = category,
    isBudgeted = isBudgeted,
    surgicalFeedEnabled = surgicalFeedEnabled
)

@Entity(tableName = "blackout_schedules")
data class BlackoutScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysMask: Int,
    val isEnabled: Boolean,
    val kind: BlackoutKind
) {
    fun toDomain(): BlackoutScheduleModel = BlackoutScheduleModel(
        id = id,
        label = label,
        startMinuteOfDay = startMinuteOfDay,
        endMinuteOfDay = endMinuteOfDay,
        daysMask = daysMask,
        isEnabled = isEnabled,
        kind = kind
    )
}

fun BlackoutScheduleModel.toEntity(): BlackoutScheduleEntity = BlackoutScheduleEntity(
    id = id,
    label = label,
    startMinuteOfDay = startMinuteOfDay,
    endMinuteOfDay = endMinuteOfDay,
    daysMask = daysMask,
    isEnabled = isEnabled,
    kind = kind
)

@Entity(
    tableName = "blocked_domains",
    primaryKeys = ["domain", "pathPrefix"]
)
data class BlockedDomainEntity(
    val domain: String,
    val pathPrefix: String,
    val isEnabled: Boolean
) {
    fun toDomain(): BlockedDomainModel = BlockedDomainModel(
        domain = domain,
        pathPrefix = pathPrefix,
        isEnabled = isEnabled
    )
}

fun BlockedDomainModel.toEntity(): BlockedDomainEntity = BlockedDomainEntity(
    domain = domain.trim().lowercase(),
    pathPrefix = pathPrefix.trim(),
    isEnabled = isEnabled
)

@Entity(
    tableName = "usage_sessions",
    indices = [Index(value = ["dateKey"]), Index(value = ["packageName"])]
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val packageName: String,
    val startedAtMs: Long,
    val durationSeconds: Int,
    val wasMicroSession: Boolean = true
)

data class DailyUsageTotalRow(
    val dateKey: String,
    val totalSeconds: Int
)

@Entity(
    tableName = "redirect_wins",
    indices = [Index(value = ["dateKey"])]
)
data class RedirectWinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val timestampMs: Long,
    val triggerPackage: String,
    val chosenActionTitle: String,
    val estimatedSavedMinutes: Int = 15
)

@Entity(
    tableName = "bible_ritual_logs",
    indices = [Index(value = ["dateKey"])]
)
data class BibleRitualLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val isMorning: Boolean,
    val method: BibleRitualMethod,
    val durationMinutes: Int,
    val completed: Boolean,
    val completedAtMs: Long,
    @ColumnInfo(defaultValue = "")
    val reflectionNote: String = ""
) {
    fun toCalculatorEntry(): ReclaimedLifeCalculator.BibleRitualEntry =
        ReclaimedLifeCalculator.BibleRitualEntry(
            dateKey = dateKey,
            isMorning = isMorning,
            durationMinutes = durationMinutes,
            completed = completed
        )
}

@Entity(tableName = "live_actions")
data class LiveActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subtitle: String,
    val timeSlot: TimeSlot,
    val durationMinutes: Int,
    val iconKey: String,
    val isCustom: Boolean,
    val isEnabled: Boolean
) {
    fun toDomain(): LiveActionModel = LiveActionModel(
        id = id,
        title = title,
        subtitle = subtitle,
        timeSlot = timeSlot,
        durationMinutes = durationMinutes,
        iconKey = iconKey,
        isCustom = isCustom,
        isEnabled = isEnabled
    )
}

fun LiveActionModel.toEntity(): LiveActionEntity = LiveActionEntity(
    id = id,
    title = title,
    subtitle = subtitle,
    timeSlot = timeSlot,
    durationMinutes = durationMinutes,
    iconKey = iconKey,
    isCustom = isCustom,
    isEnabled = isEnabled
)

@Entity(tableName = "scripture_verses")
data class ScriptureVerseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val reference: String,
    val text: String,
    val theme: VerseTheme,
    val isCustom: Boolean,
    val isFavorite: Boolean
) {
    fun toDomain(): ScriptureVerseModel = ScriptureVerseModel(
        id = id,
        reference = reference,
        text = text,
        theme = theme,
        isCustom = isCustom,
        isFavorite = isFavorite
    )
}

fun ScriptureVerseModel.toEntity(): ScriptureVerseEntity = ScriptureVerseEntity(
    id = id,
    reference = reference,
    text = text,
    theme = theme,
    isCustom = isCustom,
    isFavorite = isFavorite
)

@Entity(
    tableName = "vault_cooldowns",
    indices = [Index(value = ["status"])]
)
data class VaultCooldownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mutationType: VaultMutationType,
    val payloadJson: String,
    val summaryText: String,
    val requestedAtMs: Long,
    val unlocksAtMs: Long,
    val status: CooldownStatus
) {
    fun toDomain(): VaultCooldownModel = VaultCooldownModel(
        id = id,
        mutationType = mutationType,
        payloadJson = payloadJson,
        summaryText = summaryText,
        requestedAtMs = requestedAtMs,
        unlocksAtMs = unlocksAtMs,
        status = status
    )
}

fun VaultCooldownModel.toEntity(): VaultCooldownEntity = VaultCooldownEntity(
    id = id,
    mutationType = mutationType,
    payloadJson = payloadJson,
    summaryText = summaryText,
    requestedAtMs = requestedAtMs,
    unlocksAtMs = unlocksAtMs,
    status = status
)
