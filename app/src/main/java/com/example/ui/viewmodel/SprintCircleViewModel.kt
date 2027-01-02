package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppConfig
import com.example.BuildConfig
import com.example.data.ai.PdfTrackerImportService
import com.example.data.local.LocalGuestStore
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReminderSettings
import com.example.data.model.AppUpdateInfo
import com.example.data.model.Circle
import com.example.data.model.CircleDefaultSprint
import com.example.data.model.CircleInvite
import com.example.data.model.CircleMember
import com.example.data.model.DefaultSprintHabitTemplate
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.JoinRequest
import com.example.data.model.ParsedTrackerImport
import com.example.data.model.PeerPublishedBundle
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalSprint
import com.example.data.model.PublishedSummary
import com.example.data.model.ShareMode
import com.example.data.model.SharingEvaluator
import com.example.data.model.SprintDateUtils
import com.example.data.model.SprintStats
import com.example.data.model.SprintStatsCalculator
import com.example.data.model.UserProfile
import com.example.data.network.ConnectivityObserver
import com.example.data.notifications.ReminderScheduler
import com.example.data.repository.JoinCircleResult
import com.example.data.repository.SprintCircleRepository
import androidx.credentials.CredentialManager
import com.example.firebase.FirestoreErrorHandler
import com.example.ui.auth.signOutSafely
import com.example.ui.theme.AccentStyle
import com.example.ui.theme.ThemeMode
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "SprintCircleVM"

enum class AuthStage {
    CHECKING,
    SIGNED_OUT,
    SIGNED_IN
}

data class SprintCircleUiState(
    val authStage: AuthStage = AuthStage.CHECKING,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val isOffline: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentStyle: AccentStyle = AccentStyle.VIOLET_OBSIDIAN,
    val firstRunHintDismissed: Boolean = false,
    val reminderSettings: ReminderSettings = ReminderSettings(),

    // User profile & personal data (circle-independent)
    val userProfile: UserProfile? = null,
    val personalSprints: List<PersonalSprint> = emptyList(),
    val selectedSprintId: String? = null,
    val selectedDate: String = SprintDateUtils.todayIso(),
    val myHabits: List<PersonalHabit> = emptyList(),
    val myDays: Map<String, PersonalDay> = emptyMap(),

    // Multi-circle data
    val circles: List<Circle> = emptyList(),
    val selectedCircleId: String? = null,
    val membersByCircle: Map<String, List<CircleMember>> = emptyMap(),
    val peerSummariesByCircle: Map<String, Map<String, PublishedSummary>> = emptyMap(),
    val activeCircleJoinRequests: List<JoinRequest> = emptyList(),
    val activeCircleInvites: List<CircleInvite> = emptyList(),
    val activeCirclePeerBundles: Map<String, PeerPublishedBundle> = emptyMap(),
    val activeCircleDefaultSprint: CircleDefaultSprint? = null,

    // Universal File & AI Import state
    val pdfImporting: Boolean = false,
    val aiParsingLabel: String = "Reading file with AI...",
    val pdfImportError: String? = null,
    val pendingPdfImport: ParsedTrackerImport? = null,
    val lastImportedPartnerHint: String? = null,

    // Zero-Knowledge Vault & Guest Mode state
    val isGuest: Boolean = false,
    val hasGoogleKeyBackup: Boolean = false,
    val vaultReady: Boolean = false,
    val needsVaultPassphraseRestore: Boolean = false,
    val hasVaultRecoveryBackup: Boolean = false,
    val vaultError: String? = null,
    val missingKeyCircleIds: Set<String> = emptySet(),
    val circleKeysVersion: Int = 0,

    // In-app APK update state (GitHub Releases / self-hosted manifest)
    val availableAppUpdate: AppUpdateInfo? = null,
    val latestReleaseUrl: String? = AppConfig.GITHUB_RELEASES_URL.takeIf { AppConfig.isSafeHttpsUrl(it) },
    val appUpdateDismissed: Boolean = false,
    val checkingAppUpdate: Boolean = false,

    // Transient UI status
    val busyAction: Boolean = false,
    val snackbarMessage: String? = null
) {
    val activeSprint: PersonalSprint?
        get() = personalSprints.firstOrNull { it.id == selectedSprintId } ?: personalSprints.firstOrNull()

    val activeCircle: Circle?
        get() = circles.firstOrNull { it.id == selectedCircleId } ?: circles.firstOrNull()

    val activeCircleMembers: List<CircleMember>
        get() = activeCircle?.let { membersByCircle[it.id] }.orEmpty()

    val myMemberInActiveCircle: CircleMember?
        get() {
            val uid = userProfile?.uid ?: return null
            return activeCircleMembers.firstOrNull { it.memberUid() == uid }
        }

    val activeHabits: List<PersonalHabit>
        get() = myHabits.filter { !it.archived }.sortedBy { it.order }

    val archivedHabits: List<PersonalHabit>
        get() = myHabits.filter { it.archived }.sortedBy { it.order }

    val mySprintStats: SprintStats
        get() {
            val sprint = activeSprint ?: return SprintStats(0, 0, 0, 0, 0, 0, 0)
            return SprintStatsCalculator.calculate(sprint, myHabits, myDays)
        }

    val ownedCircles: List<Circle>
        get() {
            val uid = userProfile?.uid ?: return emptyList()
            return circles.filter { it.ownerUid == uid }
        }
}

class SprintCircleViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SprintCircleRepository(application)
    private val preferences = PreferencesRepository(application)
    private val guestStore = LocalGuestStore.getInstance(application)
    private val connectivityObserver = ConnectivityObserver(application)
    private val pdfImportService = PdfTrackerImportService()

    private val _uiState = MutableStateFlow(SprintCircleUiState())
    val uiState: StateFlow<SprintCircleUiState> = _uiState.asStateFlow()

    private var profileJob: Job? = null
    private var sprintsJob: Job? = null
    private var sprintDataJob: Job? = null
    private var circlesJob: Job? = null
    private val circleMemberJobs = mutableMapOf<String, Job>()
    private val circleEnvelopeJobs = mutableMapOf<String, Job>()
    private var adminExtrasJob: Job? = null
    private var circleDefaultSprintJob: Job? = null
    private val peerSummaryJobs = mutableMapOf<String, Job>()
    private val peerDaysJobs = mutableMapOf<String, Job>()
    private val peerReflJobs = mutableMapOf<String, Job>()
    private val overviewSummaryJobs = mutableMapOf<String, Job>()
    private var publishDebounceJob: Job? = null

    private var observedSprintId: String? = null
    private var observedAdminCircleKey: String? = null
    private var observedDefaultSprintCircleId: String? = null
    private var checkedUpdateForUid: String? = null

    init {
        viewModelScope.launch {
            preferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            preferences.accentStyle.collect { style ->
                _uiState.update { it.copy(accentStyle = style) }
            }
        }
        viewModelScope.launch {
            preferences.firstRunHintDismissed.collect { dismissed ->
                _uiState.update { it.copy(firstRunHintDismissed = dismissed) }
            }
        }
        viewModelScope.launch {
            preferences.reminderSettings.collect { reminders ->
                _uiState.update { it.copy(reminderSettings = reminders) }
            }
        }
        viewModelScope.launch {
            var prevOnline = connectivityObserver.isCurrentlyOnline()
            _uiState.update { it.copy(isOffline = !prevOnline) }
            connectivityObserver.observeOnlineStatus().collect { online ->
                _uiState.update { it.copy(isOffline = !online) }
                if (!prevOnline && online) {
                    val uid = _uiState.value.userProfile?.uid
                    if (!_uiState.value.isGuest && !uid.isNullOrBlank()) {
                        repository.currentUser?.let { u ->
                            runCatching { repository.ensureUserProfile(u, isOffline = false) }
                        }
                        runCatching { repository.ensureVaultInitialized(uid, isOffline = false) }
                        checkForAppUpdate(manual = false)
                    }
                }
                prevOnline = online
            }
        }
        viewModelScope.launch {
            combine(
                repository.observeAuthState(),
                preferences.guestModeActive
            ) { user, guestActive -> user to guestActive }
                .collect { (user, guestActive) ->
                    handleSessionStateChanged(user, guestActive)
                }
        }
    }

    // =========================================================================
    // AUTH & GUEST LIFECYCLE
    // =========================================================================

    fun continueAsGuest() {
        viewModelScope.launch {
            preferences.setGuestMode(true)
        }
    }

    fun exitGuestMode(wipeLocalData: Boolean = false) {
        viewModelScope.launch {
            if (wipeLocalData) {
                guestStore.clearAll()
            }
            preferences.setGuestMode(false)
            if (wipeLocalData) {
                showMessage("Guest data cleared from this device.")
            }
        }
    }

    private fun loadGuestSession() {
        cancelUserListeners()
        val profile = guestStore.getProfile()
        val defaultSprint = guestStore.ensureDefaultSprint()
        val sprints = guestStore.getSprints().ifEmpty { listOf(defaultSprint) }
        val active = sprints.firstOrNull { it.id == _uiState.value.selectedSprintId } ?: sprints.first()
        val habits = guestStore.getHabits(active.id)
        val days = guestStore.getDays(active.id)
        _uiState.update {
            it.copy(
                authStage = AuthStage.SIGNED_IN,
                authLoading = false,
                authError = null,
                isGuest = true,
                hasGoogleKeyBackup = false,
                userProfile = profile,
                personalSprints = sprints,
                selectedSprintId = active.id,
                selectedDate = SprintDateUtils.activeDateForSprint(active),
                myHabits = habits,
                myDays = days,
                circles = emptyList(),
                selectedCircleId = null,
                membersByCircle = emptyMap(),
                peerSummariesByCircle = emptyMap(),
                activeCircleJoinRequests = emptyList(),
                activeCircleInvites = emptyList(),
                activeCirclePeerBundles = emptyMap(),
                activeCircleDefaultSprint = null,
                vaultReady = true,
                needsVaultPassphraseRestore = false,
                hasVaultRecoveryBackup = false,
                vaultError = null,
                missingKeyCircleIds = emptySet()
            )
        }
    }

    private fun handleSessionStateChanged(user: FirebaseUser?, guestActive: Boolean) {
        if (user == null) {
            if (guestActive) {
                loadGuestSession()
                return
            }
            cancelUserListeners()
            _uiState.update {
                it.copy(
                    authStage = AuthStage.SIGNED_OUT,
                    authLoading = false,
                    isGuest = false,
                    hasGoogleKeyBackup = false,
                    userProfile = null,
                    personalSprints = emptyList(),
                    selectedSprintId = null,
                    myHabits = emptyList(),
                    myDays = emptyMap(),
                    circles = emptyList(),
                    selectedCircleId = null,
                    membersByCircle = emptyMap(),
                    peerSummariesByCircle = emptyMap(),
                    activeCircleJoinRequests = emptyList(),
                    activeCircleInvites = emptyList(),
                    activeCirclePeerBundles = emptyMap(),
                    activeCircleDefaultSprint = null,
                    pendingPdfImport = null,
                    lastImportedPartnerHint = null,
                    vaultReady = false,
                    needsVaultPassphraseRestore = false,
                    hasVaultRecoveryBackup = false,
                    vaultError = null,
                    missingKeyCircleIds = emptySet(),
                    availableAppUpdate = null,
                    appUpdateDismissed = false,
                    checkingAppUpdate = false
                )
            }
            checkedUpdateForUid = null
            return
        }

        viewModelScope.launch {
            if (guestActive) {
                preferences.setGuestMode(false)
            }
            _uiState.update { it.copy(authLoading = true, authError = null, vaultError = null, isGuest = false) }
            val offlineNow = !connectivityObserver.isCurrentlyOnline()
            try {
                val profile = repository.ensureUserProfile(user, isOffline = offlineNow)
                val vaultInit = repository.ensureVaultInitialized(user.uid, isOffline = offlineNow)
                val hasGooglePm = repository.hasGoogleBackupSaved(user.uid)
                _uiState.update {
                    it.copy(
                        authStage = AuthStage.SIGNED_IN,
                        authLoading = false,
                        authError = null,
                        isGuest = false,
                        isOffline = offlineNow,
                        hasGoogleKeyBackup = hasGooglePm,
                        userProfile = profile,
                        vaultReady = vaultInit.ready,
                        needsVaultPassphraseRestore = vaultInit.needsPassphraseRestore,
                        hasVaultRecoveryBackup = vaultInit.hasRecoveryBackup
                    )
                }
                if (vaultInit.ready) {
                    startSignedInSession(user.uid)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Profile init failed", e)
                val hasLocal = repository.hasLocalVault(user.uid)
                if (offlineNow || hasLocal) {
                    val fallback = UserProfile(
                        uid = user.uid,
                        displayName = (user.displayName ?: "").trim().ifBlank { "Member" }.take(60),
                        photoUrl = user.photoUrl?.toString()?.take(500),
                        onboardingCompleted = hasLocal
                    )
                    _uiState.update {
                        it.copy(
                            authStage = AuthStage.SIGNED_IN,
                            authLoading = false,
                            authError = null,
                            isGuest = false,
                            isOffline = true,
                            userProfile = fallback,
                            vaultReady = hasLocal,
                            needsVaultPassphraseRestore = !hasLocal
                        )
                    }
                    if (hasLocal) startSignedInSession(user.uid)
                    showMessage("You're offline — loaded your cached session.")
                } else {
                    _uiState.update {
                        it.copy(
                            authStage = AuthStage.SIGNED_OUT,
                            authLoading = false,
                            authError = FirestoreErrorHandler.friendlyMessage(e)
                        )
                    }
                }
            }
        }
    }

    private fun startSignedInSession(uid: String) {
        startUserListeners(uid)
        viewModelScope.launch {
            val migratedGuest = if (guestStore.hasCoreDataToMigrate()) {
                val snap = guestStore.snapshotCoreData()
                runCatching { repository.migrateGuestCoreDataToCloud(uid, snap) }
                    .getOrDefault(false)
                    .also { ok ->
                        if (ok) {
                            guestStore.clearCoreData()
                            showMessage("Your Guest habits were synced & encrypted to your Google account!")
                        }
                    }
            } else {
                false
            }
            if (!migratedGuest) {
                runCatching { repository.ensureDefaultPersonalSprint(uid) }
            } else {
                runCatching { repository.ensureDefaultPersonalSprint(uid) }
            }
            runCatching { repository.migrateLegacyPlaintextIfNeeded(uid) }
        }
        if (checkedUpdateForUid != uid) {
            checkedUpdateForUid = uid
            checkForAppUpdate(manual = false)
        }
    }

    fun dismissVaultError() {
        _uiState.update { it.copy(vaultError = null) }
    }

    fun createVaultBackup(passphrase: String, onSuccess: () -> Unit = {}) {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true, vaultError = null) }
            repository.createVaultBackup(uid, passphrase).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            busyAction = false,
                            hasVaultRecoveryBackup = true,
                            vaultError = null
                        )
                    }
                    showMessage("Encrypted recovery backup saved.")
                    onSuccess()
                },
                onFailure = { e ->
                    val msg = e.message ?: "Couldn't save recovery backup."
                    _uiState.update { it.copy(busyAction = false, vaultError = msg) }
                    showMessage(msg)
                }
            )
        }
    }

    fun restoreVaultWithPassphrase(passphrase: String) {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true, vaultError = null) }
            repository.restoreVaultWithPassphrase(uid, passphrase).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            busyAction = false,
                            vaultReady = true,
                            needsVaultPassphraseRestore = false,
                            hasVaultRecoveryBackup = true,
                            vaultError = null
                        )
                    }
                    startSignedInSession(uid)
                    showMessage("Encryption vault unlocked!")
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            busyAction = false,
                            vaultError = e.message ?: "Incorrect recovery passphrase."
                        )
                    }
                }
            )
        }
    }

    fun backupKeyToGoogle(activityContext: Context, onSuccess: () -> Unit = {}) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        if (state.isGuest) return
        val label = repository.currentUser?.email?.takeIf { it.isNotBlank() }
            ?: state.userProfile.displayName.ifBlank { "SprintCircle Backup" }
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true, vaultError = null) }
            repository.saveVaultToGooglePasswordManager(activityContext, uid, label).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            busyAction = false,
                            hasGoogleKeyBackup = true,
                            vaultError = null
                        )
                    }
                    showMessage("Encryption key saved to Google Password Manager!")
                    onSuccess()
                },
                onFailure = { e ->
                    val msg = e.message ?: "Couldn't save backup to Google Password Manager."
                    _uiState.update { it.copy(busyAction = false, vaultError = msg) }
                    showMessage(msg)
                }
            )
        }
    }

    fun restoreKeyFromGoogle(activityContext: Context) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        if (state.isGuest) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true, vaultError = null) }
            repository.restoreVaultFromGooglePasswordManager(activityContext, uid).fold(
                onSuccess = {
                    val wasLocked = !_uiState.value.vaultReady
                    _uiState.update {
                        it.copy(
                            busyAction = false,
                            vaultReady = true,
                            hasGoogleKeyBackup = true,
                            needsVaultPassphraseRestore = false,
                            vaultError = null
                        )
                    }
                    if (wasLocked) {
                        startSignedInSession(uid)
                    }
                    showMessage("Encryption key restored from Google!")
                },
                onFailure = { e ->
                    val msg = e.message ?: "Couldn't restore backup from Google."
                    _uiState.update { it.copy(busyAction = false, vaultError = msg) }
                }
            )
        }
    }

    fun exportRecoveryKey(): String? {
        val uid = _uiState.value.userProfile?.uid ?: return null
        return repository.exportRecoveryKey(uid)
    }

    fun importRecoveryKey(recoveryKey: String, onSuccess: () -> Unit = {}) {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true, vaultError = null) }
            repository.importRecoveryKey(uid, recoveryKey).fold(
                onSuccess = {
                    val wasLocked = !_uiState.value.vaultReady
                    _uiState.update {
                        it.copy(
                            busyAction = false,
                            vaultReady = true,
                            needsVaultPassphraseRestore = false,
                            vaultError = null
                        )
                    }
                    if (wasLocked) {
                        startSignedInSession(uid)
                    }
                    showMessage("Recovery key imported!")
                    onSuccess()
                },
                onFailure = { e ->
                    val msg = e.message ?: "Invalid recovery key."
                    _uiState.update { it.copy(busyAction = false, vaultError = msg) }
                    showMessage(msg)
                }
            )
        }
    }

    fun skipVaultRestoreAndStartFresh() {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true, vaultError = null) }
            runCatching { repository.startFreshLocalVault(uid) }
                .onSuccess { init ->
                    _uiState.update {
                        it.copy(
                            busyAction = false,
                            vaultReady = init.ready,
                            needsVaultPassphraseRestore = false,
                            hasVaultRecoveryBackup = init.hasRecoveryBackup,
                            vaultError = null
                        )
                    }
                    startSignedInSession(uid)
                    showMessage("Created a new encryption vault on this device.")
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(busyAction = false, vaultError = e.message ?: "Couldn't initialize vault.")
                    }
                }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun signOut(context: Context) {
        cancelUserListeners()
        signOutSafely(
            credentialManager = CredentialManager.create(context),
            scope = viewModelScope
        )
    }

    fun deleteAccountAndData(
        context: Context,
        ownedCircleTransfers: Map<String, String?>
    ) {
        val uid = _uiState.value.userProfile?.uid ?: return
        val circles = _uiState.value.circles
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                cancelUserListeners()
                repository.deleteAccountAndData(uid, circles, ownedCircleTransfers)
                signOutSafely(
                    credentialManager = CredentialManager.create(context),
                    scope = viewModelScope
                )
                showMessage("Your account and data have been permanently deleted.")
            } catch (e: Exception) {
                showMessage(e.message ?: FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    // =========================================================================
    // REAL-TIME LISTENERS
    // =========================================================================

    private fun startUserListeners(uid: String) {
        cancelUserListeners()

        profileJob = viewModelScope.launch {
            repository.observeUserProfile(uid)
                .catch { Log.w(TAG, "Profile listener error", it) }
                .collect { profile ->
                    if (profile != null) {
                        _uiState.update { it.copy(userProfile = profile) }
                    }
                }
        }

        sprintsJob = viewModelScope.launch {
            repository.observePersonalSprints(uid)
                .catch { Log.w(TAG, "Sprints listener error", it) }
                .collect { sprints ->
                    val currentSelected = _uiState.value.selectedSprintId
                    val nextSelected = if (sprints.any { it.id == currentSelected }) {
                        currentSelected
                    } else {
                        sprints.firstOrNull()?.id
                    }
                    val activeSprint = sprints.firstOrNull { it.id == nextSelected }
                    _uiState.update { state ->
                        val nextDate = if (activeSprint != null && observedSprintId != activeSprint.id) {
                            SprintDateUtils.activeDateForSprint(activeSprint)
                        } else state.selectedDate
                        state.copy(
                            personalSprints = sprints,
                            selectedSprintId = nextSelected,
                            selectedDate = nextDate
                        )
                    }
                    if (nextSelected != null && nextSelected != observedSprintId) {
                        observePersonalSprintContent(uid, nextSelected)
                    }
                }
        }

        circlesJob = viewModelScope.launch {
            repository.observeMyCircles(uid)
                .catch { Log.w(TAG, "Circles listener error", it) }
                .collect { circles ->
                    val currentSelected = _uiState.value.selectedCircleId
                    val nextSelected = if (circles.any { it.id == currentSelected }) {
                        currentSelected
                    } else {
                        circles.firstOrNull()?.id
                    }
                    _uiState.update { it.copy(circles = circles, selectedCircleId = nextSelected) }
                    syncCircleMemberListeners(circles)
                    refreshActiveCircleObservers()
                }
        }
    }

    private fun observePersonalSprintContent(uid: String, sprintId: String) {
        observedSprintId = sprintId
        sprintDataJob?.cancel()
        sprintDataJob = viewModelScope.launch {
            launch {
                repository.observePersonalHabits(uid, sprintId)
                    .catch { Log.w(TAG, "Habits listener error", it) }
                    .collect { habits ->
                        _uiState.update { it.copy(myHabits = habits) }
                        scheduleDebouncedPublish()
                    }
            }
            launch {
                repository.observePersonalDays(uid, sprintId)
                    .catch { Log.w(TAG, "Days listener error", it) }
                    .collect { days ->
                        _uiState.update { it.copy(myDays = days) }
                        scheduleDebouncedPublish()
                    }
            }
        }
    }

    private fun syncCircleMemberListeners(circles: List<Circle>) {
        val activeIds = circles.map { it.id }.toSet()
        val uid = _uiState.value.userProfile?.uid

        // Remove stale circle member & envelope listeners
        val staleIds = circleMemberJobs.keys.filter { it !in activeIds }
        staleIds.forEach { cid ->
            circleMemberJobs.remove(cid)?.cancel()
            circleEnvelopeJobs.remove(cid)?.cancel()
            _uiState.update { state ->
                state.copy(membersByCircle = state.membersByCircle - cid)
            }
        }
        (circleEnvelopeJobs.keys - activeIds).forEach { cid ->
            circleEnvelopeJobs.remove(cid)?.cancel()
        }

        // Start listeners for newly joined circles
        circles.forEach { circle ->
            if (!circleMemberJobs.containsKey(circle.id)) {
                circleMemberJobs[circle.id] = viewModelScope.launch {
                    repository.observeCircleMembers(circle.id)
                        .catch { Log.w(TAG, "Circle members error (${circle.id})", it) }
                        .collect { members ->
                            _uiState.update { state ->
                                state.copy(membersByCircle = state.membersByCircle + (circle.id to members))
                            }
                            syncCircleKeyForMembers(circle, members)
                            syncAllCircleOverviewSummaries()
                            if (_uiState.value.activeCircle?.id == circle.id) {
                                syncPeerPublishedListeners()
                            }
                        }
                }
            }
            if (uid != null && !circleEnvelopeJobs.containsKey(circle.id)) {
                circleEnvelopeJobs[circle.id] = viewModelScope.launch {
                    repository.observeMyCircleKeyEnvelope(circle.id, uid)
                        .catch { Log.w(TAG, "Circle envelope error (${circle.id})", it) }
                        .collect { env ->
                            val localVer = repository.getLocalCircleKeyVersion(uid, circle.id)
                            val needsSync = env.exists &&
                                (!repository.hasCircleKey(uid, circle.id) || env.version > localVer)
                            if (needsSync) {
                                val currentMembers = _uiState.value.membersByCircle[circle.id].orEmpty()
                                syncCircleKeyForMembers(circle, currentMembers)
                            }
                        }
                }
            }
        }
        syncAllCircleOverviewSummaries()
    }

    fun retryCircleKeySync(circleId: String) {
        val uid = _uiState.value.userProfile?.uid ?: return
        val circle = _uiState.value.circles.firstOrNull { it.id == circleId } ?: return
        val members = _uiState.value.membersByCircle[circleId].orEmpty()
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            val changed = runCatching {
                repository.syncCircleKeyEnvelopes(uid, circle.id, circle.ownerUid, members)
            }.getOrDefault(false)
            val hasKey = repository.hasCircleKey(uid, circle.id)
            _uiState.update { state ->
                val nextMissing = if (hasKey) state.missingKeyCircleIds - circle.id else state.missingKeyCircleIds + circle.id
                state.copy(
                    busyAction = false,
                    missingKeyCircleIds = nextMissing,
                    circleKeysVersion = if (changed) state.circleKeysVersion + 1 else state.circleKeysVersion
                )
            }
            if (changed) {
                overviewSummaryJobs.keys.filter { it.startsWith("${circle.id}:") }.forEach {
                    overviewSummaryJobs.remove(it)?.cancel()
                }
                syncAllCircleOverviewSummaries()
                if (_uiState.value.activeCircle?.id == circle.id) {
                    observedDefaultSprintCircleId = null
                    clearPeerListeners()
                    refreshActiveCircleObservers()
                }
                scheduleDebouncedPublish()
            }
            showMessage(
                if (hasKey) "Encryption keys synced with '${circle.name}'."
                else "Waiting for another member of '${circle.name}' to come online and seal your key."
            )
        }
    }

    private fun syncCircleKeyForMembers(circle: Circle, members: List<CircleMember>) {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            val newlyUnlocked = runCatching {
                repository.syncCircleKeyEnvelopes(uid, circle.id, circle.ownerUid, members)
            }.getOrDefault(false)
            val hasKey = repository.hasCircleKey(uid, circle.id)
            _uiState.update { state ->
                val nextMissing = if (hasKey) {
                    state.missingKeyCircleIds - circle.id
                } else {
                    state.missingKeyCircleIds + circle.id
                }
                state.copy(
                    missingKeyCircleIds = nextMissing,
                    circleKeysVersion = if (newlyUnlocked) state.circleKeysVersion + 1 else state.circleKeysVersion
                )
            }
            if (newlyUnlocked) {
                // Re-subscribe overview & active peer streams so buffered docs decrypt cleanly
                overviewSummaryJobs.keys.filter { it.startsWith("${circle.id}:") }.forEach {
                    overviewSummaryJobs.remove(it)?.cancel()
                }
                syncAllCircleOverviewSummaries()
                if (_uiState.value.activeCircle?.id == circle.id) {
                    observedDefaultSprintCircleId = null
                    clearPeerListeners()
                    refreshActiveCircleObservers()
                }
                scheduleDebouncedPublish()
            }
        }
    }

    private fun syncAllCircleOverviewSummaries() {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val allowedKeys = mutableSetOf<String>()

        state.circles.forEach { circle ->
            val members = state.membersByCircle[circle.id].orEmpty()
            val me = members.firstOrNull { it.memberUid() == uid } ?: return@forEach
            members.filter { it.memberUid() != uid }.forEach { peer ->
                val peerUid = peer.memberUid()
                if (SharingEvaluator.evaluateProgress(me, peer).canView) {
                    val key = "${circle.id}:$peerUid"
                    allowedKeys += key
                    if (!overviewSummaryJobs.containsKey(key)) {
                        overviewSummaryJobs[key] = viewModelScope.launch {
                            repository.observePeerPublishedSummary(circle.id, peerUid).collect { summary ->
                                _uiState.update { s ->
                                    val circleMap = s.peerSummariesByCircle[circle.id].orEmpty()
                                    val nextCircleMap = if (summary != null) {
                                        circleMap + (peerUid to summary)
                                    } else {
                                        circleMap - peerUid
                                    }
                                    s.copy(peerSummariesByCircle = s.peerSummariesByCircle + (circle.id to nextCircleMap))
                                }
                            }
                        }
                    }
                }
            }
        }

        (overviewSummaryJobs.keys - allowedKeys).forEach { key ->
            overviewSummaryJobs.remove(key)?.cancel()
            val cid = key.substringBefore(":")
            val pUid = key.substringAfter(":")
            _uiState.update { s ->
                val existing = s.peerSummariesByCircle[cid] ?: return@update s
                s.copy(peerSummariesByCircle = s.peerSummariesByCircle + (cid to (existing - pUid)))
            }
        }
    }

    private fun refreshActiveCircleObservers() {
        val state = _uiState.value
        val uid = state.userProfile?.uid
        val circle = state.activeCircle
        val isAdminOrOwner = uid != null && circle != null && circle.isAdminOrOwner(uid)
        val adminKey = if (isAdminOrOwner && circle != null) "${circle.id}:admin" else null

        if (adminKey != observedAdminCircleKey) {
            observedAdminCircleKey = adminKey
            adminExtrasJob?.cancel()
            if (circle == null || !isAdminOrOwner) {
                _uiState.update {
                    it.copy(
                        activeCircleJoinRequests = emptyList(),
                        activeCircleInvites = emptyList()
                    )
                }
            } else {
                adminExtrasJob = viewModelScope.launch {
                    launch {
                        repository.observeJoinRequests(circle.id)
                            .catch { Log.w(TAG, "JoinRequests error", it) }
                            .collect { reqs ->
                                _uiState.update { it.copy(activeCircleJoinRequests = reqs) }
                            }
                    }
                    launch {
                        combine(
                            repository.observeCircleInvites(circle.id),
                            _uiState.map { it.membersByCircle[circle.id]?.size ?: 0 }.distinctUntilChanged()
                        ) { indexInvites, _ -> indexInvites }
                            .catch { Log.w(TAG, "CircleInvites error", it) }
                            .collect { indexInvites ->
                                val liveMap = repository.fetchLiveInviteUses(indexInvites.map { it.code })
                                val merged = indexInvites.map { inv -> liveMap[inv.code] ?: inv }
                                _uiState.update { it.copy(activeCircleInvites = merged) }
                            }
                    }
                }
            }
        }
        if (circle?.id != observedDefaultSprintCircleId) {
            observedDefaultSprintCircleId = circle?.id
            circleDefaultSprintJob?.cancel()
            if (circle == null) {
                _uiState.update { it.copy(activeCircleDefaultSprint = null) }
            } else {
                circleDefaultSprintJob = viewModelScope.launch {
                    repository.observeCircleDefaultSprint(circle.id)
                        .catch { Log.w(TAG, "DefaultSprint listener error", it) }
                        .collect { tpl ->
                            _uiState.update { it.copy(activeCircleDefaultSprint = tpl) }
                        }
                }
            }
        }
        syncPeerPublishedListeners()
    }

    private fun syncPeerPublishedListeners() {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val circle = state.activeCircle
        if (circle == null) {
            clearPeerListeners()
            return
        }
        val members = state.membersByCircle[circle.id].orEmpty()
        val me = members.firstOrNull { it.memberUid() == uid }
        if (me == null) {
            clearPeerListeners()
            return
        }

        val allowedProgressKeys = mutableSetOf<String>()
        val allowedReflKeys = mutableSetOf<String>()

        members.filter { it.memberUid() != uid }.forEach { peer ->
            val peerUid = peer.memberUid()
            val key = "${circle.id}:$peerUid"
            val progressAccess = SharingEvaluator.evaluateProgress(me, peer)
            val reflAccess = SharingEvaluator.evaluateReflections(me, peer)

            if (progressAccess.canView) {
                allowedProgressKeys += key
                if (!peerSummaryJobs.containsKey(key)) {
                    peerSummaryJobs[key] = viewModelScope.launch {
                        repository.observePeerPublishedSummary(circle.id, peerUid)
                            .collect { summary ->
                                _uiState.update { s ->
                                    val existing = s.activeCirclePeerBundles[peerUid] ?: PeerPublishedBundle(peer)
                                    s.copy(
                                        activeCirclePeerBundles = s.activeCirclePeerBundles +
                                            (peerUid to existing.copy(member = peer, summary = summary))
                                    )
                                }
                            }
                    }
                }
                if (!peerDaysJobs.containsKey(key)) {
                    peerDaysJobs[key] = viewModelScope.launch {
                        repository.observePeerPublishedDays(circle.id, peerUid)
                            .collect { days ->
                                _uiState.update { s ->
                                    val existing = s.activeCirclePeerBundles[peerUid] ?: PeerPublishedBundle(peer)
                                    s.copy(
                                        activeCirclePeerBundles = s.activeCirclePeerBundles +
                                            (peerUid to existing.copy(member = peer, days = days))
                                    )
                                }
                            }
                    }
                }
            }

            if (reflAccess.canView) {
                allowedReflKeys += key
                if (!peerReflJobs.containsKey(key)) {
                    peerReflJobs[key] = viewModelScope.launch {
                        repository.observePeerPublishedReflections(circle.id, peerUid)
                            .collect { refls ->
                                _uiState.update { s ->
                                    val existing = s.activeCirclePeerBundles[peerUid] ?: PeerPublishedBundle(peer)
                                    s.copy(
                                        activeCirclePeerBundles = s.activeCirclePeerBundles +
                                            (peerUid to existing.copy(member = peer, reflections = refls))
                                    )
                                }
                            }
                    }
                }
            }
        }

        // Immediately cancel any listener whose mutual permission was revoked or switched circle
        peerSummaryJobs.keys.filter { it !in allowedProgressKeys }.forEach { k ->
            peerSummaryJobs.remove(k)?.cancel()
            val peerUid = k.substringAfter(":")
            _uiState.update { s ->
                val cur = s.activeCirclePeerBundles[peerUid]
                if (cur != null) {
                    s.copy(activeCirclePeerBundles = s.activeCirclePeerBundles + (peerUid to cur.copy(summary = null, days = emptyMap())))
                } else s
            }
        }
        peerDaysJobs.keys.filter { it !in allowedProgressKeys }.forEach { k ->
            peerDaysJobs.remove(k)?.cancel()
        }
        peerReflJobs.keys.filter { it !in allowedReflKeys }.forEach { k ->
            peerReflJobs.remove(k)?.cancel()
            val peerUid = k.substringAfter(":")
            _uiState.update { s ->
                val cur = s.activeCirclePeerBundles[peerUid]
                if (cur != null) {
                    s.copy(activeCirclePeerBundles = s.activeCirclePeerBundles + (peerUid to cur.copy(reflections = emptyMap())))
                } else s
            }
        }

        // Prune peer bundles belonging to members no longer in the active circle
        val activeMemberUids = members.map { it.memberUid() }.toSet()
        _uiState.update { s ->
            val filtered = s.activeCirclePeerBundles.filterKeys { it in activeMemberUids }
            if (filtered.size != s.activeCirclePeerBundles.size) {
                s.copy(activeCirclePeerBundles = filtered)
            } else s
        }
    }

    private fun clearPeerListeners() {
        peerSummaryJobs.values.forEach { it.cancel() }
        peerSummaryJobs.clear()
        peerDaysJobs.values.forEach { it.cancel() }
        peerDaysJobs.clear()
        peerReflJobs.values.forEach { it.cancel() }
        peerReflJobs.clear()
        _uiState.update { it.copy(activeCirclePeerBundles = emptyMap()) }
    }

    private fun cancelUserListeners() {
        profileJob?.cancel()
        sprintsJob?.cancel()
        sprintDataJob?.cancel()
        circlesJob?.cancel()
        adminExtrasJob?.cancel()
        circleDefaultSprintJob?.cancel()
        publishDebounceJob?.cancel()
        circleMemberJobs.values.forEach { it.cancel() }
        circleMemberJobs.clear()
        circleEnvelopeJobs.values.forEach { it.cancel() }
        circleEnvelopeJobs.clear()
        overviewSummaryJobs.values.forEach { it.cancel() }
        overviewSummaryJobs.clear()
        clearPeerListeners()
        observedSprintId = null
        observedAdminCircleKey = null
        observedDefaultSprintCircleId = null
    }

    // =========================================================================
    // DEBOUNCED SANITIZED PUBLISHING ENGINE (1.5s debounce)
    // =========================================================================

    private fun scheduleDebouncedPublish() {
        if (_uiState.value.isGuest) return
        publishDebounceJob?.cancel()
        publishDebounceJob = viewModelScope.launch {
            delay(AppConfig.PUBLISH_DEBOUNCE_MS)
            publishNowToAllSharingCircles()
        }
    }

    private suspend fun publishNowToAllSharingCircles() {
        val state = _uiState.value
        if (state.isGuest) return
        val uid = state.userProfile?.uid ?: return
        val sprint = state.activeSprint ?: return

        state.circles.forEach { circle ->
            val myMember = state.membersByCircle[circle.id]?.firstOrNull { it.memberUid() == uid }
            if (myMember != null && myMember.sharingConfigured) {
                if (myMember.sharesAnyProgress()) {
                    repository.publishProgressToCircle(
                        circleId = circle.id,
                        ownerUid = uid,
                        sprint = sprint,
                        habits = state.myHabits,
                        daysByDate = state.myDays
                    )
                }
                if (myMember.sharesAnyReflections()) {
                    repository.publishReflectionsToCircle(
                        circleId = circle.id,
                        ownerUid = uid,
                        sprint = sprint,
                        daysByDate = state.myDays
                    )
                }
            }
        }
    }

    // =========================================================================
    // PROFILE & ONBOARDING ACTIONS
    // =========================================================================

    fun saveProfile(displayName: String, avatarColor: String, markOnboardingDone: Boolean = false) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        if (state.isGuest) {
            val saved = guestStore.saveProfile(
                displayName = displayName,
                avatarColor = avatarColor,
                onboardingCompleted = if (markOnboardingDone) true else null
            )
            _uiState.update { it.copy(userProfile = saved) }
            return
        }
        val circleIds = state.circles.map { it.id }
        viewModelScope.launch {
            try {
                repository.updateUserProfile(
                    uid = uid,
                    displayName = displayName,
                    avatarColor = avatarColor,
                    onboardingCompleted = if (markOnboardingDone) true else null,
                    circleIdsToSync = circleIds
                )
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun completeOnboarding() {
        val profile = _uiState.value.userProfile ?: return
        saveProfile(profile.displayName, profile.avatarColor, markOnboardingDone = true)
    }

    fun dismissFirstRunHint() {
        viewModelScope.launch { preferences.dismissFirstRunHint() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setAccentStyle(style: AccentStyle) {
        viewModelScope.launch {
            preferences.setAccentStyle(style)
            com.example.ui.theme.AppIconManager.applyIcon(getApplication(), style)
        }
    }

    fun updateDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            preferences.setDailyReminder(enabled, hour, minute)
            if (enabled) {
                ReminderScheduler.scheduleDailyReminder(getApplication(), hour, minute)
                showMessage("Daily reminder set for %02d:%02d.".format(hour, minute))
            } else {
                ReminderScheduler.cancelDailyReminder(getApplication())
                showMessage("Daily check-in reminder turned off.")
            }
        }
    }

    fun updatePeerCompletionAlerts(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPeerCompletionAlerts(enabled)
            if (enabled) {
                ReminderScheduler.schedulePeerCompletionChecks(getApplication())
                showMessage("Circle completion notifications enabled.")
            } else {
                ReminderScheduler.cancelPeerCompletionChecks(getApplication())
                showMessage("Circle completion notifications turned off.")
            }
        }
    }

    fun updateReminderSettings(transform: (ReminderSettings) -> ReminderSettings) {
        viewModelScope.launch {
            preferences.updateReminderSettings(transform)
            val updated = preferences.getReminderSettingsNow()
            if (updated.masterEnabled && updated.dailyReminderEnabled) {
                ReminderScheduler.scheduleDailyReminder(getApplication(), updated.dailyReminderHour, updated.dailyReminderMinute)
            } else {
                ReminderScheduler.cancelDailyReminder(getApplication())
            }
        }
    }

    fun sendTestNotification() {
        com.example.data.notifications.ReminderEngine.sendTestNotification(getApplication())
        showMessage("Test notification sent.")
    }

    fun updateHabitExtras(
        habitId: String,
        linkedGoalId: String,
        identityPillarId: String,
        reminders: com.example.data.model.ItemReminderConfig?
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        val existing = state.myHabits.firstOrNull { it.id == habitId } ?: return
        if (state.isGuest) {
            guestStore.updateHabit(
                sprintId = sprintId,
                habitId = habitId,
                name = existing.name,
                type = existing.habitType(),
                identity = existing.identity,
                target = existing.target,
                privacy = existing.habitPrivacy(),
                visibleToUids = existing.visibleToUids,
                category = existing.category,
                repeatType = existing.repeatType,
                repeatDays = existing.repeatDays,
                linkedGoalId = linkedGoalId,
                identityPillarId = identityPillarId,
                reminders = reminders
            )
            _uiState.update { it.copy(myHabits = guestStore.getHabits(sprintId)) }
            return
        }
        viewModelScope.launch {
            try {
                repository.updatePersonalHabit(
                    uid = uid,
                    sprintId = sprintId,
                    habitId = habitId,
                    name = existing.name,
                    type = existing.habitType(),
                    identity = existing.identity,
                    target = existing.target,
                    privacy = existing.habitPrivacy(),
                    visibleToUids = existing.visibleToUids,
                    category = existing.category,
                    repeatType = existing.repeatType,
                    repeatDays = existing.repeatDays,
                    linkedGoalId = linkedGoalId,
                    identityPillarId = identityPillarId,
                    reminders = reminders
                )
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    // =========================================================================
    // PERSONAL SPRINT, HABIT & DAILY CHECK-IN ACTIONS (AUTO-SAVE)
    // =========================================================================

    fun selectSprint(sprintId: String) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprint = state.personalSprints.firstOrNull { it.id == sprintId } ?: return
        if (state.isGuest) {
            _uiState.update {
                it.copy(
                    selectedSprintId = sprintId,
                    selectedDate = SprintDateUtils.activeDateForSprint(sprint),
                    myHabits = guestStore.getHabits(sprintId),
                    myDays = guestStore.getDays(sprintId)
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedSprintId = sprintId,
                selectedDate = SprintDateUtils.activeDateForSprint(sprint)
            )
        }
        observePersonalSprintContent(uid, sprintId)
    }

    fun selectDate(isoDate: String) {
        _uiState.update { it.copy(selectedDate = isoDate) }
    }

    fun createNewPersonalSprint(
        title: String,
        startDate: String,
        endDate: String,
        copyFromCurrentSprint: Boolean,
        useCircleDefault: Boolean = false
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        if (state.personalSprints.any { it.startDate == startDate && it.endDate == endDate }) {
            showMessage("A sprint for $startDate – $endDate already exists.")
            return
        }
        if (state.isGuest) {
            runCatching {
                val created = guestStore.createSprint(
                    title = title,
                    startDate = startDate,
                    endDate = endDate,
                    copyFromSprintId = if (copyFromCurrentSprint) state.activeSprint?.id else null
                )
                _uiState.update {
                    it.copy(
                        personalSprints = guestStore.getSprints(),
                        selectedSprintId = created.id,
                        selectedDate = SprintDateUtils.activeDateForSprint(created),
                        myHabits = guestStore.getHabits(created.id),
                        myDays = guestStore.getDays(created.id)
                    )
                }
                showMessage("Sprint '${created.title}' created!")
            }.onFailure { e ->
                showMessage(e.message ?: "Couldn't create sprint.")
            }
            return
        }
        val starterTemplates = if (useCircleDefault) {
            state.activeCircleDefaultSprint?.habits.orEmpty()
        } else emptyList()
        val currentSprintId = if (!useCircleDefault && copyFromCurrentSprint) state.activeSprint?.id else null
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                val created = repository.createPersonalSprint(
                    uid = uid,
                    title = title,
                    startDate = startDate,
                    endDate = endDate,
                    copyFromSprintId = currentSprintId,
                    starterTemplates = starterTemplates
                )
                _uiState.update {
                    it.copy(
                        selectedSprintId = created.id,
                        selectedDate = SprintDateUtils.activeDateForSprint(created)
                    )
                }
                observePersonalSprintContent(uid, created.id)
                scheduleDebouncedPublish()
                showMessage("Sprint '${created.title}' created!")
            } catch (e: Exception) {
                showMessage(e.message ?: FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun deletePersonalSprint(sprintId: String) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val target = state.personalSprints.firstOrNull { it.id == sprintId } ?: return
        val remaining = state.personalSprints.filter { it.id != sprintId }
        val nextSprint = if (state.selectedSprintId == sprintId) remaining.firstOrNull() else state.activeSprint

        if (state.isGuest) {
            guestStore.deleteSprint(sprintId)
            val updatedList = guestStore.getSprints()
            val next = nextSprint?.let { n -> updatedList.firstOrNull { it.id == n.id } } ?: updatedList.firstOrNull()
            _uiState.update {
                it.copy(
                    personalSprints = updatedList,
                    selectedSprintId = next?.id,
                    selectedDate = next?.let { s -> SprintDateUtils.activeDateForSprint(s) } ?: SprintDateUtils.todayIso(),
                    myHabits = next?.let { s -> guestStore.getHabits(s.id) } ?: emptyList(),
                    myDays = next?.let { s -> guestStore.getDays(s.id) } ?: emptyMap()
                )
            }
            showMessage("Deleted '${target.title}'.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                repository.deletePersonalSprint(uid, sprintId)
                if (nextSprint != null) {
                    _uiState.update {
                        it.copy(
                            selectedSprintId = nextSprint.id,
                            selectedDate = SprintDateUtils.activeDateForSprint(nextSprint)
                        )
                    }
                    observePersonalSprintContent(uid, nextSprint.id)
                    scheduleDebouncedPublish()
                } else {
                    sprintDataJob?.cancel()
                    observedSprintId = null
                    _uiState.update {
                        it.copy(
                            selectedSprintId = null,
                            myHabits = emptyList(),
                            myDays = emptyMap()
                        )
                    }
                    state.circles.forEach { c ->
                        repository.deletePublishedProgressFromCircle(c.id, uid)
                    }
                }
                showMessage("Deleted '${target.title}'.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun addHabit(
        name: String,
        type: HabitType,
        identity: String,
        target: String,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList(),
        category: String = "",
        repeatType: String = com.example.data.model.RepeatType.EVERYDAY.name,
        repeatDays: List<Int> = emptyList()
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val effectiveVisible = if (privacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList()
        if (state.isGuest) {
            val sprint = state.activeSprint ?: guestStore.ensureDefaultSprint()
            val nextOrder = (state.myHabits.maxOfOrNull { it.order } ?: -1) + 1
            guestStore.addHabit(
                sprint.id, cleanName, type, identity, target, nextOrder, privacy, effectiveVisible,
                category = category, repeatType = repeatType, repeatDays = repeatDays
            )
            _uiState.update {
                it.copy(
                    personalSprints = guestStore.getSprints(),
                    selectedSprintId = sprint.id,
                    myHabits = guestStore.getHabits(sprint.id)
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                val sprintId = _uiState.value.activeSprint?.id
                    ?: repository.ensureDefaultPersonalSprint(uid).id
                val nextOrder = (_uiState.value.myHabits.maxOfOrNull { it.order } ?: -1) + 1
                repository.addPersonalHabit(
                    uid = uid,
                    sprintId = sprintId,
                    name = cleanName,
                    type = type,
                    identity = identity,
                    target = target,
                    order = nextOrder,
                    privacy = privacy,
                    visibleToUids = effectiveVisible,
                    category = category,
                    repeatType = repeatType,
                    repeatDays = repeatDays
                )
                scheduleDebouncedPublish()
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun updateHabit(
        habitId: String,
        name: String,
        type: HabitType,
        identity: String,
        target: String,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList(),
        category: String = "",
        repeatType: String = com.example.data.model.RepeatType.EVERYDAY.name,
        repeatDays: List<Int> = emptyList()
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        val existing = state.myHabits.firstOrNull { it.id == habitId }
        val effectivePrivacy = if (existing?.sharedLocked == true) HabitPrivacy.SHARED else privacy
        val effectiveVisible = if (effectivePrivacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList()
        if (state.isGuest) {
            guestStore.updateHabit(
                sprintId, habitId, name, type, identity, target, effectivePrivacy, effectiveVisible,
                category = category, repeatType = repeatType, repeatDays = repeatDays
            )
            _uiState.update { it.copy(myHabits = guestStore.getHabits(sprintId)) }
            return
        }
        viewModelScope.launch {
            try {
                repository.updatePersonalHabit(
                    uid = uid,
                    sprintId = sprintId,
                    habitId = habitId,
                    name = name,
                    type = type,
                    identity = identity,
                    target = target,
                    privacy = effectivePrivacy,
                    visibleToUids = effectiveVisible,
                    category = category,
                    repeatType = repeatType,
                    repeatDays = repeatDays
                )
                scheduleDebouncedPublish()
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun setHabitPrivacy(
        habitId: String,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList()
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        val existing = state.myHabits.firstOrNull { it.id == habitId }
        if (existing?.sharedLocked == true && privacy != HabitPrivacy.SHARED) {
            showMessage("Circle default habits stay Shared with your circle.")
            return
        }
        val effectiveVisible = if (privacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList()
        if (state.isGuest) {
            guestStore.updateHabitPrivacy(sprintId, habitId, privacy, effectiveVisible)
            _uiState.update { it.copy(myHabits = guestStore.getHabits(sprintId)) }
            return
        }
        viewModelScope.launch {
            try {
                repository.updatePersonalHabitPrivacy(uid, sprintId, habitId, privacy, effectiveVisible)
                // Re-publish promptly so masking/selective/private changes apply quickly
                scheduleDebouncedPublish()
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun archiveHabit(habitId: String, archived: Boolean) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        if (state.isGuest) {
            guestStore.archiveHabit(sprintId, habitId, archived)
            _uiState.update { it.copy(myHabits = guestStore.getHabits(sprintId)) }
            return
        }
        viewModelScope.launch {
            try {
                repository.archivePersonalHabit(uid, sprintId, habitId, archived)
                scheduleDebouncedPublish()
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun deleteHabit(habitId: String) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        if (state.isGuest) {
            guestStore.deleteHabit(sprintId, habitId)
            _uiState.update { it.copy(myHabits = guestStore.getHabits(sprintId)) }
            return
        }
        viewModelScope.launch {
            try {
                repository.deletePersonalHabit(uid, sprintId, habitId)
                scheduleDebouncedPublish()
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun toggleHabitDone(habitId: String, date: String = _uiState.value.selectedDate) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        val currentDay = state.myDays[date] ?: PersonalDay(id = date, date = date)
        val nextDone = if (habitId in currentDay.doneHabitIds) {
            currentDay.doneHabitIds - habitId
        } else {
            currentDay.doneHabitIds + habitId
        }
        val updated = currentDay.copy(date = date, doneHabitIds = nextDone)

        // Optimistic UI update for snappy zero-lag feel
        _uiState.update { it.copy(myDays = it.myDays + (date to updated)) }

        if (state.isGuest) {
            guestStore.saveDay(sprintId, updated)
            return
        }
        viewModelScope.launch {
            try {
                repository.savePersonalDay(uid, sprintId, updated)
                scheduleDebouncedPublish()
            } catch (e: Exception) {
                // Revert optimistic toggle if cloud save failed so UI matches Firestore
                _uiState.update { it.copy(myDays = it.myDays + (date to currentDay)) }
                showMessage("Could not save log: ${FirestoreErrorHandler.friendlyMessage(e)}")
            }
        }
    }

    fun saveDayReflection(
        freshness: Int?,
        dayRating: Int?,
        win: String,
        moodTag: String = "",
        focusMinutes: Int? = null,
        sleepHours: Double? = null,
        blocker: String = "",
        tomorrowFocus: String = "",
        date: String = _uiState.value.selectedDate
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        val currentDay = state.myDays[date] ?: PersonalDay(id = date, date = date)
        val updated = currentDay.copy(
            date = date,
            freshness = freshness,
            dayRating = dayRating,
            win = win.take(300),
            moodTag = moodTag.take(40),
            focusMinutes = focusMinutes?.coerceIn(0, 720),
            sleepHours = sleepHours?.coerceIn(0.0, 24.0),
            blocker = blocker.take(200),
            tomorrowFocus = tomorrowFocus.take(200)
        )
        _uiState.update { it.copy(myDays = it.myDays + (date to updated)) }
        if (state.isGuest) {
            guestStore.saveDay(sprintId, updated)
            return
        }
        viewModelScope.launch {
            try {
                repository.savePersonalDay(uid, sprintId, updated)
                scheduleDebouncedPublish()
            } catch (e: Exception) {
                // Revert optimistic toggle if cloud save failed so UI matches Firestore
                _uiState.update { it.copy(myDays = it.myDays + (date to currentDay)) }
                showMessage("Could not save log: ${FirestoreErrorHandler.friendlyMessage(e)}")
            }
        }
    }

    fun saveDayNote(noteText: String, date: String = _uiState.value.selectedDate) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        val currentDay = state.myDays[date] ?: PersonalDay(id = date, date = date)
        val updated = currentDay.copy(date = date, dailyNoteText = noteText.take(4000))
        _uiState.update { it.copy(myDays = it.myDays + (date to updated)) }
        if (state.isGuest) {
            guestStore.saveDay(sprintId, updated)
            return
        }
        viewModelScope.launch {
            runCatching { repository.savePersonalDay(uid, sprintId, updated) }
                .onFailure { e ->
                    _uiState.update { it.copy(myDays = it.myDays + (date to currentDay)) }
                    showMessage("Could not save note: ${FirestoreErrorHandler.friendlyMessage(e)}")
                }
        }
    }

    fun setDayExcluded(
        excluded: Boolean,
        reason: String = "",
        date: String = _uiState.value.selectedDate
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val sprintId = state.activeSprint?.id ?: return
        val currentDay = state.myDays[date] ?: PersonalDay(id = date, date = date)
        val updated = currentDay.copy(
            date = date,
            isExcluded = excluded,
            excludeReason = if (excluded) reason.trim().take(80) else ""
        )
        _uiState.update { it.copy(myDays = it.myDays + (date to updated)) }
        if (state.isGuest) {
            guestStore.saveDay(sprintId, updated)
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.savePersonalDay(uid, sprintId, updated)
                scheduleDebouncedPublish()
            }.onFailure { e ->
                _uiState.update { it.copy(myDays = it.myDays + (date to currentDay)) }
                showMessage("Could not update day: ${FirestoreErrorHandler.friendlyMessage(e)}")
            }
        }
    }

    // =========================================================================
    // MULTI-CIRCLE ACTIONS, ROLES, INVITES & MUTUAL SHARING
    // =========================================================================

    fun selectCircle(circleId: String) {
        if (_uiState.value.selectedCircleId == circleId) return
        _uiState.update { it.copy(selectedCircleId = circleId, activeCirclePeerBundles = emptyMap()) }
        refreshActiveCircleObservers()
    }

    fun createCircle(name: String, onSuccess: ((Circle) -> Unit)? = null) {
        val profile = _uiState.value.userProfile ?: return
        val currentCircles = _uiState.value.circles
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                val created = repository.createCircle(profile, name, currentCircles)
                _uiState.update { it.copy(selectedCircleId = created.id) }
                showMessage("Circle '${created.name}' created!")
                onSuccess?.invoke(created)
            } catch (e: Exception) {
                showMessage(e.message ?: FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun joinCircleByCode(code: String, onSuccess: ((JoinCircleResult) -> Unit)? = null) {
        val profile = _uiState.value.userProfile ?: return
        val currentCircles = _uiState.value.circles
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                val result = repository.joinCircleByCode(profile, code, currentCircles)
                when (result) {
                    is JoinCircleResult.Joined -> {
                        _uiState.update { it.copy(selectedCircleId = result.circleId) }
                        // If joining with an empty sprint, seed circle default habits cleanly
                        val curState = _uiState.value
                        val defaultTpl = repository.getCircleDefaultSprintOnce(result.circleId)
                        if (defaultTpl != null && defaultTpl.habits.isNotEmpty() && curState.myHabits.isEmpty()) {
                            val activeId = curState.activeSprint?.id
                                ?: repository.ensureDefaultPersonalSprint(profile.uid).id
                            defaultTpl.habits.forEachIndexed { idx, tpl ->
                                repository.addPersonalHabit(
                                    uid = profile.uid,
                                    sprintId = activeId,
                                    name = tpl.name,
                                    type = tpl.habitType(),
                                    identity = tpl.identity,
                                    target = tpl.target,
                                    order = idx,
                                    privacy = HabitPrivacy.SHARED,
                                    sharedLocked = true
                                )
                            }
                            showMessage("Joined '${result.circleName}' & loaded its starter habits!")
                        } else {
                            showMessage("Joined '${result.circleName}'!")
                        }
                    }
                    is JoinCircleResult.PendingApproval -> {
                        val msg = if (result.alreadyPending) {
                            "Your request to join '${result.circleName}' is already pending admin approval."
                        } else {
                            "Join request sent to '${result.circleName}'. Waiting for admin approval."
                        }
                        showMessage(msg)
                    }
                }
                onSuccess?.invoke(result)
            } catch (e: Exception) {
                val friendly = if (e is FirebaseFirestoreException) {
                    FirestoreErrorHandler.friendlyMessage(e)
                } else {
                    e.message ?: FirestoreErrorHandler.friendlyMessage(e)
                }
                showMessage(friendly)
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun updateCircleSharing(
        circleId: String,
        shareProgress: ShareMode,
        shareProgressWith: List<String>,
        shareReflections: ShareMode,
        shareReflectionsWith: List<String>
    ) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        viewModelScope.launch {
            try {
                repository.updateMySharingSettings(
                    circleId = circleId,
                    uid = uid,
                    shareProgress = shareProgress,
                    shareProgressWith = shareProgressWith,
                    shareReflections = shareReflections,
                    shareReflectionsWith = shareReflectionsWith
                )
                val sprint = _uiState.value.activeSprint
                val sharesProg = shareProgress == ShareMode.ALL ||
                    (shareProgress == ShareMode.SELECTED && shareProgressWith.isNotEmpty())
                val sharesRefl = shareReflections == ShareMode.ALL ||
                    (shareReflections == ShareMode.SELECTED && shareReflectionsWith.isNotEmpty())

                if (sharesProg && sprint != null) {
                    repository.publishProgressToCircle(
                        circleId = circleId,
                        ownerUid = uid,
                        sprint = sprint,
                        habits = _uiState.value.myHabits,
                        daysByDate = _uiState.value.myDays
                    )
                } else {
                    repository.deletePublishedProgressFromCircle(circleId, uid)
                }

                if (sharesRefl && sprint != null) {
                    repository.publishReflectionsToCircle(
                        circleId = circleId,
                        ownerUid = uid,
                        sprint = sprint,
                        daysByDate = _uiState.value.myDays
                    )
                } else {
                    repository.deletePublishedReflectionsFromCircle(circleId, uid)
                }

                showMessage("Sharing preferences saved.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun createInvite(circleId: String, maxUses: Int = AppConfig.DEFAULT_INVITE_MAX_USES) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val circle = state.circles.firstOrNull { it.id == circleId } ?: return
        val safeUses = maxUses.coerceIn(1, AppConfig.MAX_INVITE_USES)
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                val invite = repository.createInvite(circle.id, circle.name, uid, safeUses)
                val label = if (safeUses == 1) {
                    "Single-use invite ${invite.code} created!"
                } else {
                    "Reusable invite ${invite.code} ($safeUses uses · ${AppConfig.INVITE_EXPIRY_DAYS}d) created!"
                }
                showMessage(label)
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun revokeInvite(circleId: String, code: String) {
        viewModelScope.launch {
            try {
                repository.revokeInvite(circleId, code)
                showMessage("Invite $code revoked.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun updateCircleSettings(circleId: String, name: String, requireApproval: Boolean) {
        viewModelScope.launch {
            try {
                repository.updateCircleSettings(circleId, name, requireApproval)
                showMessage("Circle settings updated.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun saveCircleDefaultSprint(
        circleId: String,
        title: String,
        sprintType: String,
        durationDays: Int,
        habits: List<DefaultSprintHabitTemplate>
    ) {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                repository.saveCircleDefaultSprint(circleId, uid, title, sprintType, durationDays, habits)
                showMessage("Circle default sprint saved for all members!")
            } catch (e: Exception) {
                showMessage(e.message ?: FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun clearCircleDefaultSprint(circleId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                repository.clearCircleDefaultSprint(circleId)
                showMessage("Circle default sprint cleared.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun applyCircleDefaultSprint(template: CircleDefaultSprint) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val (startIso, endIso) = SprintDateUtils.nextAvailableSprintDates(
            existingSprints = state.personalSprints,
            previous = null,
            durationDays = template.durationDays
        )
        val todayIso = SprintDateUtils.todayIso()
        val finalStart = if (startIso < todayIso) todayIso else startIso
        val startLocal = SprintDateUtils.parseOrNull(finalStart) ?: java.time.LocalDate.now()
        val finalEnd = SprintDateUtils.formatIso(startLocal.plusDays((template.durationDays.coerceIn(1, 90) - 1).toLong()))

        if (state.personalSprints.any { it.startDate == finalStart && it.endDate == finalEnd }) {
            showMessage("A sprint for $finalStart – $finalEnd already exists.")
            return
        }

        createNewPersonalSprint(
            title = template.title.ifBlank { template.sprintType },
            startDate = finalStart,
            endDate = finalEnd,
            copyFromCurrentSprint = false,
            useCircleDefault = true
        )
    }

    fun approveJoinRequest(circleId: String, request: JoinRequest) {
        val approverUid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            try {
                repository.approveJoinRequest(circleId, request, approverUid)
                showMessage("${request.displayName} joined the circle!")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun declineJoinRequest(circleId: String, requestUid: String) {
        viewModelScope.launch {
            try {
                repository.declineJoinRequest(circleId, requestUid)
                showMessage("Join request declined.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun promoteToAdmin(circleId: String, targetUid: String, displayName: String) {
        viewModelScope.launch {
            try {
                repository.promoteToAdmin(circleId, targetUid)
                showMessage("$displayName is now an Admin.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun demoteAdmin(circleId: String, targetUid: String, displayName: String) {
        viewModelScope.launch {
            try {
                repository.demoteAdmin(circleId, targetUid)
                showMessage("$displayName is now a Member.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun transferOwnership(circleId: String, newOwnerUid: String, newOwnerName: String) {
        val currentOwnerUid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            try {
                repository.transferOwnership(circleId, currentOwnerUid, newOwnerUid)
                showMessage("Ownership transferred to $newOwnerName.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun removeMember(circleId: String, targetUid: String, targetName: String) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val circle = state.circles.firstOrNull { it.id == circleId } ?: return
        val callerIsOwner = circle.ownerUid == uid
        val remainingMembers = state.membersByCircle[circleId]
            .orEmpty()
            .filter { it.memberUid() != targetUid }
        viewModelScope.launch {
            try {
                val rotated = repository.removeMember(
                    circleId = circleId,
                    targetUid = targetUid,
                    callerUid = uid,
                    callerIsOwner = callerIsOwner,
                    remainingMembers = remainingMembers
                )
                if (rotated) {
                    _uiState.update { it.copy(circleKeysVersion = it.circleKeysVersion + 1) }
                    overviewSummaryJobs.keys.filter { it.startsWith("$circleId:") }.forEach {
                        overviewSummaryJobs.remove(it)?.cancel()
                    }
                    syncAllCircleOverviewSummaries()
                    if (_uiState.value.activeCircle?.id == circleId) {
                        observedDefaultSprintCircleId = null
                        clearPeerListeners()
                        refreshActiveCircleObservers()
                    }
                    scheduleDebouncedPublish()
                    showMessage("$targetName was removed and circle encryption keys were rotated.")
                } else {
                    showMessage("$targetName was removed from the circle.")
                }
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun leaveCircle(circleId: String) {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                repository.leaveCircle(circleId, uid)
                showMessage("You left the circle and your shared data there was deleted.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    fun deleteCircleAsOwner(circleId: String) {
        val uid = _uiState.value.userProfile?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                repository.deleteCircleAsOwner(circleId, uid)
                showMessage("Circle deleted.")
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    // =========================================================================
    // UNIVERSAL FILE IMPORT & AI VOICE / TEXT HABIT CREATOR
    // =========================================================================

    fun parseTrackerPdf(context: Context, uri: Uri) {
        parseTrackerDocument(context, uri, addToActiveSprint = _uiState.value.activeSprint != null)
    }

    fun parseTrackerDocument(context: Context, uri: Uri, addToActiveSprint: Boolean = false) {
        if (_uiState.value.isOffline) {
            _uiState.update {
                it.copy(
                    pdfImporting = false,
                    pdfImportError = "You're offline right now. Connect to the internet to import your file, or add habits manually on the Today tab."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pdfImporting = true,
                    aiParsingLabel = "Reading file & extracting habits...",
                    pdfImportError = null,
                    pendingPdfImport = null
                )
            }
            val result = pdfImportService.parseTrackerDocument(context, uri, addToActiveSprint)
            result.fold(
                onSuccess = { parsed ->
                    _uiState.update {
                        it.copy(
                            pdfImporting = false,
                            pdfImportError = null,
                            pendingPdfImport = parsed
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            pdfImporting = false,
                            pdfImportError = error.message ?: "We couldn't read that file. Try another document or add habits manually."
                        )
                    }
                }
            )
        }
    }

    fun generateHabitsWithAi(
        textPrompt: String,
        audioBytes: ByteArray? = null,
        audioMimeType: String = "audio/mp4",
        addToActiveSprint: Boolean = _uiState.value.activeSprint != null
    ) {
        if (_uiState.value.isOffline) {
            _uiState.update {
                it.copy(
                    pdfImporting = false,
                    pdfImportError = "You're offline right now. Connect to the internet to use AI habit creation, or add habits manually on the Today tab."
                )
            }
            return
        }
        val active = _uiState.value.activeSprint
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pdfImporting = true,
                    aiParsingLabel = if (audioBytes != null) {
                        "Listening to voice & crafting habits..."
                    } else {
                        "Crafting your habits..."
                    },
                    pdfImportError = null,
                    pendingPdfImport = null
                )
            }
            val result = pdfImportService.parseNaturalHabitRequest(
                textPrompt = textPrompt,
                audioBytes = audioBytes,
                audioMimeType = audioMimeType,
                activeSprintTitle = active?.title,
                activeSprintStart = active?.startDate,
                activeSprintEnd = active?.endDate,
                addToActiveSprint = addToActiveSprint && active != null
            )
            result.fold(
                onSuccess = { parsed ->
                    _uiState.update {
                        it.copy(
                            pdfImporting = false,
                            pdfImportError = null,
                            pendingPdfImport = parsed
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            pdfImporting = false,
                            pdfImportError = error.message ?: "Couldn't build habits from that prompt. Please try again."
                        )
                    }
                }
            )
        }
    }

    fun updatePendingPdfImport(updated: ParsedTrackerImport) {
        _uiState.update { it.copy(pendingPdfImport = updated) }
    }

    fun dismissPdfImport() {
        _uiState.update { it.copy(pendingPdfImport = null, pdfImportError = null) }
    }

    fun dismissPartnerHint() {
        _uiState.update { it.copy(lastImportedPartnerHint = null) }
    }

    fun confirmPdfImport(onImported: () -> Unit = {}) {
        val state = _uiState.value
        val uid = state.userProfile?.uid ?: return
        val draft = state.pendingPdfImport ?: return
        val activeSprintId = state.activeSprint?.id
        if (state.isGuest) {
            val created = guestStore.importParsedTracker(draft, activeSprintId)
            _uiState.update {
                it.copy(
                    personalSprints = guestStore.getSprints(),
                    selectedSprintId = created.id,
                    selectedDate = SprintDateUtils.activeDateForSprint(created),
                    myHabits = guestStore.getHabits(created.id),
                    myDays = guestStore.getDays(created.id),
                    pendingPdfImport = null,
                    pdfImportError = null,
                    lastImportedPartnerHint = draft.partnerName.trim().ifBlank { null }
                )
            }
            val msg = if (draft.addToActiveSprint && activeSprintId != null) {
                "Added habits to '${created.title}'!"
            } else {
                "Imported '${created.title}' onto this device!"
            }
            showMessage(msg)
            onImported()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyAction = true) }
            try {
                val created = repository.importParsedTrackerAsPersonalSprint(uid, draft, activeSprintId)
                _uiState.update {
                    it.copy(
                        selectedSprintId = created.id,
                        selectedDate = SprintDateUtils.activeDateForSprint(created),
                        pendingPdfImport = null,
                        pdfImportError = null,
                        lastImportedPartnerHint = draft.partnerName.trim().ifBlank { null }
                    )
                }
                observePersonalSprintContent(uid, created.id)
                scheduleDebouncedPublish()
                val msg = if (draft.addToActiveSprint && activeSprintId != null) {
                    "Added habits to '${created.title}'!"
                } else {
                    "Imported '${created.title}' into your private habits!"
                }
                showMessage(msg)
                onImported()
            } catch (e: Exception) {
                showMessage(FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(busyAction = false) }
            }
        }
    }

    // =========================================================================
    // IN-APP APK UPDATE CHECKER (SELF-HOSTED / GITHUB RELEASES)
    // =========================================================================

    fun checkForAppUpdate(manual: Boolean = true) {
        val state = _uiState.value
        if (state.isGuest) {
            if (manual) {
                showMessage("Connect a Google Account to check for updates (v${BuildConfig.VERSION_NAME}).")
            }
            return
        }
        if (state.checkingAppUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(checkingAppUpdate = true) }
            try {
                val info = repository.fetchAppUpdateConfig()
                val resolvedReleaseUrl = info?.apkUrl?.takeIf { AppConfig.isSafeHttpsUrl(it) }
                    ?: AppConfig.GITHUB_RELEASES_URL.takeIf { AppConfig.isSafeHttpsUrl(it) }
                val hasNewer = info?.hasNewerVersion(BuildConfig.VERSION_CODE) == true
                _uiState.update {
                    it.copy(
                        availableAppUpdate = if (hasNewer) info else null,
                        latestReleaseUrl = resolvedReleaseUrl,
                        appUpdateDismissed = if (hasNewer && manual) false else it.appUpdateDismissed,
                        checkingAppUpdate = false
                    )
                }
                if (manual && !hasNewer) {
                    val msg = if (info == null || !AppConfig.isSafeHttpsUrl(info.apkUrl)) {
                        "You're on SprintCircle v${BuildConfig.VERSION_NAME} (no newer release published yet)."
                    } else {
                        "You're on the latest version (v${BuildConfig.VERSION_NAME})."
                    }
                    showMessage(msg)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(checkingAppUpdate = false) }
                if (manual) {
                    showMessage(FirestoreErrorHandler.friendlyMessage(e))
                }
            }
        }
    }

    fun dismissAppUpdateDialog() {
        val info = _uiState.value.availableAppUpdate ?: return
        if (!info.forceUpdate) {
            _uiState.update { it.copy(appUpdateDismissed = true) }
        }
    }

    // =========================================================================
    // SNACKBAR HELPERS
    // =========================================================================

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
