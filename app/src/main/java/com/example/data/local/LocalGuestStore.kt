package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.AppConfig
import com.example.data.model.AppUsageEntry
import com.example.data.model.GoalHorizon
import com.example.data.model.GoalMilestone
import com.example.data.model.GoalPeriodType
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.IdentityCheckpoint
import com.example.data.model.IdentityPillar
import com.example.data.model.ItemReminderConfig
import com.example.data.model.ParsedTrackerImport
import com.example.data.model.PeriodReview
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalIdentity
import com.example.data.model.PersonalScreenTime
import com.example.data.model.PersonalSprint
import com.example.data.model.PersonalTodo
import com.example.data.model.ScheduleEvent
import com.example.data.model.SprintDateUtils
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class GuestCoreSnapshot(
    val profile: UserProfile,
    val sprints: List<PersonalSprint>,
    val habitsBySprint: Map<String, List<PersonalHabit>>,
    val daysBySprint: Map<String, Map<String, PersonalDay>>
)

data class GuestExtendedSnapshot(
    val todos: List<PersonalTodo>,
    val scheduleEvents: List<ScheduleEvent>,
    val goals: List<PersonalGoal>,
    val reviews: List<PeriodReview>,
    val screenTimeByDate: Map<String, PersonalScreenTime>,
    val identity: PersonalIdentity = PersonalIdentity()
)

/**
 * 100% device-local persistence store for Guest Mode sessions.
 * Never calls Firebase Auth anonymous sign-in or Firestore while in Guest Mode.
 * When a Guest upgrades to a Google Account, all local records are migrated into their
 * zero-knowledge encrypted Firestore vault and wiped from this local store.
 */
class LocalGuestStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    // =========================================================================
    // PROFILE
    // =========================================================================

    fun getProfile(): UserProfile = synchronized(lock) {
        val raw = prefs.getString(KEY_PROFILE, null)
        if (raw.isNullOrBlank()) {
            return UserProfile(
                uid = GUEST_UID,
                displayName = "Guest",
                avatarColor = "#FF2E88",
                onboardingCompleted = false
            )
        }
        return runCatching {
            val j = JSONObject(raw)
            UserProfile(
                uid = GUEST_UID,
                displayName = j.optString("displayName", "Guest").ifBlank { "Guest" },
                avatarColor = j.optString("avatarColor", "#FF2E88").ifBlank { "#FF2E88" },
                onboardingCompleted = j.optBoolean("onboardingCompleted", false)
            )
        }.getOrElse {
            UserProfile(uid = GUEST_UID, displayName = "Guest", avatarColor = "#FF2E88")
        }
    }

    fun saveProfile(
        displayName: String,
        avatarColor: String,
        onboardingCompleted: Boolean? = null
    ): UserProfile = synchronized(lock) {
        val current = getProfile()
        val updated = current.copy(
            uid = GUEST_UID,
            displayName = displayName.trim().ifBlank { "Guest" }.take(60),
            avatarColor = avatarColor.ifBlank { "#FF2E88" },
            onboardingCompleted = onboardingCompleted ?: current.onboardingCompleted
        )
        val json = JSONObject()
            .put("displayName", updated.displayName)
            .put("avatarColor", updated.avatarColor)
            .put("onboardingCompleted", updated.onboardingCompleted)
        prefs.edit().putString(KEY_PROFILE, json.toString()).commit()
        updated
    }

    // =========================================================================
    // SPRINTS, HABITS & DAYS
    // =========================================================================

    fun getSprints(): List<PersonalSprint> = synchronized(lock) {
        readSprintsLocked().sortedByDescending { it.startDate }
    }

    fun ensureDefaultSprint(): PersonalSprint = synchronized(lock) {
        val current = readSprintsLocked()
        val existing = current.maxByOrNull { it.startDate }
        if (existing != null) return existing
        val created = PersonalSprint(
            id = "guest_sprint_${UUID.randomUUID().toString().take(8)}",
            title = AppConfig.DEFAULT_SPRINT_TITLE,
            startDate = AppConfig.DEFAULT_SPRINT_START,
            endDate = AppConfig.DEFAULT_SPRINT_END,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        writeSprintsLocked(listOf(created))
        created
    }

    fun createSprint(
        title: String,
        startDate: String,
        endDate: String,
        copyFromSprintId: String? = null
    ): PersonalSprint = synchronized(lock) {
        val existing = readSprintsLocked()
        if (existing.any { it.startDate == startDate && it.endDate == endDate }) {
            throw IllegalStateException("A sprint for $startDate – $endDate already exists.")
        }
        val cleanTitle = title.trim().ifBlank { AppConfig.DEFAULT_SPRINT_TITLE }.take(80)
        val newSprint = PersonalSprint(
            id = "guest_sprint_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            startDate = startDate,
            endDate = endDate,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        writeSprintsLocked(existing + newSprint)

        if (!copyFromSprintId.isNullOrBlank()) {
            val prevHabits = readHabitsLocked(copyFromSprintId)
                .filter { !it.archived }
                .sortedBy { it.order }
            val copied = prevHabits.mapIndexed { idx, h ->
                h.copy(
                    id = "guest_hab_${UUID.randomUUID().toString().take(8)}",
                    order = idx,
                    archived = false,
                    sharedLocked = false
                )
            }
            writeHabitsLocked(newSprint.id, copied)
        }
        newSprint
    }

    fun deleteSprint(sprintId: String) = synchronized(lock) {
        val remaining = readSprintsLocked().filter { it.id != sprintId }
        writeSprintsLocked(remaining)
        prefs.edit()
            .remove(keyHabits(sprintId))
            .remove(keyDays(sprintId))
            .commit()
    }

    fun getHabits(sprintId: String): List<PersonalHabit> = synchronized(lock) {
        readHabitsLocked(sprintId).sortedBy { it.order }
    }

    fun addHabit(
        sprintId: String,
        name: String,
        type: HabitType,
        identity: String,
        target: String,
        order: Int,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList(),
        category: String = "",
        repeatType: String = com.example.data.model.RepeatType.EVERYDAY.name,
        repeatDays: List<Int> = emptyList(),
        linkedGoalId: String = "",
        identityPillarId: String = "",
        reminders: ItemReminderConfig? = null
    ): PersonalHabit = synchronized(lock) {
        val list = readHabitsLocked(sprintId).toMutableList()
        val habit = PersonalHabit(
            id = "guest_hab_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().take(100),
            type = type.name,
            identity = identity.trim().take(80),
            target = target.trim().take(40),
            order = order.coerceAtLeast(0),
            archived = false,
            privacy = privacy.name,
            visibleToUids = if (privacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList(),
            sharedLocked = false,
            category = category.trim().take(40),
            repeatType = repeatType,
            repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
            linkedGoalId = linkedGoalId.trim(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        list.add(habit)
        writeHabitsLocked(sprintId, list)
        habit
    }

    fun updateHabit(
        sprintId: String,
        habitId: String,
        name: String,
        type: HabitType,
        identity: String,
        target: String,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList(),
        category: String = "",
        repeatType: String = com.example.data.model.RepeatType.EVERYDAY.name,
        repeatDays: List<Int> = emptyList(),
        linkedGoalId: String? = null,
        identityPillarId: String? = null,
        reminders: ItemReminderConfig? = null
    ) = synchronized(lock) {
        val list = readHabitsLocked(sprintId).map { h ->
            if (h.id == habitId) {
                h.copy(
                    name = name.trim().take(100),
                    type = type.name,
                    identity = identity.trim().take(80),
                    target = target.trim().take(40),
                    privacy = privacy.name,
                    visibleToUids = if (privacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList(),
                    category = category.trim().take(40),
                    repeatType = repeatType,
                    repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
                    linkedGoalId = linkedGoalId ?: h.linkedGoalId,
                    identityPillarId = identityPillarId ?: h.identityPillarId,
                    reminders = reminders ?: h.reminders
                )
            } else h
        }
        writeHabitsLocked(sprintId, list)
    }

    fun updateHabitPrivacy(
        sprintId: String,
        habitId: String,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList()
    ) = synchronized(lock) {
        val list = readHabitsLocked(sprintId).map { h ->
            if (h.id == habitId) {
                h.copy(
                    privacy = privacy.name,
                    visibleToUids = if (privacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList()
                )
            } else h
        }
        writeHabitsLocked(sprintId, list)
    }

    fun archiveHabit(sprintId: String, habitId: String, archived: Boolean) = synchronized(lock) {
        val list = readHabitsLocked(sprintId).map { h ->
            if (h.id == habitId) h.copy(archived = archived) else h
        }
        writeHabitsLocked(sprintId, list)
    }

    fun deleteHabit(sprintId: String, habitId: String) = synchronized(lock) {
        val list = readHabitsLocked(sprintId).filter { it.id != habitId }
        writeHabitsLocked(sprintId, list)
    }

    fun getDays(sprintId: String): Map<String, PersonalDay> = synchronized(lock) {
        readDaysLocked(sprintId)
    }

    fun saveDay(sprintId: String, day: PersonalDay) = synchronized(lock) {
        val map = readDaysLocked(sprintId).toMutableMap()
        val clean = day.copy(
            id = day.date,
            doneHabitIds = day.doneHabitIds.distinct().take(100),
            freshness = day.freshness?.coerceIn(1, 10),
            dayRating = day.dayRating?.coerceIn(1, 10),
            win = day.win.take(300),
            moodTag = day.moodTag.take(40),
            focusMinutes = day.focusMinutes?.coerceIn(0, 720),
            sleepHours = day.sleepHours?.coerceIn(0.0, 24.0),
            blocker = day.blocker.take(200),
            tomorrowFocus = day.tomorrowFocus.take(200),
            dailyNoteText = day.dailyNoteText.take(4000),
            isExcluded = day.isExcluded,
            excludeReason = day.excludeReason.take(80)
        )
        map[clean.date] = clean
        writeDaysLocked(sprintId, map)
    }

    fun importParsedTracker(parsed: ParsedTrackerImport, targetSprintId: String?): PersonalSprint = synchronized(lock) {
        val includedHabits = parsed.habits.filter { it.included && it.name.isNotBlank() }

        if (parsed.addToActiveSprint && !targetSprintId.isNullOrBlank()) {
            val sprint = readSprintsLocked().firstOrNull { it.id == targetSprintId }
                ?: ensureDefaultSprint()
            val habits = readHabitsLocked(sprint.id).toMutableList()
            val nameToId = habits.associate { it.name.trim().lowercase() to it.id }.toMutableMap()
            var nextOrder = (habits.maxOfOrNull { it.order } ?: -1) + 1

            includedHabits.forEach { draft ->
                val lower = draft.name.trim().lowercase()
                if (lower !in nameToId) {
                    val model = PersonalHabit(
                        id = "guest_hab_${UUID.randomUUID().toString().take(8)}",
                        name = draft.name.trim().take(100),
                        type = draft.type.name,
                        identity = draft.identity.trim().take(80),
                        target = draft.target.trim().take(40),
                        order = nextOrder++,
                        archived = false,
                        privacy = draft.privacy.name,
                        visibleToUids = if (draft.privacy == HabitPrivacy.SELECTED) draft.visibleToUids.distinct() else emptyList(),
                        sharedLocked = false
                    )
                    nameToId[lower] = model.id
                    habits.add(model)
                }
            }
            writeHabitsLocked(sprint.id, habits)

            val days = readDaysLocked(sprint.id).toMutableMap()
            parsed.days.forEach { dayDraft ->
                if (SprintDateUtils.parseOrNull(dayDraft.date) == null) return@forEach
                val newDoneIds = dayDraft.doneHabitNames.mapNotNull { nameToId[it.trim().lowercase()] }
                if (newDoneIds.isEmpty() && dayDraft.freshness == null && dayDraft.dayRating == null && dayDraft.win.isBlank()) {
                    return@forEach
                }
                val prev = days[dayDraft.date]
                days[dayDraft.date] = PersonalDay(
                    id = dayDraft.date,
                    date = dayDraft.date,
                    doneHabitIds = ((prev?.doneHabitIds ?: emptyList()) + newDoneIds).distinct().take(100),
                    freshness = dayDraft.freshness?.coerceIn(1, 10) ?: prev?.freshness,
                    dayRating = dayDraft.dayRating?.coerceIn(1, 10) ?: prev?.dayRating,
                    win = dayDraft.win.trim().take(300).ifBlank { prev?.win.orEmpty() }
                )
            }
            writeDaysLocked(sprint.id, days)
            return sprint
        }

        val cleanTitle = parsed.sprintTitle.trim().ifBlank { AppConfig.DEFAULT_SPRINT_TITLE }.take(80)
        val newSprint = PersonalSprint(
            id = "guest_sprint_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            startDate = parsed.startDate,
            endDate = parsed.endDate,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        writeSprintsLocked(readSprintsLocked() + newSprint)

        val nameToId = mutableMapOf<String, String>()
        val habits = includedHabits.mapIndexed { idx, draft ->
            val id = "guest_hab_${UUID.randomUUID().toString().take(8)}"
            nameToId[draft.name.trim().lowercase()] = id
            PersonalHabit(
                id = id,
                name = draft.name.trim().take(100),
                type = draft.type.name,
                identity = draft.identity.trim().take(80),
                target = draft.target.trim().take(40),
                order = idx,
                archived = false,
                privacy = draft.privacy.name,
                visibleToUids = if (draft.privacy == HabitPrivacy.SELECTED) draft.visibleToUids.distinct() else emptyList(),
                sharedLocked = false
            )
        }
        writeHabitsLocked(newSprint.id, habits)

        val days = mutableMapOf<String, PersonalDay>()
        parsed.days.forEach { dayDraft ->
            if (SprintDateUtils.parseOrNull(dayDraft.date) == null) return@forEach
            val doneIds = dayDraft.doneHabitNames.mapNotNull { nameToId[it.trim().lowercase()] }.distinct()
            if (doneIds.isEmpty() && dayDraft.freshness == null && dayDraft.dayRating == null && dayDraft.win.isBlank()) {
                return@forEach
            }
            days[dayDraft.date] = PersonalDay(
                id = dayDraft.date,
                date = dayDraft.date,
                doneHabitIds = doneIds,
                freshness = dayDraft.freshness?.coerceIn(1, 10),
                dayRating = dayDraft.dayRating?.coerceIn(1, 10),
                win = dayDraft.win.trim().take(300)
            )
        }
        writeDaysLocked(newSprint.id, days)
        newSprint
    }

    // =========================================================================
    // EXTENDED FEATURES (TO-DOS, SCHEDULE, GOALS, REVIEWS, SCREEN TIME)
    // =========================================================================

    fun getTodos(): List<PersonalTodo> = synchronized(lock) { readTodosLocked() }

    fun addTodo(
        title: String,
        dueDate: String?,
        visibleToCircle: Boolean = false,
        category: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        identityPillarId: String = "",
        reminders: ItemReminderConfig? = null
    ): List<PersonalTodo> = synchronized(lock) {
        val current = readTodosLocked()
        val item = PersonalTodo(
            id = "guest_todo_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().take(140),
            dueDate = dueDate?.trim()?.ifBlank { null },
            done = false,
            visibleToCircle = visibleToCircle,
            category = category.trim().take(40),
            linkedGoalId = linkedGoalId.trim(),
            repeatType = repeatType,
            repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        val updated = listOf(item) + current
        writeTodosLocked(updated)
        updated
    }

    fun updateTodo(
        todoId: String,
        title: String,
        dueDate: String?,
        visibleToCircle: Boolean,
        category: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        identityPillarId: String? = null,
        reminders: ItemReminderConfig? = null
    ): List<PersonalTodo> = synchronized(lock) {
        val updated = readTodosLocked().map {
            if (it.id == todoId) {
                it.copy(
                    title = title.trim().take(140),
                    dueDate = dueDate?.trim()?.ifBlank { null },
                    visibleToCircle = visibleToCircle,
                    category = category.trim().take(40),
                    linkedGoalId = linkedGoalId.trim(),
                    repeatType = repeatType,
                    repeatDays = repeatDays.filter { d -> d in 1..7 }.distinct().sorted(),
                    identityPillarId = identityPillarId ?: it.identityPillarId,
                    reminders = reminders ?: it.reminders
                )
            } else it
        }
        writeTodosLocked(updated)
        updated
    }

    fun toggleTodo(todoId: String, done: Boolean): List<PersonalTodo> = synchronized(lock) {
        val updated = readTodosLocked().map { if (it.id == todoId) it.copy(done = done) else it }
        writeTodosLocked(updated)
        updated
    }

    fun setTodoVisibleToCircle(todoId: String, visible: Boolean): List<PersonalTodo> = synchronized(lock) {
        val updated = readTodosLocked().map { if (it.id == todoId) it.copy(visibleToCircle = visible) else it }
        writeTodosLocked(updated)
        updated
    }

    fun deleteTodo(todoId: String): List<PersonalTodo> = synchronized(lock) {
        val updated = readTodosLocked().filter { it.id != todoId }
        writeTodosLocked(updated)
        updated
    }

    fun getScheduleEvents(): List<ScheduleEvent> = synchronized(lock) {
        readScheduleLocked().sortedWith(compareBy<ScheduleEvent> { it.date }.thenBy { it.startMinute })
    }

    fun addScheduleEvent(
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        category: String = "",
        linkedTodoId: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        identityPillarId: String = "",
        reminders: ItemReminderConfig? = null
    ): List<ScheduleEvent> = synchronized(lock) {
        val safeStart = startMinute.coerceIn(0, 1438)
        val safeEnd = endMinute.coerceIn(safeStart + 1, 1439)
        val event = ScheduleEvent(
            id = "guest_evt_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().take(120),
            date = date,
            startMinute = safeStart,
            endMinute = safeEnd,
            notes = notes.trim().take(240),
            category = category.trim().take(40),
            linkedTodoId = linkedTodoId.trim(),
            linkedGoalId = linkedGoalId.trim(),
            repeatType = repeatType,
            repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        val updated = (readScheduleLocked() + event)
            .sortedWith(compareBy<ScheduleEvent> { it.date }.thenBy { it.startMinute })
        writeScheduleLocked(updated)
        updated
    }

    fun updateScheduleEvent(
        eventId: String,
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        category: String = "",
        linkedTodoId: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        identityPillarId: String? = null,
        reminders: ItemReminderConfig? = null
    ): List<ScheduleEvent> = synchronized(lock) {
        val safeStart = startMinute.coerceIn(0, 1438)
        val safeEnd = endMinute.coerceIn(safeStart + 1, 1439)
        val updated = readScheduleLocked().map { ev ->
            if (ev.id == eventId) {
                ev.copy(
                    title = title.trim().take(120),
                    date = date,
                    startMinute = safeStart,
                    endMinute = safeEnd,
                    notes = notes.trim().take(240),
                    category = category.trim().take(40),
                    linkedTodoId = linkedTodoId.trim(),
                    linkedGoalId = linkedGoalId.trim(),
                    repeatType = repeatType,
                    repeatDays = repeatDays.filter { d -> d in 1..7 }.distinct().sorted(),
                    identityPillarId = identityPillarId ?: ev.identityPillarId,
                    reminders = reminders ?: ev.reminders
                )
            } else ev
        }.sortedWith(compareBy<ScheduleEvent> { it.date }.thenBy { it.startMinute })
        writeScheduleLocked(updated)
        updated
    }

    fun deleteScheduleEvent(eventId: String): List<ScheduleEvent> = synchronized(lock) {
        val updated = readScheduleLocked().filter { it.id != eventId }
            .sortedWith(compareBy<ScheduleEvent> { it.date }.thenBy { it.startMinute })
        writeScheduleLocked(updated)
        updated
    }

    fun getGoals(): List<PersonalGoal> = synchronized(lock) { readGoalsLocked() }

    fun addGoal(
        title: String,
        periodType: GoalPeriodType,
        periodKey: String,
        description: String = "",
        dueDate: String? = null,
        reminderDaysBefore: Int = 3,
        actionStep: String = "",
        milestones: List<GoalMilestone> = emptyList(),
        category: String = "",
        horizon: String = GoalHorizon.SHORT_TERM.name,
        targetDate: String? = null,
        parentGoalId: String = "",
        identityPillarId: String = "",
        reminders: ItemReminderConfig? = null
    ): List<PersonalGoal> = synchronized(lock) {
        val goal = PersonalGoal(
            id = "guest_goal_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().take(140),
            periodType = periodType.name,
            periodKey = periodKey,
            progress = 0,
            category = category.trim().take(40),
            description = description.trim().take(300),
            dueDate = dueDate?.trim()?.ifBlank { null },
            reminderDaysBefore = reminderDaysBefore.coerceIn(0, 14),
            actionStep = actionStep.trim().take(140),
            milestones = milestones,
            horizon = GoalHorizon.fromRaw(horizon).name,
            targetDate = targetDate?.trim()?.ifBlank { null },
            parentGoalId = parentGoalId.trim(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        val updated = listOf(goal) + readGoalsLocked()
        writeGoalsLocked(updated)
        updated
    }

    fun updateGoal(updatedGoal: PersonalGoal): List<PersonalGoal> = synchronized(lock) {
        val clamped = updatedGoal.copy(progress = updatedGoal.effectiveProgress())
        val updated = readGoalsLocked().map { if (it.id == clamped.id) clamped else it }
        writeGoalsLocked(updated)
        updated
    }

    fun updateGoalProgress(goalId: String, progress: Int): List<PersonalGoal> = synchronized(lock) {
        val clamped = progress.coerceIn(0, 100)
        val updated = readGoalsLocked().map { if (it.id == goalId) it.copy(progress = clamped) else it }
        writeGoalsLocked(updated)
        updated
    }

    fun deleteGoal(goalId: String): List<PersonalGoal> = synchronized(lock) {
        val updated = readGoalsLocked().filter { it.id != goalId }
        writeGoalsLocked(updated)
        updated
    }

    fun getReviews(): List<PeriodReview> = synchronized(lock) {
        readReviewsLocked().sortedByDescending { it.periodKey }
    }

    fun savePeriodReview(
        periodType: GoalPeriodType,
        periodKey: String,
        wins: String,
        misses: String,
        nextFocus: String,
        energyScore: Int? = null,
        lesson: String = "",
        identityAlignmentScore: Int? = null
    ): List<PeriodReview> = synchronized(lock) {
        val docId = "${periodType.name.lowercase()}_$periodKey"
        val model = PeriodReview(
            id = docId,
            periodType = periodType.name,
            periodKey = periodKey,
            wins = wins.trim().take(600),
            misses = misses.trim().take(600),
            nextFocus = nextFocus.trim().take(600),
            energyScore = energyScore?.coerceIn(1, 10),
            lesson = lesson.trim().take(400),
            identityAlignmentScore = identityAlignmentScore?.coerceIn(1, 10)
        )
        val current = readReviewsLocked().filter { it.id != docId }
        val updated = (listOf(model) + current).sortedByDescending { it.periodKey }
        writeReviewsLocked(updated)
        updated
    }

    fun getScreenTimeByDate(): Map<String, PersonalScreenTime> = synchronized(lock) {
        readScreenTimeLocked()
    }

    fun saveScreenTime(record: PersonalScreenTime): Map<String, PersonalScreenTime> = synchronized(lock) {
        val current = readScreenTimeLocked().toMutableMap()
        current[record.date] = record.copy(id = record.date)
        writeScreenTimeLocked(current)
        current
    }

    // =========================================================================
    // PERSONAL IDENTITY (PHASE 1 — LOCAL ONLY IN GUEST MODE)
    // =========================================================================

    fun getIdentity(): PersonalIdentity = synchronized(lock) {
        readIdentityLocked()
    }

    fun saveIdentity(identity: PersonalIdentity): PersonalIdentity = synchronized(lock) {
        val clean = com.example.data.repository.IdentityRepository.sanitizeIdentity(identity)
        writeIdentityLocked(clean)
        clean
    }

    fun dismissTodayIdentityCard(): PersonalIdentity = synchronized(lock) {
        val updated = readIdentityLocked().copy(todayCardDismissed = true)
        writeIdentityLocked(updated)
        updated
    }

    // =========================================================================
    // MIGRATION & CLEANUP
    // =========================================================================

    fun hasCoreDataToMigrate(): Boolean = synchronized(lock) {
        val sprints = readSprintsLocked()
        val hasHabitsOrDays = sprints.any { s ->
            readHabitsLocked(s.id).isNotEmpty() || readDaysLocked(s.id).isNotEmpty()
        }
        val profile = getProfile()
        val hasCustomProfile = profile.displayName != "Guest" || profile.onboardingCompleted
        sprints.size > 1 || hasHabitsOrDays || hasCustomProfile
    }

    fun hasExtendedDataToMigrate(): Boolean = synchronized(lock) {
        val id = readIdentityLocked()
        readTodosLocked().isNotEmpty() ||
            readScheduleLocked().isNotEmpty() ||
            readGoalsLocked().isNotEmpty() ||
            readReviewsLocked().isNotEmpty() ||
            readScreenTimeLocked().isNotEmpty() ||
            id.hasAnyIdentity() ||
            id.todayCardDismissed
    }

    fun snapshotCoreData(): GuestCoreSnapshot = synchronized(lock) {
        val sprints = readSprintsLocked()
        val habitsBySprint = sprints.associate { it.id to readHabitsLocked(it.id) }
        val daysBySprint = sprints.associate { it.id to readDaysLocked(it.id) }
        GuestCoreSnapshot(
            profile = getProfile(),
            sprints = sprints,
            habitsBySprint = habitsBySprint,
            daysBySprint = daysBySprint
        )
    }

    fun snapshotExtendedData(): GuestExtendedSnapshot = synchronized(lock) {
        GuestExtendedSnapshot(
            todos = readTodosLocked(),
            scheduleEvents = readScheduleLocked(),
            goals = readGoalsLocked(),
            reviews = readReviewsLocked(),
            screenTimeByDate = readScreenTimeLocked(),
            identity = readIdentityLocked()
        )
    }

    fun clearCoreData() = synchronized(lock) {
        val sprints = readSprintsLocked()
        val editor = prefs.edit()
            .remove(KEY_PROFILE)
            .remove(KEY_SPRINTS)
        sprints.forEach {
            editor.remove(keyHabits(it.id)).remove(keyDays(it.id))
        }
        editor.commit()
    }

    fun clearExtendedData() = synchronized(lock) {
        prefs.edit()
            .remove(KEY_TODOS)
            .remove(KEY_SCHEDULE)
            .remove(KEY_GOALS)
            .remove(KEY_REVIEWS)
            .remove(KEY_SCREEN_TIME)
            .remove(KEY_IDENTITY)
            .commit()
    }

    fun clearAll() = synchronized(lock) {
        prefs.edit().clear().commit()
    }

    // =========================================================================
    // JSON SERIALIZATION HELPERS
    // =========================================================================

    private fun keyHabits(sprintId: String) = "habits_$sprintId"
    private fun keyDays(sprintId: String) = "days_$sprintId"

    private fun readSprintsLocked(): List<PersonalSprint> {
        val raw = prefs.getString(KEY_SPRINTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                PersonalSprint(
                    id = j.getString("id"),
                    title = j.optString("title", AppConfig.DEFAULT_SPRINT_TITLE),
                    startDate = j.optString("startDate", AppConfig.DEFAULT_SPRINT_START),
                    endDate = j.optString("endDate", AppConfig.DEFAULT_SPRINT_END)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeSprintsLocked(list: List<PersonalSprint>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("title", s.title)
                    .put("startDate", s.startDate)
                    .put("endDate", s.endDate)
            )
        }
        prefs.edit().putString(KEY_SPRINTS, arr.toString()).commit()
    }

    private fun readHabitsLocked(sprintId: String): List<PersonalHabit> {
        val raw = prefs.getString(keyHabits(sprintId), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val visArr = j.optJSONArray("visibleToUids")
                val visible = if (visArr != null) {
                    (0 until visArr.length()).mapNotNull { idx -> visArr.optString(idx).takeIf { it.isNotBlank() } }
                } else emptyList()
                val rdArr = j.optJSONArray("repeatDays")
                val repeatDays = if (rdArr != null) {
                    (0 until rdArr.length()).mapNotNull { idx -> rdArr.optInt(idx).takeIf { it in 1..7 } }
                } else emptyList()
                PersonalHabit(
                    id = j.getString("id"),
                    name = j.optString("name", ""),
                    type = j.optString("type", HabitType.TO_PURSUE.name),
                    identity = j.optString("identity", ""),
                    target = j.optString("target", ""),
                    order = j.optInt("order", i),
                    archived = j.optBoolean("archived", false),
                    privacy = j.optString("privacy", HabitPrivacy.PRIVATE.name),
                    visibleToUids = visible,
                    sharedLocked = false,
                    category = j.optString("category", ""),
                    repeatType = j.optString("repeatType", com.example.data.model.RepeatType.EVERYDAY.name),
                    repeatDays = repeatDays,
                    linkedGoalId = j.optString("linkedGoalId", ""),
                    identityPillarId = j.optString("identityPillarId", ""),
                    reminders = j.optJSONObject("reminders")?.let { reminderFromJson(it) }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeHabitsLocked(sprintId: String, list: List<PersonalHabit>) {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("name", h.name)
                    .put("type", h.type)
                    .put("identity", h.identity)
                    .put("target", h.target)
                    .put("order", h.order)
                    .put("archived", h.archived)
                    .put("privacy", h.privacy)
                    .put("visibleToUids", JSONArray(h.visibleToUids))
                    .put("category", h.category)
                    .put("repeatType", h.repeatType)
                    .put("repeatDays", JSONArray(h.repeatDays))
                    .put("linkedGoalId", h.linkedGoalId)
                    .put("identityPillarId", h.identityPillarId)
                    .put("reminders", reminderToJson(h.reminders) ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(keyHabits(sprintId), arr.toString()).commit()
    }

    private fun readDaysLocked(sprintId: String): Map<String, PersonalDay> {
        val raw = prefs.getString(keyDays(sprintId), null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, PersonalDay>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val date = keys.next()
                val j = obj.getJSONObject(date)
                val doneArr = j.optJSONArray("done") ?: JSONArray()
                val doneList = (0 until doneArr.length()).map { doneArr.getString(it) }
                val freshness = if (j.has("freshness") && !j.isNull("freshness")) j.getInt("freshness") else null
                val rating = if (j.has("dayRating") && !j.isNull("dayRating")) j.getInt("dayRating") else null
                val focusMin = if (j.has("focusMinutes") && !j.isNull("focusMinutes")) j.getInt("focusMinutes") else null
                val sleepHrs = if (j.has("sleepHours") && !j.isNull("sleepHours")) j.getDouble("sleepHours") else null
                map[date] = PersonalDay(
                    id = date,
                    date = date,
                    doneHabitIds = doneList,
                    freshness = freshness,
                    dayRating = rating,
                    win = j.optString("win", ""),
                    moodTag = j.optString("moodTag", ""),
                    focusMinutes = focusMin,
                    sleepHours = sleepHrs,
                    blocker = j.optString("blocker", ""),
                    tomorrowFocus = j.optString("tomorrowFocus", ""),
                    dailyNoteText = j.optString("dailyNoteText", ""),
                    isExcluded = j.optBoolean("isExcluded", false),
                    excludeReason = j.optString("excludeReason", "")
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun writeDaysLocked(sprintId: String, map: Map<String, PersonalDay>) {
        val root = JSONObject()
        map.forEach { (date, d) ->
            val doneArr = JSONArray().apply { d.doneHabitIds.forEach { put(it) } }
            val j = JSONObject()
                .put("done", doneArr)
                .put("freshness", d.freshness ?: JSONObject.NULL)
                .put("dayRating", d.dayRating ?: JSONObject.NULL)
                .put("win", d.win)
                .put("moodTag", d.moodTag)
                .put("focusMinutes", d.focusMinutes ?: JSONObject.NULL)
                .put("sleepHours", d.sleepHours ?: JSONObject.NULL)
                .put("blocker", d.blocker)
                .put("tomorrowFocus", d.tomorrowFocus)
                .put("dailyNoteText", d.dailyNoteText)
                .put("isExcluded", d.isExcluded)
                .put("excludeReason", d.excludeReason)
            root.put(date, j)
        }
        prefs.edit().putString(keyDays(sprintId), root.toString()).commit()
    }

    private fun readTodosLocked(): List<PersonalTodo> {
        val raw = prefs.getString(KEY_TODOS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val rdArr = j.optJSONArray("repeatDays")
                val repeatDays = if (rdArr != null) {
                    (0 until rdArr.length()).mapNotNull { idx -> rdArr.optInt(idx).takeIf { it in 1..7 } }
                } else emptyList()
                PersonalTodo(
                    id = j.getString("id"),
                    title = j.optString("title", ""),
                    dueDate = j.optString("dueDate", "").ifBlank { null },
                    done = j.optBoolean("done", false),
                    visibleToCircle = j.optBoolean("visibleToCircle", false),
                    category = j.optString("category", ""),
                    linkedGoalId = j.optString("linkedGoalId", ""),
                    repeatType = j.optString("repeatType", com.example.data.model.RepeatType.ONCE.name),
                    repeatDays = repeatDays,
                    identityPillarId = j.optString("identityPillarId", ""),
                    reminders = j.optJSONObject("reminders")?.let { reminderFromJson(it) }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeTodosLocked(list: List<PersonalTodo>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("dueDate", t.dueDate ?: "")
                    .put("done", t.done)
                    .put("visibleToCircle", t.visibleToCircle)
                    .put("category", t.category)
                    .put("linkedGoalId", t.linkedGoalId)
                    .put("repeatType", t.repeatType)
                    .put("repeatDays", JSONArray(t.repeatDays))
                    .put("identityPillarId", t.identityPillarId)
                    .put("reminders", reminderToJson(t.reminders) ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(KEY_TODOS, arr.toString()).commit()
    }

    private fun readScheduleLocked(): List<ScheduleEvent> {
        val raw = prefs.getString(KEY_SCHEDULE, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val rdArr = j.optJSONArray("repeatDays")
                val repeatDays = if (rdArr != null) {
                    (0 until rdArr.length()).mapNotNull { idx -> rdArr.optInt(idx).takeIf { it in 1..7 } }
                } else emptyList()
                ScheduleEvent(
                    id = j.getString("id"),
                    title = j.optString("title", ""),
                    date = j.optString("date", SprintDateUtils.todayIso()),
                    startMinute = j.optInt("startMinute", 540),
                    endMinute = j.optInt("endMinute", 600),
                    notes = j.optString("notes", ""),
                    category = j.optString("category", ""),
                    linkedTodoId = j.optString("linkedTodoId", ""),
                    linkedGoalId = j.optString("linkedGoalId", ""),
                    repeatType = j.optString("repeatType", com.example.data.model.RepeatType.ONCE.name),
                    repeatDays = repeatDays,
                    identityPillarId = j.optString("identityPillarId", ""),
                    reminders = j.optJSONObject("reminders")?.let { reminderFromJson(it) }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeScheduleLocked(list: List<ScheduleEvent>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("date", e.date)
                    .put("startMinute", e.startMinute)
                    .put("endMinute", e.endMinute)
                    .put("notes", e.notes)
                    .put("category", e.category)
                    .put("linkedTodoId", e.linkedTodoId)
                    .put("linkedGoalId", e.linkedGoalId)
                    .put("repeatType", e.repeatType)
                    .put("repeatDays", JSONArray(e.repeatDays))
                    .put("identityPillarId", e.identityPillarId)
                    .put("reminders", reminderToJson(e.reminders) ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(KEY_SCHEDULE, arr.toString()).commit()
    }

    private fun readGoalsLocked(): List<PersonalGoal> {
        val raw = prefs.getString(KEY_GOALS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val mArr = j.optJSONArray("milestones") ?: JSONArray()
                val milestones = (0 until mArr.length()).mapNotNull { idx ->
                    val mo = mArr.optJSONObject(idx) ?: return@mapNotNull null
                    val mTitle = mo.optString("title").trim()
                    if (mTitle.isEmpty()) return@mapNotNull null
                    GoalMilestone(
                        id = mo.optString("id").ifBlank { "m_$idx" },
                        title = mTitle,
                        done = mo.optBoolean("done", false)
                    )
                }
                PersonalGoal(
                    id = j.getString("id"),
                    title = j.optString("title", ""),
                    periodType = j.optString("periodType", GoalPeriodType.WEEKLY.name),
                    periodKey = j.optString("periodKey", ""),
                    progress = j.optInt("progress", 0),
                    category = j.optString("category", ""),
                    description = j.optString("description", ""),
                    dueDate = j.optString("dueDate", "").ifBlank { null },
                    reminderDaysBefore = j.optInt("reminderDaysBefore", 3).coerceIn(0, 14),
                    actionStep = j.optString("actionStep", ""),
                    milestones = milestones,
                    horizon = j.optString("horizon", GoalHorizon.SHORT_TERM.name),
                    targetDate = j.optString("targetDate", "").ifBlank { null },
                    parentGoalId = j.optString("parentGoalId", ""),
                    identityPillarId = j.optString("identityPillarId", ""),
                    reminders = j.optJSONObject("reminders")?.let { reminderFromJson(it) }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeGoalsLocked(list: List<PersonalGoal>) {
        val arr = JSONArray()
        list.forEach { g ->
            val mArr = JSONArray()
            g.milestones.forEach { m ->
                mArr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("title", m.title)
                        .put("done", m.done)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", g.id)
                    .put("title", g.title)
                    .put("periodType", g.periodType)
                    .put("periodKey", g.periodKey)
                    .put("progress", g.effectiveProgress())
                    .put("category", g.category)
                    .put("description", g.description)
                    .put("dueDate", g.dueDate ?: "")
                    .put("reminderDaysBefore", g.reminderDaysBefore)
                    .put("actionStep", g.actionStep)
                    .put("milestones", mArr)
                    .put("horizon", g.horizon)
                    .put("targetDate", g.targetDate ?: "")
                    .put("parentGoalId", g.parentGoalId)
                    .put("identityPillarId", g.identityPillarId)
                    .put("reminders", reminderToJson(g.reminders) ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(KEY_GOALS, arr.toString()).commit()
    }

    private fun readReviewsLocked(): List<PeriodReview> {
        val raw = prefs.getString(KEY_REVIEWS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val energy = if (j.has("energyScore") && !j.isNull("energyScore")) j.getInt("energyScore") else null
                val alignment = if (j.has("identityAlignmentScore") && !j.isNull("identityAlignmentScore")) {
                    j.getInt("identityAlignmentScore").coerceIn(1, 10)
                } else null
                PeriodReview(
                    id = j.getString("id"),
                    periodType = j.optString("periodType", GoalPeriodType.WEEKLY.name),
                    periodKey = j.optString("periodKey", ""),
                    wins = j.optString("wins", ""),
                    misses = j.optString("misses", ""),
                    nextFocus = j.optString("nextFocus", ""),
                    energyScore = energy,
                    lesson = j.optString("lesson", ""),
                    identityAlignmentScore = alignment
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeReviewsLocked(list: List<PeriodReview>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("periodType", r.periodType)
                    .put("periodKey", r.periodKey)
                    .put("wins", r.wins)
                    .put("misses", r.misses)
                    .put("nextFocus", r.nextFocus)
                    .put("energyScore", r.energyScore ?: JSONObject.NULL)
                    .put("lesson", r.lesson)
                    .put("identityAlignmentScore", r.identityAlignmentScore ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(KEY_REVIEWS, arr.toString()).commit()
    }

    private fun readScreenTimeLocked(): Map<String, PersonalScreenTime> {
        val raw = prefs.getString(KEY_SCREEN_TIME, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val map = mutableMapOf<String, PersonalScreenTime>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val date = keys.next()
                val j = root.getJSONObject(date)
                val appsArr = j.optJSONArray("topApps") ?: JSONArray()
                val apps = (0 until appsArr.length()).map { idx ->
                    val aj = appsArr.getJSONObject(idx)
                    AppUsageEntry(
                        appName = aj.optString("appName", ""),
                        packageName = aj.optString("packageName", ""),
                        minutes = aj.optInt("minutes", 0)
                    )
                }
                map[date] = PersonalScreenTime(
                    id = date,
                    date = date,
                    totalMinutes = j.optInt("totalMinutes", 0),
                    topApps = apps
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun writeScreenTimeLocked(map: Map<String, PersonalScreenTime>) {
        val root = JSONObject()
        map.forEach { (date, st) ->
            val appsArr = JSONArray()
            st.topApps.forEach { app ->
                appsArr.put(
                    JSONObject()
                        .put("appName", app.appName)
                        .put("packageName", app.packageName)
                        .put("minutes", app.minutes)
                )
            }
            root.put(
                date,
                JSONObject()
                    .put("totalMinutes", st.totalMinutes)
                    .put("topApps", appsArr)
            )
        }
        prefs.edit().putString(KEY_SCREEN_TIME, root.toString()).commit()
    }

    private fun reminderToJson(cfg: ItemReminderConfig?): JSONObject? {
        if (cfg == null) return null
        return JSONObject()
            .put("enabled", cfg.enabled)
            .put("offsets", JSONArray(cfg.offsets))
            .put("customHour", cfg.customHour ?: JSONObject.NULL)
            .put("customMinute", cfg.customMinute ?: JSONObject.NULL)
            .put("bypassQuietHours", cfg.bypassQuietHours)
    }

    private fun reminderFromJson(j: JSONObject): ItemReminderConfig {
        val offArr = j.optJSONArray("offsets") ?: JSONArray()
        val offsets = (0 until offArr.length()).mapNotNull { i -> offArr.optString(i).takeIf { it.isNotBlank() } }
        val ch = if (j.has("customHour") && !j.isNull("customHour")) j.getInt("customHour") else null
        val cm = if (j.has("customMinute") && !j.isNull("customMinute")) j.getInt("customMinute") else null
        return ItemReminderConfig(
            enabled = j.optBoolean("enabled", false),
            offsets = offsets,
            customHour = ch,
            customMinute = cm,
            bypassQuietHours = j.optBoolean("bypassQuietHours", false)
        )
    }

    private fun readIdentityLocked(): PersonalIdentity {
        val raw = prefs.getString(KEY_IDENTITY, null) ?: return PersonalIdentity()
        return runCatching {
            val j = JSONObject(raw)
            val tagsArr = j.optJSONArray("patternTags") ?: JSONArray()
            val tags = (0 until tagsArr.length()).mapNotNull { i -> tagsArr.optString(i).takeIf { it.isNotBlank() } }
            val pArr = j.optJSONArray("pillars") ?: JSONArray()
            val pillars = (0 until pArr.length()).mapNotNull { i ->
                val o = pArr.optJSONObject(i) ?: return@mapNotNull null
                IdentityPillar(
                    id = o.optString("id", ""),
                    label = o.optString("label", ""),
                    iconName = o.optString("iconName", "WORKOUT"),
                    why = o.optString("why", "")
                )
            }
            val cpArr = j.optJSONArray("checkpoints") ?: JSONArray()
            val cps = (0 until cpArr.length()).mapNotNull { i ->
                val o = cpArr.optJSONObject(i) ?: return@mapNotNull null
                IdentityCheckpoint(
                    id = o.optString("id", ""),
                    kind = o.optString("kind", "CURRENT"),
                    statement = o.optString("statement", ""),
                    savedAtIso = o.optString("savedAtIso", ""),
                    savedAtEpochMs = o.optLong("savedAtEpochMs", 0L)
                )
            }
            PersonalIdentity(
                currentStatement = j.optString("currentStatement", ""),
                patternTags = tags.take(PersonalIdentity.MAX_PATTERN_TAGS),
                ifContinueText = j.optString("ifContinueText", ""),
                ifContinueIsAiDraft = j.optBoolean("ifContinueIsAiDraft", false),
                desiredStatement = j.optString("desiredStatement", ""),
                pillars = pillars.take(PersonalIdentity.MAX_PILLARS),
                checkpoints = cps.takeLast(PersonalIdentity.MAX_CHECKPOINTS),
                todayCardDismissed = j.optBoolean("todayCardDismissed", false)
            )
        }.getOrDefault(PersonalIdentity())
    }

    private fun writeIdentityLocked(identity: PersonalIdentity) {
        val pArr = JSONArray()
        identity.pillars.take(PersonalIdentity.MAX_PILLARS).forEach { p ->
            pArr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("label", p.label)
                    .put("iconName", p.iconName)
                    .put("why", p.why)
            )
        }
        val cpArr = JSONArray()
        identity.checkpoints.takeLast(PersonalIdentity.MAX_CHECKPOINTS).forEach { cp ->
            cpArr.put(
                JSONObject()
                    .put("id", cp.id)
                    .put("kind", cp.kind)
                    .put("statement", cp.statement)
                    .put("savedAtIso", cp.savedAtIso)
                    .put("savedAtEpochMs", cp.savedAtEpochMs)
            )
        }
        val j = JSONObject()
            .put("currentStatement", identity.currentStatement)
            .put("patternTags", JSONArray(identity.patternTags.take(PersonalIdentity.MAX_PATTERN_TAGS)))
            .put("ifContinueText", identity.ifContinueText)
            .put("ifContinueIsAiDraft", identity.ifContinueIsAiDraft)
            .put("desiredStatement", identity.desiredStatement)
            .put("pillars", pArr)
            .put("checkpoints", cpArr)
            .put("todayCardDismissed", identity.todayCardDismissed)
        prefs.edit().putString(KEY_IDENTITY, j.toString()).commit()
    }

    companion object {
        const val GUEST_UID = "local_guest"
        private const val PREFS_NAME = "sprintcircle_guest_store"
        private const val KEY_PROFILE = "profile"
        private const val KEY_SPRINTS = "sprints"
        private const val KEY_TODOS = "todos"
        private const val KEY_SCHEDULE = "schedule"
        private const val KEY_GOALS = "goals"
        private const val KEY_REVIEWS = "reviews"
        private const val KEY_SCREEN_TIME = "screen_time"
        private const val KEY_IDENTITY = "identity"

        @Volatile
        private var instance: LocalGuestStore? = null

        fun getInstance(context: Context): LocalGuestStore {
            return instance ?: synchronized(this) {
                instance ?: LocalGuestStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
