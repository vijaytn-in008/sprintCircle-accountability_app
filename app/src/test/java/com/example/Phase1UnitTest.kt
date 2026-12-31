package com.example

import com.example.data.model.GoalHorizon
import com.example.data.model.GoalMilestone
import com.example.data.model.GoalPeriodType
import com.example.data.model.IdentityCheckpoint
import com.example.data.model.ItemReminderConfig
import com.example.data.model.LongTermProgressCalculator
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalIdentity
import com.example.data.model.PersonalTodo
import com.example.data.model.ReminderOffset
import com.example.data.model.ReminderScheduleMath
import com.example.data.model.RepeatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class Phase1UnitTest {

    @Test
    fun reminderOffsets_handleDstSpringForwardAndTimezoneChange() {
        // America/New_York spring forward: 2027-03-14 02:00 jumps to 03:00
        val nyZone = ZoneId.of("America/New_York")
        val trigger1h = ReminderScheduleMath.computeOffsetTrigger(
            date = LocalDate.of(2027, 3, 14),
            hour = 3,
            minute = 30,
            offset = ReminderOffset.ONE_HOUR_BEFORE,
            zone = nyZone
        )
        // 1 hour before 03:30 EDT is 01:30 EST (because 02:00-02:59 doesn't exist)
        assertEquals(1, trigger1h.hour)
        assertEquals(30, trigger1h.minute)

        // 1 day before across spring forward stays at the same wall-clock time (09:00)
        val trigger1d = ReminderScheduleMath.computeOffsetTrigger(
            date = LocalDate.of(2027, 3, 15),
            hour = 9,
            minute = 0,
            offset = ReminderOffset.ONE_DAY_BEFORE,
            zone = nyZone
        )
        assertEquals(LocalDate.of(2027, 3, 14), trigger1d.toLocalDate())
        assertEquals(9, trigger1d.hour)
        assertEquals(0, trigger1d.minute)

        // Different timezone produces different UTC epoch for same local time
        val kolkataZone = ZoneId.of("Asia/Kolkata")
        val tNy = ReminderScheduleMath.computeOffsetTrigger(
            LocalDate.of(2027, 1, 15), 9, 0, ReminderOffset.AT_TIME, nyZone
        ).toInstant().toEpochMilli()
        val tIst = ReminderScheduleMath.computeOffsetTrigger(
            LocalDate.of(2027, 1, 15), 9, 0, ReminderOffset.AT_TIME, kolkataZone
        ).toInstant().toEpochMilli()
        assertTrue(tNy > tIst)
    }

    @Test
    fun quietHours_defersOvernightUnlessBypassed() {
        val zone = ZoneId.of("UTC")
        assertTrue(ReminderScheduleMath.isInQuietHours(LocalTime.of(22, 0)))
        assertTrue(ReminderScheduleMath.isInQuietHours(LocalTime.of(23, 30)))
        assertTrue(ReminderScheduleMath.isInQuietHours(LocalTime.of(6, 59)))
        assertFalse(ReminderScheduleMath.isInQuietHours(LocalTime.of(7, 0)))
        assertFalse(ReminderScheduleMath.isInQuietHours(LocalTime.of(21, 59)))

        val lateTrigger = ZonedDateTime.of(LocalDateTime.of(2027, 1, 10, 23, 15), zone)
        val deferred = ReminderScheduleMath.applyQuietHours(
            trigger = lateTrigger,
            quietHoursEnabled = true,
            bypassQuietHours = false
        )
        assertEquals(LocalDate.of(2027, 1, 11), deferred.toLocalDate())
        assertEquals(7, deferred.hour)
        assertEquals(0, deferred.minute)

        val bypassed = ReminderScheduleMath.applyQuietHours(
            trigger = lateTrigger,
            quietHoursEnabled = true,
            bypassQuietHours = true
        )
        assertEquals(lateTrigger, bypassed)
    }

    @Test
    fun snoozeAndRecurrenceAndOverdueSelection_behaveCorrectly() {
        val zone = ZoneId.of("UTC")
        val base = ZonedDateTime.of(LocalDateTime.of(2027, 1, 10, 14, 0), zone).toInstant().toEpochMilli()
        assertEquals(base + 10 * 60_000L, ReminderScheduleMath.computeSnoozeEpochMs(base, "10M", zone))
        assertEquals(base + 60 * 60_000L, ReminderScheduleMath.computeSnoozeEpochMs(base, "1H", zone))
        val tomorrow = ReminderScheduleMath.computeSnoozeEpochMs(base, "TOMORROW", zone, morningHour = 8, morningMinute = 0)
        val tomorrowZdt = java.time.Instant.ofEpochMilli(tomorrow).atZone(zone)
        assertEquals(LocalDate.of(2027, 1, 11), tomorrowZdt.toLocalDate())
        assertEquals(8, tomorrowZdt.hour)

        // Recurrence expansion over 7 days (2027-01-11 is Monday)
        val weekdays = ReminderScheduleMath.upcomingDatesForRecurrence(
            RepeatType.WEEKDAYS.name, emptyList(), null, LocalDate.of(2027, 1, 11), 7L
        )
        assertEquals(5, weekdays.size)

        // Overdue task picks oldest incomplete task (at most 1)
        val todos = listOf(
            PersonalTodo(id = "t1", title = "Done overdue", dueDate = "2027-01-01", done = true),
            PersonalTodo(id = "t2", title = "Slightly overdue", dueDate = "2027-01-09", done = false),
            PersonalTodo(id = "t3", title = "Oldest overdue", dueDate = "2027-01-05", done = false),
            PersonalTodo(id = "t4", title = "Future", dueDate = "2027-01-20", done = false)
        )
        val picked = ReminderScheduleMath.pickOverdueTask(todos, "2027-01-10")
        assertNotNull(picked)
        assertEquals("t3", picked?.id)
        assertNull(ReminderScheduleMath.pickOverdueTask(listOf(todos[0], todos[3]), "2027-01-10"))
    }

    @Test
    fun longTermProgressFormula_andOldGoalDefaults_workCorrectly() {
        // Old goal defaults to SHORT_TERM with no parent
        val oldGoal = PersonalGoal(id = "old1", title = "Legacy goal", progress = 40)
        assertEquals(GoalHorizon.SHORT_TERM, oldGoal.goalHorizon())
        assertEquals("", oldGoal.parentGoalId)
        assertEquals(40, LongTermProgressCalculator.compute(oldGoal, listOf(oldGoal)))

        val lt = PersonalGoal(
            id = "lt1",
            title = "Run a half marathon",
            horizon = GoalHorizon.LONG_TERM.name,
            progress = 15,
            milestones = listOf(
                GoalMilestone("m1", "5K", done = true),
                GoalMilestone("m2", "10K", done = false)
            )
        )
        val st1 = PersonalGoal(
            id = "st1",
            title = "Week 1 runs",
            periodType = GoalPeriodType.WEEKLY.name,
            parentGoalId = "lt1",
            progress = 100
        )
        val st2 = PersonalGoal(
            id = "st2",
            title = "Week 2 runs",
            periodType = GoalPeriodType.WEEKLY.name,
            parentGoalId = "lt1",
            progress = 60
        )

        // Milestones only: 1/2 = 50%
        assertEquals(50, LongTermProgressCalculator.compute(lt, listOf(lt)))
        // Both milestones (50%) and linked short-term avg ((100+60)/2 = 80%): avg = 65%
        assertEquals(65, LongTermProgressCalculator.compute(lt, listOf(lt, st1, st2)))
        // Linked short-term only: avg = 80%
        val ltNoMilestones = lt.copy(milestones = emptyList())
        assertEquals(80, LongTermProgressCalculator.compute(ltNoMilestones, listOf(ltNoMilestones, st1, st2)))
        // Neither: falls back to manual progress = 15%
        assertEquals(15, LongTermProgressCalculator.compute(ltNoMilestones, listOf(ltNoMilestones)))
    }

    @Test
    fun legacyReminderDaysBefore_mapsWithoutDataLoss() {
        val off = ItemReminderConfig.fromLegacyReminderDaysBefore(0)
        assertFalse(off.enabled)
        val on = ItemReminderConfig.fromLegacyReminderDaysBefore(3)
        assertTrue(on.enabled)
        assertTrue(on.offsets.contains(ReminderOffset.ONE_DAY_BEFORE.name))
    }

    @Test
    fun identityCheckpoints_capAt20AndSkipDuplicates() {
        var cps = emptyList<IdentityCheckpoint>()
        var prev = ""
        for (i in 1..25) {
            val next = "Statement #$i"
            cps = PersonalIdentity.appendCheckpointIfChanged(
                existing = cps,
                kind = "DESIRED",
                previousStatement = prev,
                newStatement = next,
                nowIso = "2027-01-${i.toString().padStart(2, '0')}",
                nowEpochMs = i.toLong() * 1000L
            )
            prev = next
        }
        assertEquals(PersonalIdentity.MAX_CHECKPOINTS, cps.size)
        assertEquals("Statement #6", cps.first().statement)
        assertEquals("Statement #25", cps.last().statement)

        // Unchanged statement does not append a duplicate checkpoint
        val same = PersonalIdentity.appendCheckpointIfChanged(
            existing = cps,
            kind = "DESIRED",
            previousStatement = "Statement #25",
            newStatement = "  Statement #25  "
        )
        assertEquals(PersonalIdentity.MAX_CHECKPOINTS, same.size)
        assertEquals("Statement #25", same.last().statement)
    }
}
