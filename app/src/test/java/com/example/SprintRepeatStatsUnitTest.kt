package com.example

import com.example.data.model.PersonalDay
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalSprint
import com.example.data.model.RepeatType
import com.example.data.model.SprintStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class SprintRepeatStatsUnitTest {

    @Test
    fun calculate_respectsWeekdaysAndWeekendsOnlyHabits() {
        // 2026-12-28 (Mon) .. 2027-01-03 (Sun) => 5 weekdays + 2 weekend days
        val sprint = PersonalSprint(id = "s1", startDate = "2026-12-28", endDate = "2027-01-03")
        val habits = listOf(
            PersonalHabit(id = "h_wd", name = "Deep Work", repeatType = RepeatType.WEEKDAYS.name),
            PersonalHabit(id = "h_we", name = "Long Hike", repeatType = RepeatType.WEEKENDS.name)
        )
        val days = mapOf(
            "2026-12-28" to PersonalDay(date = "2026-12-28", doneHabitIds = listOf("h_wd")),
            "2026-12-29" to PersonalDay(date = "2026-12-29", doneHabitIds = listOf("h_wd")),
            "2026-12-30" to PersonalDay(date = "2026-12-30", doneHabitIds = listOf("h_wd")),
            "2026-12-31" to PersonalDay(date = "2026-12-31", doneHabitIds = listOf("h_wd")),
            "2027-01-01" to PersonalDay(date = "2027-01-01", doneHabitIds = listOf("h_wd")),
            "2027-01-02" to PersonalDay(date = "2027-01-02", doneHabitIds = listOf("h_we")),
            "2027-01-03" to PersonalDay(date = "2027-01-03", doneHabitIds = listOf("h_we"))
        )

        val stats = SprintStatsCalculator.calculate(sprint, habits, days, todayIso = "2027-01-03")
        assertEquals(7, stats.totalPossible) // NOT 14!
        assertEquals(7, stats.totalDone)
        assertEquals(100, stats.overallRatePercent)
        assertEquals(100, stats.todayPercent)
        assertEquals(100, stats.weekAveragePercent)
        assertEquals(7, stats.currentStreak)
    }

    @Test
    fun calculate_restDaysDoNotBreakStreak() {
        // 2026-12-28 (Mon) .. 2027-01-04 (Mon) with only WEEKDAYS habit
        val sprint = PersonalSprint(id = "s1", startDate = "2026-12-28", endDate = "2027-01-04")
        val habits = listOf(
            PersonalHabit(id = "h_wd", name = "Study", repeatType = RepeatType.WEEKDAYS.name)
        )
        val days = mapOf(
            "2027-01-01" to PersonalDay(date = "2027-01-01", doneHabitIds = listOf("h_wd")), // Fri
            // Sat Jan 2 & Sun Jan 3 are rest days (no entry)
            "2027-01-04" to PersonalDay(date = "2027-01-04", doneHabitIds = listOf("h_wd"))  // Mon
        )

        val stats = SprintStatsCalculator.calculate(sprint, habits, days, todayIso = "2027-01-04")
        assertEquals(2, stats.currentStreak) // Fri + Mon connected across weekend!
        assertEquals(6, stats.totalPossible) // 6 weekdays, not 8
    }

    @Test
    fun calculate_excludedEventDaySkippedFromStatsAndStreak() {
        val sprint = PersonalSprint(id = "s1", startDate = "2027-01-01", endDate = "2027-01-03")
        val habits = listOf(PersonalHabit(id = "h1", name = "Read", repeatType = RepeatType.EVERYDAY.name))
        val days = mapOf(
            "2027-01-01" to PersonalDay(date = "2027-01-01", doneHabitIds = listOf("h1")),
            "2027-01-02" to PersonalDay(date = "2027-01-02", isExcluded = true, excludeReason = "Travel"),
            "2027-01-03" to PersonalDay(date = "2027-01-03", doneHabitIds = listOf("h1"))
        )

        val stats = SprintStatsCalculator.calculate(sprint, habits, days, todayIso = "2027-01-03")
        assertEquals(2, stats.totalPossible) // Jan 2 excluded!
        assertEquals(2, stats.totalDone)
        assertEquals(100, stats.overallRatePercent)
        assertEquals(2, stats.currentStreak) // Streak preserved across Jan 2!
    }
}
