package com.example.data.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AppConfig
import com.example.MainActivity
import com.example.R
import com.example.data.local.ReminderSettings
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalTodo
import com.example.data.model.ReminderItemType
import com.example.data.model.ReminderOffset
import com.example.data.model.ReminderScheduleMath
import com.example.data.model.ScheduleEvent
import com.example.data.model.ScheduledReminderTrigger
import com.example.data.model.SprintDateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

private const val TAG = "ReminderEngine"

object ReminderEngine {
    const val ACTION_TRIGGER_REMINDER = "com.vijaymano.sprintcircle.ACTION_TRIGGER_REMINDER"
    const val ACTION_MARK_DONE = "com.vijaymano.sprintcircle.ACTION_MARK_DONE"
    const val ACTION_SNOOZE_10M = "com.vijaymano.sprintcircle.ACTION_SNOOZE_10M"
    const val ACTION_SNOOZE_1H = "com.vijaymano.sprintcircle.ACTION_SNOOZE_1H"
    const val ACTION_SNOOZE_TOMORROW = "com.vijaymano.sprintcircle.ACTION_SNOOZE_TOMORROW"

    const val EXTRA_ITEM_TYPE = "reminder_item_type"
    const val EXTRA_ITEM_ID = "reminder_item_id"
    const val EXTRA_NOTIFICATION_ID = "reminder_notif_id"
    const val EXTRA_OPEN_TAB = "reminder_open_tab"

    const val CHANNEL_ITEMS = "sprintcircle_item_reminders"
    const val CHANNEL_HABITS = "sprintcircle_habit_reminders"
    const val CHANNEL_WEEKLY_REVIEW = "sprintcircle_weekly_review"
    const val CHANNEL_OVERDUE = "sprintcircle_overdue_nudge"

    private const val REFILL_WORK_NAME = "sprintcircle_reminder_window_refill"

    fun ensureAllChannels(context: Context) {
        // Keep existing channels intact
        SprintCircleNotificationChannels.ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val extras = listOf(
            NotificationChannel(CHANNEL_ITEMS, "Task, block & goal reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Scheduled reminders for tasks, schedule blocks, and goals."
            },
            NotificationChannel(CHANNEL_HABITS, "Habit daily reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Daily habit nudges (automatically skipped if already ticked)."
            },
            NotificationChannel(CHANNEL_WEEKLY_REVIEW, "Weekly review & alignment", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Weekly reminder to review your progress and identity alignment."
            },
            NotificationChannel(CHANNEL_OVERDUE, "Overdue task nudge", NotificationManager.IMPORTANCE_LOW).apply {
                description = "One gentle daily nudge when a task is overdue."
            }
        )
        extras.forEach { manager.createNotificationChannel(it) }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }

    /**
     * Builds the rolling 7-day window of triggers, updates the local ID-only cache,
     * cancels stale alarms, and schedules up to [ReminderScheduleMath.MAX_OS_ALARMS_WINDOW].
     * Returns true if exact alarms were permitted, false if fell back to inexact.
     */
    fun syncSchedule(
        context: Context,
        settings: ReminderSettings,
        habits: List<PersonalHabit>,
        doneHabitIdsToday: Set<String>,
        todos: List<PersonalTodo>,
        events: List<ScheduleEvent>,
        goals: List<PersonalGoal>,
        checkedInToday: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!AppConfig.ENABLE_ENHANCED_REMINDERS) return true
        ensureAllChannels(context)
        val cache = ReminderCacheStore(context)
        val todayIso = SprintDateUtils.todayIso()
        if (checkedInToday) cache.setCheckedInToday(todayIso)
        cache.saveSnapshot(
            masterEnabled = settings.masterEnabled,
            itemEnabled = settings.itemRemindersEnabled,
            habitEnabled = settings.habitRemindersEnabled,
            checkInEnabled = settings.dailyReminderEnabled,
            checkInHour = settings.dailyReminderHour,
            checkInMinute = settings.dailyReminderMinute,
            weeklyEnabled = settings.weeklyReviewEnabled,
            weeklyDay = settings.weeklyReviewDayOfWeek,
            weeklyHour = settings.weeklyReviewHour,
            weeklyMinute = settings.weeklyReviewMinute,
            overdueEnabled = settings.overdueNudgeEnabled,
            quietEnabled = settings.quietHoursEnabled,
            quietStart = settings.quietStartMinute,
            quietEnd = settings.quietEndMinute
        )

        val previousTriggers = cache.getScheduledTriggers()
        cancelTriggers(context, previousTriggers)

        if (!settings.masterEnabled) {
            cache.saveScheduledTriggers(emptyList())
            cache.saveItems(emptyMap())
            return canScheduleExactAlarms(context)
        }

        val items = mutableMapOf<String, CachedReminderItem>()
        val triggers = mutableListOf<ScheduledReminderTrigger>()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val nowZdt = Instant.ofEpochMilli(nowMs).atZone(zone)

        fun addTrigger(
            triggerId: String,
            type: ReminderItemType,
            itemId: String,
            rawTime: ZonedDateTime,
            bypassQuiet: Boolean
        ) {
            val adjusted = ReminderScheduleMath.applyQuietHours(
                trigger = rawTime,
                quietHoursEnabled = settings.quietHoursEnabled,
                quietStartMinute = settings.quietStartMinute,
                quietEndMinute = settings.quietEndMinute,
                bypassQuietHours = bypassQuiet
            )
            val epoch = adjusted.toInstant().toEpochMilli()
            if (epoch > nowMs + 5_000L) {
                triggers.add(
                    ScheduledReminderTrigger(
                        triggerId = triggerId,
                        requestCode = ReminderScheduleMath.requestCodeFor(triggerId),
                        itemType = type,
                        itemId = itemId,
                        triggerEpochMs = epoch,
                        bypassQuietHours = bypassQuiet
                    )
                )
            }
        }

        // 1. Habit daily reminders (skip today if already ticked)
        if (settings.habitRemindersEnabled) {
            habits.filter { !it.archived && it.reminders?.enabled == true }.forEach { h ->
                val cfg = h.reminders!!
                val hour = cfg.customHour ?: 9
                val minute = cfg.customMinute ?: 0
                val isDoneToday = h.id in doneHabitIdsToday
                items[ReminderCacheStore.itemKey(ReminderItemType.HABIT, h.id)] = CachedReminderItem(
                    itemType = ReminderItemType.HABIT,
                    itemId = h.id,
                    title = h.name,
                    subtitle = if (h.target.isNotBlank()) "Target: ${h.target}" else "Daily habit check-in",
                    deepLinkTab = "TODAY",
                    completed = isDoneToday,
                    bypassQuietHours = cfg.bypassQuietHours
                )
                val dates = ReminderScheduleMath.upcomingDatesForRecurrence(
                    h.repeatType, h.repeatDays, null, today, ReminderScheduleMath.WINDOW_DAYS
                )
                dates.forEach { d ->
                    if (d == today && isDoneToday) return@forEach
                    val zdt = ReminderScheduleMath.computeOffsetTrigger(d, hour, minute, ReminderOffset.AT_TIME, zone)
                    addTrigger("habit:${h.id}:$d", ReminderItemType.HABIT, h.id, zdt, cfg.bypassQuietHours)
                }
            }
        }

        // 2. Item reminders: Tasks, Schedule Blocks, Goals
        if (settings.itemRemindersEnabled) {
            todos.filter { !it.done && it.reminders?.enabled == true }.forEach { t ->
                val cfg = t.reminders!!
                val hour = cfg.customHour ?: 9
                val minute = cfg.customMinute ?: 0
                val offsets = cfg.parsedOffsets().ifEmpty { listOf(ReminderOffset.AT_TIME) }
                items[ReminderCacheStore.itemKey(ReminderItemType.ITEM, "todo_${t.id}")] = CachedReminderItem(
                    itemType = ReminderItemType.ITEM,
                    itemId = "todo_${t.id}",
                    title = t.title,
                    subtitle = t.dueDate?.let { "Task due $it" } ?: "Personal task",
                    deepLinkTab = "PLAN",
                    completed = t.done,
                    bypassQuietHours = cfg.bypassQuietHours
                )
                val dates = ReminderScheduleMath.upcomingDatesForRecurrence(
                    t.repeatType, t.repeatDays, t.dueDate, today, ReminderScheduleMath.WINDOW_DAYS
                )
                dates.forEach { d ->
                    offsets.forEach { off ->
                        val zdt = ReminderScheduleMath.computeOffsetTrigger(d, hour, minute, off, zone)
                        addTrigger("todo:${t.id}:$d:${off.name}", ReminderItemType.ITEM, "todo_${t.id}", zdt, cfg.bypassQuietHours)
                    }
                }
            }

            events.filter { it.reminders?.enabled == true }.forEach { ev ->
                val cfg = ev.reminders!!
                val hour = ev.startMinute / 60
                val minute = ev.startMinute % 60
                val offsets = cfg.parsedOffsets().ifEmpty { listOf(ReminderOffset.TEN_MIN_BEFORE) }
                items[ReminderCacheStore.itemKey(ReminderItemType.ITEM, "evt_${ev.id}")] = CachedReminderItem(
                    itemType = ReminderItemType.ITEM,
                    itemId = "evt_${ev.id}",
                    title = ev.title,
                    subtitle = String.format("Scheduled %02d:%02d", hour, minute),
                    deepLinkTab = "PLAN",
                    completed = false,
                    bypassQuietHours = cfg.bypassQuietHours
                )
                val dates = ReminderScheduleMath.upcomingDatesForRecurrence(
                    ev.repeatType, ev.repeatDays, ev.date, today, ReminderScheduleMath.WINDOW_DAYS
                )
                dates.forEach { d ->
                    offsets.forEach { off ->
                        val zdt = ReminderScheduleMath.computeOffsetTrigger(d, hour, minute, off, zone)
                        addTrigger("evt:${ev.id}:$d:${off.name}", ReminderItemType.ITEM, "evt_${ev.id}", zdt, cfg.bypassQuietHours)
                    }
                }
            }

            goals.filter { it.effectiveProgress() < 100 }.forEach { g ->
                val cfg = g.effectiveReminders()
                val dueIso = g.effectiveTargetDate() ?: return@forEach
                if (!cfg.enabled) return@forEach
                val dueDate = SprintDateUtils.parseOrNull(dueIso) ?: return@forEach
                val hour = cfg.customHour ?: 9
                val minute = cfg.customMinute ?: 0
                val offsets = cfg.parsedOffsets().ifEmpty { listOf(ReminderOffset.ONE_DAY_BEFORE) }
                items[ReminderCacheStore.itemKey(ReminderItemType.ITEM, "goal_${g.id}")] = CachedReminderItem(
                    itemType = ReminderItemType.ITEM,
                    itemId = "goal_${g.id}",
                    title = g.title,
                    subtitle = if (g.actionStep.isNotBlank()) "Next: ${g.actionStep}" else "Goal due $dueIso",
                    deepLinkTab = "GOALS",
                    completed = false,
                    bypassQuietHours = cfg.bypassQuietHours
                )
                offsets.forEach { off ->
                    val zdt = ReminderScheduleMath.computeOffsetTrigger(dueDate, hour, minute, off, zone)
                    addTrigger("goal:${g.id}:$dueIso:${off.name}", ReminderItemType.ITEM, "goal_${g.id}", zdt, cfg.bypassQuietHours)
                }
            }
        }

        // 3. Evening check-in reminder (skip today if already checked in)
        if (settings.dailyReminderEnabled) {
            items[ReminderCacheStore.itemKey(ReminderItemType.CHECK_IN, "daily")] = CachedReminderItem(
                itemType = ReminderItemType.CHECK_IN,
                itemId = "daily",
                title = "Time for your daily check-in",
                subtitle = "Log today's habits in SprintCircle — takes 15 seconds.",
                deepLinkTab = "TODAY",
                completed = checkedInToday
            )
            for (i in 0L until ReminderScheduleMath.WINDOW_DAYS) {
                val d = today.plusDays(i)
                if (i == 0L && checkedInToday) continue
                val zdt = ReminderScheduleMath.computeOffsetTrigger(
                    d, settings.dailyReminderHour, settings.dailyReminderMinute, ReminderOffset.AT_TIME, zone
                )
                addTrigger("checkin:$d", ReminderItemType.CHECK_IN, "daily", zdt, false)
            }
        }

        // 4. Weekly review & identity alignment reminder
        if (settings.weeklyReviewEnabled) {
            items[ReminderCacheStore.itemKey(ReminderItemType.WEEKLY_REVIEW, "weekly")] = CachedReminderItem(
                itemType = ReminderItemType.WEEKLY_REVIEW,
                itemId = "weekly",
                title = "Weekly review & identity check-in",
                subtitle = "Rate your identity alignment and pick next week's focus.",
                deepLinkTab = "GOALS"
            )
            val nextWeekly = ReminderScheduleMath.nextWeeklyTrigger(
                nowZdt, settings.weeklyReviewDayOfWeek, settings.weeklyReviewHour, settings.weeklyReviewMinute
            )
            addTrigger("weekly:${nextWeekly.toLocalDate()}", ReminderItemType.WEEKLY_REVIEW, "weekly", nextWeekly, false)
        }

        // 5. At most ONE overdue task nudge per day
        if (settings.overdueNudgeEnabled) {
            val overdue = ReminderScheduleMath.pickOverdueTask(todos, todayIso)
            if (overdue != null) {
                items[ReminderCacheStore.itemKey(ReminderItemType.OVERDUE, overdue.id)] = CachedReminderItem(
                    itemType = ReminderItemType.OVERDUE,
                    itemId = overdue.id,
                    title = "Overdue task: ${overdue.title}",
                    subtitle = "Tap Done or snooze until tomorrow morning.",
                    deepLinkTab = "PLAN",
                    completed = false
                )
                val zdt = ReminderScheduleMath.computeOffsetTrigger(today, 11, 0, ReminderOffset.AT_TIME, zone)
                addTrigger("overdue:${overdue.id}:$today", ReminderItemType.OVERDUE, overdue.id, zdt, false)
            }
        }

        // Cap total scheduled OS alarms to stay well below Android limits
        val capped = triggers
            .sortedBy { it.triggerEpochMs }
            .take(ReminderScheduleMath.MAX_OS_ALARMS_WINDOW)

        cache.saveItems(items)
        cache.saveScheduledTriggers(capped)
        val exactOk = scheduleTriggers(context, capped)
        scheduleDailyRefillWorker(context)
        return exactOk
    }

    private fun scheduleTriggers(context: Context, triggers: List<ScheduledReminderTrigger>): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val exactAllowed = canScheduleExactAlarms(context)
        triggers.forEach { t ->
            val pi = buildTriggerPendingIntent(context, t)
            runCatching {
                if (exactAllowed) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.triggerEpochMs, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.triggerEpochMs, pi)
                }
            }.onFailure {
                Log.w(TAG, "Alarm schedule failed (${t.triggerId}): ${it.message}")
            }
        }
        return exactAllowed
    }

    fun scheduleSingleAlarm(context: Context, trigger: ScheduledReminderTrigger) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildTriggerPendingIntent(context, trigger)
        val exactAllowed = canScheduleExactAlarms(context)
        runCatching {
            if (exactAllowed) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerEpochMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerEpochMs, pi)
            }
        }
    }

    fun cancelTriggers(context: Context, triggers: List<ScheduledReminderTrigger>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        triggers.forEach { t ->
            val pi = buildTriggerPendingIntent(context, t)
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun rescheduleStoredTriggers(context: Context) {
        val cache = ReminderCacheStore(context)
        val nowMs = System.currentTimeMillis()
        val future = cache.getScheduledTriggers().filter { it.triggerEpochMs > nowMs + 5_000L }
        cancelTriggers(context, cache.getScheduledTriggers())
        cache.saveScheduledTriggers(future)
        scheduleTriggers(context, future)
        scheduleDailyRefillWorker(context)
    }

    private fun buildTriggerPendingIntent(context: Context, trigger: ScheduledReminderTrigger): PendingIntent {
        // Privacy rule: Intent carries IDs only — NEVER decrypted titles or notes.
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_ITEM_TYPE, trigger.itemType.name)
            putExtra(EXTRA_ITEM_ID, trigger.itemId)
            putExtra(EXTRA_NOTIFICATION_ID, trigger.requestCode)
        }
        return PendingIntent.getBroadcast(
            context,
            trigger.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun postNotification(
        context: Context,
        itemType: ReminderItemType,
        itemId: String,
        notificationId: Int
    ) {
        if (!SprintCircleNotificationChannels.hasNotificationPermission(context)) return
        ensureAllChannels(context)
        val cache = ReminderCacheStore(context)
        val todayIso = SprintDateUtils.todayIso()
        val cached = cache.getItem(itemType, itemId)
        if (cached == null) return
        if (itemType == ReminderItemType.CHECK_IN && cache.isCheckedInToday(todayIso)) return
        if (cached.completed) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, cached.deepLinkTab)
            putExtra(EXTRA_ITEM_ID, itemId)
        }
        val openPi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicVersion = NotificationCompat.Builder(context, itemType.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Reminder")
            .setContentText("You have a SprintCircle reminder.")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val builder = NotificationCompat.Builder(context, itemType.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(cached.title)
            .setContentText(cached.subtitle.ifBlank { "Tap to open in SprintCircle" })
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setPriority(
                if (itemType == ReminderItemType.ITEM) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(openPi)

        // Action buttons: Done + Snooze 10m / 1h (offline-capable)
        val canMarkDone = itemType == ReminderItemType.HABIT ||
            itemType == ReminderItemType.OVERDUE ||
            (itemType == ReminderItemType.ITEM && itemId.startsWith("todo_"))
        if (canMarkDone) {
            builder.addAction(
                0,
                "Done",
                buildActionPendingIntent(context, ACTION_MARK_DONE, itemType, itemId, notificationId, 1)
            )
        }
        builder.addAction(
            0,
            "Snooze 10m",
            buildActionPendingIntent(context, ACTION_SNOOZE_10M, itemType, itemId, notificationId, 2)
        )
        builder.addAction(
            0,
            "1h",
            buildActionPendingIntent(context, ACTION_SNOOZE_1H, itemType, itemId, notificationId, 3)
        )
        builder.addAction(
            0,
            "Tomorrow",
            buildActionPendingIntent(context, ACTION_SNOOZE_TOMORROW, itemType, itemId, notificationId, 4)
        )

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun sendTestNotification(context: Context) {
        if (!SprintCircleNotificationChannels.hasNotificationPermission(context)) return
        ensureAllChannels(context)
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ITEMS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Reminder")
            .setContentText("You have a SprintCircle reminder.")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        val notif = NotificationCompat.Builder(context, CHANNEL_ITEMS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Test reminder")
            .setContentText("Reminders are working! Lock screen shows generic 'Reminder'.")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .setContentIntent(SprintCircleNotificationChannels.buildLaunchPendingIntent(context))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(9901, notif)
        }
    }

    private fun buildActionPendingIntent(
        context: Context,
        action: String,
        itemType: ReminderItemType,
        itemId: String,
        notifId: Int,
        salt: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ITEM_TYPE, itemType.name)
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
        }
        return PendingIntent.getBroadcast(
            context,
            ((notifId * 31) + salt) and 0x7FFFFFFF,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun scheduleDailyRefillWorker(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderWindowRefillWorker>(24, TimeUnit.HOURS)
            .build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                REFILL_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }.onFailure {
            Log.w(TAG, "Refill worker enqueue deferred: ${it.message}")
        }
    }
}

class ReminderWindowRefillWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        ReminderEngine.rescheduleStoredTriggers(applicationContext)
        return Result.success()
    }
}

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val typeRaw = intent.getStringExtra(ReminderEngine.EXTRA_ITEM_TYPE) ?: return
        val itemType = ReminderItemType.entries.firstOrNull { it.name == typeRaw } ?: return
        val itemId = intent.getStringExtra(ReminderEngine.EXTRA_ITEM_ID) ?: return
        val notifId = intent.getIntExtra(ReminderEngine.EXTRA_NOTIFICATION_ID, 1000)

        when (action) {
            ReminderEngine.ACTION_TRIGGER_REMINDER -> {
                ReminderEngine.postNotification(context, itemType, itemId, notifId)
            }
            ReminderEngine.ACTION_MARK_DONE -> {
                ReminderCacheStore(context).markCompletedLocally(
                    itemType = itemType,
                    itemId = itemId,
                    todayIso = SprintDateUtils.todayIso()
                )
                NotificationManagerCompat.from(context).cancel(notifId)
            }
            ReminderEngine.ACTION_SNOOZE_10M,
            ReminderEngine.ACTION_SNOOZE_1H,
            ReminderEngine.ACTION_SNOOZE_TOMORROW -> {
                val kind = when (action) {
                    ReminderEngine.ACTION_SNOOZE_1H -> "1H"
                    ReminderEngine.ACTION_SNOOZE_TOMORROW -> "TOMORROW"
                    else -> "10M"
                }
                val nextEpoch = ReminderScheduleMath.computeSnoozeEpochMs(
                    nowEpochMs = System.currentTimeMillis(),
                    snoozeKind = kind,
                    zone = ZoneId.systemDefault()
                )
                ReminderEngine.scheduleSingleAlarm(
                    context,
                    ScheduledReminderTrigger(
                        triggerId = "snooze:${itemType.name}:$itemId:$kind",
                        requestCode = ReminderScheduleMath.requestCodeFor("snooze:${itemType.name}:$itemId:$kind"),
                        itemType = itemType,
                        itemId = itemId,
                        triggerEpochMs = nextEpoch
                    )
                )
                NotificationManagerCompat.from(context).cancel(notifId)
            }
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                ReminderEngine.ensureAllChannels(context)
                ReminderEngine.rescheduleStoredTriggers(context)
            }
        }
    }
}
