package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.model.AccountVisibility
import com.example.data.model.CircleDirectoryEntry
import com.example.data.model.CircleJoinMode
import com.example.data.model.DirectCircleInvite
import com.example.data.model.HandleRecord
import com.example.data.model.IdentitySharingSettings
import com.example.data.model.PersonalIdentity
import com.example.data.model.PillarEvidence
import com.example.data.model.PublicProfile
import com.example.data.repository.Phase2Repository
import com.example.security.VaultKeyManager
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Phase2UiState(
    val identitySharing: IdentitySharingSettings = IdentitySharingSettings(),
    val blockedUids: Set<String> = emptySet(),
    val incomingInvites: List<DirectCircleInvite> = emptyList(),
    val directoryEntries: List<CircleDirectoryEntry> = emptyList(),
    val directoryLoading: Boolean = false,
    val directoryHasMore: Boolean = false,
    val searchResults: List<HandleRecord> = emptyList(),
    val exactLookupResult: HandleRecord? = null,
    val exactLookupPublicProfile: PublicProfile? = null,
    val friends: List<com.example.data.model.FriendEntry> = emptyList(),
    val messageRequests: List<com.example.data.model.MessageRequest> = emptyList(),
    val currentDirectoryEntry: CircleDirectoryEntry? = null,
    val message: String? = null,
    val busy: Boolean = false
)

class Phase2ViewModel(application: Application) : AndroidViewModel(application) {
    private val db = FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
    private val repo = Phase2Repository(db, VaultKeyManager.getInstance(application))

    private val _uiState = MutableStateFlow(Phase2UiState())
    val uiState: StateFlow<Phase2UiState> = _uiState.asStateFlow()

    private var boundUid: String? = null
    private var observerJob: Job? = null
    private var lastDirectorySnap: DocumentSnapshot? = null

    fun syncUser(uid: String?, isGuest: Boolean) {
        if (isGuest || uid.isNullOrBlank()) {
            observerJob?.cancel()
            boundUid = null
            _uiState.value = Phase2UiState()
            return
        }
        if (boundUid == uid) return
        boundUid = uid
        observerJob?.cancel()
        observerJob = viewModelScope.launch {
            launch {
                repo.observeIdentitySharing(uid).collect { s ->
                    _uiState.update { it.copy(identitySharing = s) }
                }
            }
            launch {
                repo.observeBlockedUids(uid).collect { set ->
                    _uiState.update { it.copy(blockedUids = set) }
                }
            }
            launch {
                repo.observeIncomingCircleInvites(uid).collect { list ->
                    _uiState.update { it.copy(incomingInvites = list) }
                }
            }
            launch {
                repo.observeFriends(uid).collect { list ->
                    _uiState.update { it.copy(friends = list) }
                }
            }
            launch {
                repo.observeMessageRequests(uid).collect { list ->
                    _uiState.update { it.copy(messageRequests = list) }
                }
            }
        }
    }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    fun saveIdentitySharing(
        uid: String,
        displayName: String,
        avatarColor: String,
        handle: String,
        identity: PersonalIdentity,
        settings: IdentitySharingSettings,
        alignmentTrend: List<Int>,
        pillarEvidence: List<PillarEvidence>,
        joinedCircleIds: List<String>
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            runCatching {
                repo.saveIdentitySharingAndPublish(
                    uid, displayName, avatarColor, handle, identity, settings, alignmentTrend, pillarEvidence, joinedCircleIds
                )
            }.onSuccess {
                _uiState.update { it.copy(busy = false, identitySharing = settings, message = "Identity visibility updated.") }
            }.onFailure { err ->
                _uiState.update { it.copy(busy = false, message = err.message ?: "Couldn't update visibility.") }
            }
        }
    }

    fun unpublishPublicIdentity(uid: String) {
        viewModelScope.launch {
            repo.unpublishPublicProfile(uid)
            _uiState.update { it.copy(message = "Public profile removed.") }
        }
    }

    fun claimOrChangeHandle(
        uid: String,
        oldHandle: String?,
        newHandle: String,
        visibility: AccountVisibility,
        displayName: String,
        avatarColor: String,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            val res = repo.claimOrChangeHandle(uid, oldHandle, newHandle, visibility, displayName, avatarColor)
            res.onSuccess { clean ->
                _uiState.update { it.copy(busy = false, message = "Handle @$clean saved.") }
                onSuccess(clean)
            }.onFailure { err ->
                _uiState.update { it.copy(busy = false, message = err.message ?: "Couldn't claim handle.") }
            }
        }
    }

    fun setAccountVisibility(
        uid: String,
        handle: String?,
        visibility: AccountVisibility,
        displayName: String,
        avatarColor: String
    ) {
        viewModelScope.launch {
            runCatching { repo.setAccountVisibility(uid, handle, visibility, displayName, avatarColor) }
                .onSuccess {
                    _uiState.update { it.copy(message = "Account is now ${visibility.label}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(message = err.message ?: "Couldn't update account visibility.") }
                }
        }
    }

    fun findPeople(query: String) {
        viewModelScope.launch {
            val exact = repo.findHandleExact(query)
            val prefix = repo.searchPublicHandlesPrefix(query)
            val pubProfile = if (exact != null && exact.searchable) {
                repo.fetchPublicProfile(exact.uid)
            } else null
            _uiState.update {
                it.copy(
                    exactLookupResult = exact,
                    exactLookupPublicProfile = pubProfile,
                    searchResults = prefix
                )
            }
        }
    }

    fun blockUser(myUid: String, otherUid: String) {
        viewModelScope.launch {
            runCatching { repo.blockUser(myUid, otherUid) }
                .onSuccess { _uiState.update { it.copy(message = "User blocked.") } }
                .onFailure { _uiState.update { it.copy(message = "Couldn't block user.") } }
        }
    }

    fun unblockUser(myUid: String, otherUid: String) {
        viewModelScope.launch {
            runCatching { repo.unblockUser(myUid, otherUid) }
                .onSuccess { _uiState.update { it.copy(message = "User unblocked.") } }
        }
    }

    fun sendDirectInvite(
        circleId: String,
        circleName: String,
        fromUid: String,
        fromName: String,
        toUid: String,
        inviteCode: String
    ) {
        viewModelScope.launch {
            runCatching {
                repo.sendDirectCircleInvite(circleId, circleName, fromUid, fromName, toUid, inviteCode)
            }.onSuccess {
                _uiState.update { it.copy(message = "Invitation sent (expires in 7 days).") }
            }.onFailure { err ->
                _uiState.update { it.copy(message = err.message ?: "Couldn't send invitation (user may be blocked).") }
            }
        }
    }

    fun declineDirectInvite(myUid: String, inviteId: String) {
        viewModelScope.launch {
            runCatching { repo.declineDirectCircleInvite(myUid, inviteId) }
                .onSuccess { _uiState.update { it.copy(message = "Invitation declined.") } }
        }
    }

    fun publishCircleDirectory(
        circleId: String,
        listed: Boolean,
        name: String,
        description: String,
        categories: List<String>,
        joinMode: CircleJoinMode,
        memberCount: Int,
        activeMembersCount: Int = 0,
        sprintWindow: String = "",
        avgStreakDays: Int = 0
    ) {
        viewModelScope.launch {
            runCatching {
                repo.publishCircleDirectory(
                    circleId, listed, name, description, categories, joinMode, memberCount,
                    activeMembersCount, sprintWindow, avgStreakDays
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        currentDirectoryEntry = null,
                        message = if (listed) "Circle listed in Discover." else "Circle removed from Discover."
                    )
                }
                loadDirectoryFirstPage()
            }.onFailure { err ->
                _uiState.update { it.copy(message = err.message ?: "Couldn't update discovery settings.") }
            }
        }
    }

    fun loadCircleDirectoryEntry(circleId: String) {
        viewModelScope.launch {
            val entry = repo.fetchCircleDirectoryEntry(circleId)
            _uiState.update { it.copy(currentDirectoryEntry = entry) }
        }
    }

    fun addFriend(myUid: String, friendUid: String, displayName: String, handle: String, avatarColor: String) {
        viewModelScope.launch {
            runCatching { repo.addFriend(myUid, friendUid, displayName, handle, avatarColor) }
                .onSuccess { _uiState.update { it.copy(message = "Added $displayName to friends.") } }
                .onFailure { _uiState.update { it.copy(message = "Couldn't add friend.") } }
        }
    }

    fun removeFriend(myUid: String, friendUid: String) {
        viewModelScope.launch {
            runCatching { repo.removeFriend(myUid, friendUid) }
                .onSuccess { _uiState.update { it.copy(message = "Removed from friends.") } }
        }
    }

    fun sendMessageRequest(toUid: String, fromUid: String, fromName: String, fromHandle: String, message: String) {
        viewModelScope.launch {
            runCatching { repo.sendMessageRequest(toUid, fromUid, fromName, fromHandle, message) }
                .onSuccess { _uiState.update { it.copy(message = "Message request sent.") } }
                .onFailure { err -> _uiState.update { it.copy(message = err.message ?: "Couldn't send request.") } }
        }
    }

    fun respondMessageRequest(myUid: String, fromUid: String, accept: Boolean) {
        viewModelScope.launch {
            runCatching { repo.respondMessageRequest(myUid, fromUid, accept) }
                .onSuccess {
                    _uiState.update {
                        it.copy(message = if (accept) "Message request accepted." else "Message request declined.")
                    }
                }
        }
    }

    fun loadDirectoryFirstPage(modeFilter: CircleJoinMode? = null, categoryFilter: String = "") {
        lastDirectorySnap = null
        _uiState.update { it.copy(directoryLoading = true) }
        viewModelScope.launch {
            val (items, last) = repo.fetchCircleDirectoryPage(null, modeFilter, categoryFilter)
            lastDirectorySnap = last
            _uiState.update {
                it.copy(
                    directoryEntries = items,
                    directoryLoading = false,
                    directoryHasMore = items.size >= 20
                )
            }
        }
    }

    fun loadDirectoryNextPage(modeFilter: CircleJoinMode? = null, categoryFilter: String = "") {
        val cursor = lastDirectorySnap ?: return
        if (_uiState.value.directoryLoading) return
        _uiState.update { it.copy(directoryLoading = true) }
        viewModelScope.launch {
            val (items, last) = repo.fetchCircleDirectoryPage(cursor, modeFilter, categoryFilter)
            lastDirectorySnap = last
            _uiState.update {
                it.copy(
                    directoryEntries = (it.directoryEntries + items).distinctBy { e -> e.circleId },
                    directoryLoading = false,
                    directoryHasMore = items.size >= 20
                )
            }
        }
    }

    fun submitReport(reporterUid: String, targetType: String, targetId: String, reason: String, note: String = "") {
        viewModelScope.launch {
            runCatching { repo.submitReport(reporterUid, targetType, targetId, reason, note) }
                .onSuccess { _uiState.update { it.copy(message = "Report submitted for review.") } }
                .onFailure { _uiState.update { it.copy(message = "Couldn't submit report.") } }
        }
    }
}
