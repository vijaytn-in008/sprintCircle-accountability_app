package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppConfig
import com.example.data.local.LocalGuestStore
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.CircleTodo
import com.example.data.model.DayCheer
import com.example.data.model.ExtendedSharingEvaluator
import com.example.data.model.GoalMilestone
import com.example.data.model.GoalPeriodType
import com.example.data.model.PartnerInteraction
import com.example.data.model.PartnerInteractionKind
import com.example.data.model.PartnerInteractionStatus
import com.example.data.model.PartnerNudgePreset
import com.example.data.model.PartnerQuestionPreset
import com.example.data.model.PartnerReplyOption
import com.example.data.model.PeerScreenTimeSnapshot
import com.example.data.model.PeriodReview
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalScreenTime
import com.example.data.model.PersonalTodo
import com.example.data.model.PublishedGoal
import com.example.data.model.PublishedReview
import com.example.data.model.PublishedScheduleEvent
import com.example.data.model.PublishedTodo
import com.example.data.model.ScheduleEvent
import com.example.data.model.ScheduleShareMode
import com.example.data.model.ScreenTimeGrant
import com.example.data.model.ScreenTimeGrantStatus
import com.example.data.model.ScreenTimeLevel
import com.example.data.model.ShareMode
import com.example.data.model.SprintDateUtils
import com.example.data.repository.ExtendedFeaturesRepository
import com.example.data.screentime.ScreenTimeUsageReader
import com.example.firebase.FirestoreErrorHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ExtendedVM"

data class ActiveScreenTimeViewer(
    val circleId: String,
    val circleName: String,
    val grant: ScreenTimeGrant
)

data class ExtendedFeaturesUiState(
    // Prompt 2: To-dos & Schedule
    val personalTodos: List<PersonalTodo> = emptyList(),
    val circleTodosByCircle: Map<String, List<CircleTodo>> = emptyMap(),
    val peerTodosInActiveCircle: Map<String, List<PublishedTodo>> = emptyMap(),
    val personalSchedule: List<ScheduleEvent> = emptyList(),
    val peerScheduleInActiveCircle: Map<String, List<PublishedScheduleEvent>> = emptyMap(),

    // Prompt 2: Goals & Reviews
    val personalGoals: List<PersonalGoal> = emptyList(),
    val personalReviews: List<PeriodReview> = emptyList(),
    val peerGoalsInActiveCircle: Map<String, List<PublishedGoal>> = emptyMap(),
    val peerReviewsInActiveCircle: Map<String, List<PublishedReview>> = emptyMap(),

    // Partner Nudges & Preset Questions
    val incomingInteractionsByCircle: Map<String, List<PartnerInteraction>> = emptyMap(),
    val sentInteractionsByCircle: Map<String, List<PartnerInteraction>> = emptyMap(),

    // Prompt 3: Opt-in Screen Time with explicit consent
    val hasUsageAccess: Boolean = false,
    val personalScreenTimeByDate: Map<String, PersonalScreenTime> = emptyMap(),
    val ownerGrantsByCircle: Map<String, List<ScreenTimeGrant>> = emptyMap(),
    val viewerGrantsByCircle: Map<String, List<ScreenTimeGrant>> = emptyMap(),
    val peerScreenTimeInActiveCircle: Map<String, PeerScreenTimeSnapshot> = emptyMap(),
    val refreshingUsage: Boolean = false,

    // Prompt 4: Day Cheers (keyed by "ownerUid:date" in active circle)
    val cheersByOwnerDate: Map<String, List<DayCheer>> = emptyMap(),

    // Phase 1: Personal Identity (private & encrypted, owner-only)
    val identity: com.example.data.model.PersonalIdentity = com.example.data.model.PersonalIdentity(),
    val identityLoaded: Boolean = false,

    val message: String? = null
) {
    val todayScreenTime: PersonalScreenTime?
        get() = personalScreenTimeByDate[SprintDateUtils.todayIso()]

    val allIncomingActiveInteractions: List<PartnerInteraction>
        get() = incomingInteractionsByCircle.values.flatten()
            .filter { it.interactionStatus() == PartnerInteractionStatus.SENT }
            .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }

    fun activeViewersAcrossCircles(circles: List<Circle>): List<ActiveScreenTimeViewer> {
        val circleNameById = circles.associate { it.id to it.name }
        return ownerGrantsByCircle.flatMap { (cid, grants) ->
            grants.filter { it.grantStatus() == ScreenTimeGrantStatus.ACCEPTED }.map { grant ->
                ActiveScreenTimeViewer(
                    circleId = cid,
                    circleName = circleNameById[cid] ?: "Circle",
                    grant = grant
                )
            }
        }
    }

    fun pendingIncomingRequests(circleId: String): List<ScreenTimeGrant> =
        ownerGrantsByCircle[circleId].orEmpty()
            .filter { it.grantStatus() == ScreenTimeGrantStatus.PENDING }
}

/**
 * Modular ViewModel coordinating Prompts 2, 3, and 4 so SprintCircleViewModel stays focused.
 * Driven reactively by the signed-in user's circles and membership metadata via [syncContext].
 */
class ExtendedFeaturesViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ExtendedFeaturesRepository(application)
    private val identityRepo = com.example.data.repository.IdentityRepository(
        com.google.firebase.firestore.FirebaseFirestore.getInstance(application.getString(com.example.R.string.firestore_database_id)),
        com.example.security.VaultKeyManager.getInstance(application)
    )
    private val guestStore = LocalGuestStore.getInstance(application)

    private val _uiState = MutableStateFlow(ExtendedFeaturesUiState())
    val uiState: StateFlow<ExtendedFeaturesUiState> = _uiState.asStateFlow()

    private var currentUid: String? = null
    private var currentIsGuest: Boolean = false
    private var currentVaultReady: Boolean = false
    private var currentCircleKeysVersion: Int = 0
    private var currentDisplayName: String = "Member"
    private var currentCircles: List<Circle> = emptyList()
    private var currentMembersByCircle: Map<String, List<CircleMember>> = emptyMap()
    private var currentActiveCircleId: String? = null

    // Listener jobs
    private var personalJobs: Job? = null
    private val circleTodoJobs = mutableMapOf<String, Job>()
    private val incomingInteractionJobs = mutableMapOf<String, Job>()
    private val sentInteractionJobs = mutableMapOf<String, Job>()
    private val ownerGrantJobs = mutableMapOf<String, Job>()
    private val viewerGrantJobs = mutableMapOf<String, Job>()

    private val peerTodosJobs = mutableMapOf<String, Job>()
    private val peerScheduleJobs = mutableMapOf<String, Job>()
    private val peerGoalsJobs = mutableMapOf<String, Job>()
    private val peerReviewsJobs = mutableMapOf<String, Job>()
    private val peerScreenTimeTotalJobs = mutableMapOf<String, Job>()
    private val peerScreenTimeAppsJobs = mutableMapOf<String, Job>()
    private val cheerJobs = mutableMapOf<String, Job>()

    // Debounced publishing jobs
    private var todosPublishJob: Job? = null
    private var schedulePublishJob: Job? = null
    private var goalsPublishJob: Job? = null
    private var reviewsPublishJob: Job? = null

    init {
        refreshUsageAccessStatus()
    }

    /**
     * Synchronize the active user, joined circles, members, and selected circle from the primary ViewModel.
     */
    fun syncContext(
        uid: String?,
        displayName: String,
        circles: List<Circle>,
        membersByCircle: Map<String, List<CircleMember>>,
        activeCircleId: String?,
        vaultReady: Boolean = true,
        circleKeysVersion: Int = 0,
        isGuest: Boolean = false
    ) {
        currentDisplayName = displayName.ifBlank { "Member" }
        val uidChanged = uid != currentUid
        val guestChanged = isGuest != currentIsGuest
        val vaultJustUnlocked = vaultReady && !currentVaultReady
        val circleKeysChanged = circleKeysVersion != currentCircleKeysVersion
        val activeCircleChanged = activeCircleId != currentActiveCircleId

        currentCircles = circles
        currentMembersByCircle = membersByCircle
        currentActiveCircleId = activeCircleId
        currentVaultReady = vaultReady
        currentCircleKeysVersion = circleKeysVersion
        currentIsGuest = isGuest

        if (isGuest) {
            if (uidChanged || guestChanged) {
                currentUid = uid
                cancelAllListeners()
                loadGuestExtendedState()
                refreshScreenTimeFromDevice(silent = true)
            }
            return
        }

        if (uidChanged || guestChanged) {
            currentUid = uid
            cancelAllListeners()
            if (uid == null) {
                _uiState.value = ExtendedFeaturesUiState(
                    hasUsageAccess = ScreenTimeUsageReader.hasUsageAccess(getApplication())
                )
                return
            }
            if (vaultReady) {
                startSignedInExtendedSession(uid)
            }
        } else if (vaultJustUnlocked && uid != null) {
            startSignedInExtendedSession(uid)
        }

        if (uid == null || !vaultReady) return

        if (circleKeysChanged) {
            circleTodoJobs.values.forEach { it.cancel() }
            circleTodoJobs.clear()
            incomingInteractionJobs.values.forEach { it.cancel() }
            incomingInteractionJobs.clear()
            sentInteractionJobs.values.forEach { it.cancel() }
            sentInteractionJobs.clear()
            clearActiveCirclePeerListeners()
            scheduleDebouncedTodosPublish()
            scheduleDebouncedSchedulePublish()
            scheduleDebouncedGoalsPublish()
            scheduleDebouncedReviewsPublish()
            reconcileScreenTimePublishingForAllCircles()
        }

        syncPerCircleListeners(uid, circles)
        if (activeCircleChanged) {
            clearActiveCirclePeerListeners()
        }
        syncActiveCirclePeerListeners(uid)
        syncPeerScreenTimeListeners(uid)
    }

    private fun loadGuestExtendedState() {
        _uiState.value = ExtendedFeaturesUiState(
            personalTodos = guestStore.getTodos(),
            personalSchedule = guestStore.getScheduleEvents(),
            personalGoals = guestStore.getGoals(),
            personalReviews = guestStore.getReviews(),
            hasUsageAccess = ScreenTimeUsageReader.hasUsageAccess(getApplication()),
            personalScreenTimeByDate = guestStore.getScreenTimeByDate(),
            identity = guestStore.getIdentity(),
            identityLoaded = true
        )
    }

    private fun startSignedInExtendedSession(uid: String) {
        viewModelScope.launch {
            if (guestStore.hasExtendedDataToMigrate()) {
                val snap = guestStore.snapshotExtendedData()
                val ok = runCatching { repo.migrateGuestExtendedDataToCloud(uid, snap) }.getOrDefault(false)
                if (ok) {
                    guestStore.clearExtendedData()
                }
            }
            runCatching { repo.migrateLegacyPlaintextIfNeeded(uid) }
        }
        startPersonalListeners(uid)
        refreshScreenTimeFromDevice(silent = true)
    }

    private fun startPersonalListeners(uid: String) {
        personalJobs?.cancel()
        personalJobs = viewModelScope.launch {
            launch {
                repo.observePersonalTodos(uid)
                    .catch { Log.w(TAG, "personalTodos error", it) }
                    .collect { todos ->
                        _uiState.update { it.copy(personalTodos = todos) }
                        scheduleDebouncedTodosPublish()
                    }
            }
            launch {
                repo.observePersonalScheduleEvents(uid)
                    .catch { Log.w(TAG, "personalSchedule error", it) }
                    .collect { events ->
                        _uiState.update { it.copy(personalSchedule = events) }
                        scheduleDebouncedSchedulePublish()
                    }
            }
            launch {
                repo.observePersonalGoals(uid)
                    .catch { Log.w(TAG, "personalGoals error", it) }
                    .collect { goals ->
                        _uiState.update { it.copy(personalGoals = goals) }
                        scheduleDebouncedGoalsPublish()
                    }
            }
            launch {
                repo.observePersonalReviews(uid)
                    .catch { Log.w(TAG, "personalReviews error", it) }
                    .collect { reviews ->
                        _uiState.update { it.copy(personalReviews = reviews) }
                        scheduleDebouncedReviewsPublish()
                    }
            }
            launch {
                repo.observePersonalScreenTime(uid)
                    .catch { Log.w(TAG, "personalScreenTime error", it) }
                    .collect { byDate ->
                        _uiState.update { it.copy(personalScreenTimeByDate = byDate) }
                        reconcileScreenTimePublishingForAllCircles()
                    }
            }
            if (com.example.AppConfig.ENABLE_IDENTITY) {
                launch {
                    identityRepo.observeIdentity(uid)
                        .catch { Log.w(TAG, "identity error", it) }
                        .collect { id ->
                            _uiState.update { it.copy(identity = id, identityLoaded = true) }
                        }
                }
            }
        }
    }

    private fun syncPerCircleListeners(uid: String, circles: List<Circle>) {
        val activeIds = circles.map { it.id }.toSet()

        (circleTodoJobs.keys - activeIds).forEach { cid ->
            circleTodoJobs.remove(cid)?.cancel()
            _uiState.update { it.copy(circleTodosByCircle = it.circleTodosByCircle - cid) }
        }
        (incomingInteractionJobs.keys - activeIds).forEach { cid ->
            incomingInteractionJobs.remove(cid)?.cancel()
            _uiState.update { it.copy(incomingInteractionsByCircle = it.incomingInteractionsByCircle - cid) }
        }
        (sentInteractionJobs.keys - activeIds).forEach { cid ->
            sentInteractionJobs.remove(cid)?.cancel()
            _uiState.update { it.copy(sentInteractionsByCircle = it.sentInteractionsByCircle - cid) }
        }
        (ownerGrantJobs.keys - activeIds).forEach { cid ->
            ownerGrantJobs.remove(cid)?.cancel()
            _uiState.update { it.copy(ownerGrantsByCircle = it.ownerGrantsByCircle - cid) }
        }
        (viewerGrantJobs.keys - activeIds).forEach { cid ->
            viewerGrantJobs.remove(cid)?.cancel()
            _uiState.update { it.copy(viewerGrantsByCircle = it.viewerGrantsByCircle - cid) }
        }

        circles.forEach { circle ->
            val cid = circle.id
            if (!circleTodoJobs.containsKey(cid)) {
                circleTodoJobs[cid] = viewModelScope.launch {
                    repo.observeCircleTodos(cid)
                        .catch { Log.w(TAG, "circleTodos($cid) error", it) }
                        .collect { todos ->
                            _uiState.update { it.copy(circleTodosByCircle = it.circleTodosByCircle + (cid to todos)) }
                        }
                }
            }
            if (!incomingInteractionJobs.containsKey(cid)) {
                incomingInteractionJobs[cid] = viewModelScope.launch {
                    repo.observeIncomingInteractions(cid, uid)
                        .catch { Log.w(TAG, "incomingInteractions($cid) error", it) }
                        .collect { list ->
                            _uiState.update { it.copy(incomingInteractionsByCircle = it.incomingInteractionsByCircle + (cid to list)) }
                        }
                }
            }
            if (!sentInteractionJobs.containsKey(cid)) {
                sentInteractionJobs[cid] = viewModelScope.launch {
                    repo.observeSentInteractions(cid, uid)
                        .catch { Log.w(TAG, "sentInteractions($cid) error", it) }
                        .collect { list ->
                            _uiState.update { it.copy(sentInteractionsByCircle = it.sentInteractionsByCircle + (cid to list)) }
                        }
                }
            }
            if (!ownerGrantJobs.containsKey(cid)) {
                ownerGrantJobs[cid] = viewModelScope.launch {
                    repo.observeScreenTimeGrantsAsOwner(cid, uid)
                        .catch { Log.w(TAG, "ownerGrants($cid) error", it) }
                        .collect { grants ->
                            _uiState.update { it.copy(ownerGrantsByCircle = it.ownerGrantsByCircle + (cid to grants)) }
                            reconcileScreenTimePublishing(cid, grants)
                        }
                }
            }
            if (!viewerGrantJobs.containsKey(cid)) {
                viewerGrantJobs[cid] = viewModelScope.launch {
                    repo.observeScreenTimeGrantsAsViewer(cid, uid)
                        .catch { Log.w(TAG, "viewerGrants($cid) error", it) }
                        .collect { grants ->
                            _uiState.update { it.copy(viewerGrantsByCircle = it.viewerGrantsByCircle + (cid to grants)) }
                            if (cid == currentActiveCircleId) {
                                syncPeerScreenTimeListeners(uid)
                            }
                        }
                }
            }
        }
    }

    private fun syncActiveCirclePeerListeners(uid: String) {
        val cid = currentActiveCircleId ?: return
        val members = currentMembersByCircle[cid].orEmpty()
        val me = members.firstOrNull { it.memberUid() == uid } ?: return

        val allowedTodoKeys = mutableSetOf<String>()
        val allowedSchedKeys = mutableSetOf<String>()
        val allowedGoalKeys = mutableSetOf<String>()
        val allowedRevKeys = mutableSetOf<String>()

        members.filter { it.memberUid() != uid }.forEach { peer ->
            val peerUid = peer.memberUid()
            val key = "$cid:$peerUid"

            if (ExtendedSharingEvaluator.evaluateTasks(me, peer).canView) {
                allowedTodoKeys += key
                if (!peerTodosJobs.containsKey(key)) {
                    peerTodosJobs[key] = viewModelScope.launch {
                        repo.observePeerPublishedTodos(cid, peerUid).collect { list ->
                            _uiState.update {
                                it.copy(peerTodosInActiveCircle = it.peerTodosInActiveCircle + (peerUid to list))
                            }
                        }
                    }
                }
            }

            if (ExtendedSharingEvaluator.evaluateSchedule(me, peer).canView) {
                allowedSchedKeys += key
                if (!peerScheduleJobs.containsKey(key)) {
                    peerScheduleJobs[key] = viewModelScope.launch {
                        repo.observePeerPublishedSchedule(cid, peerUid).collect { list ->
                            _uiState.update {
                                it.copy(peerScheduleInActiveCircle = it.peerScheduleInActiveCircle + (peerUid to list))
                            }
                        }
                    }
                }
            }

            if (ExtendedSharingEvaluator.evaluateGoals(me, peer).canView) {
                allowedGoalKeys += key
                if (!peerGoalsJobs.containsKey(key)) {
                    peerGoalsJobs[key] = viewModelScope.launch {
                        repo.observePeerPublishedGoals(cid, peerUid).collect { list ->
                            _uiState.update {
                                it.copy(peerGoalsInActiveCircle = it.peerGoalsInActiveCircle + (peerUid to list))
                            }
                        }
                    }
                }
            }

            if (ExtendedSharingEvaluator.evaluateReviews(me, peer).canView) {
                allowedRevKeys += key
                if (!peerReviewsJobs.containsKey(key)) {
                    peerReviewsJobs[key] = viewModelScope.launch {
                        repo.observePeerPublishedReviews(cid, peerUid).collect { list ->
                            _uiState.update {
                                it.copy(peerReviewsInActiveCircle = it.peerReviewsInActiveCircle + (peerUid to list))
                            }
                        }
                    }
                }
            }
        }

        (peerTodosJobs.keys - allowedTodoKeys).forEach { k ->
            peerTodosJobs.remove(k)?.cancel()
            val pUid = k.substringAfter(":")
            _uiState.update { it.copy(peerTodosInActiveCircle = it.peerTodosInActiveCircle - pUid) }
        }
        (peerScheduleJobs.keys - allowedSchedKeys).forEach { k ->
            peerScheduleJobs.remove(k)?.cancel()
            val pUid = k.substringAfter(":")
            _uiState.update { it.copy(peerScheduleInActiveCircle = it.peerScheduleInActiveCircle - pUid) }
        }
        (peerGoalsJobs.keys - allowedGoalKeys).forEach { k ->
            peerGoalsJobs.remove(k)?.cancel()
            val pUid = k.substringAfter(":")
            _uiState.update { it.copy(peerGoalsInActiveCircle = it.peerGoalsInActiveCircle - pUid) }
        }
        (peerReviewsJobs.keys - allowedRevKeys).forEach { k ->
            peerReviewsJobs.remove(k)?.cancel()
            val pUid = k.substringAfter(":")
            _uiState.update { it.copy(peerReviewsInActiveCircle = it.peerReviewsInActiveCircle - pUid) }
        }
    }

    private fun syncPeerScreenTimeListeners(uid: String) {
        val cid = currentActiveCircleId ?: return
        val today = SprintDateUtils.todayIso()
        val viewerGrants = _uiState.value.viewerGrantsByCircle[cid].orEmpty()

        val allowedTotalKeys = mutableSetOf<String>()
        val allowedAppsKeys = mutableSetOf<String>()

        viewerGrants.forEach { grant ->
            val peerUid = grant.ownerUid
            if (peerUid == uid || peerUid.isBlank()) return@forEach
            val key = "$cid:$peerUid"

            if (grant.grantStatus() == ScreenTimeGrantStatus.ACCEPTED) {
                allowedTotalKeys += key
                if (!peerScreenTimeTotalJobs.containsKey(key)) {
                    peerScreenTimeTotalJobs[key] = viewModelScope.launch {
                        repo.observePeerScreenTimeTotal(cid, peerUid, today).collect { totalDoc ->
                            _uiState.update { s ->
                                val prev = s.peerScreenTimeInActiveCircle[peerUid]
                                    ?: PeerScreenTimeSnapshot(grant = grant)
                                s.copy(
                                    peerScreenTimeInActiveCircle = s.peerScreenTimeInActiveCircle +
                                        (peerUid to prev.copy(grant = grant, todayTotalMinutes = totalDoc?.totalMinutes))
                                )
                            }
                        }
                    }
                }
                if (grant.grantLevel() == ScreenTimeLevel.TOTAL_AND_APPS) {
                    allowedAppsKeys += key
                    if (!peerScreenTimeAppsJobs.containsKey(key)) {
                        peerScreenTimeAppsJobs[key] = viewModelScope.launch {
                            repo.observePeerScreenTimeApps(cid, peerUid, today).collect { appsDoc ->
                                _uiState.update { s ->
                                    val prev = s.peerScreenTimeInActiveCircle[peerUid]
                                        ?: PeerScreenTimeSnapshot(grant = grant)
                                    s.copy(
                                        peerScreenTimeInActiveCircle = s.peerScreenTimeInActiveCircle +
                                            (peerUid to prev.copy(grant = grant, topApps = appsDoc?.topApps.orEmpty()))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Revoke/pause immediately clears snapshot & cancels listeners
        (peerScreenTimeTotalJobs.keys - allowedTotalKeys).forEach { k ->
            peerScreenTimeTotalJobs.remove(k)?.cancel()
            val pUid = k.substringAfter(":")
            _uiState.update { it.copy(peerScreenTimeInActiveCircle = it.peerScreenTimeInActiveCircle - pUid) }
        }
        (peerScreenTimeAppsJobs.keys - allowedAppsKeys).forEach { k ->
            peerScreenTimeAppsJobs.remove(k)?.cancel()
            val pUid = k.substringAfter(":")
            _uiState.update { s ->
                val cur = s.peerScreenTimeInActiveCircle[pUid]
                if (cur != null) {
                    s.copy(peerScreenTimeInActiveCircle = s.peerScreenTimeInActiveCircle + (pUid to cur.copy(topApps = emptyList())))
                } else s
            }
        }
    }

    private fun clearActiveCirclePeerListeners() {
        peerTodosJobs.values.forEach { it.cancel() }
        peerTodosJobs.clear()
        peerScheduleJobs.values.forEach { it.cancel() }
        peerScheduleJobs.clear()
        peerGoalsJobs.values.forEach { it.cancel() }
        peerGoalsJobs.clear()
        peerReviewsJobs.values.forEach { it.cancel() }
        peerReviewsJobs.clear()
        peerScreenTimeTotalJobs.values.forEach { it.cancel() }
        peerScreenTimeTotalJobs.clear()
        peerScreenTimeAppsJobs.values.forEach { it.cancel() }
        peerScreenTimeAppsJobs.clear()
        cheerJobs.values.forEach { it.cancel() }
        cheerJobs.clear()
        _uiState.update {
            it.copy(
                peerTodosInActiveCircle = emptyMap(),
                peerScheduleInActiveCircle = emptyMap(),
                peerGoalsInActiveCircle = emptyMap(),
                peerReviewsInActiveCircle = emptyMap(),
                peerScreenTimeInActiveCircle = emptyMap(),
                cheersByOwnerDate = emptyMap()
            )
        }
    }

    private fun cancelAllListeners() {
        personalJobs?.cancel()
        todosPublishJob?.cancel()
        schedulePublishJob?.cancel()
        goalsPublishJob?.cancel()
        reviewsPublishJob?.cancel()
        circleTodoJobs.values.forEach { it.cancel() }
        circleTodoJobs.clear()
        incomingInteractionJobs.values.forEach { it.cancel() }
        incomingInteractionJobs.clear()
        sentInteractionJobs.values.forEach { it.cancel() }
        sentInteractionJobs.clear()
        ownerGrantJobs.values.forEach { it.cancel() }
        ownerGrantJobs.clear()
        viewerGrantJobs.values.forEach { it.cancel() }
        viewerGrantJobs.clear()
        clearActiveCirclePeerListeners()
    }

    // =========================================================================
    // DEBOUNCED SANITIZED PUBLISHING (TASKS, SCHEDULE, GOALS, REVIEWS)
    // =========================================================================

    private fun scheduleDebouncedTodosPublish() {
        if (currentIsGuest) return
        todosPublishJob?.cancel()
        todosPublishJob = viewModelScope.launch {
            delay(AppConfig.PUBLISH_DEBOUNCE_MS)
            val uid = currentUid ?: return@launch
            val todos = _uiState.value.personalTodos
            currentCircles.forEach { circle ->
                val me = currentMembersByCircle[circle.id]?.firstOrNull { it.memberUid() == uid }
                if (me != null && me.sharesAnyTasks()) {
                    repo.publishTodosToCircle(circle.id, uid, todos)
                }
            }
        }
    }

    private fun scheduleDebouncedSchedulePublish() {
        if (currentIsGuest) return
        schedulePublishJob?.cancel()
        schedulePublishJob = viewModelScope.launch {
            delay(AppConfig.PUBLISH_DEBOUNCE_MS)
            val uid = currentUid ?: return@launch
            val events = _uiState.value.personalSchedule
            currentCircles.forEach { circle ->
                val me = currentMembersByCircle[circle.id]?.firstOrNull { it.memberUid() == uid }
                if (me != null && me.sharesAnySchedule()) {
                    repo.publishScheduleToCircle(circle.id, uid, me.scheduleShareMode(), events)
                }
            }
        }
    }

    private fun scheduleDebouncedGoalsPublish() {
        if (currentIsGuest) return
        goalsPublishJob?.cancel()
        goalsPublishJob = viewModelScope.launch {
            delay(AppConfig.PUBLISH_DEBOUNCE_MS)
            val uid = currentUid ?: return@launch
            val goals = _uiState.value.personalGoals
            currentCircles.forEach { circle ->
                val me = currentMembersByCircle[circle.id]?.firstOrNull { it.memberUid() == uid }
                if (me != null && me.sharesAnyGoals()) {
                    repo.publishGoalsToCircle(circle.id, uid, goals)
                }
            }
        }
    }

    private fun scheduleDebouncedReviewsPublish() {
        if (currentIsGuest) return
        reviewsPublishJob?.cancel()
        reviewsPublishJob = viewModelScope.launch {
            delay(AppConfig.PUBLISH_DEBOUNCE_MS)
            val uid = currentUid ?: return@launch
            val reviews = _uiState.value.personalReviews
            currentCircles.forEach { circle ->
                val me = currentMembersByCircle[circle.id]?.firstOrNull { it.memberUid() == uid }
                if (me != null && me.sharesAnyReviews()) {
                    repo.publishReviewsToCircle(circle.id, uid, reviews)
                }
            }
        }
    }

    // =========================================================================
    // PROMPT 2 ACTIONS: TO-DOS, SCHEDULE, GOALS, REVIEWS & SHARING
    // =========================================================================

    fun addPersonalTodo(
        title: String,
        dueDate: String?,
        visibleToCircle: Boolean = false,
        category: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList()
    ) {
        if (title.isBlank()) return
        if (currentIsGuest) {
            val next = guestStore.addTodo(title, dueDate, visibleToCircle, category, linkedGoalId, repeatType, repeatDays)
            _uiState.update { it.copy(personalTodos = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.addPersonalTodo(uid, title, dueDate, visibleToCircle, category, linkedGoalId, repeatType, repeatDays)
                scheduleDebouncedTodosPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun updatePersonalTodo(
        todoId: String,
        title: String,
        dueDate: String?,
        visibleToCircle: Boolean,
        category: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList()
    ) {
        if (title.isBlank()) return
        if (currentIsGuest) {
            val next = guestStore.updateTodo(todoId, title, dueDate, visibleToCircle, category, linkedGoalId, repeatType, repeatDays)
            _uiState.update { it.copy(personalTodos = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.updatePersonalTodo(uid, todoId, title, dueDate, visibleToCircle, category, linkedGoalId, repeatType, repeatDays)
                scheduleDebouncedTodosPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun togglePersonalTodo(todoId: String, done: Boolean) {
        if (currentIsGuest) {
            val next = guestStore.toggleTodo(todoId, done)
            _uiState.update { it.copy(personalTodos = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.togglePersonalTodo(uid, todoId, done)
                scheduleDebouncedTodosPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun setPersonalTodoVisibleToCircle(todoId: String, visible: Boolean) {
        if (currentIsGuest) {
            val next = guestStore.setTodoVisibleToCircle(todoId, visible)
            _uiState.update { it.copy(personalTodos = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.setPersonalTodoVisibleToCircle(uid, todoId, visible)
                scheduleDebouncedTodosPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun deletePersonalTodo(todoId: String) {
        if (currentIsGuest) {
            val next = guestStore.deleteTodo(todoId)
            _uiState.update { it.copy(personalTodos = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.deletePersonalTodo(uid, todoId)
                scheduleDebouncedTodosPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun addCircleTodo(
        circleId: String,
        title: String,
        assigneeUid: String?,
        assigneeName: String?,
        dueDate: String?,
        category: String = ""
    ) {
        val uid = currentUid ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            try {
                repo.addCircleTodo(circleId, uid, title, assigneeUid, assigneeName, dueDate, category)
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun updateCircleTodo(
        circleId: String,
        todoId: String,
        title: String,
        assigneeUid: String?,
        assigneeName: String?,
        dueDate: String?,
        category: String = ""
    ) {
        val uid = currentUid ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            try {
                repo.updateCircleTodo(circleId, todoId, uid, title, assigneeUid, assigneeName, dueDate, category)
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun toggleCircleTodo(circleId: String, todoId: String, done: Boolean) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.toggleCircleTodo(circleId, todoId, uid, done)
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun deleteCircleTodo(circleId: String, todoId: String) {
        viewModelScope.launch {
            try {
                repo.deleteCircleTodo(circleId, todoId)
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun addScheduleEvent(
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        category: String = "",
        linkedTodoId: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList()
    ) {
        if (title.isBlank()) return
        if (currentIsGuest) {
            val next = guestStore.addScheduleEvent(
                title = title,
                date = date,
                startMinute = startMinute,
                endMinute = endMinute,
                notes = notes,
                category = category,
                linkedTodoId = linkedTodoId,
                linkedGoalId = linkedGoalId,
                repeatType = repeatType,
                repeatDays = repeatDays
            )
            _uiState.update { it.copy(personalSchedule = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.addScheduleEvent(uid, title, date, startMinute, endMinute, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays)
                scheduleDebouncedSchedulePublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun updateScheduleEvent(
        eventId: String,
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        category: String = "",
        linkedTodoId: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList()
    ) {
        if (title.isBlank()) return
        if (currentIsGuest) {
            val next = guestStore.updateScheduleEvent(
                eventId = eventId,
                title = title,
                date = date,
                startMinute = startMinute,
                endMinute = endMinute,
                notes = notes,
                category = category,
                linkedTodoId = linkedTodoId,
                linkedGoalId = linkedGoalId,
                repeatType = repeatType,
                repeatDays = repeatDays
            )
            _uiState.update { it.copy(personalSchedule = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.updateScheduleEvent(uid, eventId, title, date, startMinute, endMinute, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays)
                scheduleDebouncedSchedulePublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun deleteScheduleEvent(eventId: String) {
        if (currentIsGuest) {
            val next = guestStore.deleteScheduleEvent(eventId)
            _uiState.update { it.copy(personalSchedule = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.deleteScheduleEvent(uid, eventId)
                scheduleDebouncedSchedulePublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun addGoal(
        title: String,
        periodType: GoalPeriodType,
        periodKey: String,
        description: String = "",
        dueDate: String? = null,
        reminderDaysBefore: Int = 3,
        actionStep: String = "",
        milestones: List<GoalMilestone> = emptyList(),
        category: String = ""
    ) {
        if (title.isBlank()) return
        if (currentIsGuest) {
            val next = guestStore.addGoal(
                title = title,
                periodType = periodType,
                periodKey = periodKey,
                description = description,
                dueDate = dueDate,
                reminderDaysBefore = reminderDaysBefore,
                actionStep = actionStep,
                milestones = milestones,
                category = category
            )
            _uiState.update { it.copy(personalGoals = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.addGoal(uid, title, periodType, periodKey, description, dueDate, reminderDaysBefore, actionStep, milestones, category)
                scheduleDebouncedGoalsPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun updateGoal(updatedGoal: PersonalGoal) {
        val clean = updatedGoal.copy(progress = updatedGoal.effectiveProgress())
        if (currentIsGuest) {
            val next = guestStore.updateGoal(clean)
            _uiState.update { it.copy(personalGoals = next) }
            return
        }
        val uid = currentUid ?: return
        _uiState.update { state ->
            state.copy(personalGoals = state.personalGoals.map { if (it.id == clean.id) clean else it })
        }
        viewModelScope.launch {
            try {
                repo.updateGoal(uid, clean)
                scheduleDebouncedGoalsPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun toggleGoalMilestone(goal: PersonalGoal, milestoneId: String) {
        val nextMilestones = goal.milestones.map { m ->
            if (m.id == milestoneId) m.copy(done = !m.done) else m
        }
        val updated = goal.copy(milestones = nextMilestones)
        updateGoal(updated.copy(progress = updated.effectiveProgress()))
    }

    fun updateGoalProgress(goalId: String, progress: Int) {
        val clamped = progress.coerceIn(0, 100)
        if (currentIsGuest) {
            val next = guestStore.updateGoalProgress(goalId, clamped)
            _uiState.update { it.copy(personalGoals = next) }
            return
        }
        val uid = currentUid ?: return
        // Optimistic UI update
        _uiState.update { state ->
            state.copy(
                personalGoals = state.personalGoals.map {
                    if (it.id == goalId) it.copy(progress = clamped) else it
                }
            )
        }
        viewModelScope.launch {
            try {
                repo.updateGoalProgress(uid, goalId, clamped)
                scheduleDebouncedGoalsPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun deleteGoal(goalId: String) {
        if (currentIsGuest) {
            val next = guestStore.deleteGoal(goalId)
            _uiState.update { it.copy(personalGoals = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.deleteGoal(uid, goalId)
                scheduleDebouncedGoalsPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun savePeriodReview(
        periodType: GoalPeriodType,
        periodKey: String,
        wins: String,
        misses: String,
        nextFocus: String,
        energyScore: Int? = null,
        lesson: String = "",
        identityAlignmentScore: Int? = null
    ) {
        if (currentIsGuest) {
            val next = guestStore.savePeriodReview(periodType, periodKey, wins, misses, nextFocus, energyScore, lesson, identityAlignmentScore)
            _uiState.update { it.copy(personalReviews = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.savePeriodReview(uid, periodType, periodKey, wins, misses, nextFocus, energyScore, lesson, identityAlignmentScore)
                scheduleDebouncedReviewsPublish()
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun addLongTermGoal(
        title: String,
        description: String,
        targetDate: String,
        category: String,
        identityPillarId: String,
        actionStep: String,
        reminders: com.example.data.model.ItemReminderConfig?
    ) {
        if (title.isBlank()) return
        val periodKey = com.example.data.model.PeriodUtils.currentMonthKey()
        if (currentIsGuest) {
            val next = guestStore.addGoal(
                title = title,
                periodType = GoalPeriodType.MONTHLY,
                periodKey = periodKey,
                description = description,
                dueDate = targetDate,
                reminderDaysBefore = 3,
                actionStep = actionStep,
                milestones = emptyList(),
                category = category,
                horizon = com.example.data.model.GoalHorizon.LONG_TERM.name,
                targetDate = targetDate,
                identityPillarId = identityPillarId,
                reminders = reminders
            )
            _uiState.update { it.copy(personalGoals = next) }
            return
        }
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.addGoal(
                    uid = uid,
                    title = title,
                    periodType = GoalPeriodType.MONTHLY,
                    periodKey = periodKey,
                    description = description,
                    dueDate = targetDate,
                    reminderDaysBefore = 3,
                    actionStep = actionStep,
                    milestones = emptyList(),
                    category = category,
                    horizon = com.example.data.model.GoalHorizon.LONG_TERM.name,
                    targetDate = targetDate,
                    identityPillarId = identityPillarId,
                    reminders = reminders
                )
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun saveIdentity(identity: com.example.data.model.PersonalIdentity) {
        val clean = com.example.data.repository.IdentityRepository.sanitizeIdentity(identity)
        if (currentIsGuest) {
            val saved = guestStore.saveIdentity(clean)
            _uiState.update { it.copy(identity = saved, identityLoaded = true) }
            emitMessage("Identity saved locally.")
            return
        }
        val uid = currentUid ?: return
        _uiState.update { it.copy(identity = clean, identityLoaded = true) }
        viewModelScope.launch {
            try {
                identityRepo.saveIdentity(uid, clean)
                emitMessage("Identity saved privately.")
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun dismissTodayIdentityCard() {
        val curr = _uiState.value.identity
        if (currentIsGuest) {
            val saved = guestStore.dismissTodayIdentityCard()
            _uiState.update { it.copy(identity = saved, identityLoaded = true) }
            return
        }
        val uid = currentUid ?: return
        val updated = curr.copy(todayCardDismissed = true)
        _uiState.update { it.copy(identity = updated, identityLoaded = true) }
        viewModelScope.launch {
            runCatching { identityRepo.dismissTodayIdentityCard(uid, curr) }
        }
    }

    fun updateTodoAndScheduleReminders(
        reminderSettings: com.example.data.local.ReminderSettings,
        habits: List<com.example.data.model.PersonalHabit>,
        doneHabitIdsToday: Set<String>,
        checkedInToday: Boolean
    ) {
        if (!com.example.AppConfig.ENABLE_ENHANCED_REMINDERS) return
        val st = _uiState.value
        com.example.data.notifications.ReminderEngine.syncSchedule(
            context = getApplication(),
            settings = reminderSettings,
            habits = habits,
            doneHabitIdsToday = doneHabitIdsToday,
            todos = st.personalTodos,
            events = st.personalSchedule,
            goals = st.personalGoals,
            checkedInToday = checkedInToday
        )
    }

    fun computePillarEvidenceThisWeek(
        habits: List<com.example.data.model.PersonalHabit>,
        daysByDate: Map<String, com.example.data.model.PersonalDay>,
        scheduleEvents: List<ScheduleEvent>
    ): List<com.example.data.model.PillarEvidence> {
        val pillars = _uiState.value.identity.pillars
        if (pillars.isEmpty()) return emptyList()
        val today = java.time.LocalDate.now()
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val weekDates = (0L..6L).map { weekStart.plusDays(it).toString() }.toSet()
        val todos = _uiState.value.personalTodos
        return pillars.map { p ->
            val pillarHabitIds = habits.filter { it.identityPillarId == p.id }.map { it.id }.toSet()
            val habitsTicked = weekDates.sumOf { d ->
                daysByDate[d]?.doneHabitIds?.count { it in pillarHabitIds } ?: 0
            }
            val tasksDone = todos.count { it.identityPillarId == p.id && it.done }
            val blocksDone = scheduleEvents.count { ev ->
                ev.identityPillarId == p.id &&
                    ev.date in weekDates &&
                    (ev.date < today.toString() || ev.date == today.toString())
            }
            com.example.data.model.PillarEvidence(
                pillar = p,
                habitsTickedThisWeek = habitsTicked,
                tasksDoneThisWeek = tasksDone,
                blocksCompletedThisWeek = blocksDone
            )
        }
    }

    fun updateExtendedSharing(
        circleId: String,
        shareGoals: ShareMode,
        shareGoalsWith: List<String>,
        shareReviews: ShareMode,
        shareReviewsWith: List<String>,
        shareTasks: ShareMode = ShareMode.NONE,
        shareTasksWith: List<String> = emptyList(),
        shareSchedule: ScheduleShareMode,
        shareScheduleAudience: ShareMode,
        shareScheduleWith: List<String>
    ) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.updateExtendedCircleSharing(
                    circleId = circleId,
                    uid = uid,
                    shareGoals = shareGoals,
                    shareGoalsWith = shareGoalsWith,
                    shareReviews = shareReviews,
                    shareReviewsWith = shareReviewsWith,
                    shareTasks = shareTasks,
                    shareTasksWith = shareTasksWith,
                    shareSchedule = shareSchedule,
                    shareScheduleAudience = shareScheduleAudience,
                    shareScheduleWith = shareScheduleWith
                )

                val sharesG = shareGoals == ShareMode.ALL || (shareGoals == ShareMode.SELECTED && shareGoalsWith.isNotEmpty())
                if (sharesG) {
                    repo.publishGoalsToCircle(circleId, uid, _uiState.value.personalGoals)
                } else {
                    repo.deletePublishedGoalsFromCircle(circleId, uid)
                }

                val sharesR = shareReviews == ShareMode.ALL || (shareReviews == ShareMode.SELECTED && shareReviewsWith.isNotEmpty())
                if (sharesR) {
                    repo.publishReviewsToCircle(circleId, uid, _uiState.value.personalReviews)
                } else {
                    repo.deletePublishedReviewsFromCircle(circleId, uid)
                }

                val sharesT = shareTasks == ShareMode.ALL || (shareTasks == ShareMode.SELECTED && shareTasksWith.isNotEmpty())
                if (sharesT) {
                    repo.publishTodosToCircle(circleId, uid, _uiState.value.personalTodos)
                } else {
                    repo.deletePublishedTodosFromCircle(circleId, uid)
                }

                val sharesS = shareSchedule != ScheduleShareMode.NONE &&
                    (shareScheduleAudience == ShareMode.ALL ||
                        (shareScheduleAudience == ShareMode.SELECTED && shareScheduleWith.isNotEmpty()))
                if (sharesS) {
                    repo.publishScheduleToCircle(circleId, uid, shareSchedule, _uiState.value.personalSchedule)
                } else {
                    repo.deletePublishedScheduleFromCircle(circleId, uid)
                }

                emitMessage("Sharing settings updated.")
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun setLeaderboardOptIn(circleId: String, optIn: Boolean) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.setLeaderboardOptIn(circleId, uid, optIn)
                emitMessage(
                    if (optIn) "You're now visible on this circle's leaderboard."
                    else "Hidden from this circle's leaderboard."
                )
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    // =========================================================================
    // PROMPT 3 ACTIONS: SCREEN TIME CONSENT, READ & CONDITIONAL PUBLISH/DELETE
    // =========================================================================

    fun refreshUsageAccessStatus() {
        val granted = ScreenTimeUsageReader.hasUsageAccess(getApplication())
        _uiState.update { it.copy(hasUsageAccess = granted) }
    }

    fun refreshScreenTimeFromDevice(silent: Boolean = false) {
        val uid = currentUid ?: return
        val hasAccess = ScreenTimeUsageReader.hasUsageAccess(getApplication())
        _uiState.update { it.copy(hasUsageAccess = hasAccess) }
        if (!hasAccess) {
            if (!silent) emitMessage("Enable Usage Access first to read today's screen time.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(refreshingUsage = true) }
            try {
                val record = withContext(Dispatchers.IO) {
                    ScreenTimeUsageReader.readTodayScreenTime(getApplication())
                }
                if (record != null) {
                    if (currentIsGuest) {
                        val updatedMap = guestStore.saveScreenTime(record)
                        _uiState.update { it.copy(personalScreenTimeByDate = updatedMap) }
                    } else {
                        repo.savePersonalScreenTime(uid, record)
                        _uiState.update {
                            it.copy(personalScreenTimeByDate = it.personalScreenTimeByDate + (record.date to record))
                        }
                        reconcileScreenTimePublishingForAllCircles()
                    }
                    if (!silent) emitMessage("Screen time refreshed privately.")
                }
            } catch (e: Exception) {
                if (!silent) emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            } finally {
                _uiState.update { it.copy(refreshingUsage = false) }
            }
        }
    }

    fun requestScreenTime(
        circleId: String,
        targetOwnerUid: String,
        targetOwnerName: String,
        shareMineToo: Boolean,
        myShareLevel: ScreenTimeLevel
    ) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.requestScreenTimeAccess(
                    circleId = circleId,
                    myUid = uid,
                    myName = currentDisplayName,
                    targetOwnerUid = targetOwnerUid,
                    targetOwnerName = targetOwnerName,
                    shareMineToo = shareMineToo,
                    myShareLevel = myShareLevel
                )
                emitMessage(
                    if (shareMineToo) {
                        "Requested $targetOwnerName's screen time and shared yours (${myShareLevel.shortLabel})."
                    } else {
                        "Screen time request sent to $targetOwnerName."
                    }
                )
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun updateScreenTimeGrant(
        circleId: String,
        grantId: String,
        status: ScreenTimeGrantStatus,
        level: ScreenTimeLevel
    ) {
        viewModelScope.launch {
            try {
                repo.respondToScreenTimeGrant(circleId, grantId, status, level)
                val msg = when (status) {
                    ScreenTimeGrantStatus.ACCEPTED -> "Sharing screen time (${level.shortLabel})."
                    ScreenTimeGrantStatus.DECLINED -> "Request declined."
                    ScreenTimeGrantStatus.PAUSED -> "Screen time sharing paused immediately."
                    ScreenTimeGrantStatus.REVOKED -> "Screen time access revoked immediately."
                    ScreenTimeGrantStatus.PENDING -> "Updated."
                }
                emitMessage(msg)
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    /**
     * Strictly enforces Prompt 3 publishing contract:
     * - Publish screen time ONLY while at least one ACCEPTED grant exists in the circle.
     * - Publish top apps ONLY while at least one ACCEPTED grant has TOTAL_AND_APPS.
     * - Delete published screen time immediately when 0 ACCEPTED grants remain!
     */
    private fun reconcileScreenTimePublishingForAllCircles() {
        _uiState.value.ownerGrantsByCircle.forEach { (cid, grants) ->
            reconcileScreenTimePublishing(cid, grants)
        }
    }

    private fun reconcileScreenTimePublishing(circleId: String, ownerGrants: List<ScreenTimeGrant>) {
        val uid = currentUid ?: return
        val accepted = ownerGrants.filter { it.grantStatus() == ScreenTimeGrantStatus.ACCEPTED }
        val wantsApps = accepted.any { it.grantLevel() == ScreenTimeLevel.TOTAL_AND_APPS }
        val todayRecord = _uiState.value.todayScreenTime

        viewModelScope.launch {
            if (accepted.isEmpty()) {
                repo.deleteAllPublishedScreenTimeFromCircle(circleId, uid)
            } else {
                if (todayRecord != null) {
                    repo.publishScreenTimeToCircle(circleId, uid, todayRecord, publishApps = wantsApps)
                }
                if (!wantsApps) {
                    repo.deletePublishedScreenTimeAppsFromCircle(circleId, uid)
                }
            }
        }
    }

    // =========================================================================
    // PROMPT 4 ACTIONS: DAY CHEERS (ONLY ON DAYS ALLOWED TO VIEW)
    // =========================================================================

    fun ensureObservingCheers(circleId: String, ownerUid: String, date: String) {
        val key = "$circleId:$ownerUid:$date"
        if (cheerJobs.containsKey(key)) return
        val mapKey = "$ownerUid:$date"
        cheerJobs[key] = viewModelScope.launch {
            repo.observeDayCheers(circleId, ownerUid, date).collect { cheers ->
                _uiState.update { s ->
                    s.copy(cheersByOwnerDate = s.cheersByOwnerDate + (mapKey to cheers))
                }
            }
        }
    }

    fun toggleDayCheer(circleId: String, ownerUid: String, date: String, emoji: String) {
        val uid = currentUid ?: return
        val mapKey = "$ownerUid:$date"
        val existingMine = _uiState.value.cheersByOwnerDate[mapKey]?.firstOrNull { it.cheererUid == uid }
        viewModelScope.launch {
            try {
                if (existingMine != null && existingMine.emoji == emoji) {
                    repo.removeDayCheer(circleId, ownerUid, date, uid)
                } else {
                    repo.sendDayCheer(circleId, ownerUid, date, uid, currentDisplayName, emoji)
                }
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    // =========================================================================
    // ACCOUNTABILITY PARTNER PRESET NUDGES & QUICK Q&A
    // =========================================================================

    fun sendPartnerNudge(
        circleId: String,
        recipientUid: String,
        recipientName: String,
        preset: PartnerNudgePreset
    ) {
        val uid = currentUid ?: return
        if (currentIsGuest) {
            emitMessage("Sign in with Google to nudge circle partners.")
            return
        }
        viewModelScope.launch {
            try {
                repo.sendPartnerInteraction(
                    circleId = circleId,
                    senderUid = uid,
                    senderName = currentDisplayName,
                    recipientUid = recipientUid,
                    recipientName = recipientName,
                    kind = PartnerInteractionKind.NUDGE,
                    templateId = preset.id,
                    promptText = "${preset.emoji} ${preset.message}"
                )
                emitMessage("Sent nudge to ${recipientName.split(" ").firstOrNull() ?: recipientName}.")
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun sendPartnerQuestion(
        circleId: String,
        recipientUid: String,
        recipientName: String,
        preset: PartnerQuestionPreset
    ) {
        val uid = currentUid ?: return
        if (currentIsGuest) {
            emitMessage("Sign in with Google to send quick check-ins.")
            return
        }
        viewModelScope.launch {
            try {
                repo.sendPartnerInteraction(
                    circleId = circleId,
                    senderUid = uid,
                    senderName = currentDisplayName,
                    recipientUid = recipientUid,
                    recipientName = recipientName,
                    kind = PartnerInteractionKind.QUESTION,
                    templateId = preset.id,
                    promptText = "${preset.emoji} ${preset.question}"
                )
                emitMessage("Asked ${recipientName.split(" ").firstOrNull() ?: recipientName}.")
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun replyToPartnerInteraction(interaction: PartnerInteraction, option: PartnerReplyOption) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.respondToPartnerInteraction(
                    circleId = interaction.circleId,
                    interaction = interaction,
                    recipientUid = uid,
                    replyCode = option.code,
                    replyText = option.label,
                    status = PartnerInteractionStatus.ANSWERED
                )
                emitMessage("Sent reply: ${option.label}")
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    fun dismissPartnerInteraction(interaction: PartnerInteraction) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                repo.respondToPartnerInteraction(
                    circleId = interaction.circleId,
                    interaction = interaction,
                    recipientUid = uid,
                    replyCode = "",
                    replyText = "",
                    status = PartnerInteractionStatus.DISMISSED
                )
            } catch (e: Exception) {
                emitMessage(FirestoreErrorHandler.friendlyMessage(e))
            }
        }
    }

    private fun emitMessage(msg: String) {
        _uiState.update { it.copy(message = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
