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
    val enc: String? = null,
    val createdAt: Timestamp? = null,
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
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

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
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalGoal(
    @DocumentId val id: String = "",
    val title: String = "",
    val periodType: String = GoalPeriodType.WEEKLY.name,
    val periodKey: String = PeriodUtils.currentWeekKey(),
    val progress: Int = 0,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun type(): GoalPeriodType = GoalPeriodType.fromRaw(periodType)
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
    val enc: String? = null,
    val updatedAt: Timestamp? = null
) {
    fun type(): GoalPeriodType = GoalPeriodType.fromRaw(periodType)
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
// EXTENDED MUTUAL SHARING EVALUATORS & PERIOD UTILS
// =============================================================================

object ExtendedSharingEvaluator {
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
