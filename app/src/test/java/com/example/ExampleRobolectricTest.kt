package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalGuestStore
import com.example.data.model.GoalPeriodType
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalSprint
import com.example.security.EncryptedPayloadCodec
import com.example.security.ZeroKnowledgeCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("SprintCircle", appName)
  }

  @Test
  fun `zero knowledge crypto and codec round trip`() {
    val uid = "user_vijay_123"
    val vaultKey = ZeroKnowledgeCrypto.generateAesKey()

    // 1. Personal sprint & habit encryption keeps plaintext absent on Firestore side
    val sprint = PersonalSprint(
      id = "s1",
      title = "Morning Athlete Sprint",
      startDate = "2026-12-01",
      endDate = "2026-12-14"
    )
    val encSprint = EncryptedPayloadCodec.encryptSprint(uid, vaultKey, sprint)
    assertTrue(ZeroKnowledgeCrypto.isEncryptedPayload(encSprint))
    assertTrue("Morning Athlete" !in encSprint)

    val restoredSprint = EncryptedPayloadCodec.decryptSprint(
      uid,
      vaultKey,
      PersonalSprint(id = "s1", enc = encSprint)
    )
    assertEquals("Morning Athlete Sprint", restoredSprint.title)
    assertEquals("2026-12-01", restoredSprint.startDate)
    assertEquals("2026-12-14", restoredSprint.endDate)

    val habit = PersonalHabit(
      id = "h1",
      name = "Run 5k",
      type = HabitType.TO_PURSUE.name,
      identity = "Runner",
      target = "5 km",
      privacy = HabitPrivacy.SHARED.name,
      sharedLocked = true
    )
    val encHabit = EncryptedPayloadCodec.encryptHabit(uid, vaultKey, habit)
    val restoredHabit = EncryptedPayloadCodec.decryptHabit(
      uid,
      vaultKey,
      PersonalHabit(id = "h1", enc = encHabit)
    )
    assertEquals("Run 5k", restoredHabit.name)
    assertEquals("5 km", restoredHabit.target)
    assertTrue(restoredHabit.sharedLocked)

    // 2. ECDH P-256 key exchange produces identical circle wrapping key for both peers
    val kpA = ZeroKnowledgeCrypto.generateEcKeyPair()
    val kpB = ZeroKnowledgeCrypto.generateEcKeyPair()
    val secretA = ZeroKnowledgeCrypto.deriveCircleWrappingKey(kpA.private, kpB.public, "circle_abc")
    val secretB = ZeroKnowledgeCrypto.deriveCircleWrappingKey(kpB.private, kpA.public, "circle_abc")
    assertArrayEquals(secretA, secretB)

    val circleKey = ZeroKnowledgeCrypto.generateAesKey()
    val wrappedForB = ZeroKnowledgeCrypto.encryptAesGcm(
      secretA,
      ZeroKnowledgeCrypto.toBase64(circleKey),
      "wrap:circle_abc:peerB"
    )
    val unwrappedByB = ZeroKnowledgeCrypto.fromBase64(
      ZeroKnowledgeCrypto.decryptAesGcm(secretB, wrappedForB, "wrap:circle_abc:peerB")
    )
    assertArrayEquals(circleKey, unwrappedByB)

    // 3. PBKDF2 passphrase backup key derivation is deterministic per salt
    val salt = ZeroKnowledgeCrypto.generateSalt()
    val k1 = ZeroKnowledgeCrypto.derivePassphraseKey("correct-horse-battery", salt, iterations = 10_000)
    val k2 = ZeroKnowledgeCrypto.derivePassphraseKey("correct-horse-battery", salt, iterations = 10_000)
    val kWrong = ZeroKnowledgeCrypto.derivePassphraseKey("wrong-passphrase", salt, iterations = 10_000)
    assertArrayEquals(k1, k2)
    assertNotEquals(ZeroKnowledgeCrypto.toBase64(k1), ZeroKnowledgeCrypto.toBase64(kWrong))
  }

  @Test
  fun `local guest store round trip migration snapshots and clearAll`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = LocalGuestStore.getInstance(context)
    store.clearAll()

    assertFalse(store.hasCoreDataToMigrate())
    assertFalse(store.hasExtendedDataToMigrate())

    val savedProfile = store.saveProfile("Alex Guest", "#6366F1", onboardingCompleted = true)
    assertEquals("Alex Guest", savedProfile.displayName)
    assertTrue(savedProfile.onboardingCompleted)

    val sprint = store.ensureDefaultSprint()
    val habit = store.addHabit(
      sprintId = sprint.id,
      name = "Read 20 pages",
      type = HabitType.TO_PURSUE,
      identity = "Learner",
      target = "20 pages",
      order = 0,
      privacy = HabitPrivacy.PRIVATE
    )
    store.saveDay(
      sprint.id,
      PersonalDay(
        id = "2026-12-17",
        date = "2026-12-17",
        doneHabitIds = listOf(habit.id),
        freshness = 8,
        dayRating = 9,
        win = "Finished chapter 1"
      )
    )
    store.addTodo("Pack gym bag", "2026-12-18", visibleToCircle = true, category = "HEALTH", linkedGoalId = "g_fit")
    store.addScheduleEvent(
      title = "Workout prep",
      date = "2026-12-18",
      startMinute = 420,
      endMinute = 450,
      notes = "Warmup",
      category = "HEALTH",
      linkedTodoId = "t1",
      linkedGoalId = "g_fit"
    )
    store.addGoal(
      title = "Finish 2 books",
      periodType = GoalPeriodType.MONTHLY,
      periodKey = "2026-12",
      description = "Deep reading",
      dueDate = "2026-12-30",
      reminderDaysBefore = 4,
      actionStep = "Read 15 mins",
      milestones = listOf(
        com.example.data.model.GoalMilestone(id = "m1", title = "Book 1", done = true),
        com.example.data.model.GoalMilestone(id = "m2", title = "Book 2", done = false)
      ),
      category = "LEARNING"
    )

    assertTrue(store.hasCoreDataToMigrate())
    assertTrue(store.hasExtendedDataToMigrate())

    val coreSnapshot = store.snapshotCoreData()
    assertEquals("Alex Guest", coreSnapshot.profile.displayName)
    assertEquals(1, coreSnapshot.sprints.size)
    assertEquals(1, coreSnapshot.habitsBySprint[sprint.id]?.size)
    assertEquals(listOf(habit.id), coreSnapshot.daysBySprint[sprint.id]?.get("2026-12-17")?.doneHabitIds)

    val extSnapshot = store.snapshotExtendedData()
    assertEquals(1, extSnapshot.todos.size)
    assertTrue(extSnapshot.todos.first().visibleToCircle)
    assertEquals("HEALTH", extSnapshot.todos.first().category)
    assertEquals("g_fit", extSnapshot.todos.first().linkedGoalId)
    assertEquals(1, extSnapshot.scheduleEvents.size)
    assertEquals("t1", extSnapshot.scheduleEvents.first().linkedTodoId)
    assertEquals(1, extSnapshot.goals.size)
    assertEquals(4, extSnapshot.goals.first().reminderDaysBefore)
    assertEquals("LEARNING", extSnapshot.goals.first().category)
    assertEquals(50, extSnapshot.goals.first().effectiveProgress())

    store.clearAll()
    assertFalse(store.hasCoreDataToMigrate())
    assertFalse(store.hasExtendedDataToMigrate())
    assertEquals("Guest", store.getProfile().displayName)
  }

  @Test
  fun encryptedPayloadCodec_roundTripsExtendedLogGoalTodoScheduleAndInteraction() {
    val keyBytes = ByteArray(32) { (it + 1).toByte() }

    val day = PersonalDay(
      id = "2026-12-21",
      date = "2026-12-21",
      doneHabitIds = listOf("h1"),
      freshness = 8,
      dayRating = 9,
      win = "Completed sprint block",
      moodTag = "LOCKED_IN",
      focusMinutes = 120,
      sleepHours = 7.5,
      blocker = "Too many notifications",
      tomorrowFocus = "Ship milestone 1"
    )
    val encDay = com.example.security.EncryptedPayloadCodec.encryptPersonalDay("u1", keyBytes, day)
    val decDay = com.example.security.EncryptedPayloadCodec.decryptPersonalDay("u1", keyBytes, day.copy(enc = encDay, moodTag = "", focusMinutes = null))
    assertEquals("LOCKED_IN", decDay.moodTag)
    assertEquals(120, decDay.focusMinutes)
    assertEquals(7.5, decDay.sleepHours ?: 0.0, 0.01)
    assertEquals("Too many notifications", decDay.blocker)
    assertEquals("Ship milestone 1", decDay.tomorrowFocus)

    val todo = com.example.data.model.PersonalTodo(
      id = "t1",
      title = "Draft architecture",
      dueDate = "2026-12-22",
      done = false,
      visibleToCircle = true,
      category = "WORK",
      linkedGoalId = "g1"
    )
    val encTodo = com.example.security.EncryptedPayloadCodec.encryptPersonalTodo("u1", keyBytes, todo)
    val decTodo = com.example.security.EncryptedPayloadCodec.decryptPersonalTodo(
      "u1",
      keyBytes,
      com.example.data.model.PersonalTodo(id = "t1", enc = encTodo)
    )
    assertEquals("Draft architecture", decTodo.title)
    assertEquals("WORK", decTodo.category)
    assertEquals("g1", decTodo.linkedGoalId)
    assertTrue(decTodo.visibleToCircle)

    val event = com.example.data.model.ScheduleEvent(
      id = "e1",
      title = "Focus block",
      date = "2026-12-22",
      startMinute = 540,
      endMinute = 630,
      notes = "No phone",
      category = "WORK",
      linkedTodoId = "t1",
      linkedGoalId = "g1"
    )
    val encEvent = com.example.security.EncryptedPayloadCodec.encryptScheduleEvent("u1", keyBytes, event)
    val decEvent = com.example.security.EncryptedPayloadCodec.decryptScheduleEvent(
      "u1",
      keyBytes,
      com.example.data.model.ScheduleEvent(id = "e1", enc = encEvent)
    )
    assertEquals("Focus block", decEvent.title)
    assertEquals("WORK", decEvent.category)
    assertEquals("t1", decEvent.linkedTodoId)
    assertEquals("g1", decEvent.linkedGoalId)

    val goal = com.example.data.model.PersonalGoal(
      id = "g1",
      title = "Launch beta",
      periodType = "WEEKLY",
      periodKey = "2026-W51",
      progress = 50,
      category = "WORK",
      description = "End-to-end test ready",
      dueDate = "2026-12-25",
      reminderDaysBefore = 3,
      actionStep = "Run test suite",
      milestones = listOf(com.example.data.model.GoalMilestone("m1", "Build APK", done = true))
    )
    val encGoal = com.example.security.EncryptedPayloadCodec.encryptPersonalGoal("u1", keyBytes, goal)
    val decGoal = com.example.security.EncryptedPayloadCodec.decryptPersonalGoal(
      "u1",
      keyBytes,
      com.example.data.model.PersonalGoal(id = "g1", enc = encGoal)
    )
    assertEquals("WORK", decGoal.category)
    assertEquals("End-to-end test ready", decGoal.description)
    assertEquals("2026-12-25", decGoal.dueDate)
    assertEquals(3, decGoal.reminderDaysBefore)
    assertEquals(1, decGoal.milestones.size)
    assertEquals("Build APK", decGoal.milestones.first().title)

    val interaction = com.example.data.model.PartnerInteraction(
      id = "i1",
      circleId = "c1",
      senderUid = "u1",
      senderName = "Vijay",
      recipientUid = "u2",
      recipientName = "Alex",
      kind = com.example.data.model.PartnerInteractionKind.QUESTION.name,
      templateId = "q_started_task",
      promptText = "Did you start today's top task?",
      status = com.example.data.model.PartnerInteractionStatus.SENT.name
    )
    val encInteraction = com.example.security.EncryptedPayloadCodec.encryptPartnerInteraction("c1", keyBytes, interaction)
    val decInteraction = com.example.security.EncryptedPayloadCodec.decryptPartnerInteraction(
      "c1",
      keyBytes,
      interaction.copy(promptText = "", enc = encInteraction)
    )
    assertEquals("Did you start today's top task?", decInteraction.promptText)
    assertEquals("Vijay", decInteraction.senderName)

    val habit = PersonalHabit(
      id = "h_rep",
      name = "Workout",
      type = HabitType.TO_PURSUE.name,
      category = "WORKOUT",
      repeatType = "SPECIFIC_DAYS",
      repeatDays = listOf(1, 3, 5)
    )
    val encHabit = com.example.security.EncryptedPayloadCodec.encryptHabit("u1", keyBytes, habit)
    val decHabit = com.example.security.EncryptedPayloadCodec.decryptHabit("u1", keyBytes, PersonalHabit(id = "h_rep", enc = encHabit))
    assertEquals("WORKOUT", decHabit.category)
    assertEquals("SPECIFIC_DAYS", decHabit.repeatType)
    assertEquals(listOf(1, 3, 5), decHabit.repeatDays)
  }
}
