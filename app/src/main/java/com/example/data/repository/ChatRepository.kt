package com.example.data.repository

import android.util.Log
import com.example.AppConfig
import com.example.data.model.ChatIndexMeta
import com.example.data.model.ChatMath
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.CircleChatState
import com.example.security.EncryptedPayloadCodec
import com.example.security.VaultKeyManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

private const val TAG = "ChatRepository"

data class ChatPageResult(
    val messages: List<ChatMessage>,
    val oldestCursor: DocumentSnapshot?,
    val hasMore: Boolean,
    val fromCache: Boolean = false
)

class ChatRepository(
    private val db: FirebaseFirestore,
    private val vaultManager: VaultKeyManager
) {
    private fun metaDoc(uid: String) =
        db.collection("users").document(uid).collection("chatMeta").document("index")

    private fun messagesCol(circleId: String) =
        db.collection("circles").document(circleId).collection("messages")

    private fun chatStateDoc(circleId: String) =
        db.collection("circles").document(circleId).collection("chatState").document("meta")

    private fun parseMeta(snap: DocumentSnapshot?): ChatIndexMeta {
        if (snap == null || !snap.exists()) return ChatIndexMeta()
        val rawMap = snap.get("lastReadAtMs") as? Map<*, *>
        val readMap = mutableMapOf<String, Long>()
        rawMap?.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val ms = when (v) {
                is Number -> v.toLong()
                else -> return@forEach
            }
            readMap[key] = ms
        }
        val muted = (snap.get("mutedCircleIds") as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
        return ChatIndexMeta(
            lastReadAtMs = readMap,
            mutedCircleIds = muted,
            notificationsEnabled = snap.getBoolean("notificationsEnabled") ?: true,
            updatedAtMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
        )
    }

    fun observeChatMeta(uid: String): Flow<ChatIndexMeta> = callbackFlow {
        val reg = metaDoc(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "observeChatMeta error: ${err.message}")
                trySend(ChatIndexMeta())
                return@addSnapshotListener
            }
            trySend(parseMeta(snap))
        }
        awaitClose { reg.remove() }
    }

    suspend fun fetchChatMeta(uid: String): ChatIndexMeta =
        runCatching { parseMeta(metaDoc(uid).get().await()) }.getOrDefault(ChatIndexMeta())

    private suspend fun writeMeta(uid: String, meta: ChatIndexMeta) {
        metaDoc(uid).set(
            mapOf(
                "lastReadAtMs" to meta.lastReadAtMs,
                "mutedCircleIds" to meta.mutedCircleIds.toList().take(50),
                "notificationsEnabled" to meta.notificationsEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun markChatRead(uid: String, circleId: String, current: ChatIndexMeta, atMs: Long = System.currentTimeMillis()) {
        val prev = current.lastReadAtMs[circleId] ?: 0L
        if (atMs <= prev) return
        val next = current.copy(lastReadAtMs = current.lastReadAtMs + (circleId to atMs))
        writeMeta(uid, next)
    }

    suspend fun setCircleMuted(uid: String, circleId: String, current: ChatIndexMeta, muted: Boolean) {
        val nextMuted = if (muted) current.mutedCircleIds + circleId else current.mutedCircleIds - circleId
        writeMeta(uid, current.copy(mutedCircleIds = nextMuted))
    }

    suspend fun setNotificationsEnabled(uid: String, current: ChatIndexMeta, enabled: Boolean) {
        writeMeta(uid, current.copy(notificationsEnabled = enabled))
    }

    /**
     * One-shot read of lightweight chatState/meta docs (1 read per joined circle, zero message text).
     * Never attaches listeners to closed chats.
     */
    suspend fun fetchCircleChatStates(circleIds: List<String>): List<CircleChatState> {
        if (circleIds.isEmpty()) return emptyList()
        return circleIds.mapNotNull { cid ->
            runCatching {
                val snap = chatStateDoc(cid).get().await()
                if (!snap.exists()) return@runCatching null
                CircleChatState(
                    circleId = cid,
                    lastMessageAtMs = snap.getTimestamp("lastMessageAt")?.toDate()?.time ?: 0L,
                    lastSenderUid = snap.getString("lastSenderUid").orEmpty(),
                    updatedAtMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                )
            }.getOrNull()
        }
    }

    /**
     * Lightweight real-time listener on a single circle's chatState/meta marker doc
     * (zero message content). Used while the app is open so unread badges & local
     * generic alerts fire immediately without waiting 15 min for WorkManager.
     */
    fun observeCircleChatState(circleId: String): Flow<CircleChatState?> = callbackFlow {
        val reg = chatStateDoc(circleId).addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "observeCircleChatState($circleId) error: ${err.message}")
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            trySend(
                CircleChatState(
                    circleId = circleId,
                    lastMessageAtMs = snap.getTimestamp("lastMessageAt")?.toDate()?.time ?: 0L,
                    lastSenderUid = snap.getString("lastSenderUid").orEmpty(),
                    updatedAtMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                )
            )
        }
        awaitClose { reg.remove() }
    }

    private fun parseAndDecrypt(circleId: String, uid: String, doc: DocumentSnapshot): ChatMessage? {
        if (!doc.exists()) return null
        val reactionsRaw = doc.get("reactions") as? Map<*, *>
        val reactions = mutableMapOf<String, String>()
        reactionsRaw?.forEach { (k, v) ->
            val rk = k as? String ?: return@forEach
            val rv = v as? String ?: return@forEach
            reactions[rk] = rv
        }
        val base = ChatMessage(
            id = doc.id,
            circleId = doc.getString("circleId") ?: circleId,
            senderUid = doc.getString("senderUid").orEmpty(),
            type = doc.getString("type") ?: ChatMessageType.TEXT.name,
            enc = doc.getString("enc").orEmpty(),
            replyToId = doc.getString("replyToId").orEmpty(),
            reactions = reactions,
            deleted = doc.getBoolean("deleted") ?: false,
            deletedByRole = doc.getString("deletedByRole").orEmpty(),
            createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
            updatedAtMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
            expireAtMs = doc.getTimestamp("expireAt")?.toDate()?.time ?: 0L
        )
        val cKey = vaultManager.getCircleKey(uid, circleId)
        return EncryptedPayloadCodec.decryptChatMessage(circleId, cKey, base)
    }

    /**
     * Attaches a real-time listener ONLY to the currently open circle chat (latest [pageSize] messages).
     */
    fun observeLatestMessages(
        circleId: String,
        uid: String,
        pageSize: Long = AppConfig.CHAT_PAGE_SIZE
    ): Flow<Result<ChatPageResult>> = callbackFlow {
        val reg = messagesCol(circleId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(pageSize)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observeLatestMessages error: ${err.message}")
                    trySend(Result.failure(err))
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                val decrypted = snap.documents.mapNotNull { parseAndDecrypt(circleId, uid, it) }
                val sorted = ChatMath.sortChronological(decrypted)
                val oldest = snap.documents.lastOrNull()
                trySend(
                    Result.success(
                        ChatPageResult(
                            messages = sorted,
                            oldestCursor = oldest,
                            hasMore = snap.documents.size >= pageSize,
                            fromCache = snap.metadata.isFromCache
                        )
                    )
                )
            }
        awaitClose { reg.remove() }
    }

    suspend fun loadOlderMessages(
        circleId: String,
        uid: String,
        beforeCursor: DocumentSnapshot,
        pageSize: Long = AppConfig.CHAT_PAGE_SIZE
    ): ChatPageResult {
        val snap = messagesCol(circleId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .startAfter(beforeCursor)
            .limit(pageSize)
            .get()
            .await()
        val decrypted = snap.documents.mapNotNull { parseAndDecrypt(circleId, uid, it) }
        return ChatPageResult(
            messages = ChatMath.sortChronological(decrypted),
            oldestCursor = snap.documents.lastOrNull(),
            hasMore = snap.documents.size >= pageSize,
            fromCache = snap.metadata.isFromCache
        )
    }

    suspend fun sendMessage(
        circleId: String,
        senderUid: String,
        type: ChatMessageType,
        text: String,
        templateId: String = "",
        replyToId: String = "",
        replyToPreview: String = "",
        shareKind: String = "",
        shareTitle: String = ""
    ): Result<String> {
        val cKey = vaultManager.getCircleKey(senderUid, circleId)
            ?: return Result.failure(IllegalStateException("Circle encryption key not synced yet."))
        val safeText = ChatMath.validateMessageText(text)
            ?: if (type == ChatMessageType.TEXT) {
                return Result.failure(IllegalArgumentException("Message cannot be empty."))
            } else ""

        val nowMs = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString().replace("-", "").take(20)
        val draft = ChatMessage(
            id = msgId,
            circleId = circleId,
            senderUid = senderUid,
            type = type.name,
            text = safeText,
            templateId = templateId,
            replyToId = replyToId.take(80),
            replyToPreview = ChatMath.truncateForPreview(replyToPreview, 80),
            shareKind = shareKind,
            shareTitle = shareTitle.take(120)
        )
        val enc = EncryptedPayloadCodec.encryptChatMessage(circleId, cKey, draft)
        val expireTs = Timestamp(Date(ChatMath.buildExpiryMs(nowMs)))

        return runCatching {
            val batch = db.batch()
            batch.set(
                messagesCol(circleId).document(msgId),
                mapOf(
                    "circleId" to circleId,
                    "senderUid" to senderUid,
                    "type" to type.name,
                    "enc" to enc,
                    "replyToId" to draft.replyToId,
                    "reactions" to emptyMap<String, String>(),
                    "deleted" to false,
                    "deletedByRole" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "expireAt" to expireTs
                )
            )
            batch.set(
                chatStateDoc(circleId),
                mapOf(
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "lastSenderUid" to senderUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            msgId
        }
    }

    suspend fun toggleReaction(
        circleId: String,
        msgId: String,
        myUid: String,
        currentReactions: Map<String, String>,
        emoji: String
    ) {
        val next = ChatMath.toggleReaction(currentReactions, myUid, emoji)
        if (next == currentReactions) return
        messagesCol(circleId).document(msgId).update(
            mapOf(
                "reactions" to next,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun tombstoneMessage(circleId: String, msgId: String, byAdmin: Boolean) {
        messagesCol(circleId).document(msgId).update(
            mapOf(
                "deleted" to true,
                "deletedByRole" to if (byAdmin) "ADMIN" else "SENDER",
                "enc" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Best-effort client-side prune of expired messages (> 30 days).
     * Bounded to 20 docs per run to respect Spark plan limits.
     */
    suspend fun pruneExpiredMessages(circleId: String): Int = runCatching {
        val now = Timestamp(Date())
        val expiredSnap = messagesCol(circleId)
            .whereLessThanOrEqualTo("expireAt", now)
            .limit(20)
            .get()
            .await()
        if (expiredSnap.isEmpty) return@runCatching 0
        val batch = db.batch()
        expiredSnap.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
        expiredSnap.size()
    }.getOrDefault(0)
}
