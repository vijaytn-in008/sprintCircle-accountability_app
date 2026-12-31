package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalGuestStore
import com.example.data.model.GoalHorizon
import com.example.data.model.GoalPeriodType
import com.example.data.model.IdentityCheckpoint
import com.example.data.model.IdentityPillar
import com.example.data.model.ItemReminderConfig
import com.example.data.model.PersonalIdentity
import com.example.data.model.ReminderItemType
import com.example.data.model.ReminderOffset
import com.example.data.model.ScheduledReminderTrigger
import com.example.data.notifications.ReminderActionReceiver
import com.example.data.notifications.ReminderBootReceiver
import com.example.data.notifications.ReminderCacheStore
import com.example.data.notifications.ReminderEngine
import com.example.security.EncryptedPayloadCodec
import com.example.security.ZeroKnowledgeCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Phase1RobolectricTest {

    @Test
    fun identityCodecAndGuestStore_roundTripAndSnapshotForMigration() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalGuestStore.getInstance(context)
        store.clearAll()

        val identity = PersonalIdentity(
            currentStatement = "Right now I stay consistent on mornings",
            patternTags = listOf("focused", "early riser"),
            ifContinueText = "If I continue like this for a year, I finish my degree calmly.",
            ifContinueIsAiDraft = true,
            desiredStatement = "An energized builder and runner",
            pillars = listOf(IdentityPillar("p1", "Athlete", "WORKOUT", "Feel strong")),
            checkpoints = listOf(IdentityCheckpoint("c1", "DESIRED", "An energized builder", "2027-01-01", 1000L)),
            todayCardDismissed = false
        )
        store.saveIdentity(identity)

        // Add a long-term goal and linked short-term goal with reminder config
        val ltGoalList = store.addGoal(
            title = "Complete Marathon",
            periodType = GoalPeriodType.MONTHLY,
            periodKey = "2027-01",
            horizon = GoalHorizon.LONG_TERM.name,
            targetDate = "2027-06-01",
            identityPillarId = "p1",
            reminders = ItemReminderConfig(enabled = true, offsets = listOf(ReminderOffset.ONE_DAY_BEFORE.name), customHour = 8, customMinute = 30)
        )
        val ltId = ltGoalList.first().id
        store.addGoal(
            title = "Run 20km this week",
            periodType = GoalPeriodType.WEEKLY,
            periodKey = "2027-W01",
            parentGoalId = ltId,
            identityPillarId = "p1"
        )

        assertTrue(store.hasExtendedDataToMigrate())
        val snap = store.snapshotExtendedData()
        assertEquals("An energized builder and runner", snap.identity.desiredStatement)
        assertEquals(2, snap.goals.size)
        val migratedLt = snap.goals.first { it.id == ltId }
        assertEquals(GoalHorizon.LONG_TERM, migratedLt.goalHorizon())
        assertEquals("2027-06-01", migratedLt.targetDate)
        assertTrue(migratedLt.reminders?.enabled == true)
        val migratedSt = snap.goals.first { it.id != ltId }
        assertEquals(ltId, migratedSt.parentGoalId)

        // E2EE codec round-trip for PersonalIdentity
        val vk = ZeroKnowledgeCrypto.generateAesKey()
        val enc = EncryptedPayloadCodec.encryptIdentity("u1", vk, identity)
        assertTrue(ZeroKnowledgeCrypto.isEncryptedPayload(enc))
        val decrypted = EncryptedPayloadCodec.decryptIdentity("u1", vk, PersonalIdentity(enc = enc))
        assertEquals(identity.currentStatement, decrypted.currentStatement)
        assertEquals(identity.patternTags, decrypted.patternTags)
        assertEquals(identity.desiredStatement, decrypted.desiredStatement)
        assertEquals(identity.pillars.first().label, decrypted.pillars.first().label)
        assertEquals(1, decrypted.checkpoints.size)
        assertTrue(decrypted.ifContinueIsAiDraft)

        store.clearAll()
    }

    @Test
    fun reminderReceivers_markDoneOfflineAndHandleBootReschedule() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = ReminderCacheStore(context)
        cache.saveItems(emptyMap())
        cache.saveScheduledTriggers(
            listOf(
                ScheduledReminderTrigger(
                    triggerId = "test_future",
                    requestCode = 12345,
                    itemType = ReminderItemType.HABIT,
                    itemId = "hab_1",
                    triggerEpochMs = System.currentTimeMillis() + 3600_000L
                )
            )
        )

        // Offline Done action queues PendingOfflineDone without requiring network
        val actionReceiver = ReminderActionReceiver()
        val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderEngine.ACTION_MARK_DONE
            putExtra(ReminderEngine.EXTRA_ITEM_TYPE, ReminderItemType.HABIT.name)
            putExtra(ReminderEngine.EXTRA_ITEM_ID, "hab_1")
            putExtra(ReminderEngine.EXTRA_NOTIFICATION_ID, 42)
        }
        actionReceiver.onReceive(context, doneIntent)

        val pending = cache.consumePendingDone()
        assertEquals(1, pending.size)
        assertEquals(ReminderItemType.HABIT, pending.first().itemType)
        assertEquals("hab_1", pending.first().itemId)
        assertTrue(cache.consumePendingDone().isEmpty())

        // Snooze action completes gracefully
        val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderEngine.ACTION_SNOOZE_10M
            putExtra(ReminderEngine.EXTRA_ITEM_TYPE, ReminderItemType.ITEM.name)
            putExtra(ReminderEngine.EXTRA_ITEM_ID, "todo_1")
            putExtra(ReminderEngine.EXTRA_NOTIFICATION_ID, 43)
        }
        actionReceiver.onReceive(context, snoozeIntent)

        // Boot / timezone change receiver retains future scheduled trigger
        val bootReceiver = ReminderBootReceiver()
        bootReceiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        bootReceiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        val retained = cache.getScheduledTriggers()
        assertFalse(retained.isEmpty())
    }
}
