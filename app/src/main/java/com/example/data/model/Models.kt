package com.example.data.model

import androidx.annotation.Keep
import com.example.AppConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class HabitType(val label: String, val shortLabel: String) {
    TO_PURSUE("To Pursue", "Pursue"),
    TO_QUIT("To Quit", "Quit");

    companion object {
        fun fromRaw(raw: String?): HabitType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TO_PURSUE
    }
}

enum class HabitPrivacy(val label: String, val shortLabel: String, val description: String) {
    SHARED(
        label = "Shared",
        shortLabel = "Shared",
        description = "All circle members see the habit name and daily check-ins."
    ),
    SELECTED(
        label = "Selected People",
        shortLabel = "Selected",
        description = "Only the specific circle members you choose see this habit and its check-ins."
    ),
    MASKED(
        label = "Masked",
        shortLabel = "Masked",
        description = "Circles see 'Private habit' + check-ins; real name stays private."
    ),
    PRIVATE(
        label = "Private",
        shortLabel = "Private",
        description = "Only you can see it. Never shared or counted in circle totals."
    );

    fun next(): HabitPrivacy = when (this) {
        SHARED -> SELECTED
        SELECTED -> MASKED
        MASKED -> PRIVATE
        PRIVATE -> SHARED
    }

    companion object {
        fun fromRaw(raw: String?): HabitPrivacy =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SHARED
    }
}

enum class CircleRole(val label: String) {
    OWNER("Owner"),
    ADMIN("Admin"),
    MEMBER("Member");

    companion object {
        fun fromRaw(raw: String?): CircleRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEMBER
    }
}

enum class ShareMode(val label: String, val shortLabel: String) {
    ALL("Everyone in this circle", "Everyone"),
    SELECTED("Only selected members", "Selected"),
    NONE("No one", "No one");

    companion object {
        fun fromRaw(raw: String?): ShareMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

// =============================================================================
// 1. PRIVATE USER AREA: users/{uid}/...
// =============================================================================

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val uid: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val avatarColor: String = "#FF2E88",
    val onboardingCompleted: Boolean = false,
    val e2eePublicKey: String? = null,
    val accountVisibility: String = AccountVisibility.PRIVATE.name,
    val handle: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalSprint(
    @DocumentId val id: String = "",
    val title: String = "",
    val startDate: String = AppConfig.DEFAULT_SPRINT_START,
    val endDate: String = AppConfig.DEFAULT_SPRINT_END,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalHabit(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = HabitType.TO_PURSUE.name,
    val identity: String = "",
    val target: String = "",
    val order: Int = 0,
    val archived: Boolean = false,
    val privacy: String = HabitPrivacy.SHARED.name,
    val visibleToUids: List<String> = emptyList(),
    val sharedLocked: Boolean = false,
    val category: String = "",
    val repeatType: String = RepeatType.EVERYDAY.name,
    val repeatDays: List<Int> = emptyList(),
    val linkedGoalId: String = "",
    val identityPillarId: String = "",
    val reminders: ItemReminderConfig? = null,
    val enc: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun habitType(): HabitType = HabitType.fromRaw(type)
    fun habitPrivacy(): HabitPrivacy = if (sharedLocked) HabitPrivacy.SHARED else HabitPrivacy.fromRaw(privacy)
    fun habitRepeatType(): RepeatType = RepeatType.fromRaw(repeatType, RepeatType.EVERYDAY)
    fun appliesToDate(dateIso: String): Boolean =
        RepeatScheduleHelper.matchesDate(repeatType, repeatDays, dateIso)
}

@Keep
@IgnoreExtraProperties
data class PersonalDay(
    @DocumentId val id: String = "",
    val date: String = "",
    val doneHabitIds: List<String> = emptyList(),
    val freshness: Int? = null,
    val dayRating: Int? = null,
    val win: String = "",
    val moodTag: String = "",
    val focusMinutes: Int? = null,
    val sleepHours: Double? = null,
    val blocker: String = "",
    val tomorrowFocus: String = "",
    val dailyNoteText: String = "",
    val isExcluded: Boolean = false,
    val excludeReason: String = "",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

// =============================================================================
// 2. CIRCLES, MEMBERS, JOIN REQUESTS & INVITES
// =============================================================================

@Keep
@IgnoreExtraProperties
data class Circle(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val requireApproval: Boolean = false,
    val lastJoinCode: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun roleOf(uid: String): CircleRole = when {
        ownerUid == uid -> CircleRole.OWNER
        uid in adminUids -> CircleRole.ADMIN
        else -> CircleRole.MEMBER
    }

    fun isAdminOrOwner(uid: String): Boolean = ownerUid == uid || uid in adminUids
}

@Keep
@IgnoreExtraProperties
data class CircleMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val avatarColor: String = "#FF2E88",
    val role: String = CircleRole.MEMBER.name,
    val sharingConfigured: Boolean = false,
    val shareProgress: String = ShareMode.ALL.name,
    val shareProgressWith: List<String> = emptyList(),
    val shareReflections: String = ShareMode.NONE.name,
    val shareReflectionsWith: List<String> = emptyList(),
    val shareGoals: String = ShareMode.NONE.name,
    val shareGoalsWith: List<String> = emptyList(),
    val shareReviews: String = ShareMode.NONE.name,
    val shareReviewsWith: List<String> = emptyList(),
    val shareTasks: String = ShareMode.NONE.name,
    val shareTasksWith: List<String> = emptyList(),
    val shareSchedule: String = "NONE",
    val shareScheduleAudience: String = ShareMode.NONE.name,
    val shareScheduleWith: List<String> = emptyList(),
    val leaderboardOptIn: Boolean = false,
    val e2eePublicKey: String? = null,
    val joinedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun memberUid(): String = uid.ifBlank { id }
    fun circleRole(): CircleRole = CircleRole.fromRaw(role)
    fun progressShareMode(): ShareMode = ShareMode.fromRaw(shareProgress)
    fun reflectionsShareMode(): ShareMode = ShareMode.fromRaw(shareReflections)
    fun goalsShareMode(): ShareMode = ShareMode.fromRaw(shareGoals)
    fun reviewsShareMode(): ShareMode = ShareMode.fromRaw(shareReviews)
    fun tasksShareMode(): ShareMode = ShareMode.fromRaw(shareTasks)
    fun scheduleShareMode(): ScheduleShareMode = ScheduleShareMode.fromRaw(shareSchedule)
    fun scheduleAudienceMode(): ShareMode = ShareMode.fromRaw(shareScheduleAudience)

    fun sharesProgressWith(targetUid: String): Boolean = when (progressShareMode()) {
        ShareMode.ALL -> true
        ShareMode.SELECTED -> targetUid in shareProgressWith
        ShareMode.NONE -> false
    }

    fun sharesReflectionsWith(targetUid: String): Boolean = when (reflectionsShareMode()) {
        ShareMode.ALL -> true
        ShareMode.SELECTED -> targetUid in shareReflectionsWith
        ShareMode.NONE -> false
    }

    fun sharesGoalsWith(targetUid: String): Boolean = when (goalsShareMode()) {
        ShareMode.ALL -> true
        ShareMode.SELECTED -> targetUid in shareGoalsWith
        ShareMode.NONE -> false
    }

    fun sharesReviewsWith(targetUid: String): Boolean = when (reviewsShareMode()) {
        ShareMode.ALL -> true
        ShareMode.SELECTED -> targetUid in shareReviewsWith
        ShareMode.NONE -> false
    }

    fun sharesTasksWith(targetUid: String): Boolean = when (tasksShareMode()) {
        ShareMode.ALL -> true
        ShareMode.SELECTED -> targetUid in shareTasksWith
        ShareMode.NONE -> false
    }

    fun sharesScheduleWith(targetUid: String): Boolean {
        if (scheduleShareMode() == ScheduleShareMode.NONE) return false
        return when (scheduleAudienceMode()) {
            ShareMode.ALL -> true
            ShareMode.SELECTED -> targetUid in shareScheduleWith
            ShareMode.NONE -> false
        }
    }

    fun sharesAnyProgress(): Boolean =
        progressShareMode() == ShareMode.ALL ||
            (progressShareMode() == ShareMode.SELECTED && shareProgressWith.isNotEmpty())

    fun sharesAnyReflections(): Boolean =
        reflectionsShareMode() == ShareMode.ALL ||
            (reflectionsShareMode() == ShareMode.SELECTED && shareReflectionsWith.isNotEmpty())

    fun sharesAnyGoals(): Boolean =
        goalsShareMode() == ShareMode.ALL ||
            (goalsShareMode() == ShareMode.SELECTED && shareGoalsWith.isNotEmpty())

    fun sharesAnyReviews(): Boolean =
        reviewsShareMode() == ShareMode.ALL ||
            (reviewsShareMode() == ShareMode.SELECTED && shareReviewsWith.isNotEmpty())

    fun sharesAnyTasks(): Boolean =
        tasksShareMode() == ShareMode.ALL ||
            (tasksShareMode() == ShareMode.SELECTED && shareTasksWith.isNotEmpty())

    fun sharesAnySchedule(): Boolean =
        scheduleShareMode() != ScheduleShareMode.NONE && (
            scheduleAudienceMode() == ShareMode.ALL ||
                (scheduleAudienceMode() == ShareMode.SELECTED && shareScheduleWith.isNotEmpty())
            )
}

@Keep
@IgnoreExtraProperties
data class JoinRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val avatarColor: String = "#FF2E88",
    val inviteCode: String = "",
    val e2eePublicKey: String? = null,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CircleInvite(
    @DocumentId val code: String = "",
    val circleId: String = "",
    val circleName: String = "",
    val createdBy: String = "",
    val expiresAt: Timestamp? = null,
    val maxUses: Int = 1,
    val uses: Int = 0,
    val revoked: Boolean = false,
    val createdAt: Timestamp? = null
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = expiresAt?.toDate()?.time ?: return false
        return exp <= nowMs
    }

    fun isExhausted(): Boolean = uses >= maxUses
    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        !revoked && !isExpired(nowMs) && !isExhausted()

    fun remainingUses(): Int = (maxUses - uses).coerceAtLeast(0)

    fun remainingDays(nowMs: Long = System.currentTimeMillis()): Int? {
        val exp = expiresAt?.toDate()?.time ?: return null
        val diffMs = exp - nowMs
        if (diffMs <= 0L) return 0
        val dayMs = 86_400_000L
        return ((diffMs + dayMs - 1L) / dayMs).toInt().coerceAtLeast(1)
    }
}

@Keep
@IgnoreExtraProperties
data class DefaultSprintHabitTemplate(
    val name: String = "",
    val type: String = HabitType.TO_PURSUE.name,
    val identity: String = "",
    val target: String = ""
) {
    fun habitType(): HabitType = HabitType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class CircleDefaultSprint(
    @DocumentId val id: String = "defaultSprint",
    val title: String = "",
    val sprintType: String = "14-Day Sprint",
    val durationDays: Int = 14,
    val habits: List<DefaultSprintHabitTemplate> = emptyList(),
    val updatedBy: String = "",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

// =============================================================================
// 3. PUBLISHED (SANITIZED) PROJECTIONS PER CIRCLE
// =============================================================================

@Keep
@IgnoreExtraProperties
data class PublishedHabit(
    val id: String = "",
    val displayName: String = "",
    val type: String = HabitType.TO_PURSUE.name,
    val identity: String = "",
    val target: String = "",
    val order: Int = 0,
    val masked: Boolean = false,
    val selective: Boolean = false,
    val visibleToUids: List<String> = emptyList()
) {
    fun habitType(): HabitType = HabitType.fromRaw(type)
    fun isVisibleTo(viewerUid: String): Boolean = !selective || viewerUid in visibleToUids
}

@Keep
@IgnoreExtraProperties
data class PublishedSummary(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val sprintId: String = "",
    val sprintTitle: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val habits: List<PublishedHabit> = emptyList(),
    val overallRatePercent: Int = 0,
    val weekAveragePercent: Int = 0,
    val totalDone: Int = 0,
    val totalPossible: Int = 0,
    val activeHabitsCount: Int = 0,
    val currentStreak: Int = 0,
    val todayPercent: Int = 0,
    val todayDate: String = "",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
) {
    fun visibleHabitsFor(viewerUid: String): List<PublishedHabit> =
        habits.filter { it.isVisibleTo(viewerUid) }

    fun viewerAdjustedStats(
        viewerUid: String,
        daysByDate: Map<String, PublishedDay> = emptyMap(),
        todayIso: String = SprintDateUtils.todayIso()
    ): SprintStats {
        val hasSelective = habits.any { it.selective }
        if (!hasSelective) {
            return SprintStats(
                overallRatePercent = overallRatePercent,
                totalDone = totalDone,
                totalPossible = totalPossible,
                currentStreak = currentStreak,
                activeHabitsCount = activeHabitsCount.coerceAtLeast(habits.size),
                daysElapsedCount = 0,
                todayPercent = todayPercent,
                weekAveragePercent = weekAveragePercent
            )
        }
        val visible = visibleHabitsFor(viewerUid)
        if (visible.isEmpty()) {
            return SprintStats(0, 0, 0, 0, 0, 0, 0, 0)
        }
        val visibleIds = visible.map { it.id }.toSet()
        val allDates = SprintDateUtils.datesInRange(startDate, endDate)
        val referenceDate = when {
            allDates.isEmpty() -> todayIso
            todayIso < allDates.first() -> allDates.first()
            todayIso > allDates.last() -> allDates.last()
            else -> todayIso
        }
        val elapsedDates = allDates.filter { it <= referenceDate }.ifEmpty { listOf(referenceDate) }
        val totalDoneFiltered = elapsedDates.sumOf { d ->
            daysByDate[d]?.doneHabitIds?.count { it in visibleIds } ?: 0
        }
        val totalPossibleFiltered = elapsedDates.size * visible.size
        val overallFiltered = if (totalPossibleFiltered > 0) {
            ((totalDoneFiltered * 100.0) / totalPossibleFiltered).toInt().coerceIn(0, 100)
        } else 0
        val refDone = daysByDate[referenceDate]?.doneHabitIds?.count { it in visibleIds } ?: 0
        val todayFiltered = ((refDone * 100.0) / visible.size).toInt().coerceIn(0, 100)
        var streakFiltered = 0
        val descDates = elapsedDates.reversed()
        for ((idx, d) in descDates.withIndex()) {
            val done = daysByDate[d]?.doneHabitIds?.count { it in visibleIds } ?: 0
            val rate = done.toDouble() / visible.size.toDouble()
            if (rate >= AppConfig.STREAK_THRESHOLD) {
                streakFiltered++
            } else {
                if (idx == 0 && d == todayIso) continue
                break
            }
        }
        val weekDates = elapsedDates.takeLast(7)
        val weekDone = weekDates.sumOf { d ->
            daysByDate[d]?.doneHabitIds?.count { it in visibleIds } ?: 0
        }
        val weekPossible = weekDates.size * visible.size
        val weekAvgFiltered = if (weekPossible > 0) {
            ((weekDone * 100.0) / weekPossible).toInt().coerceIn(0, 100)
        } else 0

        return SprintStats(
            overallRatePercent = overallFiltered,
            totalDone = totalDoneFiltered,
            totalPossible = totalPossibleFiltered,
            currentStreak = streakFiltered,
            activeHabitsCount = visible.size,
            daysElapsedCount = elapsedDates.size,
            todayPercent = todayFiltered,
            weekAveragePercent = weekAvgFiltered
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PublishedDay(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val date: String = "",
    val doneHabitIds: List<String> = emptyList(),
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublishedReflection(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val date: String = "",
    val freshness: Int? = null,
    val dayRating: Int? = null,
    val win: String = "",
    val moodTag: String = "",
    val focusMinutes: Int? = null,
    val sleepHours: Double? = null,
    val blocker: String = "",
    val tomorrowFocus: String = "",
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

data class PeerPublishedBundle(
    val member: CircleMember,
    val summary: PublishedSummary? = null,
    val days: Map<String, PublishedDay> = emptyMap(),
    val reflections: Map<String, PublishedReflection> = emptyMap()
)

// =============================================================================
// 4. MUTUAL SHARING VISIBILITY EVALUATOR (PLAIN LANGUAGE)
// =============================================================================

data class MutualAccessResult(
    val canView: Boolean,
    val viewerSharesWithPeer: Boolean,
    val peerSharesWithViewer: Boolean,
    val reason: String
)

object SharingEvaluator {

    fun evaluateProgress(viewer: CircleMember, peer: CircleMember): MutualAccessResult {
        if (viewer.memberUid() == peer.memberUid()) {
            return MutualAccessResult(true, true, true, "Your own progress")
        }
        val iShare = viewer.sharesProgressWith(peer.memberUid())
        val theyShare = peer.sharesProgressWith(viewer.memberUid())
        val peerName = peer.displayName.ifBlank { "This member" }
        val reason = when {
            iShare && theyShare -> "Mutual progress sharing is active."
            !iShare && !theyShare -> "Neither of you is sharing progress with each other yet."
            !iShare -> "You're not sharing progress with $peerName yet — share yours to unlock theirs."
            else -> "$peerName isn't sharing progress with you in this circle."
        }
        return MutualAccessResult(
            canView = iShare && theyShare,
            viewerSharesWithPeer = iShare,
            peerSharesWithViewer = theyShare,
            reason = reason
        )
    }

    fun evaluateReflections(viewer: CircleMember, peer: CircleMember): MutualAccessResult {
        if (viewer.memberUid() == peer.memberUid()) {
            return MutualAccessResult(true, true, true, "Your own reflections")
        }
        val iShare = viewer.sharesReflectionsWith(peer.memberUid())
        val theyShare = peer.sharesReflectionsWith(viewer.memberUid())
        val peerName = peer.displayName.ifBlank { "This member" }
        val reason = when {
            iShare && theyShare -> "Mutual reflections sharing is active."
            !iShare && !theyShare -> "Neither of you is sharing reflections with each other yet."
            !iShare -> "You're not sharing reflections with $peerName — share yours to see theirs."
            else -> "$peerName keeps reflections private from you in this circle."
        }
        return MutualAccessResult(
            canView = iShare && theyShare,
            viewerSharesWithPeer = iShare,
            peerSharesWithViewer = theyShare,
            reason = reason
        )
    }
}

// =============================================================================
// 5. PDF IMPORT DRAFTS
// =============================================================================

data class ImportedHabitDraft(
    val tempId: String,
    val name: String,
    val type: HabitType,
    val identity: String,
    val target: String,
    val privacy: HabitPrivacy = HabitPrivacy.SHARED,
    val visibleToUids: List<String> = emptyList(),
    val included: Boolean = true
)

data class ImportedDayDraft(
    val date: String,
    val doneHabitNames: List<String>,
    val freshness: Int?,
    val dayRating: Int?,
    val win: String
)

data class ParsedTrackerImport(
    val ownerName: String,
    val partnerName: String,
    val sprintTitle: String,
    val startDate: String,
    val endDate: String,
    val habits: List<ImportedHabitDraft>,
    val days: List<ImportedDayDraft>,
    val addToActiveSprint: Boolean = false,
    val sourceLabel: String = "tracker file"
)

// =============================================================================
// 6. STATS & DATE UTILITIES
// =============================================================================

data class SprintStats(
    val overallRatePercent: Int,
    val totalDone: Int,
    val totalPossible: Int,
    val currentStreak: Int,
    val activeHabitsCount: Int,
    val daysElapsedCount: Int,
    val todayPercent: Int,
    val weekAveragePercent: Int = overallRatePercent
)

object SprintDateUtils {
    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val shortMonthDay = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val fullMonthDayYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    private val weekdayShort = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    fun todayIso(): String = LocalDate.now().format(isoFormatter)

    fun parseOrNull(iso: String): LocalDate? = runCatching { LocalDate.parse(iso, isoFormatter) }.getOrNull()

    fun formatIso(date: LocalDate): String = date.format(isoFormatter)

    fun formatPrettyDate(iso: String): String {
        val date = parseOrNull(iso) ?: return iso
        return date.format(weekdayShort)
    }

    fun formatShortMonthDay(iso: String): String {
        val date = parseOrNull(iso) ?: return iso
        return date.format(shortMonthDay)
    }

    fun formatDayNumber(iso: String): String {
        val date = parseOrNull(iso) ?: return iso.takeLast(2)
        return date.dayOfMonth.toString()
    }

    fun formatWeekdayInitial(iso: String): String {
        val date = parseOrNull(iso) ?: return ""
        return date.dayOfWeek.name.take(1)
    }

    fun formatSprintTitle(start: LocalDate, end: LocalDate): String {
        return if (start.year == end.year) {
            "${start.format(shortMonthDay)} – ${end.format(fullMonthDayYear)}"
        } else {
            "${start.format(fullMonthDayYear)} – ${end.format(fullMonthDayYear)}"
        }
    }

    fun datesInRange(startIso: String, endIso: String): List<String> {
        val start = parseOrNull(startIso) ?: return listOf(todayIso())
        val end = parseOrNull(endIso) ?: return listOf(startIso)
        if (end.isBefore(start)) return listOf(startIso)
        val count = ChronoUnit.DAYS.between(start, end).toInt().coerceAtMost(90)
        return (0..count).map { start.plusDays(it.toLong()).format(isoFormatter) }
    }

    fun activeDateForSprint(sprint: PersonalSprint): String {
        val today = LocalDate.now()
        val start = parseOrNull(sprint.startDate)
        val end = parseOrNull(sprint.endDate)
        if (start != null && end != null) {
            return when {
                today.isBefore(start) -> sprint.startDate
                today.isAfter(end) -> sprint.endDate
                else -> formatIso(today)
            }
        }
        return formatIso(today)
    }

    fun nextSprintDates(previous: PersonalSprint?): Pair<String, String> {
        val prevEnd = previous?.let { parseOrNull(it.endDate) }
        val today = LocalDate.now()
        val candidateStart = prevEnd?.plusDays(1) ?: today
        val start = if (candidateStart.isBefore(today)) today else candidateStart
        val end = start.plusDays(15)
        return formatIso(start) to formatIso(end)
    }

    fun nextAvailableSprintDates(
        existingSprints: List<PersonalSprint>,
        previous: PersonalSprint? = existingSprints.firstOrNull(),
        durationDays: Int = 16
    ): Pair<String, String> {
        val today = LocalDate.now()
        val safeDays = durationDays.coerceIn(1, 90)
        val existingRanges = existingSprints.map { it.startDate to it.endDate }.toSet()
        val prevEnd = previous?.let { parseOrNull(it.endDate) }
        var start = prevEnd?.plusDays(1)?.let { if (it.isBefore(today)) today else it } ?: today
        repeat(60) {
            val end = start.plusDays((safeDays - 1).toLong())
            val pair = formatIso(start) to formatIso(end)
            if (pair !in existingRanges) return pair
            start = start.plusDays(1)
        }
        val fallbackEnd = start.plusDays((safeDays - 1).toLong())
        return formatIso(start) to formatIso(fallbackEnd)
    }
}

object SprintStatsCalculator {
    fun calculate(
        sprint: PersonalSprint,
        habits: List<PersonalHabit>,
        daysByDate: Map<String, PersonalDay>,
        todayIso: String = SprintDateUtils.todayIso()
    ): SprintStats {
        val activeHabits = habits.filter { !it.archived }
        if (activeHabits.isEmpty()) {
            return SprintStats(0, 0, 0, 0, 0, 0, 0)
        }
        val allDates = SprintDateUtils.datesInRange(sprint.startDate, sprint.endDate)
        val referenceDate = when {
            allDates.isEmpty() -> todayIso
            todayIso < allDates.first() -> allDates.first()
            todayIso > allDates.last() -> allDates.last()
            else -> todayIso
        }
        val elapsedDates = allDates.filter { it <= referenceDate }.ifEmpty { listOf(referenceDate) }

        // Respect each habit's repeat schedule (EVERYDAY, WEEKDAYS, WEEKENDS, SPECIFIC_DAYS)
        fun scheduledIdsOn(date: String): Set<String> =
            activeHabits.filter {
                RepeatScheduleHelper.matchesDate(it.repeatType, it.repeatDays, date)
            }.map { it.id }.toSet()

        var totalDone = 0
        var totalPossible = 0
        elapsedDates.forEach { date ->
            val day = daysByDate[date]
            if (day?.isExcluded == true) return@forEach
            val scheduledIds = scheduledIdsOn(date)
            totalPossible += scheduledIds.size
            if (day != null && scheduledIds.isNotEmpty()) {
                totalDone += day.doneHabitIds.count { it in scheduledIds }
            }
        }
        val overallRate = if (totalPossible > 0) ((totalDone * 100.0) / totalPossible).toInt() else 0

        val refDay = daysByDate[referenceDate]
        val refScheduledIds = if (refDay?.isExcluded == true) emptySet() else scheduledIdsOn(referenceDate)
        val refDayDone = if (refScheduledIds.isNotEmpty()) {
            refDay?.doneHabitIds?.count { it in refScheduledIds } ?: 0
        } else 0
        val todayPercent = if (refScheduledIds.isNotEmpty()) {
            ((refDayDone * 100.0) / refScheduledIds.size).toInt().coerceIn(0, 100)
        } else 0

        var streak = 0
        val descDates = elapsedDates.reversed()
        for ((idx, date) in descDates.withIndex()) {
            val day = daysByDate[date]
            // Excluded event/off days and rest days do not break the streak
            if (day?.isExcluded == true) continue
            val scheduledIds = scheduledIdsOn(date)
            if (scheduledIds.isEmpty()) continue
            val doneCount = day?.doneHabitIds?.count { it in scheduledIds } ?: 0
            val rate = doneCount.toDouble() / scheduledIds.size.toDouble()
            if (rate >= AppConfig.STREAK_THRESHOLD) {
                streak++
            } else {
                if (idx == 0 && date == todayIso) continue
                break
            }
        }

        val weekDates = elapsedDates.takeLast(7)
        var weekDone = 0
        var weekPossible = 0
        weekDates.forEach { date ->
            val day = daysByDate[date]
            if (day?.isExcluded == true) return@forEach
            val scheduledIds = scheduledIdsOn(date)
            weekPossible += scheduledIds.size
            if (day != null && scheduledIds.isNotEmpty()) {
                weekDone += day.doneHabitIds.count { it in scheduledIds }
            }
        }
        val weekAvg = if (weekPossible > 0) ((weekDone * 100.0) / weekPossible).toInt().coerceIn(0, 100) else 0

        return SprintStats(
            overallRatePercent = overallRate.coerceIn(0, 100),
            totalDone = totalDone,
            totalPossible = totalPossible,
            currentStreak = streak,
            activeHabitsCount = activeHabits.size,
            daysElapsedCount = elapsedDates.size,
            todayPercent = todayPercent,
            weekAveragePercent = weekAvg
        )
    }

    /**
     * Sanitized stats computed strictly over non-PRIVATE habits (SHARED + MASKED)
     * so PRIVATE habits never leak into circle totals, percentages, or streaks.
     */
    fun calculateSanitizedForPublishing(
        sprint: PersonalSprint,
        habits: List<PersonalHabit>,
        daysByDate: Map<String, PersonalDay>,
        todayIso: String = SprintDateUtils.todayIso()
    ): Pair<List<PublishedHabit>, SprintStats> {
        val visibleHabits = habits
            .filter { !it.archived && it.habitPrivacy() != HabitPrivacy.PRIVATE }
            .sortedBy { it.order }

        val publishedHabits = visibleHabits.map { h ->
            val p = h.habitPrivacy()
            val masked = p == HabitPrivacy.MASKED
            val selective = p == HabitPrivacy.SELECTED
            PublishedHabit(
                id = h.id,
                displayName = if (masked) "Private habit" else h.name,
                type = h.type,
                identity = if (masked) "" else h.identity,
                target = if (masked) "" else h.target,
                order = h.order,
                masked = masked,
                selective = selective,
                visibleToUids = if (selective) h.visibleToUids.distinct() else emptyList()
            )
        }

        val stats = calculate(sprint, visibleHabits, daysByDate, todayIso)
        return publishedHabits to stats
    }
}

@Keep
@IgnoreExtraProperties
data class AppUpdateInfo(
    @DocumentId val id: String = "",
    val latestVersionCode: Int = 0,
    val latestVersionName: String = "",
    val apkUrl: String = "",
    val releaseNotes: String = "",
    val forceUpdate: Boolean = false
) {
    fun hasNewerVersion(currentVersionCode: Int): Boolean =
        latestVersionCode > currentVersionCode && com.example.AppConfig.isSafeHttpsUrl(apkUrl)
}
