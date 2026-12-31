package com.example.security

import com.example.data.model.AppUsageEntry
import com.example.data.model.CircleDefaultSprint
import com.example.data.model.CircleTodo
import com.example.data.model.DayCheer
import com.example.data.model.DefaultSprintHabitTemplate
import com.example.data.model.GoalMilestone
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.GoalHorizon
import com.example.data.model.IdentityCheckpoint
import com.example.data.model.IdentityPillar
import com.example.data.model.ItemReminderConfig
import com.example.data.model.PartnerInteraction
import com.example.data.model.PeriodReview
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalIdentity
import com.example.data.model.PersonalScreenTime
import com.example.data.model.PersonalSprint
import com.example.data.model.PersonalTodo
import com.example.data.model.PublishedDay
import com.example.data.model.PublishedGoal
import com.example.data.model.PublishedHabit
import com.example.data.model.PublishedReflection
import com.example.data.model.PublishedReview
import com.example.data.model.PublishedScheduleEvent
import com.example.data.model.PublishedScreenTimeApps
import com.example.data.model.PublishedScreenTimeTotal
import com.example.data.model.PublishedSummary
import com.example.data.model.PublishedTodo
import com.example.data.model.ScheduleEvent
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes sensitive SprintCircle models to JSON and encrypts them with AES-256-GCM ("e2ee:v1:...")
 * before writing to Firestore. On read, transparently decrypts "e2ee:v1:..." payloads and falls back
 * gracefully for legacy unencrypted documents during one-time migration.
 */
object EncryptedPayloadCodec {

    private fun aadUser(uid: String, kind: String) = "u:$uid:$kind"
    private fun aadCircle(circleId: String, kind: String) = "c:$circleId:$kind"

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeIf { !it.isNaN() } else null

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null

    private fun String?.toDoneIds(): List<String> = emptyList()

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { idx -> optString(idx).takeIf { it.isNotBlank() } }

    // =========================================================================
    // 1. PERSONAL SPRINT, HABIT, DAY
    // =========================================================================

    fun encryptSprint(uid: String, vaultKey: ByteArray, sprint: PersonalSprint): String {
        val json = JSONObject()
            .put("title", sprint.title)
            .put("startDate", sprint.startDate)
            .put("endDate", sprint.endDate)
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "sprint"))
    }

    fun decryptSprint(uid: String, vaultKey: ByteArray?, sprint: PersonalSprint): PersonalSprint {
        val raw = sprint.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return sprint
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "sprint")))
            sprint.copy(
                title = json.optString("title", sprint.title),
                startDate = json.optString("startDate", sprint.startDate),
                endDate = json.optString("endDate", sprint.endDate)
            )
        }.getOrDefault(sprint)
    }

    fun encryptHabit(uid: String, vaultKey: ByteArray, habit: PersonalHabit): String {
        val json = JSONObject()
            .put("name", habit.name)
            .put("type", habit.type)
            .put("identity", habit.identity)
            .put("target", habit.target)
            .put("order", habit.order)
            .put("archived", habit.archived)
            .put("privacy", if (habit.sharedLocked) HabitPrivacy.SHARED.name else habit.privacy)
            .put("visibleToUids", JSONArray(habit.visibleToUids))
            .put("sharedLocked", habit.sharedLocked)
            .put("category", habit.category)
            .put("repeatType", habit.repeatType)
            .put("repeatDays", JSONArray(habit.repeatDays))
            .put("linkedGoalId", habit.linkedGoalId)
            .put("identityPillarId", habit.identityPillarId)
            .put("reminders", reminderToJson(habit.reminders) ?: JSONObject.NULL)
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "habit"))
    }

    fun decryptHabit(uid: String, vaultKey: ByteArray?, habit: PersonalHabit): PersonalHabit {
        val raw = habit.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw)) return habit
        if (vaultKey == null) return habit.copy(name = if (habit.name == "•") "Locked habit" else habit.name)
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "habit")))
            val sharedLocked = json.optBoolean("sharedLocked", habit.sharedLocked)
            val privacy = if (sharedLocked) HabitPrivacy.SHARED.name else json.optString("privacy", habit.privacy)
            val visArr = json.optJSONArray("visibleToUids")
            val visibleToUids = visArr?.toStringList() ?: habit.visibleToUids
            val rdArr = json.optJSONArray("repeatDays")
            val repeatDays = if (rdArr != null) {
                (0 until rdArr.length()).mapNotNull { i -> rdArr.optInt(i).takeIf { it in 1..7 } }
            } else emptyList()
            habit.copy(
                name = json.optString("name", habit.name),
                type = json.optString("type", habit.type),
                identity = json.optString("identity", habit.identity),
                target = json.optString("target", habit.target),
                order = json.optInt("order", habit.order),
                archived = json.optBoolean("archived", habit.archived),
                privacy = privacy,
                visibleToUids = visibleToUids,
                sharedLocked = sharedLocked,
                category = json.optString("category", ""),
                repeatType = json.optString("repeatType", com.example.data.model.RepeatType.EVERYDAY.name),
                repeatDays = repeatDays,
                linkedGoalId = json.optString("linkedGoalId", ""),
                identityPillarId = json.optString("identityPillarId", ""),
                reminders = json.optJSONObject("reminders")?.toReminderConfig()
            )
        }.getOrElse {
            habit.copy(name = if (habit.name == "•" || habit.name.isBlank()) "Locked habit" else habit.name)
        }
    }

    fun encryptPersonalDay(uid: String, vaultKey: ByteArray, day: PersonalDay): String {
        val json = JSONObject()
            .put("date", day.date)
            .put("doneHabitIds", JSONArray(day.doneHabitIds))
            .put("freshness", day.freshness ?: JSONObject.NULL)
            .put("dayRating", day.dayRating ?: JSONObject.NULL)
            .put("win", day.win)
            .put("moodTag", day.moodTag)
            .put("focusMinutes", day.focusMinutes ?: JSONObject.NULL)
            .put("sleepHours", day.sleepHours ?: JSONObject.NULL)
            .put("blocker", day.blocker)
            .put("tomorrowFocus", day.tomorrowFocus)
            .put("dailyNoteText", day.dailyNoteText.take(4000))
            .put("isExcluded", day.isExcluded)
            .put("excludeReason", day.excludeReason.take(80))
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "day"))
    }

    fun decryptPersonalDay(uid: String, vaultKey: ByteArray?, day: PersonalDay): PersonalDay {
        val raw = day.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return day
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "day")))
            val arr = json.optJSONArray("doneHabitIds") ?: JSONArray()
            day.copy(
                date = json.optString("date", day.date),
                doneHabitIds = arr.toStringList(),
                freshness = json.optNullableInt("freshness"),
                dayRating = json.optNullableInt("dayRating"),
                win = json.optString("win", ""),
                moodTag = json.optString("moodTag", ""),
                focusMinutes = json.optNullableInt("focusMinutes"),
                sleepHours = json.optNullableDouble("sleepHours"),
                blocker = json.optString("blocker", ""),
                tomorrowFocus = json.optString("tomorrowFocus", ""),
                dailyNoteText = json.optString("dailyNoteText", ""),
                isExcluded = json.optBoolean("isExcluded", false),
                excludeReason = json.optString("excludeReason", "")
            )
        }.getOrDefault(day)
    }

    // =========================================================================
    // 2. CIRCLE DEFAULT SPRINT & PUBLISHED PROGRESS / DAYS / REFLECTIONS
    // =========================================================================

    fun encryptCircleDefaultSprint(
        circleId: String,
        circleKey: ByteArray,
        template: CircleDefaultSprint
    ): String {
        val habitsArr = JSONArray()
        template.habits.forEach { h ->
            habitsArr.put(
                JSONObject()
                    .put("name", h.name)
                    .put("type", h.type)
                    .put("identity", h.identity)
                    .put("target", h.target)
            )
        }
        val json = JSONObject()
            .put("title", template.title)
            .put("sprintType", template.sprintType)
            .put("durationDays", template.durationDays)
            .put("habits", habitsArr)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "default_sprint"))
    }

    fun decryptCircleDefaultSprint(
        circleId: String,
        circleKey: ByteArray?,
        template: CircleDefaultSprint
    ): CircleDefaultSprint {
        val raw = template.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return template
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "default_sprint")))
            val arr = json.optJSONArray("habits") ?: JSONArray()
            val habits = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val name = obj.optString("name").trim()
                if (name.isEmpty()) return@mapNotNull null
                DefaultSprintHabitTemplate(
                    name = name,
                    type = HabitType.fromRaw(obj.optString("type")).name,
                    identity = obj.optString("identity"),
                    target = obj.optString("target")
                )
            }
            template.copy(
                title = json.optString("title", template.title),
                sprintType = json.optString("sprintType", template.sprintType),
                durationDays = json.optInt("durationDays", template.durationDays),
                habits = habits
            )
        }.getOrDefault(template)
    }

    fun encryptPublishedSummary(
        circleId: String,
        circleKey: ByteArray,
        summary: PublishedSummary
    ): String {
        val habitsArr = JSONArray()
        summary.habits.forEach { h ->
            habitsArr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("displayName", h.displayName)
                    .put("type", h.type)
                    .put("identity", h.identity)
                    .put("target", h.target)
                    .put("order", h.order)
                    .put("masked", h.masked)
                    .put("selective", h.selective)
                    .put("visibleToUids", JSONArray(h.visibleToUids))
            )
        }
        val json = JSONObject()
            .put("sprintId", summary.sprintId)
            .put("sprintTitle", summary.sprintTitle)
            .put("startDate", summary.startDate)
            .put("endDate", summary.endDate)
            .put("habits", habitsArr)
            .put("overallRatePercent", summary.overallRatePercent)
            .put("weekAveragePercent", summary.weekAveragePercent)
            .put("totalDone", summary.totalDone)
            .put("totalPossible", summary.totalPossible)
            .put("activeHabitsCount", summary.activeHabitsCount)
            .put("currentStreak", summary.currentStreak)
            .put("todayPercent", summary.todayPercent)
            .put("todayDate", summary.todayDate)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_summary"))
    }

    fun decryptPublishedSummary(
        circleId: String,
        circleKey: ByteArray?,
        summary: PublishedSummary
    ): PublishedSummary {
        val raw = summary.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw)) return summary
        if (circleKey == null) {
            return summary.copy(sprintTitle = "Syncing encrypted sprint…")
        }
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_summary")))
            val arr = json.optJSONArray("habits") ?: JSONArray()
            val habits = (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                PublishedHabit(
                    id = o.optString("id"),
                    displayName = o.optString("displayName"),
                    type = o.optString("type", HabitType.TO_PURSUE.name),
                    identity = o.optString("identity"),
                    target = o.optString("target"),
                    order = o.optInt("order", idx),
                    masked = o.optBoolean("masked", false),
                    selective = o.optBoolean("selective", false),
                    visibleToUids = o.optJSONArray("visibleToUids")?.toStringList().orEmpty()
                )
            }
            summary.copy(
                sprintId = json.optString("sprintId", summary.sprintId),
                sprintTitle = json.optString("sprintTitle", summary.sprintTitle),
                startDate = json.optString("startDate", summary.startDate),
                endDate = json.optString("endDate", summary.endDate),
                habits = habits,
                overallRatePercent = json.optInt("overallRatePercent", 0),
                weekAveragePercent = json.optInt("weekAveragePercent", 0),
                totalDone = json.optInt("totalDone", 0),
                totalPossible = json.optInt("totalPossible", 0),
                activeHabitsCount = json.optInt("activeHabitsCount", 0),
                currentStreak = json.optInt("currentStreak", 0),
                todayPercent = json.optInt("todayPercent", 0),
                todayDate = json.optString("todayDate", "")
            )
        }.getOrDefault(summary)
    }

    fun encryptPublishedDay(circleId: String, circleKey: ByteArray, day: PublishedDay): String {
        val json = JSONObject()
            .put("date", day.date)
            .put("doneHabitIds", JSONArray(day.doneHabitIds))
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_day"))
    }

    fun decryptPublishedDay(circleId: String, circleKey: ByteArray?, day: PublishedDay): PublishedDay {
        val raw = day.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return day
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_day")))
            val arr = json.optJSONArray("doneHabitIds") ?: JSONArray()
            day.copy(
                date = json.optString("date", day.date),
                doneHabitIds = arr.toStringList()
            )
        }.getOrDefault(day)
    }

    fun encryptPublishedReflection(
        circleId: String,
        circleKey: ByteArray,
        reflection: PublishedReflection
    ): String {
        val json = JSONObject()
            .put("date", reflection.date)
            .put("freshness", reflection.freshness ?: JSONObject.NULL)
            .put("dayRating", reflection.dayRating ?: JSONObject.NULL)
            .put("win", reflection.win)
            .put("moodTag", reflection.moodTag)
            .put("focusMinutes", reflection.focusMinutes ?: JSONObject.NULL)
            .put("sleepHours", reflection.sleepHours ?: JSONObject.NULL)
            .put("blocker", reflection.blocker)
            .put("tomorrowFocus", reflection.tomorrowFocus)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_reflection"))
    }

    fun decryptPublishedReflection(
        circleId: String,
        circleKey: ByteArray?,
        reflection: PublishedReflection
    ): PublishedReflection {
        val raw = reflection.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return reflection
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_reflection")))
            reflection.copy(
                date = json.optString("date", reflection.date),
                freshness = json.optNullableInt("freshness"),
                dayRating = json.optNullableInt("dayRating"),
                win = json.optString("win", ""),
                moodTag = json.optString("moodTag", ""),
                focusMinutes = json.optNullableInt("focusMinutes"),
                sleepHours = json.optNullableDouble("sleepHours"),
                blocker = json.optString("blocker", ""),
                tomorrowFocus = json.optString("tomorrowFocus", "")
            )
        }.getOrDefault(reflection)
    }

    // =========================================================================
    // 3. TO-DOS, SCHEDULE, GOALS, REVIEWS
    // =========================================================================

    fun encryptPersonalTodo(uid: String, vaultKey: ByteArray, todo: PersonalTodo): String {
        val json = JSONObject()
            .put("title", todo.title)
            .put("dueDate", todo.dueDate ?: JSONObject.NULL)
            .put("done", todo.done)
            .put("visibleToCircle", todo.visibleToCircle)
            .put("category", todo.category)
            .put("linkedGoalId", todo.linkedGoalId)
            .put("repeatType", todo.repeatType)
            .put("repeatDays", JSONArray(todo.repeatDays))
            .put("identityPillarId", todo.identityPillarId)
            .put("reminders", reminderToJson(todo.reminders) ?: JSONObject.NULL)
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "todo"))
    }

    fun decryptPersonalTodo(uid: String, vaultKey: ByteArray?, todo: PersonalTodo): PersonalTodo {
        val raw = todo.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return todo
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "todo")))
            val rdArr = json.optJSONArray("repeatDays")
            val repeatDays = if (rdArr != null) {
                (0 until rdArr.length()).mapNotNull { i -> rdArr.optInt(i).takeIf { it in 1..7 } }
            } else emptyList()
            todo.copy(
                title = json.optString("title", todo.title),
                dueDate = json.optNullableString("dueDate"),
                done = json.optBoolean("done", todo.done),
                visibleToCircle = json.optBoolean("visibleToCircle", todo.visibleToCircle),
                category = json.optString("category", ""),
                linkedGoalId = json.optString("linkedGoalId", ""),
                repeatType = json.optString("repeatType", com.example.data.model.RepeatType.ONCE.name),
                repeatDays = repeatDays,
                identityPillarId = json.optString("identityPillarId", ""),
                reminders = json.optJSONObject("reminders")?.toReminderConfig()
            )
        }.getOrDefault(todo)
    }

    fun encryptPublishedTodo(circleId: String, circleKey: ByteArray, todo: PublishedTodo): String {
        val json = JSONObject()
            .put("title", todo.title)
            .put("dueDate", todo.dueDate ?: JSONObject.NULL)
            .put("done", todo.done)
            .put("category", todo.category)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_todo"))
    }

    fun decryptPublishedTodo(circleId: String, circleKey: ByteArray?, todo: PublishedTodo): PublishedTodo {
        val raw = todo.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return todo
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_todo")))
            todo.copy(
                title = json.optString("title", todo.title),
                dueDate = json.optNullableString("dueDate"),
                done = json.optBoolean("done", todo.done),
                category = json.optString("category", "")
            )
        }.getOrDefault(todo)
    }

    fun encryptCircleTodo(circleId: String, circleKey: ByteArray, todo: CircleTodo): String {
        val json = JSONObject()
            .put("title", todo.title)
            .put("assigneeUid", todo.assigneeUid ?: JSONObject.NULL)
            .put("assigneeName", todo.assigneeName ?: JSONObject.NULL)
            .put("dueDate", todo.dueDate ?: JSONObject.NULL)
            .put("done", todo.done)
            .put("category", todo.category)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "circle_todo"))
    }

    fun decryptCircleTodo(circleId: String, circleKey: ByteArray?, todo: CircleTodo): CircleTodo {
        val raw = todo.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw)) return todo
        if (circleKey == null) return todo.copy(title = "Encrypted to-do")
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "circle_todo")))
            todo.copy(
                title = json.optString("title", todo.title),
                assigneeUid = json.optNullableString("assigneeUid"),
                assigneeName = json.optNullableString("assigneeName"),
                dueDate = json.optNullableString("dueDate"),
                done = json.optBoolean("done", todo.done),
                category = json.optString("category", "")
            )
        }.getOrDefault(todo)
    }

    fun encryptScheduleEvent(uid: String, vaultKey: ByteArray, event: ScheduleEvent): String {
        val json = JSONObject()
            .put("title", event.title)
            .put("date", event.date)
            .put("startMinute", event.startMinute)
            .put("endMinute", event.endMinute)
            .put("notes", event.notes)
            .put("category", event.category)
            .put("linkedTodoId", event.linkedTodoId)
            .put("linkedGoalId", event.linkedGoalId)
            .put("repeatType", event.repeatType)
            .put("repeatDays", JSONArray(event.repeatDays))
            .put("identityPillarId", event.identityPillarId)
            .put("reminders", reminderToJson(event.reminders) ?: JSONObject.NULL)
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "schedule"))
    }

    fun decryptScheduleEvent(uid: String, vaultKey: ByteArray?, event: ScheduleEvent): ScheduleEvent {
        val raw = event.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return event
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "schedule")))
            val rdArr = json.optJSONArray("repeatDays")
            val repeatDays = if (rdArr != null) {
                (0 until rdArr.length()).mapNotNull { i -> rdArr.optInt(i).takeIf { it in 1..7 } }
            } else emptyList()
            event.copy(
                title = json.optString("title", event.title),
                date = json.optString("date", event.date),
                startMinute = json.optInt("startMinute", event.startMinute),
                endMinute = json.optInt("endMinute", event.endMinute),
                notes = json.optString("notes", ""),
                category = json.optString("category", ""),
                linkedTodoId = json.optString("linkedTodoId", ""),
                linkedGoalId = json.optString("linkedGoalId", ""),
                repeatType = json.optString("repeatType", com.example.data.model.RepeatType.ONCE.name),
                repeatDays = repeatDays,
                identityPillarId = json.optString("identityPillarId", ""),
                reminders = json.optJSONObject("reminders")?.toReminderConfig()
            )
        }.getOrDefault(event)
    }

    fun encryptPublishedScheduleEvent(
        circleId: String,
        circleKey: ByteArray,
        event: PublishedScheduleEvent
    ): String {
        val json = JSONObject()
            .put("title", if (event.busyOnly) "Busy" else event.title)
            .put("date", event.date)
            .put("startMinute", event.startMinute)
            .put("endMinute", event.endMinute)
            .put("notes", if (event.busyOnly) "" else event.notes)
            .put("busyOnly", event.busyOnly)
            .put("category", if (event.busyOnly) "" else event.category)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_schedule"))
    }

    fun decryptPublishedScheduleEvent(
        circleId: String,
        circleKey: ByteArray?,
        event: PublishedScheduleEvent
    ): PublishedScheduleEvent {
        val raw = event.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return event
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_schedule")))
            event.copy(
                title = json.optString("title", "Busy"),
                date = json.optString("date", event.date),
                startMinute = json.optInt("startMinute", event.startMinute),
                endMinute = json.optInt("endMinute", event.endMinute),
                notes = json.optString("notes", ""),
                busyOnly = json.optBoolean("busyOnly", true),
                category = json.optString("category", "")
            )
        }.getOrDefault(event)
    }

    private fun milestonesToJson(list: List<GoalMilestone>): JSONArray {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("title", m.title)
                    .put("done", m.done)
            )
        }
        return arr
    }

    private fun JSONArray.toMilestonesList(): List<GoalMilestone> =
        (0 until length()).mapNotNull { idx ->
            val o = optJSONObject(idx) ?: return@mapNotNull null
            val title = o.optString("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            GoalMilestone(
                id = o.optString("id").ifBlank { "m_$idx" },
                title = title,
                done = o.optBoolean("done", false)
            )
        }

    fun encryptPersonalGoal(uid: String, vaultKey: ByteArray, goal: PersonalGoal): String {
        val json = JSONObject()
            .put("title", goal.title)
            .put("periodType", goal.periodType)
            .put("periodKey", goal.periodKey)
            .put("progress", goal.effectiveProgress())
            .put("category", goal.category)
            .put("description", goal.description)
            .put("dueDate", goal.dueDate ?: JSONObject.NULL)
            .put("reminderDaysBefore", goal.reminderDaysBefore)
            .put("actionStep", goal.actionStep)
            .put("milestones", milestonesToJson(goal.milestones))
            .put("horizon", goal.horizon)
            .put("targetDate", goal.targetDate ?: JSONObject.NULL)
            .put("parentGoalId", goal.parentGoalId)
            .put("identityPillarId", goal.identityPillarId)
            .put("reminders", reminderToJson(goal.reminders) ?: JSONObject.NULL)
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "goal"))
    }

    fun decryptPersonalGoal(uid: String, vaultKey: ByteArray?, goal: PersonalGoal): PersonalGoal {
        val raw = goal.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return goal
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "goal")))
            val milestones = json.optJSONArray("milestones")?.toMilestonesList().orEmpty()
            goal.copy(
                title = json.optString("title", goal.title),
                periodType = json.optString("periodType", goal.periodType),
                periodKey = json.optString("periodKey", goal.periodKey),
                progress = json.optInt("progress", 0),
                category = json.optString("category", ""),
                description = json.optString("description", ""),
                dueDate = json.optNullableString("dueDate"),
                reminderDaysBefore = json.optInt("reminderDaysBefore", 3).coerceIn(0, 14),
                actionStep = json.optString("actionStep", ""),
                milestones = milestones,
                horizon = json.optString("horizon", GoalHorizon.SHORT_TERM.name),
                targetDate = json.optNullableString("targetDate"),
                parentGoalId = json.optString("parentGoalId", ""),
                identityPillarId = json.optString("identityPillarId", ""),
                reminders = json.optJSONObject("reminders")?.toReminderConfig()
            )
        }.getOrDefault(goal)
    }

    fun encryptPublishedGoal(circleId: String, circleKey: ByteArray, goal: PublishedGoal): String {
        val json = JSONObject()
            .put("title", goal.title)
            .put("periodType", goal.periodType)
            .put("periodKey", goal.periodKey)
            .put("progress", goal.progress)
            .put("category", goal.category)
            .put("description", goal.description)
            .put("dueDate", goal.dueDate ?: JSONObject.NULL)
            .put("reminderDaysBefore", goal.reminderDaysBefore)
            .put("actionStep", goal.actionStep)
            .put("milestones", milestonesToJson(goal.milestones))
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_goal"))
    }

    fun decryptPublishedGoal(circleId: String, circleKey: ByteArray?, goal: PublishedGoal): PublishedGoal {
        val raw = goal.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return goal
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_goal")))
            val milestones = json.optJSONArray("milestones")?.toMilestonesList().orEmpty()
            goal.copy(
                title = json.optString("title", goal.title),
                periodType = json.optString("periodType", goal.periodType),
                periodKey = json.optString("periodKey", goal.periodKey),
                progress = json.optInt("progress", 0),
                category = json.optString("category", ""),
                description = json.optString("description", ""),
                dueDate = json.optNullableString("dueDate"),
                reminderDaysBefore = json.optInt("reminderDaysBefore", 3).coerceIn(0, 14),
                actionStep = json.optString("actionStep", ""),
                milestones = milestones
            )
        }.getOrDefault(goal)
    }

    fun encryptPeriodReview(uid: String, vaultKey: ByteArray, review: PeriodReview): String {
        val json = JSONObject()
            .put("periodType", review.periodType)
            .put("periodKey", review.periodKey)
            .put("wins", review.wins)
            .put("misses", review.misses)
            .put("nextFocus", review.nextFocus)
            .put("energyScore", review.energyScore ?: JSONObject.NULL)
            .put("lesson", review.lesson)
            .put("identityAlignmentScore", review.identityAlignmentScore ?: JSONObject.NULL)
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "review"))
    }

    fun decryptPeriodReview(uid: String, vaultKey: ByteArray?, review: PeriodReview): PeriodReview {
        val raw = review.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return review
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "review")))
            review.copy(
                periodType = json.optString("periodType", review.periodType),
                periodKey = json.optString("periodKey", review.periodKey),
                wins = json.optString("wins", ""),
                misses = json.optString("misses", ""),
                nextFocus = json.optString("nextFocus", ""),
                energyScore = json.optNullableInt("energyScore"),
                lesson = json.optString("lesson", ""),
                identityAlignmentScore = json.optNullableInt("identityAlignmentScore")?.coerceIn(1, 10)
            )
        }.getOrDefault(review)
    }

    fun encryptPublishedReview(circleId: String, circleKey: ByteArray, review: PublishedReview): String {
        val json = JSONObject()
            .put("periodType", review.periodType)
            .put("periodKey", review.periodKey)
            .put("wins", review.wins)
            .put("misses", review.misses)
            .put("nextFocus", review.nextFocus)
            .put("energyScore", review.energyScore ?: JSONObject.NULL)
            .put("lesson", review.lesson)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_review"))
    }

    fun decryptPublishedReview(circleId: String, circleKey: ByteArray?, review: PublishedReview): PublishedReview {
        val raw = review.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return review
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_review")))
            review.copy(
                periodType = json.optString("periodType", review.periodType),
                periodKey = json.optString("periodKey", review.periodKey),
                wins = json.optString("wins", ""),
                misses = json.optString("misses", ""),
                nextFocus = json.optString("nextFocus", ""),
                energyScore = json.optNullableInt("energyScore"),
                lesson = json.optString("lesson", "")
            )
        }.getOrDefault(review)
    }

    // =========================================================================
    // 4. SCREEN TIME & CHEERS
    // =========================================================================

    private fun appListToJson(apps: List<AppUsageEntry>): JSONArray {
        val arr = JSONArray()
        apps.forEach { a ->
            arr.put(
                JSONObject()
                    .put("appName", a.appName)
                    .put("packageName", a.packageName)
                    .put("minutes", a.minutes)
            )
        }
        return arr
    }

    private fun JSONArray.toAppUsageList(): List<AppUsageEntry> =
        (0 until length()).mapNotNull { idx ->
            val o = optJSONObject(idx) ?: return@mapNotNull null
            AppUsageEntry(
                appName = o.optString("appName"),
                packageName = o.optString("packageName"),
                minutes = o.optInt("minutes", 0)
            )
        }

    fun encryptPersonalScreenTime(uid: String, vaultKey: ByteArray, entry: PersonalScreenTime): String {
        val json = JSONObject()
            .put("date", entry.date)
            .put("totalMinutes", entry.totalMinutes)
            .put("topApps", appListToJson(entry.topApps))
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "screentime"))
    }

    fun decryptPersonalScreenTime(uid: String, vaultKey: ByteArray?, entry: PersonalScreenTime): PersonalScreenTime {
        val raw = entry.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return entry
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "screentime")))
            val arr = json.optJSONArray("topApps") ?: JSONArray()
            entry.copy(
                date = json.optString("date", entry.date),
                totalMinutes = json.optInt("totalMinutes", 0),
                topApps = arr.toAppUsageList()
            )
        }.getOrDefault(entry)
    }

    fun encryptPublishedScreenTimeTotal(
        circleId: String,
        circleKey: ByteArray,
        entry: PublishedScreenTimeTotal
    ): String {
        val json = JSONObject()
            .put("date", entry.date)
            .put("totalMinutes", entry.totalMinutes)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_st_total"))
    }

    fun decryptPublishedScreenTimeTotal(
        circleId: String,
        circleKey: ByteArray?,
        entry: PublishedScreenTimeTotal
    ): PublishedScreenTimeTotal {
        val raw = entry.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return entry
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_st_total")))
            entry.copy(
                date = json.optString("date", entry.date),
                totalMinutes = json.optInt("totalMinutes", 0)
            )
        }.getOrDefault(entry)
    }

    fun encryptPublishedScreenTimeApps(
        circleId: String,
        circleKey: ByteArray,
        entry: PublishedScreenTimeApps
    ): String {
        val json = JSONObject()
            .put("date", entry.date)
            .put("topApps", appListToJson(entry.topApps))
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_st_apps"))
    }

    fun decryptPublishedScreenTimeApps(
        circleId: String,
        circleKey: ByteArray?,
        entry: PublishedScreenTimeApps
    ): PublishedScreenTimeApps {
        val raw = entry.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return entry
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_st_apps")))
            val arr = json.optJSONArray("topApps") ?: JSONArray()
            entry.copy(
                date = json.optString("date", entry.date),
                topApps = arr.toAppUsageList()
            )
        }.getOrDefault(entry)
    }

    fun encryptDayCheer(circleId: String, circleKey: ByteArray, cheer: DayCheer): String {
        val json = JSONObject()
            .put("cheererName", cheer.cheererName)
            .put("emoji", cheer.emoji)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "cheer"))
    }

    fun decryptDayCheer(circleId: String, circleKey: ByteArray?, cheer: DayCheer): DayCheer {
        val raw = cheer.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return cheer
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "cheer")))
            cheer.copy(
                cheererName = json.optString("cheererName", cheer.cheererName),
                emoji = json.optString("emoji", cheer.emoji)
            )
        }.getOrDefault(cheer)
    }

    fun encryptPartnerInteraction(
        circleId: String,
        circleKey: ByteArray,
        item: PartnerInteraction
    ): String {
        val json = JSONObject()
            .put("senderName", item.senderName)
            .put("recipientName", item.recipientName)
            .put("kind", item.kind)
            .put("templateId", item.templateId)
            .put("promptText", item.promptText)
            .put("replyCode", item.replyCode)
            .put("replyText", item.replyText)
            .put("status", item.status)
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "interaction"))
    }

    fun decryptPartnerInteraction(
        circleId: String,
        circleKey: ByteArray?,
        item: PartnerInteraction
    ): PartnerInteraction {
        val raw = item.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return item
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "interaction")))
            item.copy(
                senderName = json.optString("senderName", item.senderName),
                recipientName = json.optString("recipientName", item.recipientName),
                kind = json.optString("kind", item.kind),
                templateId = json.optString("templateId", item.templateId),
                promptText = json.optString("promptText", item.promptText),
                replyCode = json.optString("replyCode", item.replyCode),
                replyText = json.optString("replyText", item.replyText),
                status = json.optString("status", item.status)
            )
        }.getOrDefault(item)
    }

    // =========================================================================
    // 5. PHASE 1: IDENTITY & REMINDERS (ADDITIVE, ZERO-KNOWLEDGE E2EE)
    // =========================================================================

    fun reminderToJson(cfg: ItemReminderConfig?): JSONObject? {
        if (cfg == null) return null
        return JSONObject()
            .put("enabled", cfg.enabled)
            .put("offsets", JSONArray(cfg.offsets))
            .put("customHour", cfg.customHour ?: JSONObject.NULL)
            .put("customMinute", cfg.customMinute ?: JSONObject.NULL)
            .put("bypassQuietHours", cfg.bypassQuietHours)
    }

    fun JSONObject.toReminderConfig(): ItemReminderConfig {
        val offsetsArr = optJSONArray("offsets")
        val offsets = if (offsetsArr != null) {
            (0 until offsetsArr.length()).mapNotNull { i -> offsetsArr.optString(i).takeIf { it.isNotBlank() } }
        } else emptyList()
        return ItemReminderConfig(
            enabled = optBoolean("enabled", false),
            offsets = offsets,
            customHour = optNullableInt("customHour"),
            customMinute = optNullableInt("customMinute"),
            bypassQuietHours = optBoolean("bypassQuietHours", false)
        )
    }

    fun encryptIdentity(uid: String, vaultKey: ByteArray, identity: PersonalIdentity): String {
        val pillarsArr = JSONArray()
        identity.pillars.take(PersonalIdentity.MAX_PILLARS).forEach { p ->
            pillarsArr.put(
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
        val json = JSONObject()
            .put("currentStatement", identity.currentStatement)
            .put("patternTags", JSONArray(identity.patternTags.take(PersonalIdentity.MAX_PATTERN_TAGS)))
            .put("ifContinueText", identity.ifContinueText)
            .put("ifContinueIsAiDraft", identity.ifContinueIsAiDraft)
            .put("desiredStatement", identity.desiredStatement)
            .put("pillars", pillarsArr)
            .put("checkpoints", cpArr)
            .put("todayCardDismissed", identity.todayCardDismissed)
        return ZeroKnowledgeCrypto.encryptAesGcm(vaultKey, json.toString(), aadUser(uid, "identity"))
    }

    fun decryptIdentity(uid: String, vaultKey: ByteArray?, identity: PersonalIdentity): PersonalIdentity {
        val raw = identity.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || vaultKey == null) return identity
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(vaultKey, raw!!, aadUser(uid, "identity")))
            val pillarsArr = json.optJSONArray("pillars")
            val pillars = if (pillarsArr != null) {
                (0 until pillarsArr.length()).mapNotNull { i ->
                    val o = pillarsArr.optJSONObject(i) ?: return@mapNotNull null
                    IdentityPillar(
                        id = o.optString("id", ""),
                        label = o.optString("label", ""),
                        iconName = o.optString("iconName", "WORKOUT"),
                        why = o.optString("why", "")
                    )
                }.take(PersonalIdentity.MAX_PILLARS)
            } else emptyList()
            val cpArr = json.optJSONArray("checkpoints")
            val checkpoints = if (cpArr != null) {
                (0 until cpArr.length()).mapNotNull { i ->
                    val o = cpArr.optJSONObject(i) ?: return@mapNotNull null
                    IdentityCheckpoint(
                        id = o.optString("id", ""),
                        kind = o.optString("kind", "CURRENT"),
                        statement = o.optString("statement", ""),
                        savedAtIso = o.optString("savedAtIso", ""),
                        savedAtEpochMs = o.optLong("savedAtEpochMs", 0L)
                    )
                }.takeLast(PersonalIdentity.MAX_CHECKPOINTS)
            } else emptyList()
            identity.copy(
                currentStatement = json.optString("currentStatement", ""),
                patternTags = json.optJSONArray("patternTags")?.toStringList()
                    ?.take(PersonalIdentity.MAX_PATTERN_TAGS).orEmpty(),
                ifContinueText = json.optString("ifContinueText", ""),
                ifContinueIsAiDraft = json.optBoolean("ifContinueIsAiDraft", false),
                desiredStatement = json.optString("desiredStatement", ""),
                pillars = pillars,
                checkpoints = checkpoints,
                todayCardDismissed = json.optBoolean("todayCardDismissed", false)
            )
        }.getOrDefault(identity)
    }

    fun encryptPublishedIdentity(
        circleId: String,
        circleKey: ByteArray,
        item: com.example.data.model.PublishedIdentity
    ): String {
        val pArr = JSONArray()
        item.pillars.take(PersonalIdentity.MAX_PILLARS).forEach { p ->
            pArr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("label", p.label)
                    .put("iconName", p.iconName)
                    .put("why", p.why)
            )
        }
        val evObj = JSONObject()
        item.pillarEvidenceCount.forEach { (k, v) -> evObj.put(k, v) }
        val json = JSONObject()
            .put("currentStatement", item.currentStatement)
            .put("patternTags", JSONArray(item.patternTags))
            .put("desiredStatement", item.desiredStatement)
            .put("pillars", pArr)
            .put("alignmentTrend", JSONArray(item.alignmentTrend))
            .put("pillarEvidenceCount", evObj)
            .put("visibleToUids", JSONArray(item.visibleToUids))
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "pub_identity"))
    }

    fun decryptPublishedIdentity(
        circleId: String,
        circleKey: ByteArray?,
        item: com.example.data.model.PublishedIdentity
    ): com.example.data.model.PublishedIdentity {
        val raw = item.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw) || circleKey == null) return item
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw!!, aadCircle(circleId, "pub_identity")))
            val pArr = json.optJSONArray("pillars")
            val pillars = if (pArr != null) {
                (0 until pArr.length()).mapNotNull { i ->
                    val o = pArr.optJSONObject(i) ?: return@mapNotNull null
                    IdentityPillar(
                        id = o.optString("id", ""),
                        label = o.optString("label", ""),
                        iconName = o.optString("iconName", "WORKOUT"),
                        why = o.optString("why", "")
                    )
                }
            } else emptyList()
            val tArr = json.optJSONArray("alignmentTrend")
            val trend = if (tArr != null) (0 until tArr.length()).map { tArr.optInt(it) } else emptyList()
            val evObj = json.optJSONObject("pillarEvidenceCount")
            val evMap = mutableMapOf<String, Int>()
            if (evObj != null) {
                val keys = evObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    evMap[k] = evObj.optInt(k, 0)
                }
            }
            item.copy(
                currentStatement = json.optString("currentStatement", ""),
                patternTags = json.optJSONArray("patternTags")?.toStringList().orEmpty(),
                desiredStatement = json.optString("desiredStatement", ""),
                pillars = pillars,
                alignmentTrend = trend,
                pillarEvidenceCount = evMap,
                visibleToUids = json.optJSONArray("visibleToUids")?.toStringList().orEmpty()
            )
        }.getOrDefault(item)
    }

    // =========================================================================
    // PHASE 3: CIRCLE GROUP CHAT MESSAGES (encrypted with circleKey)
    // =========================================================================

    fun encryptChatMessage(
        circleId: String,
        circleKey: ByteArray,
        msg: com.example.data.model.ChatMessage
    ): String {
        val json = JSONObject()
            .put("text", msg.text.take(com.example.AppConfig.CHAT_MESSAGE_MAX_LENGTH))
            .put("templateId", msg.templateId)
            .put("replyToPreview", msg.replyToPreview.take(120))
            .put("shareKind", msg.shareKind)
            .put("shareTitle", msg.shareTitle.take(140))
        return ZeroKnowledgeCrypto.encryptAesGcm(circleKey, json.toString(), aadCircle(circleId, "chat_msg"))
    }

    fun decryptChatMessage(
        circleId: String,
        circleKey: ByteArray?,
        msg: com.example.data.model.ChatMessage
    ): com.example.data.model.ChatMessage {
        if (msg.deleted) return msg.copy(text = "", templateId = "", replyToPreview = "", shareKind = "", shareTitle = "", undecryptable = false)
        val raw = msg.enc
        if (!ZeroKnowledgeCrypto.isEncryptedPayload(raw)) return msg.copy(undecryptable = raw.isNotBlank())
        if (circleKey == null) return msg.copy(undecryptable = true)
        return runCatching {
            val json = JSONObject(ZeroKnowledgeCrypto.decryptAesGcm(circleKey, raw, aadCircle(circleId, "chat_msg")))
            msg.copy(
                text = json.optString("text", ""),
                templateId = json.optString("templateId", ""),
                replyToPreview = json.optString("replyToPreview", ""),
                shareKind = json.optString("shareKind", ""),
                shareTitle = json.optString("shareTitle", ""),
                undecryptable = false
            )
        }.getOrElse { msg.copy(undecryptable = true) }
    }
}
