package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentStyle
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sprintcircle_prefs")

data class ReminderSettings(
    val masterEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = 20,
    val dailyReminderMinute: Int = 0,
    val peerCompletionAlertsEnabled: Boolean = false,
    val itemRemindersEnabled: Boolean = true,
    val habitRemindersEnabled: Boolean = true,
    val weeklyReviewEnabled: Boolean = false,
    val weeklyReviewDayOfWeek: Int = 7, // Sunday (ISO 1=Mon..7=Sun)
    val weeklyReviewHour: Int = 18,
    val weeklyReviewMinute: Int = 0,
    val overdueNudgeEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val quietStartMinute: Int = 22 * 60, // 22:00
    val quietEndMinute: Int = 7 * 60,    // 07:00
    val defaultOffsets: Set<String> = setOf("TEN_MIN_BEFORE"),
    val exactAlarmBannerDismissed: Boolean = false
)

class PreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val accentKey = stringPreferencesKey("accent_style")
    private val firstRunHintKey = booleanPreferencesKey("first_run_hint_dismissed")
    private val masterReminderEnabledKey = booleanPreferencesKey("reminder_master_enabled")
    private val dailyReminderEnabledKey = booleanPreferencesKey("daily_reminder_enabled")
    private val dailyReminderHourKey = intPreferencesKey("daily_reminder_hour")
    private val dailyReminderMinuteKey = intPreferencesKey("daily_reminder_minute")
    private val peerAlertsEnabledKey = booleanPreferencesKey("peer_completion_alerts_enabled")
    private val itemRemindersEnabledKey = booleanPreferencesKey("item_reminders_enabled")
    private val habitRemindersEnabledKey = booleanPreferencesKey("habit_reminders_enabled")
    private val weeklyReviewEnabledKey = booleanPreferencesKey("weekly_review_reminder_enabled")
    private val weeklyReviewDayKey = intPreferencesKey("weekly_review_reminder_day")
    private val weeklyReviewHourKey = intPreferencesKey("weekly_review_reminder_hour")
    private val weeklyReviewMinuteKey = intPreferencesKey("weekly_review_reminder_minute")
    private val overdueNudgeEnabledKey = booleanPreferencesKey("overdue_nudge_enabled")
    private val quietHoursEnabledKey = booleanPreferencesKey("quiet_hours_enabled")
    private val quietStartMinuteKey = intPreferencesKey("quiet_start_minute")
    private val quietEndMinuteKey = intPreferencesKey("quiet_end_minute")
    private val defaultOffsetsKey = stringSetPreferencesKey("default_reminder_offsets")
    private val exactAlarmBannerDismissedKey = booleanPreferencesKey("exact_alarm_banner_dismissed")
    private val notifiedCompletionsKey = stringSetPreferencesKey("notified_peer_completions")
    private val guestModeKey = booleanPreferencesKey("guest_mode_active")

    val guestModeActive: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[guestModeKey] ?: false
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val accentStyle: Flow<AccentStyle> = context.dataStore.data.map { prefs ->
        val raw = prefs[accentKey]
        AccentStyle.entries.firstOrNull { it.name == raw } ?: AccentStyle.LIQUID_PINK_RED
    }

    val firstRunHintDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[firstRunHintKey] ?: false
    }

    val reminderSettings: Flow<ReminderSettings> = context.dataStore.data.map { prefs ->
        ReminderSettings(
            masterEnabled = prefs[masterReminderEnabledKey] ?: true,
            dailyReminderEnabled = prefs[dailyReminderEnabledKey] ?: false,
            dailyReminderHour = (prefs[dailyReminderHourKey] ?: 20).coerceIn(0, 23),
            dailyReminderMinute = (prefs[dailyReminderMinuteKey] ?: 0).coerceIn(0, 59),
            peerCompletionAlertsEnabled = prefs[peerAlertsEnabledKey] ?: false,
            itemRemindersEnabled = prefs[itemRemindersEnabledKey] ?: true,
            habitRemindersEnabled = prefs[habitRemindersEnabledKey] ?: true,
            weeklyReviewEnabled = prefs[weeklyReviewEnabledKey] ?: false,
            weeklyReviewDayOfWeek = (prefs[weeklyReviewDayKey] ?: 7).coerceIn(1, 7),
            weeklyReviewHour = (prefs[weeklyReviewHourKey] ?: 18).coerceIn(0, 23),
            weeklyReviewMinute = (prefs[weeklyReviewMinuteKey] ?: 0).coerceIn(0, 59),
            overdueNudgeEnabled = prefs[overdueNudgeEnabledKey] ?: true,
            quietHoursEnabled = prefs[quietHoursEnabledKey] ?: true,
            quietStartMinute = (prefs[quietStartMinuteKey] ?: (22 * 60)).coerceIn(0, 1439),
            quietEndMinute = (prefs[quietEndMinuteKey] ?: (7 * 60)).coerceIn(0, 1439),
            defaultOffsets = prefs[defaultOffsetsKey] ?: setOf("TEN_MIN_BEFORE"),
            exactAlarmBannerDismissed = prefs[exactAlarmBannerDismissedKey] ?: false
        )
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { it[guestModeKey] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setAccentStyle(style: AccentStyle) {
        context.dataStore.edit { it[accentKey] = style.name }
    }

    suspend fun dismissFirstRunHint() {
        context.dataStore.edit { it[firstRunHintKey] = true }
    }

    suspend fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[dailyReminderEnabledKey] = enabled
            prefs[dailyReminderHourKey] = hour.coerceIn(0, 23)
            prefs[dailyReminderMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setPeerCompletionAlerts(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[peerAlertsEnabledKey] = enabled
        }
    }

    suspend fun updateReminderSettings(transform: (ReminderSettings) -> ReminderSettings) {
        context.dataStore.edit { prefs ->
            val current = ReminderSettings(
                masterEnabled = prefs[masterReminderEnabledKey] ?: true,
                dailyReminderEnabled = prefs[dailyReminderEnabledKey] ?: false,
                dailyReminderHour = (prefs[dailyReminderHourKey] ?: 20).coerceIn(0, 23),
                dailyReminderMinute = (prefs[dailyReminderMinuteKey] ?: 0).coerceIn(0, 59),
                peerCompletionAlertsEnabled = prefs[peerAlertsEnabledKey] ?: false,
                itemRemindersEnabled = prefs[itemRemindersEnabledKey] ?: true,
                habitRemindersEnabled = prefs[habitRemindersEnabledKey] ?: true,
                weeklyReviewEnabled = prefs[weeklyReviewEnabledKey] ?: false,
                weeklyReviewDayOfWeek = (prefs[weeklyReviewDayKey] ?: 7).coerceIn(1, 7),
                weeklyReviewHour = (prefs[weeklyReviewHourKey] ?: 18).coerceIn(0, 23),
                weeklyReviewMinute = (prefs[weeklyReviewMinuteKey] ?: 0).coerceIn(0, 59),
                overdueNudgeEnabled = prefs[overdueNudgeEnabledKey] ?: true,
                quietHoursEnabled = prefs[quietHoursEnabledKey] ?: true,
                quietStartMinute = (prefs[quietStartMinuteKey] ?: (22 * 60)).coerceIn(0, 1439),
                quietEndMinute = (prefs[quietEndMinuteKey] ?: (7 * 60)).coerceIn(0, 1439),
                defaultOffsets = prefs[defaultOffsetsKey] ?: setOf("TEN_MIN_BEFORE"),
                exactAlarmBannerDismissed = prefs[exactAlarmBannerDismissedKey] ?: false
            )
            val next = transform(current)
            prefs[masterReminderEnabledKey] = next.masterEnabled
            prefs[dailyReminderEnabledKey] = next.dailyReminderEnabled
            prefs[dailyReminderHourKey] = next.dailyReminderHour.coerceIn(0, 23)
            prefs[dailyReminderMinuteKey] = next.dailyReminderMinute.coerceIn(0, 59)
            prefs[peerAlertsEnabledKey] = next.peerCompletionAlertsEnabled
            prefs[itemRemindersEnabledKey] = next.itemRemindersEnabled
            prefs[habitRemindersEnabledKey] = next.habitRemindersEnabled
            prefs[weeklyReviewEnabledKey] = next.weeklyReviewEnabled
            prefs[weeklyReviewDayKey] = next.weeklyReviewDayOfWeek.coerceIn(1, 7)
            prefs[weeklyReviewHourKey] = next.weeklyReviewHour.coerceIn(0, 23)
            prefs[weeklyReviewMinuteKey] = next.weeklyReviewMinute.coerceIn(0, 59)
            prefs[overdueNudgeEnabledKey] = next.overdueNudgeEnabled
            prefs[quietHoursEnabledKey] = next.quietHoursEnabled
            prefs[quietStartMinuteKey] = next.quietStartMinute.coerceIn(0, 1439)
            prefs[quietEndMinuteKey] = next.quietEndMinute.coerceIn(0, 1439)
            prefs[defaultOffsetsKey] = next.defaultOffsets
            prefs[exactAlarmBannerDismissedKey] = next.exactAlarmBannerDismissed
        }
    }

    suspend fun getReminderSettingsNow(): ReminderSettings = reminderSettings.first()

    suspend fun getNotifiedCompletionKeys(): Set<String> =
        context.dataStore.data.first()[notifiedCompletionsKey] ?: emptySet()

    suspend fun markCompletionNotified(key: String, todayIso: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[notifiedCompletionsKey] ?: emptySet()
            // Prune entries from previous days so DataStore stays tiny
            val pruned = current.filter { it.startsWith("$todayIso:") }.toMutableSet()
            pruned.add(key)
            prefs[notifiedCompletionsKey] = pruned
        }
    }
}
