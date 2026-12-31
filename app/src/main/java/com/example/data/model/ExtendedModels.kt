package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

enum class ScheduleShareMode(val label: String, val shortLabel: String) {
    NONE("Private (Not shared)", "Private"),
    BUSY_ONLY("Busy / Free only", "Busy/Free"),
    FULL("Full event details", "Full details");

    companion object {
        fun fromRaw(raw: String?): ScheduleShareMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class GoalPeriodType(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun fromRaw(raw: String?): GoalPeriodType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WEEKLY
    }
}

enum class ScreenTimeGrantStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Active"),
    DECLINED("Declined"),
    PAUSED("Paused"),
    REVOKED("Revoked");

    companion object {
        fun fromRaw(raw: String?): ScreenTimeGrantStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ScreenTimeLevel(val label: String, val shortLabel: String) {
    TOTAL_ONLY("Daily total only", "Total only"),
    TOTAL_AND_APPS("Daily total + top apps", "Total + apps");

    companion object {
        fun fromRaw(raw: String?): ScreenTimeLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TOTAL_ONLY
    }
}

// =============================================================================
// PROMPT 2: PLAN (TO-DOS & SCHEDULE) + GOALS & END-OF-PERIOD REVIEWS
// =============================================================================

@Keep
@IgnoreExtraProperties
data class PersonalTodo(
    @DocumentId val id: String = "",
    val title: String = "",
    val dueDate: String? = null,
    val done: Boolean = false,
    val visibleToCircle: Boolean = false,
    val category: String = "",
    val linkedGoalId: String = "",
    val repeatType: String = RepeatType.ONCE.name,
    val repeatDays: List<Int> = emptyList(),
    val identityPillarId: String = "",
    val reminders: ItemReminderConfig? = null,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun todoRepeatType(): RepeatType = RepeatType.fromRaw(repeatType, RepeatType.ONCE)
}

@Keep
@IgnoreExtraProperties
data class PublishedTodo(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val title: String = "",
    val dueDate: String? = null,
    val done: Boolean = false,
    val category: String = "",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CircleTodo(
    @DocumentId val id: String = "",
    val title: String = "",
    val createdBy: String = "",
    val assigneeUid: String? = null,
    val assigneeName: String? = null,
    val dueDate: String? = null,
    val done: Boolean = false,
    val updatedBy: String = "",
    val category: String = "",
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduleEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val date: String = SprintDateUtils.todayIso(),
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 10 * 60,
    val notes: String = "",
    val category: String = "",
    val linkedTodoId: String = "",
    val linkedGoalId: String = "",
    val repeatType: String = RepeatType.ONCE.name,
    val repeatDays: List<Int> = emptyList(),
    val identityPillarId: String = "",
    val reminders: ItemReminderConfig? = null,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun eventRepeatType(): RepeatType = RepeatType.fromRaw(repeatType, RepeatType.ONCE)
    fun appliesToDate(dateIso: String): Boolean =
        RepeatScheduleHelper.matchesDate(repeatType, repeatDays, dateIso, fallbackOnceDate = date)
}

@Keep
@IgnoreExtraProperties
data class PublishedScheduleEvent(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val title: String = "",
    val date: String = "",
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 10 * 60,
    val notes: String = "",
    val busyOnly: Boolean = true,
    val category: String = "",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GoalMilestone(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class PersonalGoal(
    @DocumentId val id: String = "",
    val title: String = "",
    val periodType: String = GoalPeriodType.WEEKLY.name,
    val periodKey: String = PeriodUtils.currentWeekKey(),
    val progress: Int = 0,
    val category: String = "",
    val description: String = "",
    val dueDate: String? = null,
    val reminderDaysBefore: Int = 3,
    val actionStep: String = "",
    val milestones: List<GoalMilestone> = emptyList(),
    val horizon: String = GoalHorizon.SHORT_TERM.name,
    val targetDate: String? = null,
    val parentGoalId: String = "",
    val identityPillarId: String = "",
    val reminders: ItemReminderConfig? = null,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun type(): GoalPeriodType = GoalPeriodType.fromRaw(periodType)
    fun goalHorizon(): GoalHorizon = GoalHorizon.fromRaw(horizon)

    fun effectiveReminders(): ItemReminderConfig =
        reminders ?: ItemReminderConfig.fromLegacyReminderDaysBefore(reminderDaysBefore)

    fun effectiveTargetDate(): String? = targetDate?.takeIf { it.isNotBlank() } ?: dueDate

    fun effectiveProgress(): Int = if (milestones.isNotEmpty()) {
        val doneCount = milestones.count { it.done }
        ((doneCount * 100.0) / milestones.size.toDouble()).toInt().coerceIn(0, 100)
    } else {
        progress.coerceIn(0, 100)
    }

    fun daysUntilDue(todayIso: String = SprintDateUtils.todayIso()): Int? {
        val due = effectiveTargetDate()?.let { SprintDateUtils.parseOrNull(it) } ?: return null
        val today = SprintDateUtils.parseOrNull(todayIso) ?: LocalDate.now()
        return java.time.temporal.ChronoUnit.DAYS.between(today, due).toInt()
    }

    fun isInReminderWindow(todayIso: String = SprintDateUtils.todayIso()): Boolean {
        if (effectiveProgress() >= 100) return false
        val daysLeft = daysUntilDue(todayIso) ?: return false
        return daysLeft in 0..reminderDaysBefore.coerceIn(0, 14)
    }
}

@Keep
@IgnoreExtraProperties
data class PublishedGoal(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val title: String = "",
    val periodType: String = GoalPeriodType.WEEKLY.name,
    val periodKey: String = "",
    val progress: Int = 0,
    val category: String = "",
    val description: String = "",
    val dueDate: String? = null,
    val reminderDaysBefore: Int = 3,
    val actionStep: String = "",
    val milestones: List<GoalMilestone> = emptyList(),
    val enc: String? = null,
    val updatedAt: Timestamp? = null
) {
    fun type(): GoalPeriodType = GoalPeriodType.fromRaw(periodType)

    fun effectiveProgress(): Int = if (milestones.isNotEmpty()) {
        val doneCount = milestones.count { it.done }
        ((doneCount * 100.0) / milestones.size.toDouble()).toInt().coerceIn(0, 100)
    } else {
        progress.coerceIn(0, 100)
    }

    fun daysUntilDue(todayIso: String = SprintDateUtils.todayIso()): Int? {
        val due = dueDate?.let { SprintDateUtils.parseOrNull(it) } ?: return null
        val today = SprintDateUtils.parseOrNull(todayIso) ?: LocalDate.now()
        return java.time.temporal.ChronoUnit.DAYS.between(today, due).toInt()
    }
}

@Keep
@IgnoreExtraProperties
data class PeriodReview(
    @DocumentId val id: String = "",
    val periodType: String = GoalPeriodType.WEEKLY.name,
    val periodKey: String = PeriodUtils.currentWeekKey(),
    val wins: String = "",
    val misses: String = "",
    val nextFocus: String = "",
    val energyScore: Int? = null,
    val lesson: String = "",
    val identityAlignmentScore: Int? = null,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun type(): GoalPeriodType = GoalPeriodType.fromRaw(periodType)
}

@Keep
@IgnoreExtraProperties
data class PublishedReview(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val periodType: String = GoalPeriodType.WEEKLY.name,
    val periodKey: String = "",
    val wins: String = "",
    val misses: String = "",
    val nextFocus: String = "",
    val energyScore: Int? = null,
    val lesson: String = "",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
) {
    fun type(): GoalPeriodType = GoalPeriodType.fromRaw(periodType)
}

// =============================================================================
// PROMPT 3: OPT-IN SCREEN TIME WITH PER-PERSON CONSENT
// =============================================================================

@Keep
@IgnoreExtraProperties
data class AppUsageEntry(
    val appName: String = "",
    val packageName: String = "",
    val minutes: Int = 0
)

@Keep
@IgnoreExtraProperties
data class PersonalScreenTime(
    @DocumentId val id: String = "",
    val date: String = SprintDateUtils.todayIso(),
    val totalMinutes: Int = 0,
    val topApps: List<AppUsageEntry> = emptyList(),
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScreenTimeGrant(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val viewerUid: String = "",
    val requesterUid: String = "",
    val ownerName: String = "",
    val viewerName: String = "",
    val status: String = ScreenTimeGrantStatus.PENDING.name,
    val level: String = ScreenTimeLevel.TOTAL_ONLY.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun grantStatus(): ScreenTimeGrantStatus = ScreenTimeGrantStatus.fromRaw(status)
    fun grantLevel(): ScreenTimeLevel = ScreenTimeLevel.fromRaw(level)

    companion object {
        fun docId(ownerUid: String, viewerUid: String): String = "${ownerUid}__${viewerUid}"
    }
}

@Keep
@IgnoreExtraProperties
data class PublishedScreenTimeTotal(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val date: String = "",
    val totalMinutes: Int = 0,
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublishedScreenTimeApps(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val date: String = "",
    val topApps: List<AppUsageEntry> = emptyList(),
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

data class PeerScreenTimeSnapshot(
    val grant: ScreenTimeGrant,
    val todayTotalMinutes: Int? = null,
    val topApps: List<AppUsageEntry> = emptyList()
)

// =============================================================================
// PROMPT 4: CHEERS, CIRCLE OVERVIEW RANKING & OPT-IN LEADERBOARD
// =============================================================================

@Keep
@IgnoreExtraProperties
data class DayCheer(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val date: String = "",
    val cheererUid: String = "",
    val cheererName: String = "",
    val emoji: String = "🔥",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

data class CircleOverviewRanking(
    val circle: Circle,
    val weekAveragePercent: Int,
    val includedMembersCount: Int,
    val totalMembersCount: Int,
    val rank: Int
)

data class LeaderboardEntry(
    val uid: String,
    val displayName: String,
    val avatarColor: String,
    val photoUrl: String?,
    val isMe: Boolean,
    val weekAveragePercent: Int,
    val todayPercent: Int,
    val currentStreak: Int
)

// =============================================================================
// PARTNER PRESET NUDGES & STRUCTURED QUICK Q&A (NO FREEFORM CHAT)
// =============================================================================

enum class PartnerInteractionKind {
    NUDGE,
    QUESTION;

    companion object {
        fun fromRaw(raw: String?): PartnerInteractionKind =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NUDGE
    }
}

enum class PartnerInteractionStatus {
    SENT,
    ANSWERED,
    DISMISSED;

    companion object {
        fun fromRaw(raw: String?): PartnerInteractionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SENT
    }
}

data class PartnerNudgePreset(
    val id: String,
    val emoji: String,
    val label: String,
    val message: String
)

data class PartnerReplyOption(
    val code: String,
    val label: String
)

data class PartnerQuestionPreset(
    val id: String,
    val emoji: String,
    val question: String,
    val options: List<PartnerReplyOption>
)

@Keep
@IgnoreExtraProperties
data class PartnerInteraction(
    @DocumentId val id: String = "",
    val circleId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val recipientUid: String = "",
    val recipientName: String = "",
    val kind: String = PartnerInteractionKind.NUDGE.name,
    val templateId: String = "",
    val promptText: String = "",
    val replyCode: String = "",
    val replyText: String = "",
    val status: String = PartnerInteractionStatus.SENT.name,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun interactionKind(): PartnerInteractionKind = PartnerInteractionKind.fromRaw(kind)
    fun interactionStatus(): PartnerInteractionStatus = PartnerInteractionStatus.fromRaw(status)
}

object AccountabilityPresets {
    val MOOD_TAGS = listOf(
        "LOCKED_IN" to "🎯 Locked In",
        "ENERGIZED" to "⚡ Energized",
        "STEADY" to "🌿 Steady",
        "TIRED" to "😴 Tired",
        "STRESSED" to "🌀 Stressed"
    )

    val BLOCKER_TAGS = listOf(
        "NONE" to "Smooth day",
        "DISTRACTIONS" to "Distractions",
        "LOW_SLEEP" to "Low sleep",
        "OVERBOOKED" to "Overbooked",
        "LOW_ENERGY" to "Low energy"
    )

    val NUDGES = listOf(
        PartnerNudgePreset("nudge_sprint", "🔥", "You've got this", "Quick check-in — one small win today keeps momentum going!"),
        PartnerNudgePreset("nudge_task", "🎯", "Start top task", "Ready to give your top task 10 focused minutes?"),
        PartnerNudgePreset("nudge_streak", "⚡", "Protect streak", "Keep the streak alive — even the smallest version counts today!"),
        PartnerNudgePreset("nudge_focus", "⏱️", "25-min sprint", "Let's lock in for one clean 25-minute focus block!"),
        PartnerNudgePreset("nudge_goal", "🌟", "Tiny goal step", "Take one bite-sized step toward your goal today — proud of your consistency!"),
        PartnerNudgePreset("nudge_cheer", "👏", "Proud of you", "Noticed you showing up consistently — keep going!")
    )

    val QUESTIONS = listOf(
        PartnerQuestionPreset(
            id = "q_started_task",
            emoji = "📋",
            question = "How's today's main task going?",
            options = listOf(
                PartnerReplyOption("starting", "Starting right now"),
                PartnerReplyOption("progress", "Making progress"),
                PartnerReplyOption("done", "Already done ✅"),
                PartnerReplyOption("push", "Could use a push 💪")
            )
        ),
        PartnerQuestionPreset(
            id = "q_energy",
            emoji = "⚡",
            question = "Checking in — how's your energy right now?",
            options = listOf(
                PartnerReplyOption("locked_in", "Locked in 🎯"),
                PartnerReplyOption("steady", "Steady & calm"),
                PartnerReplyOption("low", "Low energy today"),
                PartnerReplyOption("busy", "Super busy")
            )
        ),
        PartnerQuestionPreset(
            id = "q_sprint_plan",
            emoji = "🏃",
            question = "What's your next small step?",
            options = listOf(
                PartnerReplyOption("habits", "Daily habits"),
                PartnerReplyOption("tasks", "Inbox task"),
                PartnerReplyOption("goal", "Goal milestone"),
                PartnerReplyOption("deep_work", "Focus block")
            )
        ),
        PartnerQuestionPreset(
            id = "q_checkin_later",
            emoji = "🤝",
            question = "Want a gentle check-in later today?",
            options = listOf(
                PartnerReplyOption("yes_later", "Yes, ping me later"),
                PartnerReplyOption("on_track", "All on track!"),
                PartnerReplyOption("rest_day", "Taking a rest day")
            )
        )
    )

    val CATEGORIES = AppCategory.entries.map { it.code to it.label }

    fun categoryLabel(code: String): String = AppCategory.labelFor(code)

    fun questionById(templateId: String): PartnerQuestionPreset? =
        QUESTIONS.firstOrNull { it.id == templateId }

    fun moodLabel(code: String): String =
        MOOD_TAGS.firstOrNull { it.first == code }?.second ?: code
}

// =============================================================================
// EXTENDED MUTUAL SHARING EVALUATORS & PERIOD UTILS
// =============================================================================

object ExtendedSharingEvaluator {
    fun evaluateTasks(viewer: CircleMember, peer: CircleMember): MutualAccessResult {
        if (viewer.memberUid() == peer.memberUid()) return MutualAccessResult(true, true, true, "Your own tasks")
        val iShare = viewer.sharesTasksWith(peer.memberUid())
        val theyShare = peer.sharesTasksWith(viewer.memberUid())
        val name = peer.displayName.ifBlank { "This member" }
        val reason = when {
            iShare && theyShare -> "Mutual view-only tasks sharing is active."
            !iShare && !theyShare -> "Neither of you is sharing personal tasks yet."
            !iShare -> "Share your tasks (view-only) with $name to see theirs."
            else -> "$name keeps their personal tasks private from you."
        }
        return MutualAccessResult(iShare && theyShare, iShare, theyShare, reason)
    }

    fun evaluateGoals(viewer: CircleMember, peer: CircleMember): MutualAccessResult {
        if (viewer.memberUid() == peer.memberUid()) return MutualAccessResult(true, true, true, "Your own goals")
        val iShare = viewer.sharesGoalsWith(peer.memberUid())
        val theyShare = peer.sharesGoalsWith(viewer.memberUid())
        val name = peer.displayName.ifBlank { "This member" }
        val reason = when {
            iShare && theyShare -> "Mutual goals sharing is active."
            !iShare && !theyShare -> "Neither of you is sharing goals with each other yet."
            !iShare -> "You're not sharing goals with $name yet — share yours to see theirs."
            else -> "$name isn't sharing goals with you in this circle."
        }
        return MutualAccessResult(iShare && theyShare, iShare, theyShare, reason)
    }

    fun evaluateReviews(viewer: CircleMember, peer: CircleMember): MutualAccessResult {
        if (viewer.memberUid() == peer.memberUid()) return MutualAccessResult(true, true, true, "Your own reviews")
        val iShare = viewer.sharesReviewsWith(peer.memberUid())
        val theyShare = peer.sharesReviewsWith(viewer.memberUid())
        val name = peer.displayName.ifBlank { "This member" }
        val reason = when {
            iShare && theyShare -> "Mutual period reviews sharing is active."
            !iShare && !theyShare -> "Neither of you is sharing period reviews with each other yet."
            !iShare -> "You're not sharing period reviews with $name yet — share yours to see theirs."
            else -> "$name keeps period reviews private from you."
        }
        return MutualAccessResult(iShare && theyShare, iShare, theyShare, reason)
    }

    fun evaluateSchedule(viewer: CircleMember, peer: CircleMember): MutualAccessResult {
        if (viewer.memberUid() == peer.memberUid()) return MutualAccessResult(true, true, true, "Your own schedule")
        val iShare = viewer.sharesScheduleWith(peer.memberUid())
        val theyShare = peer.sharesScheduleWith(viewer.memberUid())
        val name = peer.displayName.ifBlank { "This member" }
        val reason = when {
            iShare && theyShare -> "Mutual schedule sharing is active (${peer.scheduleShareMode().shortLabel})."
            !iShare && !theyShare -> "Neither of you is sharing your schedule yet."
            !iShare -> "Share your schedule (Busy/Free or Full) with $name to see theirs."
            else -> "$name keeps their schedule private from you."
        }
        return MutualAccessResult(iShare && theyShare, iShare, theyShare, reason)
    }
}

object PeriodUtils {
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)
    private val prettyMonthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    fun currentWeekKey(date: LocalDate = LocalDate.now()): String {
        val wf = WeekFields.ISO
        val week = date.get(wf.weekOfWeekBasedYear())
        val year = date.get(wf.weekBasedYear())
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun currentMonthKey(date: LocalDate = LocalDate.now()): String = date.format(monthFormatter)

    fun prettyPeriodLabel(type: GoalPeriodType, key: String): String = when (type) {
        GoalPeriodType.WEEKLY -> "Week $key"
        GoalPeriodType.MONTHLY -> {
            runCatching {
                LocalDate.parse("$key-01").format(prettyMonthFormatter)
            }.getOrDefault(key)
        }
    }

    fun formatMinutesOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        val h24 = clamped / 60
        val min = clamped % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", h12, min, amPm)
    }

    fun formatDurationMinutes(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hrs = safe / 60
        val mins = safe % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
            hrs > 0 -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    val CHEER_EMOJIS = listOf("🔥", "👏", "🎉", "💪", "✨", "❤️")
}
