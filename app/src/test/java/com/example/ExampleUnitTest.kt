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
}
