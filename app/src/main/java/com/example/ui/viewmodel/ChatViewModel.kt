package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppConfig
import com.example.R
import com.example.data.model.AccountabilityPresets
import com.example.data.model.ChatIndexMeta
import com.example.data.model.ChatMath
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.Circle
import com.example.data.model.CircleChatState
import com.example.data.model.PartnerNudgePreset
import com.example.data.model.PartnerQuestionPreset
import com.example.data.notifications.ChatNotificationHelper
import com.example.data.repository.ChatRepository
import com.example.security.VaultKeyManager
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
    val meta: ChatIndexMeta = ChatIndexMeta(),
    val chatStates: Map<String, CircleChatState> = emptyMap(),
    val unreadCircleIds: Set<String> = emptySet(),
    val openCircle: Circle? = null,
    val messages: List<ChatMessage> = emptyList(),
    val loading: Boolean = false,
    val loadingOlder: Boolean = false,
    val hasMore: Boolean = false,
    val isOffline: Boolean = false,
    val sending: Boolean = false,
    val searchQuery: String = "",
    val replyTarget: ChatMessage? = null,
    val message: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val db = FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
    private val repo = ChatRepository(db, VaultKeyManager.getInstance(application))

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var boundUid: String? = null
    private var metaJob: Job? = null
    private var openChatJob: Job? = null
    private val chatStateJobs = mutableMapOf<String, Job>()
    private var oldestCursor: DocumentSnapshot? = null
    private var latestBlockedUids: Set<String> = emptySet()
    private var latestCircleNames: Map<String, String> = emptyMap()

    fun syncUser(uid: String?, isGuest: Boolean, circles: List<Circle>, blockedUids: Set<String>) {
        latestBlockedUids = blockedUids
        latestCircleNames = circles.associate { it.id to it.name }
        if (!AppConfig.ENABLE_CIRCLE_CHAT || isGuest || uid.isNullOrBlank()) {
            metaJob?.cancel()
            openChatJob?.cancel()
            chatStateJobs.values.forEach { it.cancel() }
            chatStateJobs.clear()
            boundUid = null
            oldestCursor = null
            ChatNotificationHelper.cancelPeriodicCheck(getApplication())
            _uiState.value = ChatUiState()
            return
        }
        ChatNotificationHelper.cacheJoinedCircles(
            getApplication(),
            circles.map { it.id to it.name }
        )
        if (boundUid != uid) {
            boundUid = uid
            metaJob?.cancel()
            metaJob = viewModelScope.launch {
                repo.observeChatMeta(uid).collect { meta ->
                    _uiState.update { st ->
                        st.copy(
                            meta = meta,
                            unreadCircleIds = ChatMath.unreadCircleIds(
                                meta, st.chatStates.values, uid, latestBlockedUids
                            )
                        )
                    }
                    if (meta.notificationsEnabled) {
                        ChatNotificationHelper.schedulePeriodicCheck(getApplication())
                    } else {
                        ChatNotificationHelper.cancelPeriodicCheck(getApplication())
                    }
                }
            }
        }
        // Attach lightweight chatState/meta listeners (1 tiny doc per circle, zero message text)
        val activeIds = circles.map { it.id }.toSet()
        chatStateJobs.keys.filter { it !in activeIds }.toList().forEach { staleId ->
            chatStateJobs.remove(staleId)?.cancel()
        }
        activeIds.forEach { cid ->
            if (cid !in chatStateJobs) {
                chatStateJobs[cid] = viewModelScope.launch {
                    repo.observeCircleChatState(cid).collect { state ->
                        if (state == null) return@collect
                        val curMeta = _uiState.value.meta
                        val nextMap = _uiState.value.chatStates + (cid to state)
                        val unread = ChatMath.unreadCircleIds(curMeta, nextMap.values, uid, latestBlockedUids)
                        _uiState.update { st ->
                            st.copy(chatStates = nextMap, unreadCircleIds = unread)
                        }
                        val isCurrentlyOpen = _uiState.value.openCircle?.id == cid
                        if (!isCurrentlyOpen &&
                            curMeta.notificationsEnabled &&
                            cid !in curMeta.mutedCircleIds &&
                            ChatMath.hasUnread(curMeta, state, uid, latestBlockedUids)
                        ) {
                            ChatNotificationHelper.postGenericNewMessagesNotification(
                                context = getApplication(),
                                circleId = cid,
                                circleName = latestCircleNames[cid] ?: "your circle",
                                lastMessageAtMs = state.lastMessageAtMs
                            )
                        }
                    }
                }
            }
        }
    }

    fun refreshUnreadStates(circleIds: List<String>) {
        val uid = boundUid ?: return
        if (!AppConfig.ENABLE_CIRCLE_CHAT || circleIds.isEmpty()) return
        viewModelScope.launch {
            val list = repo.fetchCircleChatStates(circleIds)
            val map = list.associateBy { it.circleId }
            _uiState.update { st ->
                st.copy(
                    chatStates = map,
                    unreadCircleIds = ChatMath.unreadCircleIds(
                        st.meta, map.values, uid, latestBlockedUids
                    )
                )
            }
        }
    }

    fun openChat(circle: Circle) {
        val uid = boundUid ?: return
        if (!AppConfig.ENABLE_CIRCLE_CHAT) return
        openChatJob?.cancel()
        oldestCursor = null
        _uiState.update {
            it.copy(
                openCircle = circle,
                messages = emptyList(),
                loading = true,
                loadingOlder = false,
                hasMore = false,
                searchQuery = "",
                replyTarget = null
            )
        }
        openChatJob = viewModelScope.launch {
            // Best-effort client-side prune of expired (>30 days) messages
            launch { repo.pruneExpiredMessages(circle.id) }
            repo.observeLatestMessages(circle.id, uid).collect { result ->
                result.onSuccess { page ->
                    oldestCursor = page.oldestCursor
                    _uiState.update { st ->
                        val merged = ChatMath.mergePage(st.messages.filter { existing ->
                            // keep older paginated messages while refreshing the latest window
                            page.messages.none { p -> p.id == existing.id } &&
                                (page.messages.firstOrNull()?.createdAtMs ?: Long.MAX_VALUE) > existing.createdAtMs
                        }, page.messages)
                        st.copy(
                            messages = merged,
                            loading = false,
                            hasMore = page.hasMore || st.hasMore,
                            isOffline = page.fromCache
                        )
                    }
                    val newestMs = page.messages.maxOfOrNull { it.createdAtMs } ?: System.currentTimeMillis()
                    repo.markChatRead(uid, circle.id, _uiState.value.meta, newestMs.coerceAtLeast(System.currentTimeMillis()))
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            isOffline = true,
                            message = err.message ?: "Could not load chat messages"
                        )
                    }
                }
            }
        }
    }

    fun closeChat() {
        openChatJob?.cancel()
        openChatJob = null
        oldestCursor = null
        _uiState.update {
            it.copy(
                openCircle = null,
                messages = emptyList(),
                loading = false,
                replyTarget = null,
                searchQuery = ""
            )
        }
    }

    fun loadOlder() {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        val cursor = oldestCursor ?: return
        if (_uiState.value.loadingOlder || !_uiState.value.hasMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(loadingOlder = true) }
            runCatching { repo.loadOlderMessages(circle.id, uid, cursor) }
                .onSuccess { older ->
                    oldestCursor = older.oldestCursor ?: cursor
                    _uiState.update { st ->
                        st.copy(
                            messages = ChatMath.mergePage(st.messages, older.messages),
                            loadingOlder = false,
                            hasMore = older.hasMore,
                            isOffline = older.fromCache
                        )
                    }
                }.onFailure {
                    _uiState.update { it.copy(loadingOlder = false, isOffline = true) }
                }
        }
    }

    fun setSearchQuery(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun setReplyTarget(msg: ChatMessage?) = _uiState.update { it.copy(replyTarget = msg) }
    fun clearMessage() = _uiState.update { it.copy(message = null) }

    fun sendText(rawText: String) {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        val validated = ChatMath.validateMessageText(rawText) ?: return
        val reply = _uiState.value.replyTarget
        viewModelScope.launch {
            _uiState.update { it.copy(sending = true, replyTarget = null) }
            repo.sendMessage(
                circleId = circle.id,
                senderUid = uid,
                type = ChatMessageType.TEXT,
                text = validated,
                replyToId = reply?.id.orEmpty(),
                replyToPreview = reply?.let { if (it.deleted) "Message deleted" else it.text }.orEmpty()
            ).onFailure { e ->
                _uiState.update { it.copy(message = e.message ?: "Failed to send message") }
            }
            _uiState.update { it.copy(sending = false) }
        }
    }

    fun sendNudge(preset: PartnerNudgePreset) {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        viewModelScope.launch {
            repo.sendMessage(
                circleId = circle.id,
                senderUid = uid,
                type = ChatMessageType.NUDGE,
                text = "${preset.emoji} ${preset.label}: ${preset.message}",
                templateId = preset.id
            ).onFailure { e ->
                _uiState.update { it.copy(message = e.message ?: "Failed to send nudge") }
            }
        }
    }

    fun sendQuestion(preset: PartnerQuestionPreset) {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        viewModelScope.launch {
            repo.sendMessage(
                circleId = circle.id,
                senderUid = uid,
                type = ChatMessageType.QUESTION,
                text = "${preset.emoji} ${preset.question}",
                templateId = preset.id
            ).onFailure { e ->
                _uiState.update { it.copy(message = e.message ?: "Failed to send question") }
            }
        }
    }

    fun sendQuestionReply(questionMsg: ChatMessage, replyLabel: String) {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        viewModelScope.launch {
            val qPreset = AccountabilityPresets.questionById(questionMsg.templateId)
            repo.sendMessage(
                circleId = circle.id,
                senderUid = uid,
                type = ChatMessageType.TEXT,
                text = replyLabel,
                replyToId = questionMsg.id,
                replyToPreview = qPreset?.question ?: questionMsg.text
            )
        }
    }

    fun sendCheer(emoji: String) {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        viewModelScope.launch {
            repo.sendMessage(
                circleId = circle.id,
                senderUid = uid,
                type = ChatMessageType.CHEER,
                text = emoji
            )
        }
    }

    fun sendShare(kind: String, title: String, note: String = "") {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        viewModelScope.launch {
            repo.sendMessage(
                circleId = circle.id,
                senderUid = uid,
                type = ChatMessageType.SHARE,
                text = note.ifBlank { title },
                shareKind = kind,
                shareTitle = title
            )
        }
    }

    fun toggleReaction(msg: ChatMessage, emoji: String) {
        val uid = boundUid ?: return
        val circle = _uiState.value.openCircle ?: return
        viewModelScope.launch {
            runCatching { repo.toggleReaction(circle.id, msg.id, uid, msg.reactions, emoji) }
        }
    }

    fun deleteMessage(msg: ChatMessage, byAdmin: Boolean) {
        val circle = _uiState.value.openCircle ?: return
        viewModelScope.launch {
            runCatching { repo.tombstoneMessage(circle.id, msg.id, byAdmin) }
                .onFailure { _uiState.update { it.copy(message = "Could not delete message") } }
        }
    }

    fun setCircleMuted(circleId: String, muted: Boolean) {
        val uid = boundUid ?: return
        viewModelScope.launch {
            runCatching { repo.setCircleMuted(uid, circleId, _uiState.value.meta, muted) }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        val uid = boundUid ?: return
        viewModelScope.launch {
            runCatching { repo.setNotificationsEnabled(uid, _uiState.value.meta, enabled) }
        }
    }
}
