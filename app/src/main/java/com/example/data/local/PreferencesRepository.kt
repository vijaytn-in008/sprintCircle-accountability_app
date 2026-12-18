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
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = 20,
    val dailyReminderMinute: Int = 0,
    val peerCompletionAlertsEnabled: Boolean = false
)

class PreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val accentKey = stringPreferencesKey("accent_style")
    private val firstRunHintKey = booleanPreferencesKey("first_run_hint_dismissed")
    private val dailyReminderEnabledKey = booleanPreferencesKey("daily_reminder_enabled")
    private val dailyReminderHourKey = intPreferencesKey("daily_reminder_hour")
    private val dailyReminderMinuteKey = intPreferencesKey("daily_reminder_minute")
    private val peerAlertsEnabledKey = booleanPreferencesKey("peer_completion_alerts_enabled")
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
            dailyReminderEnabled = prefs[dailyReminderEnabledKey] ?: false,
            dailyReminderHour = (prefs[dailyReminderHourKey] ?: 20).coerceIn(0, 23),
            dailyReminderMinute = (prefs[dailyReminderMinuteKey] ?: 0).coerceIn(0, 59),
            peerCompletionAlertsEnabled = prefs[peerAlertsEnabledKey] ?: false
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
