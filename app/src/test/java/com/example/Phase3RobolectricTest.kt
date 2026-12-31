package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.Circle
import com.example.security.EncryptedPayloadCodec
import com.example.security.ZeroKnowledgeCrypto
import com.example.ui.chat.CircleChatScreen
import com.example.ui.theme.SprintCircleTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun chatMessageCodec_roundTripsAndMarksUndecryptableWithWrongKey() {
        val cKey = ZeroKnowledgeCrypto.generateAesKey()
        val wrongKey = ZeroKnowledgeCrypto.generateAesKey()
        val msg = ChatMessage(
            id = "m1",
            circleId = "c1",
            senderUid = "u1",
            type = ChatMessageType.SHARE.name,
            text = "Finished 5k!",
            replyToPreview = "How's today?",
            shareKind = "WIN",
            shareTitle = "5k morning run"
        )
        val enc = EncryptedPayloadCodec.encryptChatMessage("c1", cKey, msg)
        assertTrue(ZeroKnowledgeCrypto.isEncryptedPayload(enc))
        assertTrue("Finished 5k" !in enc)

        val ok = EncryptedPayloadCodec.decryptChatMessage("c1", cKey, ChatMessage(id = "m1", enc = enc))
        assertFalse(ok.undecryptable)
        assertEquals("Finished 5k!", ok.text)
        assertEquals("WIN", ok.shareKind)
        assertEquals("5k morning run", ok.shareTitle)

        val bad = EncryptedPayloadCodec.decryptChatMessage("c1", wrongKey, ChatMessage(id = "m1", enc = enc))
        assertTrue(bad.undecryptable)

        val tomb = EncryptedPayloadCodec.decryptChatMessage("c1", cKey, ChatMessage(id = "m1", enc = "", deleted = true))
        assertFalse(tomb.undecryptable)
        assertEquals("", tomb.text)
    }

    @Test
    fun chatScreen_showsLoadingEmptyAndOfflineStates() {
        val circle = Circle(id = "c1", name = "Morning Crew", ownerUid = "u1")

        // 1. Loading state
        composeRule.setContent {
            SprintCircleTheme {
                CircleChatScreen(
                    circle = circle,
                    members = emptyList(),
                    myUid = "u1",
                    isAdminOrOwner = true,
                    messages = emptyList(),
                    blockedUids = emptySet(),
                    loading = true,
                    loadingOlder = false,
                    hasMore = false,
                    isOffline = false,
                    sending = false,
                    isMuted = false,
                    searchQuery = "",
                    replyTarget = null,
                    onBack = {}, onToggleMute = {}, onSearchQueryChange = {}, onLoadOlder = {},
                    onSendText = {}, onSendNudge = {}, onSendQuestion = {}, onSendQuestionReply = { _, _ -> },
                    onSendCheer = {}, onSendShare = { _, _, _ -> }, onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> }, onDeleteMessage = { _, _ -> },
                    onBlockSender = {}, onReportMessage = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("chat_loading_state").assertIsDisplayed()
    }

    @Test
    fun chatScreen_showsEmptyStateAndOfflineBanner() {
        val circle = Circle(id = "c1", name = "Morning Crew", ownerUid = "u1")

        composeRule.setContent {
            SprintCircleTheme {
                CircleChatScreen(
                    circle = circle,
                    members = emptyList(),
                    myUid = "u1",
                    isAdminOrOwner = true,
                    messages = emptyList(),
                    blockedUids = emptySet(),
                    loading = false,
                    loadingOlder = false,
                    hasMore = false,
                    isOffline = true,
                    sending = false,
                    isMuted = false,
                    searchQuery = "",
                    replyTarget = null,
                    onBack = {}, onToggleMute = {}, onSearchQueryChange = {}, onLoadOlder = {},
                    onSendText = {}, onSendNudge = {}, onSendQuestion = {}, onSendQuestionReply = { _, _ -> },
                    onSendCheer = {}, onSendShare = { _, _, _ -> }, onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> }, onDeleteMessage = { _, _ -> },
                    onBlockSender = {}, onReportMessage = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithText("Showing cached messages · offline").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_empty_state").assertIsDisplayed()
    }
}
