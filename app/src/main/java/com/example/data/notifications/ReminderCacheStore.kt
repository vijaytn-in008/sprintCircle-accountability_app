package com.example.data.notifications

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.ReminderItemType
import com.example.data.model.ScheduledReminderTrigger
import org.json.JSONArray
import org.json.JSONObject

data class CachedReminderItem(
    val itemType: ReminderItemType,
    val itemId: String,
    val title: String,
    val subtitle: String,
    val deepLinkTab: String, // "TODAY" | "PLAN" | "GOALS"
    val completed: Boolean = false,
    val bypassQuietHours: Boolean = false
)

data class PendingOfflineDone(
    val itemType: ReminderItemType,
    val itemId: String,
    val completedAtIso: String
)

/**
 * Private on-device cache so AlarmManager intents carry IDs only and offline notification
 * actions (Done, Snooze, Open) work without network access or decrypted extras in OS intents.
 */
class ReminderCacheStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    fun saveItems(items: Map<String, CachedReminderItem>) = synchronized(lock) {
        val root = JSONObject()
        items.forEach { (key, item) ->
            root.put(
                key,
                JSONObject()
                    .put("itemType", item.itemType.name)
                    .put("itemId", item.itemId)
                    .put("title", item.title.take(120))
                    .put("subtitle", item.subtitle.take(160))
                    .put("deepLinkTab", item.deepLinkTab)
                    .put("completed", item.completed)
                    .put("bypassQuietHours", item.bypassQuietHours)
            )
        }
        prefs.edit().putString(KEY_ITEMS, root.toString()).commit()
    }

    fun getItem(itemType: ReminderItemType, itemId: String): CachedReminderItem? = synchronized(lock) {
        val key = itemKey(itemType, itemId)
        val raw = prefs.getString(KEY_ITEMS, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val j = root.optJSONObject(key) ?: return null
            CachedReminderItem(
                itemType = itemType,
                itemId = itemId,
                title = j.optString("title", "Reminder"),
                subtitle = j.optString("subtitle", ""),
                deepLinkTab = j.optString("deepLinkTab", "TODAY"),
                completed = j.optBoolean("completed", false),
                bypassQuietHours = j.optBoolean("bypassQuietHours", false)
            )
        }.getOrNull()
    }

    fun markCompletedLocally(itemType: ReminderItemType, itemId: String, todayIso: String) = synchronized(lock) {
        val key = itemKey(itemType, itemId)
        val raw = prefs.getString(KEY_ITEMS, null)
        if (!raw.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(raw)
                root.optJSONObject(key)?.put("completed", true)
                prefs.edit().putString(KEY_ITEMS, root.toString()).commit()
            }
        }
        val pending = readPendingDoneLocked().toMutableList()
        if (pending.none { it.itemType == itemType && it.itemId == itemId && it.completedAtIso == todayIso }) {
            pending.add(PendingOfflineDone(itemType, itemId, todayIso))
            writePendingDoneLocked(pending)
        }
    }

    fun consumePendingDone(): List<PendingOfflineDone> = synchronized(lock) {
        val list = readPendingDoneLocked()
        if (list.isNotEmpty()) {
            prefs.edit().remove(KEY_PENDING_DONE).commit()
        }
        list
    }

    fun saveScheduledTriggers(triggers: List<ScheduledReminderTrigger>) = synchronized(lock) {
        val arr = JSONArray()
        triggers.forEach { t ->
            arr.put(
                JSONObject()
                    .put("triggerId", t.triggerId)
                    .put("requestCode", t.requestCode)
                    .put("itemType", t.itemType.name)
                    .put("itemId", t.itemId)
                    .put("triggerEpochMs", t.triggerEpochMs)
                    .put("bypassQuietHours", t.bypassQuietHours)
            )
        }
        prefs.edit().putString(KEY_TRIGGERS, arr.toString()).commit()
    }

    fun getScheduledTriggers(): List<ScheduledReminderTrigger> = synchronized(lock) {
        val raw = prefs.getString(KEY_TRIGGERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val type = ReminderItemType.entries.firstOrNull { it.name == o.optString("itemType") }
                    ?: return@mapNotNull null
                ScheduledReminderTrigger(
                    triggerId = o.optString("triggerId"),
                    requestCode = o.optInt("requestCode"),
                    itemType = type,
                    itemId = o.optString("itemId"),
                    triggerEpochMs = o.optLong("triggerEpochMs"),
                    bypassQuietHours = o.optBoolean("bypassQuietHours", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun setCheckedInToday(dateIso: String) = synchronized(lock) {
        prefs.edit().putString(KEY_CHECKED_IN_DATE, dateIso).commit()
    }

    fun isCheckedInToday(dateIso: String): Boolean = synchronized(lock) {
        prefs.getString(KEY_CHECKED_IN_DATE, null) == dateIso
    }

    fun saveSnapshot(
        masterEnabled: Boolean,
        itemEnabled: Boolean,
        habitEnabled: Boolean,
        checkInEnabled: Boolean,
        checkInHour: Int,
        checkInMinute: Int,
        weeklyEnabled: Boolean,
        weeklyDay: Int,
        weeklyHour: Int,
        weeklyMinute: Int,
        overdueEnabled: Boolean,
        quietEnabled: Boolean,
        quietStart: Int,
        quietEnd: Int
    ) = synchronized(lock) {
        val j = JSONObject()
            .put("masterEnabled", masterEnabled)
            .put("itemEnabled", itemEnabled)
            .put("habitEnabled", habitEnabled)
            .put("checkInEnabled", checkInEnabled)
            .put("checkInHour", checkInHour)
            .put("checkInMinute", checkInMinute)
            .put("weeklyEnabled", weeklyEnabled)
            .put("weeklyDay", weeklyDay)
            .put("weeklyHour", weeklyHour)
            .put("weeklyMinute", weeklyMinute)
            .put("overdueEnabled", overdueEnabled)
            .put("quietEnabled", quietEnabled)
            .put("quietStart", quietStart)
            .put("quietEnd", quietEnd)
        prefs.edit().putString(KEY_SETTINGS_CACHE, j.toString()).commit()
    }

    fun getSettingsCache(): JSONObject? = synchronized(lock) {
        val raw = prefs.getString(KEY_SETTINGS_CACHE, null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun readPendingDoneLocked(): List<PendingOfflineDone> {
        val raw = prefs.getString(KEY_PENDING_DONE, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val type = ReminderItemType.entries.firstOrNull { it.name == o.optString("itemType") }
                    ?: return@mapNotNull null
                PendingOfflineDone(
                    itemType = type,
                    itemId = o.optString("itemId"),
                    completedAtIso = o.optString("completedAtIso")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writePendingDoneLocked(list: List<PendingOfflineDone>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("itemType", p.itemType.name)
                    .put("itemId", p.itemId)
                    .put("completedAtIso", p.completedAtIso)
            )
        }
        prefs.edit().putString(KEY_PENDING_DONE, arr.toString()).commit()
    }

    companion object {
        private const val PREFS_NAME = "sprintcircle_reminder_cache"
        private const val KEY_ITEMS = "items"
        private const val KEY_TRIGGERS = "triggers"
        private const val KEY_PENDING_DONE = "pending_done"
        private const val KEY_CHECKED_IN_DATE = "checked_in_date"
        private const val KEY_SETTINGS_CACHE = "settings_cache"

        fun itemKey(itemType: ReminderItemType, itemId: String) = "${itemType.name}:$itemId"
    }
}
