package com.example.data.model

import java.time.DayOfWeek
import java.time.LocalDate

// =============================================================================
// RECURRENCE / REPEAT RULES (HABITS, TASKS, SCHEDULE BLOCKS)
// =============================================================================

enum class RepeatType(val label: String, val shortLabel: String) {
    ONCE("Once", "Once"),
    EVERYDAY("Every day", "Daily"),
    WEEKDAYS("Weekdays", "Mon–Fri"),
    WEEKENDS("Weekends", "Sat–Sun"),
    SPECIFIC_DAYS("Specific days", "Custom");

    companion object {
        fun fromRaw(raw: String?, default: RepeatType = EVERYDAY): RepeatType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
    }
}

object RepeatScheduleHelper {
    // ISO day of week: 1 = Mon .. 7 = Sun
    val DAY_SHORT_LABELS = listOf(
        1 to "M",
        2 to "T",
        3 to "W",
        4 to "T",
        5 to "F",
        6 to "S",
        7 to "S"
    )

    val DAY_NAME_LABELS = listOf(
        1 to "Mon",
        2 to "Tue",
        3 to "Wed",
        4 to "Thu",
        5 to "Fri",
        6 to "Sat",
        7 to "Sun"
    )

    fun matchesDate(
        repeatTypeRaw: String,
        repeatDays: List<Int>,
        dateIso: String,
        fallbackOnceDate: String? = null
    ): Boolean {
        val type = RepeatType.fromRaw(repeatTypeRaw, RepeatType.EVERYDAY)
        val parsed = SprintDateUtils.parseOrNull(dateIso) ?: return true
        val dow = parsed.dayOfWeek.value // 1..7
        return when (type) {
            RepeatType.ONCE -> fallbackOnceDate.isNullOrBlank() || fallbackOnceDate == dateIso
            RepeatType.EVERYDAY -> true
            RepeatType.WEEKDAYS -> parsed.dayOfWeek !in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
            RepeatType.WEEKENDS -> parsed.dayOfWeek in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
            RepeatType.SPECIFIC_DAYS -> repeatDays.isEmpty() || dow in repeatDays
        }
    }

    fun shortLabel(repeatTypeRaw: String, repeatDays: List<Int>): String {
        val type = RepeatType.fromRaw(repeatTypeRaw, RepeatType.EVERYDAY)
        return when (type) {
            RepeatType.ONCE -> "Once"
            RepeatType.EVERYDAY -> "Every day"
            RepeatType.WEEKDAYS -> "Weekdays"
            RepeatType.WEEKENDS -> "Weekends"
            RepeatType.SPECIFIC_DAYS -> {
                val sorted = repeatDays.filter { it in 1..7 }.distinct().sorted()
                if (sorted.isEmpty() || sorted.size == 7) "Every day"
                else if (sorted == listOf(1, 2, 3, 4, 5)) "Weekdays"
                else if (sorted == listOf(6, 7)) "Weekends"
                else sorted.joinToString(", ") { d -> DAY_NAME_LABELS.first { it.first == d }.second }
            }
        }
    }

    fun defaultDateMatchesToday(repeatTypeRaw: String, repeatDays: List<Int>): Boolean =
        matchesDate(repeatTypeRaw, repeatDays, LocalDate.now().toString())
}

// =============================================================================
// UNIFIED BASIC CATEGORIES (NO EMOJIS — ICON-DRIVEN)
// =============================================================================

enum class AppCategory(val code: String, val label: String) {
    WORKOUT("WORKOUT", "Workout"),
    HEALTH("HEALTH", "Health"),
    STUDIES("STUDIES", "Studies"),
    WORK("WORK", "Work"),
    PEOPLE("PEOPLE", "People"),
    PERSONAL("PERSONAL", "Personal"),
    MEETINGS("MEETINGS", "Meetings"),
    PLAYING("PLAYING", "Playing"),
    TRAVEL("TRAVEL", "Travel"),
    REST("REST", "Rest"),
    FOOD("FOOD", "Food"),
    HOME("HOME", "Home"),
    FINANCE("FINANCE", "Finance"),
    QUITTING("QUITTING", "Quitting");

    companion object {
        fun fromRaw(raw: String?): AppCategory? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().uppercase()
            return when (norm) {
                "WORKOUT", "FITNESS" -> WORKOUT
                "HEALTH", "WELLNESS", "MEDICAL" -> HEALTH
                "STUDIES", "STUDY", "LEARNING" -> STUDIES
                "WORK" -> WORK
                "PEOPLE", "SOCIAL" -> PEOPLE
                "PERSONAL", "ERRANDS", "MIND" -> PERSONAL
                "MEETINGS", "MEETING" -> MEETINGS
                "PLAYING", "PLAY", "CREATIVE", "HOBBY" -> PLAYING
                "TRAVEL", "COMMUTE", "TRIP" -> TRAVEL
                "REST", "SLEEP", "BREAK", "RELAX" -> REST
                "FOOD", "MEAL", "MEALS", "EAT", "COOK", "COOKING" -> FOOD
                "HOME", "CHORES", "CLEAN", "CLEANING" -> HOME
                "FINANCE", "MONEY", "BUDGET" -> FINANCE
                "QUITTING", "QUIT" -> QUITTING
                else -> entries.firstOrNull { it.code == norm }
            }
        }

        fun labelFor(raw: String?): String = fromRaw(raw)?.label ?: raw.orEmpty()
    }
}

// =============================================================================
// CURATED, NON-OVERWHELMING HABIT TEMPLATE CATALOG (ICON-BASED, NO EMOJIS)
// =============================================================================

data class HabitTemplate(
    val id: String,
    val name: String,
    val category: AppCategory,
    val type: HabitType = HabitType.TO_PURSUE,
    val defaultTarget: String = "",
    val identity: String = "",
    val repeatType: RepeatType = RepeatType.EVERYDAY,
    val repeatDays: List<Int> = emptyList()
)

object HabitCatalog {
    val ALL: List<HabitTemplate> = listOf(
        // Workout
        HabitTemplate("w_workout", "Workout", AppCategory.WORKOUT, defaultTarget = "30 min", identity = "Athlete"),
        HabitTemplate("w_walk", "Walk outside", AppCategory.WORKOUT, defaultTarget = "20 min", identity = "Active"),
        HabitTemplate("w_stretch", "Stretch", AppCategory.WORKOUT, defaultTarget = "10 min", identity = "Mobile"),
        HabitTemplate("w_water", "Drink water", AppCategory.WORKOUT, defaultTarget = "8 glasses", identity = "Healthy"),
        HabitTemplate("w_sleep", "Sleep on time", AppCategory.WORKOUT, defaultTarget = "7+ hrs", identity = "Rested"),

        // Health
        HabitTemplate("hl_water", "Drink enough water", AppCategory.HEALTH, defaultTarget = "2.5 L", identity = "Hydrated"),
        HabitTemplate("hl_vitamins", "Take vitamins / meds", AppCategory.HEALTH, identity = "Consistent"),
        HabitTemplate("hl_sunlight", "Morning sunlight", AppCategory.HEALTH, defaultTarget = "10 min", identity = "Energized"),
        HabitTemplate("hl_breathe", "Breathing exercise", AppCategory.HEALTH, defaultTarget = "5 min", identity = "Calm"),
        HabitTemplate("hl_posture", "Posture check", AppCategory.HEALTH, identity = "Strong"),
        HabitTemplate("hl_floss", "Floss & oral care", AppCategory.HEALTH, identity = "Healthy"),

        // Studies
        HabitTemplate("s_study", "Study session", AppCategory.STUDIES, defaultTarget = "45 min", identity = "Learner", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("s_read", "Read", AppCategory.STUDIES, defaultTarget = "20 pages", identity = "Reader"),
        HabitTemplate("s_revise", "Revise notes", AppCategory.STUDIES, defaultTarget = "15 min", identity = "Prepared", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("s_practice", "Practice problems", AppCategory.STUDIES, defaultTarget = "30 min", identity = "Problem solver"),
        HabitTemplate("s_lang", "Language practice", AppCategory.STUDIES, defaultTarget = "15 min", identity = "Polyglot"),

        // Work
        HabitTemplate("wk_deep", "Deep work", AppCategory.WORK, defaultTarget = "90 min", identity = "Focused", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("wk_plan", "Plan the day", AppCategory.WORK, defaultTarget = "10 min", identity = "Intentional", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("wk_inbox", "Clear inbox", AppCategory.WORK, defaultTarget = "15 min", identity = "Organized", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("wk_code", "Side project", AppCategory.WORK, defaultTarget = "45 min", identity = "Builder"),
        HabitTemplate("wk_review", "Evening wrap-up", AppCategory.WORK, defaultTarget = "10 min", identity = "Consistent", repeatType = RepeatType.WEEKDAYS),

        // People
        HabitTemplate("p_parents", "Call family", AppCategory.PEOPLE, defaultTarget = "10 min", identity = "Present", repeatType = RepeatType.SPECIFIC_DAYS, repeatDays = listOf(3, 7)),
        HabitTemplate("p_friend", "Check in with a friend", AppCategory.PEOPLE, defaultTarget = "1 message", identity = "Supportive", repeatType = RepeatType.SPECIFIC_DAYS, repeatDays = listOf(2, 5)),
        HabitTemplate("p_kind", "Small act of kindness", AppCategory.PEOPLE, identity = "Kind"),
        HabitTemplate("p_listen", "Quality time", AppCategory.PEOPLE, defaultTarget = "20 min", identity = "Connected"),

        // Personal
        HabitTemplate("pe_journal", "Journal", AppCategory.PERSONAL, defaultTarget = "5 min", identity = "Reflective"),
        HabitTemplate("pe_meditate", "Meditate", AppCategory.PERSONAL, defaultTarget = "10 min", identity = "Calm"),
        HabitTemplate("pe_bed", "Make the bed", AppCategory.PERSONAL, identity = "Disciplined"),
        HabitTemplate("pe_tidy", "Tidy up room", AppCategory.PERSONAL, defaultTarget = "10 min", identity = "Tidy"),
        HabitTemplate("pe_expense", "Track expenses", AppCategory.PERSONAL, defaultTarget = "5 min", identity = "Mindful spender"),

        // Meetings
        HabitTemplate("m_standup", "Morning standup", AppCategory.MEETINGS, defaultTarget = "15 min", identity = "Aligned", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("m_prep", "Review meeting agenda", AppCategory.MEETINGS, defaultTarget = "5 min", identity = "Prepared", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("m_notes", "Send follow-up notes", AppCategory.MEETINGS, identity = "Reliable", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("m_oneonone", "1-on-1 check-in", AppCategory.MEETINGS, defaultTarget = "30 min", identity = "Collaborative", repeatType = RepeatType.SPECIFIC_DAYS, repeatDays = listOf(4)),

        // Playing
        HabitTemplate("pl_sport", "Play sports / game", AppCategory.PLAYING, defaultTarget = "30 min", identity = "Playful", repeatType = RepeatType.WEEKENDS),
        HabitTemplate("pl_music", "Practice music", AppCategory.PLAYING, defaultTarget = "20 min", identity = "Creative"),
        HabitTemplate("pl_draw", "Draw / sketch", AppCategory.PLAYING, defaultTarget = "20 min", identity = "Artist"),
        HabitTemplate("pl_hobby", "Hobby time", AppCategory.PLAYING, defaultTarget = "30 min", identity = "Balanced"),

        // Travel
        HabitTemplate("tr_commute", "Leave on time", AppCategory.TRAVEL, identity = "Punctual", repeatType = RepeatType.WEEKDAYS),
        HabitTemplate("tr_pack", "Pack bag night before", AppCategory.TRAVEL, defaultTarget = "5 min", identity = "Prepared"),
        HabitTemplate("tr_trip", "Plan upcoming trip", AppCategory.TRAVEL, defaultTarget = "15 min", identity = "Organized", repeatType = RepeatType.WEEKENDS),

        // Rest
        HabitTemplate("re_nap", "Short rest / break", AppCategory.REST, defaultTarget = "15 min", identity = "Balanced"),
        HabitTemplate("re_winddown", "Evening wind-down", AppCategory.REST, defaultTarget = "20 min", identity = "Rested"),
        HabitTemplate("re_unplug", "Unplug from work", AppCategory.REST, identity = "Present"),

        // Food
        HabitTemplate("fd_cook", "Cook a healthy meal", AppCategory.FOOD, defaultTarget = "30 min", identity = "Nourished"),
        HabitTemplate("fd_breakfast", "Eat breakfast", AppCategory.FOOD, identity = "Energized"),
        HabitTemplate("fd_prep", "Prep meals", AppCategory.FOOD, defaultTarget = "30 min", identity = "Prepared", repeatType = RepeatType.WEEKENDS),

        // Home
        HabitTemplate("hm_clean", "Quick clean-up", AppCategory.HOME, defaultTarget = "15 min", identity = "Tidy"),
        HabitTemplate("hm_laundry", "Laundry / dishes", AppCategory.HOME, identity = "Responsible"),
        HabitTemplate("hm_errands", "Home errands", AppCategory.HOME, repeatType = RepeatType.WEEKENDS),

        // Finance
        HabitTemplate("fi_log", "Log daily spending", AppCategory.FINANCE, defaultTarget = "5 min", identity = "Mindful spender"),
        HabitTemplate("fi_save", "Save / invest check", AppCategory.FINANCE, defaultTarget = "10 min", identity = "Builder", repeatType = RepeatType.WEEKENDS),
        HabitTemplate("fi_bills", "Review bills", AppCategory.FINANCE, defaultTarget = "10 min", identity = "Organized", repeatType = RepeatType.SPECIFIC_DAYS, repeatDays = listOf(7)),

        // Quitting
        HabitTemplate("q_scroll", "No doomscrolling", AppCategory.QUITTING, type = HabitType.TO_QUIT, identity = "Present"),
        HabitTemplate("q_junk", "No junk food", AppCategory.QUITTING, type = HabitType.TO_QUIT, identity = "Healthy"),
        HabitTemplate("q_late_screen", "No screens before bed", AppCategory.QUITTING, type = HabitType.TO_QUIT, identity = "Rested"),
        HabitTemplate("q_spend", "No impulse buying", AppCategory.QUITTING, type = HabitType.TO_QUIT, identity = "Disciplined"),
        HabitTemplate("q_skip_alarm", "No snoozing alarm", AppCategory.QUITTING, type = HabitType.TO_QUIT, identity = "Early riser")
    )

    fun byType(type: HabitType): List<HabitTemplate> = ALL.filter { it.type == type }

    fun categoriesFor(type: HabitType): List<AppCategory> =
        if (type == HabitType.TO_QUIT) listOf(AppCategory.QUITTING)
        else AppCategory.entries.filter { it != AppCategory.QUITTING }
}
