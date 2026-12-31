package com.example

import com.example.data.model.ChatIndexMeta
import com.example.data.model.ChatMath
import com.example.data.model.ChatMessage
import com.example.data.model.CircleChatState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3UnitTest {

    private fun msg(
        id: String,
        sender: String = "u1",
        createdAtMs: Long = 1000L,
        text: String = "hello $id",
        expireAtMs: Long = 5000L,
        deleted: Boolean = false
    ) = ChatMessage(
        id = id,
        circleId = "c1",
        senderUid = sender,
        text = text,
        createdAtMs = createdAtMs,
        expireAtMs = expireAtMs,
        deleted = deleted
    )

    @Test
    fun sortAndMergePage_ordersChronologicallyAndDeduplicates() {
        val existing = listOf(msg("m3", createdAtMs = 300), msg("m2", createdAtMs = 200))
        val older = listOf(msg("m2", createdAtMs = 200, text = "stale copy"), msg("m1", createdAtMs = 100))
        val merged = ChatMath.mergePage(existing, older)

        assertEquals(listOf("m1", "m2", "m3"), merged.map { it.id })
        assertEquals("hello m2", merged[1].text)
    }

    @Test
    fun sortChronological_breaksTiesById() {
        val sorted = ChatMath.sortChronological(listOf(msg("b", createdAtMs = 100), msg("a", createdAtMs = 100)))
        assertEquals(listOf("a", "b"), sorted.map { it.id })
    }

    @Test
    fun unreadMath_respectsSelfSenderBlockedAndMuted() {
        val meta = ChatIndexMeta(
            lastReadAtMs = mapOf("c1" to 100L, "c2" to 500L),
            mutedCircleIds = setOf("c3")
        )
        val states = listOf(
            CircleChatState("c1", lastMessageAtMs = 200L, lastSenderUid = "other"),
            CircleChatState("c2", lastMessageAtMs = 400L, lastSenderUid = "other"), // already read
            CircleChatState("c3", lastMessageAtMs = 300L, lastSenderUid = "other"), // muted
            CircleChatState("c4", lastMessageAtMs = 300L, lastSenderUid = "me"),    // self
            CircleChatState("c5", lastMessageAtMs = 300L, lastSenderUid = "bad")    // blocked
        )

        val unreadAll = ChatMath.unreadCircleIds(meta, states, myUid = "me", blockedUids = setOf("bad"), excludeMuted = false)
        assertEquals(setOf("c1", "c3"), unreadAll)

        val unreadNotify = ChatMath.unreadCircleIds(meta, states, myUid = "me", blockedUids = setOf("bad"), excludeMuted = true)
        assertEquals(setOf("c1"), unreadNotify)
    }

    @Test
    fun expiry_andBuildExpiryMs_useThirtyDayWindow() {
        val now = 1_700_000_000_000L
        val exp = ChatMath.buildExpiryMs(now)
        assertEquals(ChatMath.THIRTY_DAYS_MS, exp - now)
        assertTrue(ChatMath.isExpired(msg("old", expireAtMs = now - 1), now))
        assertTrue(ChatMath.isExpired(msg("exact", expireAtMs = now), now))
        assertFalse(ChatMath.isExpired(msg("future", expireAtMs = now + 1), now))
        assertFalse(ChatMath.isExpired(msg("unset", expireAtMs = 0L), now))
    }

    @Test
    fun tombstone_clearsAllContentAndMarksRole() {
        val original = msg("m1", text = "secret").copy(
            enc = "e2ee:v1:abc:def",
            templateId = "q_energy",
            replyToPreview = "prev",
            shareKind = "WIN",
            shareTitle = "5k run"
        )
        val tomb = ChatMath.applyTombstone(original, byAdmin = true, nowMs = 9999L)
        assertTrue(tomb.deleted)
        assertEquals("ADMIN", tomb.deletedByRole)
        assertEquals("", tomb.enc)
        assertEquals("", tomb.text)
        assertEquals("", tomb.templateId)
        assertEquals("", tomb.replyToPreview)
        assertEquals("", tomb.shareTitle)
        assertEquals(9999L, tomb.updatedAtMs)
    }

    @Test
    fun toggleReaction_onlyMutatesSelfAndRejectsInvalidEmoji() {
        val base = mapOf("u2" to "👏")
        val added = ChatMath.toggleReaction(base, "u1", "🔥")
        assertEquals(mapOf("u2" to "👏", "u1" to "🔥"), added)

        val changed = ChatMath.toggleReaction(added, "u1", "🎉")
        assertEquals(mapOf("u2" to "👏", "u1" to "🎉"), changed)

        val removed = ChatMath.toggleReaction(changed, "u1", "🎉")
        assertEquals(base, removed)

        val invalid = ChatMath.toggleReaction(base, "u1", "💩")
        assertEquals(base, invalid)
    }

    @Test
    fun filterVisible_hidesBlockedAndSearchesDecryptedMessages() {
        val list = listOf(
            msg("m1", sender = "u1", text = "Great morning run!"),
            msg("m2", sender = "blocked", text = "Morning spam"),
            msg("m3", sender = "u3", text = "Secret", deleted = true)
        )
        val noSearch = ChatMath.filterVisible(list, blockedUids = setOf("blocked"), searchQuery = "")
        assertEquals(listOf("m1", "m3"), noSearch.map { it.id })

        val searched = ChatMath.filterVisible(list, blockedUids = setOf("blocked"), searchQuery = "morning")
        assertEquals(listOf("m1"), searched.map { it.id })
    }

    @Test
    fun validateMessageText_andSparkReadEstimate() {
        assertNull(ChatMath.validateMessageText("   "))
        val tooLong = "x".repeat(1200)
        assertEquals(1000, ChatMath.validateMessageText(tooLong)?.length)
        val est = ChatMath.estimateDailyReads(activeUsers = 10, circlesPerUser = 2)
        assertTrue("Expected realistic Spark read count, got $est", est in 500..10_000)
    }
}
