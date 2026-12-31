package com.example

import com.example.data.model.AppUpdateInfo
import com.example.data.model.CircleInvite
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalSprint
import com.example.data.model.PublishedDay
import com.example.data.model.PublishedHabit
import com.example.data.model.PublishedSummary
import com.example.data.model.SprintStatsCalculator
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ExampleUnitTest {
    @Test
    fun selectedPeopleVisibility_filtersPerViewerUid() {
        val sprint = PersonalSprint(
            id = "s1",
            title = "Test Sprint",
            startDate = "2026-12-01",
            endDate = "2026-12-03"
        )
        val habits = listOf(
            PersonalHabit(id = "h_shared", name = "Water", privacy = HabitPrivacy.SHARED.name, order = 0),
            PersonalHabit(
                id = "h_selected",
                name = "Therapy Notes",
                privacy = HabitPrivacy.SELECTED.name,
                visibleToUids = listOf("friend_a"),
                order = 1
            ),
            PersonalHabit(id = "h_private", name = "Secret", privacy = HabitPrivacy.PRIVATE.name, order = 2)
        )
        val days = mapOf(
            "2026-12-01" to PersonalDay(date = "2026-12-01", doneHabitIds = listOf("h_shared", "h_selected", "h_private"))
        )

        val (published, _) = SprintStatsCalculator.calculateSanitizedForPublishing(
            sprint = sprint,
            habits = habits,
            daysByDate = days,
            todayIso = "2026-12-01"
        )

        assertEquals(2, published.size)
        val selectedPub = published.first { it.id == "h_selected" }
        assertTrue(selectedPub.selective)
        assertTrue(selectedPub.isVisibleTo("friend_a"))
        assertFalse(selectedPub.isVisibleTo("friend_b"))

        val summary = PublishedSummary(
            ownerUid = "owner",
            sprintId = sprint.id,
            sprintTitle = sprint.title,
            startDate = sprint.startDate,
            endDate = sprint.endDate,
            habits = published
        )
        val pubDays = mapOf(
            "2026-12-01" to PublishedDay(date = "2026-12-01", doneHabitIds = listOf("h_shared", "h_selected"))
        )

        val visibleToA = summary.visibleHabitsFor("friend_a")
        val visibleToB = summary.visibleHabitsFor("friend_b")
        assertEquals(listOf("h_shared", "h_selected"), visibleToA.map { it.id })
        assertEquals(listOf("h_shared"), visibleToB.map { it.id })

        val statsA = summary.viewerAdjustedStats("friend_a", pubDays, "2026-12-01")
        val statsB = summary.viewerAdjustedStats("friend_b", pubDays, "2026-12-01")
        assertEquals(2, statsA.activeHabitsCount)
        assertEquals(100, statsA.todayPercent)
        assertEquals(1, statsB.activeHabitsCount)
        assertEquals(100, statsB.todayPercent)
    }

    @Test
    fun selectedPeopleVisibility_emptySelectionHidesFromPeers() {
        val h = PublishedHabit(
            id = "h1",
            displayName = "Checkup",
            type = HabitType.TO_PURSUE.name,
            selective = true,
            visibleToUids = emptyList()
        )
        assertFalse(h.isVisibleTo("anyone"))
    }

    @Test
    fun inviteCodeValidation_detectsLookalikesAndSanitizesInput() {
        assertEquals("ABC234", AppConfig.sanitizeInviteCodeInput(" ab c-234 "))
        assertTrue(AppConfig.isValidInviteCodeFormat("ABC234"))
        assertFalse(AppConfig.isValidInviteCodeFormat("AB0234"))
        assertEquals(setOf('0', 'I'), AppConfig.findLookalikeChars("ab0i23"))
        assertTrue(AppConfig.findLookalikeChars("ABC234").isEmpty())
    }

    @Test
    fun circleInvite_tracksActiveRemainingUsesAndExpiry() {
        val now = 1_700_000_000_000L
        val active = CircleInvite(
            code = "ABC234",
            circleId = "c1",
            circleName = "Morning Crew",
            maxUses = 10,
            uses = 3,
            revoked = false,
            expiresAt = Timestamp(Date(now + 3L * 86_400_000L))
        )
        assertTrue(active.isActive(now))
        assertFalse(active.isExhausted())
        assertFalse(active.isExpired(now))
        assertEquals(7, active.remainingUses())
        assertEquals(3, active.remainingDays(now))

        val exhausted = active.copy(uses = 10)
        assertTrue(exhausted.isExhausted())
        assertFalse(exhausted.isActive(now))
        assertEquals(0, exhausted.remainingUses())

        val expired = active.copy(expiresAt = Timestamp(Date(now - 1_000L)))
        assertTrue(expired.isExpired(now))
        assertFalse(expired.isActive(now))
        assertEquals(0, expired.remainingDays(now))
    }

    @Test
    fun appUpdateInfo_validatesNewerVersionAndHttpsUrl() {
        assertTrue(AppConfig.isSafeHttpsUrl("https://github.com/user/repo/releases/latest"))
        assertFalse(AppConfig.isSafeHttpsUrl("http://github.com/user/repo/releases/latest"))
        assertFalse(AppConfig.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(AppConfig.isSafeHttpsUrl(""))

        val newer = AppUpdateInfo(
            latestVersionCode = 2,
            latestVersionName = "1.1",
            apkUrl = "https://github.com/user/repo/releases/download/v1.1/app.apk"
        )
        assertTrue(newer.hasNewerVersion(currentVersionCode = 1))
        assertFalse(newer.hasNewerVersion(currentVersionCode = 2))

        val insecureUrl = newer.copy(apkUrl = "http://github.com/insecure.apk")
        assertFalse(insecureUrl.hasNewerVersion(currentVersionCode = 1))
    }

    @Test
    fun personalGoal_progressAndDueReminderWindow_behaveCorrectly() {
        val milestones = listOf(
            com.example.data.model.GoalMilestone(id = "m1", title = "Draft outline", done = true),
            com.example.data.model.GoalMilestone(id = "m2", title = "Review draft", done = false),
            com.example.data.model.GoalMilestone(id = "m3", title = "Publish", done = false),
            com.example.data.model.GoalMilestone(id = "m4", title = "Share link", done = true)
        )
        val goal = com.example.data.model.PersonalGoal(
            id = "g1",
            title = "Write essay",
            periodType = com.example.data.model.GoalPeriodType.WEEKLY.name,
            periodKey = "2026-W51",
            progress = 10,
            category = "LEARNING",
            dueDate = "2026-12-23",
            reminderDaysBefore = 3,
            actionStep = "Write 200 words",
            milestones = milestones
        )

        assertEquals(50, goal.effectiveProgress())
        assertEquals(2, goal.daysUntilDue("2026-12-21"))
        assertTrue(goal.isInReminderWindow("2026-12-21"))
        assertTrue(goal.isInReminderWindow("2026-12-23"))
        assertFalse(goal.isInReminderWindow("2026-12-19"))
        assertEquals("Studies", com.example.data.model.AccountabilityPresets.categoryLabel(goal.category))

        val doneGoal = goal.copy(
            milestones = milestones.map { it.copy(done = true) }
        )
        assertEquals(100, doneGoal.effectiveProgress())
        assertFalse(doneGoal.isInReminderWindow("2026-12-21"))
    }

    @Test
    fun extendedSharingEvaluator_tasksAreStrictlyMutual() {
        val aliceAll = com.example.data.model.CircleMember(uid = "alice", displayName = "Alice", shareTasks = "ALL")
        val bobNone = com.example.data.model.CircleMember(uid = "bob", displayName = "Bob", shareTasks = "NONE")
        val bobSelectedAlice = com.example.data.model.CircleMember(
            uid = "bob",
            displayName = "Bob",
            shareTasks = "SELECTED",
            shareTasksWith = listOf("alice")
        )
        val aliceSelectedBob = com.example.data.model.CircleMember(
            uid = "alice",
            displayName = "Alice",
            shareTasks = "SELECTED",
            shareTasksWith = listOf("bob")
        )

        assertFalse(com.example.data.model.ExtendedSharingEvaluator.evaluateTasks(aliceAll, bobNone).canView)
        assertTrue(com.example.data.model.ExtendedSharingEvaluator.evaluateTasks(aliceAll, bobSelectedAlice).canView)
        assertTrue(com.example.data.model.ExtendedSharingEvaluator.evaluateTasks(bobSelectedAlice, aliceSelectedBob).canView)
    }

    @Test
    fun accountabilityPresets_questionsAlwaysHaveReplyOptions() {
        assertTrue(com.example.data.model.AccountabilityPresets.NUDGES.isNotEmpty())
        assertTrue(com.example.data.model.AccountabilityPresets.QUESTIONS.isNotEmpty())
        com.example.data.model.AccountabilityPresets.QUESTIONS.forEach { q ->
            assertTrue(q.question.isNotBlank())
            assertTrue(q.options.size >= 2)
        }
        assertTrue(com.example.data.model.AccountabilityPresets.MOOD_TAGS.isNotEmpty())
        assertTrue(com.example.data.model.AccountabilityPresets.BLOCKER_TAGS.isNotEmpty())
        assertTrue(com.example.data.model.AccountabilityPresets.CATEGORIES.isNotEmpty())
        assertEquals(13, com.example.data.model.AppCategory.entries.size)
        assertTrue(com.example.data.model.HabitCatalog.ALL.isNotEmpty())
        assertTrue(com.example.data.model.HabitCatalog.byType(HabitType.TO_QUIT).isNotEmpty())
    }

    @Test
    fun repeatScheduleHelper_matchesEverydayWeekdaysWeekendsAndSpecificDays() {
        // 2026-12-21 is Monday (1), 2026-12-26 is Saturday (6)
        assertTrue(com.example.data.model.RepeatScheduleHelper.matchesDate("EVERYDAY", emptyList(), "2026-12-21"))
        assertTrue(com.example.data.model.RepeatScheduleHelper.matchesDate("EVERYDAY", emptyList(), "2026-12-26"))
        assertTrue(com.example.data.model.RepeatScheduleHelper.matchesDate("WEEKDAYS", emptyList(), "2026-12-21"))
        assertFalse(com.example.data.model.RepeatScheduleHelper.matchesDate("WEEKDAYS", emptyList(), "2026-12-26"))
        assertFalse(com.example.data.model.RepeatScheduleHelper.matchesDate("WEEKENDS", emptyList(), "2026-12-21"))
        assertTrue(com.example.data.model.RepeatScheduleHelper.matchesDate("WEEKENDS", emptyList(), "2026-12-26"))
        assertTrue(com.example.data.model.RepeatScheduleHelper.matchesDate("SPECIFIC_DAYS", listOf(1, 3, 5), "2026-12-21"))
        assertFalse(com.example.data.model.RepeatScheduleHelper.matchesDate("SPECIFIC_DAYS", listOf(1, 3, 5), "2026-12-22"))
        assertEquals("Mon, Wed, Fri", com.example.data.model.RepeatScheduleHelper.shortLabel("SPECIFIC_DAYS", listOf(5, 1, 3)))
    }

    @Test
    fun appConfig_featureFlagsAndListenerLimits_stayBounded() {
        assertTrue(AppConfig.ENABLE_PARTNER_INTERACTIONS)
        assertTrue(AppConfig.ENABLE_VIEW_ONLY_TASK_SHARING)
        assertTrue(AppConfig.ENABLE_HABIT_TEMPLATES)
        assertTrue(AppConfig.ENABLE_DAY_CHEERS)
        assertTrue(AppConfig.ENABLE_SCREEN_TIME_SHARING)

        val limits = listOf(
            AppConfig.QUERY_LIMIT_SPRINTS,
            AppConfig.QUERY_LIMIT_HABITS,
            AppConfig.QUERY_LIMIT_DAYS,
            AppConfig.QUERY_LIMIT_TODOS,
            AppConfig.QUERY_LIMIT_CIRCLE_TODOS,
            AppConfig.QUERY_LIMIT_SCHEDULE_EVENTS,
            AppConfig.QUERY_LIMIT_GOALS,
            AppConfig.QUERY_LIMIT_REVIEWS,
            AppConfig.QUERY_LIMIT_SCREEN_TIME_DAYS,
            AppConfig.QUERY_LIMIT_INTERACTIONS,
            AppConfig.QUERY_LIMIT_GRANTS,
            AppConfig.QUERY_LIMIT_CHEERS,
            AppConfig.QUERY_LIMIT_INVITES,
            AppConfig.QUERY_LIMIT_JOIN_REQUESTS,
            AppConfig.QUERY_LIMIT_MY_CIRCLES
        )
        limits.forEach { limit ->
            assertTrue("Expected positive bounded limit, got $limit", limit in 1L..500L)
        }
        assertTrue(AppConfig.QUERY_LIMIT_HABITS <= 100L)
        assertTrue(AppConfig.QUERY_LIMIT_CHEERS >= AppConfig.MAX_CIRCLE_MEMBERS.toLong())
        assertTrue(AppConfig.QUERY_LIMIT_MY_CIRCLES >= AppConfig.MAX_JOINED_CIRCLES.toLong())
    }
}
