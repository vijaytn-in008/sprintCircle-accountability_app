package com.example.data.model

import com.example.AppConfig

enum class ChatMessageType {
    TEXT,
    NUDGE,
    QUESTION,
    CHEER,
    SHARE;

    companion object {
        fun fromRaw(raw: String?): ChatMessageType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEXT
    }
}

enum class ChatShareKind(val label: String) {
    WIN("Win"),
    GOAL_MILESTONE("Goal milestone"),
    IDENTITY_MILESTONE("Identity milestone");

    companion object {
        fun fromRaw(raw: String?): ChatShareKind =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WIN
    }
}

data class ChatMessage(
    val id: String = "",
    val circleId: String = "",
    val senderUid: String = "",
    val type: String = ChatMessageType.TEXT.name,
    val enc: String = "",
    val replyToId: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val deleted: Boolean = false,
    val deletedByRole: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val expireAtMs: Long = 0L,
    // Decrypted-only payload fields (never stored plaintext at top level in Firestore)
    val text: String = "",
    val templateId: String = "",
    val replyToPreview: String = "",
    val shareKind: String = "",
    val shareTitle: String = "",
    val undecryptable: Boolean = false
) {
    fun messageType(): ChatMessageType = ChatMessageType.fromRaw(type)
}

data class ChatIndexMeta(
    val lastReadAtMs: Map<String, Long> = emptyMap(),
    val mutedCircleIds: Set<String> = emptySet(),
    val notificationsEnabled: Boolean = true,
    val updatedAtMs: Long = 0L
)

data class CircleChatState(
    val circleId: String = "",
    val lastMessageAtMs: Long = 0L,
    val lastSenderUid: String = "",
    val updatedAtMs: Long = 0L
)

/**
 * Pure chat math & filtering helpers (unit-tested without Android or Firebase).
 */
object ChatMath {
    const val THIRTY_DAYS_MS: Long = 30L * 24L * 60L * 60L * 1000L

    fun buildExpiryMs(nowMs: Long, retentionDays: Long = AppConfig.CHAT_RETENTION_DAYS): Long =
        nowMs + retentionDays * 24L * 60L * 60L * 1000L

    fun sortChronological(messages: List<ChatMessage>): List<ChatMessage> =
        messages.sortedWith(compareBy<ChatMessage> { it.createdAtMs }.thenBy { it.id })

    /**
     * Merges a newly fetched older page into the currently loaded list without duplicates
     * and preserves deterministic ascending chronological ordering.
     */
    fun mergePage(existing: List<ChatMessage>, page: List<ChatMessage>): List<ChatMessage> {
        val byId = LinkedHashMap<String, ChatMessage>()
        existing.forEach { if (it.id.isNotBlank()) byId[it.id] = it }
        page.forEach { msg ->
            if (msg.id.isNotBlank()) {
                byId.putIfAbsent(msg.id, msg)
            }
        }
        return sortChronological(byId.values.toList())
    }

    fun hasUnread(
        meta: ChatIndexMeta,
        state: CircleChatState,
        myUid: String,
        blockedUids: Set<String> = emptySet()
    ): Boolean {
        if (state.circleId.isBlank() || state.lastMessageAtMs <= 0L) return false
        if (state.lastSenderUid == myUid) return false
        if (state.lastSenderUid in blockedUids) return false
        val readAt = meta.lastReadAtMs[state.circleId] ?: 0L
        return state.lastMessageAtMs > readAt
    }

    fun unreadCircleIds(
        meta: ChatIndexMeta,
        states: Collection<CircleChatState>,
        myUid: String,
        blockedUids: Set<String> = emptySet(),
        excludeMuted: Boolean = false
    ): Set<String> =
        states.filter { st ->
            (!excludeMuted || st.circleId !in meta.mutedCircleIds) &&
                hasUnread(meta, st, myUid, blockedUids)
        }.map { it.circleId }.toSet()

    fun isExpired(msg: ChatMessage, nowMs: Long): Boolean =
        msg.expireAtMs in 1..nowMs

    fun applyTombstone(msg: ChatMessage, byAdmin: Boolean, nowMs: Long): ChatMessage =
        msg.copy(
            enc = "",
            text = "",
            templateId = "",
            replyToPreview = "",
            shareKind = "",
            shareTitle = "",
            deleted = true,
            deletedByRole = if (byAdmin) "ADMIN" else "SENDER",
            updatedAtMs = nowMs
        )

    /**
     * Updates ONLY [myUid]'s reaction entry. Tapping the same emoji toggles it off.
     */
    fun toggleReaction(
        current: Map<String, String>,
        myUid: String,
        emoji: String
    ): Map<String, String> {
        if (myUid.isBlank() || emoji !in PeriodUtils.CHEER_EMOJIS) return current
        val next = LinkedHashMap(current)
        if (next[myUid] == emoji) {
            next.remove(myUid)
        } else {
            next[myUid] = emoji
        }
        return next
    }

    /**
     * Groups user->emoji reactions into ordered emoji->count pairs for display.
     */
    fun groupReactions(reactions: Map<String, String>): List<Pair<String, Int>> {
        if (reactions.isEmpty()) return emptyList()
        val counts = linkedMapOf<String, Int>()
        reactions.values.forEach { emoji ->
            counts[emoji] = (counts[emoji] ?: 0) + 1
        }
        return counts.entries.map { it.key to it.value }
    }

    /**
     * Hides blocked senders' messages from the blocker and applies optional case-insensitive
     * search within loaded decrypted messages.
     */
    fun filterVisible(
        messages: List<ChatMessage>,
        blockedUids: Set<String>,
        searchQuery: String
    ): List<ChatMessage> {
        val q = searchQuery.trim().lowercase()
        return messages.filter { msg ->
            if (msg.senderUid in blockedUids) return@filter false
            if (q.isEmpty()) return@filter true
            if (msg.deleted || msg.undecryptable) return@filter false
            msg.text.lowercase().contains(q) ||
                msg.shareTitle.lowercase().contains(q) ||
                msg.replyToPreview.lowercase().contains(q)
        }
    }

    fun truncateForPreview(text: String, maxChars: Int = 80): String {
        val clean = text.replace('\n', ' ').trim()
        return if (clean.length <= maxChars) clean else clean.take(maxChars - 1) + "…"
    }

    fun validateMessageText(raw: String, maxChars: Int = AppConfig.CHAT_MESSAGE_MAX_LENGTH): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.take(maxChars)
    }

    /**
     * Spark-plan daily read estimator documented in the PR description.
     */
    fun estimateDailyReads(
        activeUsers: Int = 10,
        circlesPerUser: Int = 2,
        chatOpensPerUserDay: Int = 5,
        pageSize: Int = AppConfig.CHAT_PAGE_SIZE.toInt(),
        newMsgsPerCircleDay: Int = 15,
        backgroundChecksPerUserDay: Int = 16
    ): Int {
        val openReads = activeUsers * chatOpensPerUserDay * pageSize
        val liveFanoutReads = activeUsers * newMsgsPerCircleDay
        val metaIndexReads = activeUsers * chatOpensPerUserDay
        val bgStateReads = activeUsers * circlesPerUser * backgroundChecksPerUserDay
        return openReads + liveFanoutReads + metaIndexReads + bgStateReads
    }
}
