package app.live.sanctuary.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.live.sanctuary.domain.LivePreferences
import app.live.sanctuary.domain.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.liveSanctuaryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "live_sanctuary_prefs"
)

class LivePreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.liveSanctuaryDataStore)

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val BASELINE_DAILY_MINUTES = intPreferencesKey("baseline_daily_minutes")
        val DETOX_RAMP_ENABLED = booleanPreferencesKey("detox_ramp_enabled")
        val RAMP_START_DATE_KEY = stringPreferencesKey("ramp_start_date_key")
        val WEEKLY_BUDGETS_CSV = stringPreferencesKey("weekly_budgets_csv")
        val MANUAL_DAILY_BUDGET_MINUTES = intPreferencesKey("manual_daily_budget_minutes")
        val BASE_PAUSE_SECONDS = intPreferencesKey("base_pause_seconds")
        val BROWSER_GUARD_ENABLED = booleanPreferencesKey("browser_guard_enabled")
        val MORNING_BIBLE_GATE_ENABLED = booleanPreferencesKey("morning_bible_gate_enabled")
        val MORNING_BIBLE_TARGET_MINUTES = intPreferencesKey("morning_bible_target_minutes")
        val MORNING_GATE_START_MINUTE = intPreferencesKey("morning_gate_start_minute")
        val MORNING_GATE_END_MINUTE = intPreferencesKey("morning_gate_end_minute")
        val EVENING_WIND_DOWN_MINUTE = intPreferencesKey("evening_wind_down_minute")
        val SELECTED_BIBLE_PACKAGE = stringPreferencesKey("selected_bible_package")
        val SELECTED_BIBLE_APP_NAME = stringPreferencesKey("selected_bible_app_name")
        val VAULT_ARMED = booleanPreferencesKey("vault_armed")
        val SETTINGS_SHIELD_ENABLED = booleanPreferencesKey("settings_shield_enabled")
        val COOLDOWN_HOURS = intPreferencesKey("cooldown_hours")
        val ROOM_ANCHOR_ENABLED = booleanPreferencesKey("room_anchor_enabled")
        val BIBLE_BOOKMARK_ENABLED = booleanPreferencesKey("bible_bookmark_enabled")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val DISABLED_SURGICAL_FEEDS = stringSetPreferencesKey("disabled_surgical_feeds")
    }

    val preferencesFlow: Flow<LivePreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapFromPreferences(prefs) }

    suspend fun getCurrent(): LivePreferences = preferencesFlow.first()

    suspend fun update(transform: (LivePreferences) -> LivePreferences): LivePreferences {
        var result = LivePreferences()
        dataStore.edit { mutable ->
            val current = mapFromPreferences(mutable)
            val updated = transform(current)
            writeToPreferences(mutable, updated)
            result = updated
        }
        return result
    }

    suspend fun replaceAll(newPrefs: LivePreferences) {
        dataStore.edit { mutable ->
            writeToPreferences(mutable, newPrefs)
        }
    }

    private fun mapFromPreferences(prefs: Preferences): LivePreferences {
        val defaults = LivePreferences()
        val parsedWeekly = prefs[Keys.WEEKLY_BUDGETS_CSV]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it > 0 }
            ?.takeIf { it.isNotEmpty() }
            ?: defaults.weeklyBudgetsMinutes

        val theme = prefs[Keys.THEME_PREFERENCE]
            ?.let { raw -> runCatching { ThemePreference.valueOf(raw) }.getOrNull() }
            ?: defaults.themePreference

        return LivePreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
            baselineDailyMinutes = prefs[Keys.BASELINE_DAILY_MINUTES] ?: defaults.baselineDailyMinutes,
            detoxRampEnabled = prefs[Keys.DETOX_RAMP_ENABLED] ?: defaults.detoxRampEnabled,
            rampStartDateKey = prefs[Keys.RAMP_START_DATE_KEY] ?: defaults.rampStartDateKey,
            weeklyBudgetsMinutes = parsedWeekly,
            manualDailyBudgetMinutes = prefs[Keys.MANUAL_DAILY_BUDGET_MINUTES] ?: defaults.manualDailyBudgetMinutes,
            basePauseSeconds = prefs[Keys.BASE_PAUSE_SECONDS] ?: defaults.basePauseSeconds,
            browserGuardEnabled = prefs[Keys.BROWSER_GUARD_ENABLED] ?: defaults.browserGuardEnabled,
            morningBibleGateEnabled = prefs[Keys.MORNING_BIBLE_GATE_ENABLED] ?: defaults.morningBibleGateEnabled,
            morningBibleTargetMinutes = prefs[Keys.MORNING_BIBLE_TARGET_MINUTES] ?: defaults.morningBibleTargetMinutes,
            morningGateStartMinute = prefs[Keys.MORNING_GATE_START_MINUTE] ?: defaults.morningGateStartMinute,
            morningGateEndMinute = prefs[Keys.MORNING_GATE_END_MINUTE] ?: defaults.morningGateEndMinute,
            eveningWindDownMinute = prefs[Keys.EVENING_WIND_DOWN_MINUTE] ?: defaults.eveningWindDownMinute,
            selectedBiblePackage = prefs[Keys.SELECTED_BIBLE_PACKAGE] ?: defaults.selectedBiblePackage,
            selectedBibleAppName = prefs[Keys.SELECTED_BIBLE_APP_NAME] ?: defaults.selectedBibleAppName,
            vaultArmed = prefs[Keys.VAULT_ARMED] ?: defaults.vaultArmed,
            settingsShieldEnabled = prefs[Keys.SETTINGS_SHIELD_ENABLED] ?: defaults.settingsShieldEnabled,
            cooldownHours = prefs[Keys.COOLDOWN_HOURS] ?: defaults.cooldownHours,
            roomAnchorEnabled = prefs[Keys.ROOM_ANCHOR_ENABLED] ?: defaults.roomAnchorEnabled,
            bibleBookmarkEnabled = prefs[Keys.BIBLE_BOOKMARK_ENABLED] ?: defaults.bibleBookmarkEnabled,
            themePreference = theme,
            disabledSurgicalFeeds = prefs[Keys.DISABLED_SURGICAL_FEEDS] ?: defaults.disabledSurgicalFeeds
        )
    }

    private fun writeToPreferences(mutable: MutablePreferences, value: LivePreferences) {
        mutable[Keys.ONBOARDING_COMPLETED] = value.onboardingCompleted
        mutable[Keys.BASELINE_DAILY_MINUTES] = value.baselineDailyMinutes.coerceIn(15, 1440)
        mutable[Keys.DETOX_RAMP_ENABLED] = value.detoxRampEnabled
        mutable[Keys.RAMP_START_DATE_KEY] = value.rampStartDateKey
        mutable[Keys.WEEKLY_BUDGETS_CSV] = value.weeklyBudgetsMinutes
            .filter { it > 0 }
            .ifEmpty { LivePreferences().weeklyBudgetsMinutes }
            .joinToString(",")
        mutable[Keys.MANUAL_DAILY_BUDGET_MINUTES] = value.manualDailyBudgetMinutes.coerceIn(5, 720)
        mutable[Keys.BASE_PAUSE_SECONDS] = value.basePauseSeconds.coerceIn(3, 45)
        mutable[Keys.BROWSER_GUARD_ENABLED] = value.browserGuardEnabled
        mutable[Keys.MORNING_BIBLE_GATE_ENABLED] = value.morningBibleGateEnabled
        mutable[Keys.MORNING_BIBLE_TARGET_MINUTES] = value.morningBibleTargetMinutes.coerceIn(1, 60)
        mutable[Keys.MORNING_GATE_START_MINUTE] = value.morningGateStartMinute.coerceIn(0, 1439)
        mutable[Keys.MORNING_GATE_END_MINUTE] = value.morningGateEndMinute.coerceIn(0, 1439)
        mutable[Keys.EVENING_WIND_DOWN_MINUTE] = value.eveningWindDownMinute.coerceIn(0, 1439)
        mutable[Keys.SELECTED_BIBLE_PACKAGE] = value.selectedBiblePackage
        mutable[Keys.SELECTED_BIBLE_APP_NAME] = value.selectedBibleAppName
        mutable[Keys.VAULT_ARMED] = value.vaultArmed
        mutable[Keys.SETTINGS_SHIELD_ENABLED] = value.settingsShieldEnabled
        mutable[Keys.COOLDOWN_HOURS] = value.cooldownHours.coerceIn(1, 168)
        mutable[Keys.ROOM_ANCHOR_ENABLED] = value.roomAnchorEnabled
        mutable[Keys.BIBLE_BOOKMARK_ENABLED] = value.bibleBookmarkEnabled
        mutable[Keys.THEME_PREFERENCE] = value.themePreference.name
        mutable[Keys.DISABLED_SURGICAL_FEEDS] = value.disabledSurgicalFeeds
    }
}
