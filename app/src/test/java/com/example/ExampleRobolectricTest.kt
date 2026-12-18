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
    store.addTodo("Pack gym bag", "2026-12-18")
    store.addGoal("Finish 2 books", GoalPeriodType.MONTHLY, "2026-12")

    assertTrue(store.hasCoreDataToMigrate())
    assertTrue(store.hasExtendedDataToMigrate())

    val coreSnapshot = store.snapshotCoreData()
    assertEquals("Alex Guest", coreSnapshot.profile.displayName)
    assertEquals(1, coreSnapshot.sprints.size)
    assertEquals(1, coreSnapshot.habitsBySprint[sprint.id]?.size)
    assertEquals(listOf(habit.id), coreSnapshot.daysBySprint[sprint.id]?.get("2026-12-17")?.doneHabitIds)

    val extSnapshot = store.snapshotExtendedData()
    assertEquals(1, extSnapshot.todos.size)
    assertEquals(1, extSnapshot.goals.size)

    store.clearAll()
    assertFalse(store.hasCoreDataToMigrate())
    assertFalse(store.hasExtendedDataToMigrate())
    assertEquals("Guest", store.getProfile().displayName)
  }
}
