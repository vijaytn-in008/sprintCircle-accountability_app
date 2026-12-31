package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

// =============================================================================
// SECTION A. PERSONAL IDENTITY (ZERO-KNOWLEDGE E2EE, OWNER ONLY)
// =============================================================================

@Keep
@IgnoreExtraProperties
data class IdentityPillar(
    val id: String = "",
    val label: String = "",
    val iconName: String = "WORKOUT", // maps to AppCategory icon code (icon-only, no emojis)
    val why: String = ""
)

@Keep
@IgnoreExtraProperties
data class IdentityCheckpoint(
    val id: String = "",
    val kind: String = "CURRENT", // "CURRENT" | "DESIRED"
    val statement: String = "",
    val savedAtIso: String = "",
    val savedAtEpochMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class PersonalIdentity(
    val currentStatement: String = "",
    val patternTags: List<String> = emptyList(),
    val ifContinueText: String = "",
    val ifContinueIsAiDraft: Boolean = false,
    val desiredStatement: String = "",
    val pillars: List<IdentityPillar> = emptyList(),
    val checkpoints: List<IdentityCheckpoint> = emptyList(),
    val todayCardDismissed: Boolean = false,
    val enc: String? = null,
    val updatedAt: Timestamp? = null
) {
    fun hasAnyIdentity(): Boolean =
        currentStatement.isNotBlank() ||
            desiredStatement.isNotBlank() ||
            pillars.isNotEmpty()

    companion object {
        const val MAX_PATTERN_TAGS = 25
        const val MAX_PILLARS = 25
        const val MAX_CHECKPOINTS = 20

        /**
         * Appends a dated snapshot whenever either statement changes and caps history at [MAX_CHECKPOINTS].
         */
        fun appendCheckpointIfChanged(
            existing: List<IdentityCheckpoint>,
            kind: String,
            previousStatement: String,
            newStatement: String,
            nowIso: String = SprintDateUtils.todayIso(),
            nowEpochMs: Long = System.currentTimeMillis(),
            id: String = "cp_${kind.lowercase()}_$nowEpochMs"
        ): List<IdentityCheckpoint> {
            val trimmedNew = newStatement.trim()
            if (trimmedNew.isBlank() || trimmedNew == previousStatement.trim()) {
                return existing.takeLast(MAX_CHECKPOINTS)
            }
            val cp = IdentityCheckpoint(
                id = id,
                kind = kind,
                statement = trimmedNew.take(280),
                savedAtIso = nowIso,
                savedAtEpochMs = nowEpochMs
            )
            return (existing + cp).takeLast(MAX_CHECKPOINTS)
        }
    }
}

data class PillarEvidence(
    val pillar: IdentityPillar,
    val habitsTickedThisWeek: Int,
    val tasksDoneThisWeek: Int,
    val blocksCompletedThisWeek: Int
) {
    val totalActions: Int get() = habitsTickedThisWeek + tasksDoneThisWeek + blocksCompletedThisWeek
}

// =============================================================================
// SECTION B. GOAL HORIZON & LONG-TERM PROGRESS FORMULA
// =============================================================================

enum class GoalHorizon(val label: String) {
    SHORT_TERM("Short-term"),
    LONG_TERM("Long-term");

    companion object {
        fun fromRaw(raw: String?): GoalHorizon =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SHORT_TERM
    }
}

enum class LongTermPreset(val label: String, val months: Long) {
    THREE_MONTHS("3 months", 3),
    SIX_MONTHS("6 months", 6),
    ONE_YEAR("1 year", 12)
}

object LongTermProgressCalculator {
    /**
     * Long-term goal progress formula (used consistently across UI, ViewModel, and unit tests):
     * - M = milestone completion percentage (0..100) if the goal has at least 1 milestone.
     * - L = arithmetic mean of linked short-term goals' effectiveProgress() (0..100)
     *       where linked.parentGoalId == goal.id, if at least 1 short-term goal is linked.
     * - If both M and L are present: round((M + L) / 2.0), coerced to 0..100.
     * - If only M is present: M.
     * - If only L is present: L.
     * - If neither is present: manual goal.progress coerced to 0..100.
     */
    fun compute(
        goal: PersonalGoal,
        allGoals: List<PersonalGoal>
    ): Int {
        if (goal.goalHorizon() != GoalHorizon.LONG_TERM) {
            return goal.effectiveProgress()
        }
        val hasMilestones = goal.milestones.isNotEmpty()
        val milestonePct = if (hasMilestones) {
            ((goal.milestones.count { it.done } * 100.0) / goal.milestones.size.toDouble())
        } else null

        val linkedShortTerm = allGoals.filter {
            it.id != goal.id &&
                it.parentGoalId == goal.id &&
                it.goalHorizon() == GoalHorizon.SHORT_TERM
        }
        val linkedPct = if (linkedShortTerm.isNotEmpty()) {
            linkedShortTerm.map { it.effectiveProgress() }.average()
        } else null

        return when {
            milestonePct != null && linkedPct != null -> kotlin.math.round((milestonePct + linkedPct) / 2.0).toInt()
            milestonePct != null -> kotlin.math.round(milestonePct).toInt()
            linkedPct != null -> kotlin.math.round(linkedPct).toInt()
            else -> goal.progress
        }.coerceIn(0, 100)
    }
}

// =============================================================================
// SECTION C. REMINDERS MODEL & PURE SCHEDULING MATH (DST / TIMEZONE / QUIET HOURS)
// =============================================================================

enum class ReminderOffset(val label: String, val shortLabel: String, val minutesBefore: Long) {
    AT_TIME("At time", "At time", 0L),
    TEN_MIN_BEFORE("10 min before", "10m", 10L),
    ONE_HOUR_BEFORE("1 hour before", "1h", 60L),
    ONE_DAY_BEFORE("1 day before", "1d", 1440L);

    companion object {
        fun fromRaw(raw: String?): ReminderOffset? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

@Keep
@IgnoreExtraProperties
data class ItemReminderConfig(
    val enabled: Boolean = false,
    val offsets: List<String> = emptyList(), // ReminderOffset names
    val customHour: Int? = null,
    val customMinute: Int? = null,
    val bypassQuietHours: Boolean = false
) {
    fun parsedOffsets(): List<ReminderOffset> =
        offsets.mapNotNull { ReminderOffset.fromRaw(it) }.distinct()

    fun hasCustomTime(): Boolean =
        customHour != null && customMinute != null && customHour in 0..23 && customMinute in 0..59

    companion object {
        /**
         * Losslessly maps legacy `reminderDaysBefore` (on PersonalGoal) into [ItemReminderConfig].
         */
        fun fromLegacyReminderDaysBefore(reminderDaysBefore: Int): ItemReminderConfig {
            val clean = reminderDaysBefore.coerceIn(0, 14)
            return when {
                clean <= 0 -> ItemReminderConfig(enabled = false)
                else -> ItemReminderConfig(
                    enabled = true,
                    offsets = listOf(ReminderOffset.ONE_DAY_BEFORE.name),
                    customHour = 9,
                    customMinute = 0,
                    bypassQuietHours = false
                )
            }
        }
    }
}

enum class ReminderItemType(val channelId: String) {
    ITEM("sprintcircle_item_reminders"),
    HABIT("sprintcircle_habit_reminders"),
    CHECK_IN("sprintcircle_daily_reminder"), // reuses existing channel
    WEEKLY_REVIEW("sprintcircle_weekly_review"),
    OVERDUE("sprintcircle_overdue_nudge")
}

data class ScheduledReminderTrigger(
    val triggerId: String,
    val requestCode: Int,
    val itemType: ReminderItemType,
    val itemId: String,
    val triggerEpochMs: Long,
    val bypassQuietHours: Boolean = false
)

object ReminderScheduleMath {
    const val DEFAULT_QUIET_START_MINUTE = 22 * 60 // 22:00
    const val DEFAULT_QUIET_END_MINUTE = 7 * 60    // 07:00
    const val MAX_OS_ALARMS_WINDOW = 40            // well under Android's per-app alarm limit
    const val WINDOW_DAYS = 7L

    /**
     * Checks whether [time] falls inside quiet hours [startMinute, endMinute),
     * handling overnight windows such as 22:00–07:00 cleanly.
     */
    fun isInQuietHours(
        time: LocalTime,
        quietStartMinute: Int = DEFAULT_QUIET_START_MINUTE,
        quietEndMinute: Int = DEFAULT_QUIET_END_MINUTE
    ): Boolean {
        val m = time.hour * 60 + time.minute
        val s = quietStartMinute.coerceIn(0, 1439)
        val e = quietEndMinute.coerceIn(0, 1439)
        return if (s == e) {
            false
        } else if (s < e) {
            m in s until e
        } else {
            m >= s || m < e
        }
    }

    /**
     * If [trigger] falls in quiet hours and [bypassQuietHours] is false, defers it to the
     * end of quiet hours in the same [zone] (preserving DST correctness via ZonedDateTime).
     */
    fun applyQuietHours(
        trigger: ZonedDateTime,
        quietHoursEnabled: Boolean,
        quietStartMinute: Int = DEFAULT_QUIET_START_MINUTE,
        quietEndMinute: Int = DEFAULT_QUIET_END_MINUTE,
        bypassQuietHours: Boolean = false
    ): ZonedDateTime {
        if (!quietHoursEnabled || bypassQuietHours) return trigger
        if (!isInQuietHours(trigger.toLocalTime(), quietStartMinute, quietEndMinute)) return trigger
        val endHour = (quietEndMinute.coerceIn(0, 1439)) / 60
        val endMin = (quietEndMinute.coerceIn(0, 1439)) % 60
        val m = trigger.hour * 60 + trigger.minute
        val s = quietStartMinute.coerceIn(0, 1439)
        val targetDate = if (s > quietEndMinute && m >= s) {
            trigger.toLocalDate().plusDays(1)
        } else {
            trigger.toLocalDate()
        }
        return ZonedDateTime.of(targetDate, LocalTime.of(endHour, endMin), trigger.zone)
    }

    /**
     * Computes DST- and timezone-safe trigger epoch millis for an event/task/goal occurring on
     * [date] at [hour]:[minute] with the given [offset].
     */
    fun computeOffsetTrigger(
        date: LocalDate,
        hour: Int,
        minute: Int,
        offset: ReminderOffset,
        zone: ZoneId
    ): ZonedDateTime {
        val base = ZonedDateTime.of(
            LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))),
            zone
        )
        return when (offset) {
            ReminderOffset.ONE_DAY_BEFORE -> base.minusDays(1)
            else -> base.minusMinutes(offset.minutesBefore)
        }
    }

    /**
     * Computes snooze target times using [zone] so DST transitions stay accurate.
     */
    fun computeSnoozeEpochMs(
        nowEpochMs: Long,
        snoozeKind: String,
        zone: ZoneId,
        morningHour: Int = 8,
        morningMinute: Int = 0
    ): Long {
        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zone)
        return when (snoozeKind) {
            "10M" -> now.plusMinutes(10).toInstant().toEpochMilli()
            "1H" -> now.plusHours(1).toInstant().toEpochMilli()
            "TOMORROW" -> ZonedDateTime.of(
                now.toLocalDate().plusDays(1),
                LocalTime.of(morningHour.coerceIn(0, 23), morningMinute.coerceIn(0, 59)),
                zone
            ).toInstant().toEpochMilli()
            else -> now.plusMinutes(10).toInstant().toEpochMilli()
        }
    }

    /**
     * Expands recurring or one-shot dates within [today, today + windowDays).
     */
    fun upcomingDatesForRecurrence(
        repeatTypeRaw: String,
        repeatDays: List<Int>,
        onceDateIso: String?,
        today: LocalDate,
        windowDays: Long = WINDOW_DAYS
    ): List<LocalDate> {
        val result = mutableListOf<LocalDate>()
        for (i in 0L until windowDays) {
            val d = today.plusDays(i)
            if (RepeatScheduleHelper.matchesDate(repeatTypeRaw, repeatDays, d.toString(), onceDateIso)) {
                result.add(d)
            }
        }
        return result
    }

    /**
     * Computes the next weekly review & alignment trigger at [isoDayOfWeek] (1=Mon..7=Sun) and [hour]:[minute].
     */
    fun nextWeeklyTrigger(
        now: ZonedDateTime,
        isoDayOfWeek: Int,
        hour: Int,
        minute: Int
    ): ZonedDateTime {
        val targetDow = DayOfWeek.of(isoDayOfWeek.coerceIn(1, 7))
        val targetTime = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        var candidate = ZonedDateTime.of(now.toLocalDate(), targetTime, now.zone)
        val daysAhead = (targetDow.value - now.dayOfWeek.value + 7) % 7
        candidate = candidate.plusDays(daysAhead.toLong())
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(7)
        }
        return candidate
    }

    /**
     * Builds a deterministic, collision-resistant request code from [triggerId].
     */
    fun requestCodeFor(triggerId: String): Int =
        (triggerId.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)

    /**
     * Selects at most ONE overdue incomplete task for the single daily overdue-task nudge.
     */
    fun pickOverdueTask(
        todos: List<PersonalTodo>,
        todayIso: String = SprintDateUtils.todayIso()
    ): PersonalTodo? {
        val today = SprintDateUtils.parseOrNull(todayIso) ?: return null
        return todos
            .filter { !it.done && !it.dueDate.isNullOrBlank() }
            .mapNotNull { t ->
                val d = SprintDateUtils.parseOrNull(t.dueDate!!) ?: return@mapNotNull null
                if (d.isBefore(today)) t to ChronoUnit.DAYS.between(d, today) else null
            }
            .maxByOrNull { it.second }
            ?.first
    }
}
