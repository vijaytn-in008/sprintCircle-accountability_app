package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.credentials.CredentialManager
import com.example.data.model.ScheduleShareMode
import com.example.data.model.ShareMode
import com.example.data.model.SprintDateUtils
import com.example.firebase.configureAppCheck
import com.example.ui.ai.AiHabitCreatorScreen
import com.example.ui.auth.SplashLoadingScreen
import com.example.ui.auth.WelcomeScreen
import com.example.ui.auth.launchGoogleSignIn
import com.example.ui.circle.CircleScreen
import com.example.ui.components.OfflineBanner
import com.example.ui.components.SprintCanvas
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintSurface
import com.example.ui.components.extractCircleMemberOptions
import com.example.ui.goals.GoalsScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.pdf.PdfImportReviewScreen
import com.example.ui.plan.PlanScreen
import com.example.ui.privacy.PrivacyCenterScreen
import com.example.ui.screentime.ScreenTimeScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.sprint.SprintScreen
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.SprintCircleTheme
import com.example.ui.today.TodayScreen
import com.example.ui.viewmodel.AuthStage
import com.example.ui.viewmodel.ExtendedFeaturesViewModel
import com.example.ui.viewmodel.SprintCircleViewModel

private enum class HomeTab(val label: String, val icon: ImageVector, val testTag: String) {
    TODAY("Today", Icons.Rounded.CheckCircle, "nav_tab_today"),
    PLAN("Plan", Icons.Rounded.Checklist, "nav_tab_plan"),
    GOALS("Goals", Icons.Rounded.Flag, "nav_tab_goals"),
    CIRCLES("Circles", Icons.Rounded.Groups, "nav_tab_circle"),
    PROFILE("Profile", Icons.Rounded.Person, "nav_tab_profile")
}

private enum class SecondaryScreen {
    SPRINT,
    SCREEN_TIME,
    PRIVACY_CENTER,
    IDENTITY,
    CIRCLE_CHAT
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase App Check first (before any Firebase.ai or Firestore calls)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val viewModel: SprintCircleViewModel = viewModel()
            val extViewModel: ExtendedFeaturesViewModel = viewModel()
            val phase2ViewModel: com.example.ui.viewmodel.Phase2ViewModel = viewModel()
            val chatViewModel: com.example.ui.viewmodel.ChatViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            SprintCircleTheme(
                themeMode = state.themeMode,
                accentStyle = state.accentStyle
            ) {
                SprintCircleAppRoot(
                    viewModel = viewModel,
                    extViewModel = extViewModel,
                    phase2ViewModel = phase2ViewModel,
                    chatViewModel = chatViewModel
                )
            }
        }
    }
}

@Composable
private fun SprintCircleAppRoot(
    viewModel: SprintCircleViewModel,
    extViewModel: ExtendedFeaturesViewModel,
    phase2ViewModel: com.example.ui.viewmodel.Phase2ViewModel = viewModel(),
    chatViewModel: com.example.ui.viewmodel.ChatViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extState by extViewModel.uiState.collectAsStateWithLifecycle()
    val phase2State by phase2ViewModel.uiState.collectAsStateWithLifecycle()
    val chatState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(HomeTab.TODAY) }
    var activeSecondary by rememberSaveable { mutableStateOf<SecondaryScreen?>(null) }
    var sprintInitialPeerUid by rememberSaveable { mutableStateOf<String?>(null) }
    var showAiCreatorDialog by rememberSaveable { mutableStateOf(false) }
    var showFindPeopleDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscoverDialog by rememberSaveable { mutableStateOf(false) }
    var showChatInboxDialog by rememberSaveable { mutableStateOf(false) }
    var showHelpBotDialog by rememberSaveable { mutableStateOf(false) }
    var skippedItemsLog by remember {
        mutableStateOf(com.example.ui.today.MissedItemsLogStore.read(context))
    }
    var showWhatsNewDialog by remember {
        mutableStateOf(com.example.ui.settings.WhatsNewPrefs.shouldShow(context))
    }
    var discoverySettingsCircle by remember { mutableStateOf<com.example.data.model.Circle?>(null) }

    LaunchedEffect(state.userProfile?.uid, state.isGuest) {
        phase2ViewModel.syncUser(state.userProfile?.uid, state.isGuest)
    }

    LaunchedEffect(state.userProfile?.uid, state.isGuest, state.circles, phase2State.blockedUids) {
        chatViewModel.syncUser(state.userProfile?.uid, state.isGuest, state.circles, phase2State.blockedUids)
    }

    LaunchedEffect(chatState.message) {
        val m = chatState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(m)
        chatViewModel.clearMessage()
    }

    LaunchedEffect(phase2State.message) {
        val m = phase2State.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(m)
        phase2ViewModel.clearMessage()
    }

    val openSprintAnalytics: (String?) -> Unit = { peerUid ->
        sprintInitialPeerUid = peerUid
        activeSecondary = SecondaryScreen.SPRINT
    }

    val connectGoogleFromGuest: () -> Unit = {
        launchGoogleSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onSuccess = { viewModel.clearAuthError() },
            onCancelled = { msg -> viewModel.showMessage(msg) },
            onError = { msg -> viewModel.showMessage(msg) }
        )
    }

    // Deep-link from reminder notification intent extras (IDs/tab name only)
    LaunchedEffect(Unit) {
        val openTab = (context as? ComponentActivity)?.intent?.getStringExtra(
            com.example.data.notifications.ReminderEngine.EXTRA_OPEN_TAB
        )
        when (openTab) {
            "PLAN" -> currentTab = HomeTab.PLAN
            "GOALS" -> currentTab = HomeTab.GOALS
            "TODAY" -> currentTab = HomeTab.TODAY
        }
        val openChatCid = (context as? ComponentActivity)?.intent?.getStringExtra(
            com.example.data.notifications.ChatNotificationHelper.EXTRA_OPEN_CIRCLE_CHAT_ID
        )
        if (!openChatCid.isNullOrBlank()) {
            state.circles.firstOrNull { it.id == openChatCid }?.let { c ->
                chatViewModel.openChat(c)
                activeSecondary = SecondaryScreen.CIRCLE_CHAT
            }
        }
    }

    // Drain any offline notification "Done" actions & keep AlarmManager window in sync
    LaunchedEffect(
        state.userProfile?.uid,
        state.activeHabits,
        state.myDays,
        extState.personalTodos,
        extState.personalSchedule,
        extState.personalGoals,
        state.reminderSettings
    ) {
        val uid = state.userProfile?.uid ?: return@LaunchedEffect
        val todayIso = SprintDateUtils.todayIso()
        val cache = com.example.data.notifications.ReminderCacheStore(context)
        val pending = cache.consumePendingDone()
        pending.forEach { p ->
            when (p.itemType) {
                com.example.data.model.ReminderItemType.HABIT -> {
                    val already = state.myDays[todayIso]?.doneHabitIds?.contains(p.itemId) == true
                    if (!already) viewModel.toggleHabitDone(p.itemId)
                }
                com.example.data.model.ReminderItemType.OVERDUE -> {
                    extViewModel.togglePersonalTodo(p.itemId, true)
                }
                com.example.data.model.ReminderItemType.ITEM -> {
                    if (p.itemId.startsWith("todo_")) {
                        extViewModel.togglePersonalTodo(p.itemId.removePrefix("todo_"), true)
                    }
                }
                else -> Unit
            }
        }
        val doneToday = state.myDays[todayIso]?.doneHabitIds?.toSet().orEmpty()
        val checkedIn = state.myDays[todayIso]?.let {
            it.dayRating != null || it.win.isNotBlank() || it.doneHabitIds.isNotEmpty()
        } == true
        if (com.example.AppConfig.ENABLE_ENHANCED_REMINDERS) {
            extViewModel.updateTodoAndScheduleReminders(
                reminderSettings = state.reminderSettings,
                habits = state.activeHabits,
                doneHabitIdsToday = doneToday,
                checkedInToday = checkedIn
            )
        }
    }

    // Keep ExtendedFeaturesViewModel synchronized with active user, guest flag, vault state, & circles
    LaunchedEffect(
        state.userProfile?.uid,
        state.userProfile?.displayName,
        state.circles,
        state.membersByCircle,
        state.activeCircle?.id,
        state.vaultReady,
        state.circleKeysVersion,
        state.isGuest
    ) {
        extViewModel.syncContext(
            uid = state.userProfile?.uid,
            displayName = state.userProfile?.displayName.orEmpty(),
            circles = state.circles,
            membersByCircle = state.membersByCircle,
            activeCircleId = state.activeCircle?.id,
            vaultReady = state.vaultReady,
            circleKeysVersion = state.circleKeysVersion,
            isGuest = state.isGuest
        )
    }

    // Re-check Usage Access permission and refresh today's screen time on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                extViewModel.refreshUsageAccessStatus()
                extViewModel.refreshScreenTimeFromDevice(silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Zero-permission system document picker for any tracker spreadsheet, document, PDF, or image
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.parseTrackerDocument(
                context = context,
                uri = uri,
                addToActiveSprint = state.activeSprint != null
            )
        }
    }

    val openPdfPicker: () -> Unit = {
        pdfPickerLauncher.launch(arrayOf("*/*"))
    }

    // Show snackbar messages emitted from either ViewModel
    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(extState.message) {
        val msg = extState.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            extViewModel.clearMessage()
        }
    }

    val circleMemberOptions = remember(state.userProfile?.uid, state.circles, state.membersByCircle) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isBlank()) emptyList() else extractCircleMemberOptions(uid, state.circles, state.membersByCircle)
    }

    // Full-screen AI import / habit creation review overlay
    val pendingImport = state.pendingPdfImport
    if (pendingImport != null) {
        PdfImportReviewScreen(
            draft = pendingImport,
            busy = state.busyAction,
            canAddToActiveSprint = state.activeSprint != null,
            activeSprintTitle = state.activeSprint?.title.orEmpty(),
            circleMemberOptions = circleMemberOptions,
            onUpdateDraft = viewModel::updatePendingPdfImport,
            onConfirmImport = {
                viewModel.confirmPdfImport {
                    if (state.userProfile?.onboardingCompleted != true) {
                        viewModel.completeOnboarding()
                    }
                    activeSecondary = null
                    currentTab = HomeTab.TODAY
                }
            },
            onCancel = viewModel::dismissPdfImport
        )
        return
    }

    if (showAiCreatorDialog) {
        AiHabitCreatorScreen(
            hasActiveSprint = state.activeSprint != null,
            activeSprintTitle = state.activeSprint?.title,
            busy = state.pdfImporting || state.busyAction,
            isOffline = state.isOffline,
            onDismiss = { showAiCreatorDialog = false },
            onGenerate = { textPrompt, audioBytes, addToActive ->
                showAiCreatorDialog = false
                viewModel.generateHabitsWithAi(
                    textPrompt = textPrompt,
                    audioBytes = audioBytes,
                    addToActiveSprint = addToActive
                )
            },
            onPickFile = openPdfPicker
        )
        return
    }

    // Import / AI error dialog
    state.pdfImportError?.let { errorMsg ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPdfImport,
            title = { Text("Couldn't finish") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(errorMsg)
                    Text(
                        text = "Tip: You can retry in Ask AI, pick another file, or add habits manually on the Today tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalSprintTokens.current.textSecondary
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        viewModel.dismissPdfImport()
                        showAiCreatorDialog = true
                    }) { Text("Ask AI") }
                    TextButton(onClick = {
                        viewModel.dismissPdfImport()
                        openPdfPicker()
                    }) { Text("Pick a file") }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPdfImport) { Text("Close") }
            }
        )
    }

    val pendingAppUpdate = state.availableAppUpdate
    if (pendingAppUpdate != null && (!state.appUpdateDismissed || pendingAppUpdate.forceUpdate)) {
        val safeUrl = pendingAppUpdate.apkUrl.takeIf { AppConfig.isSafeHttpsUrl(it) }
            ?: AppConfig.GITHUB_RELEASES_URL
        com.example.ui.settings.FullScreenUpdateScreen(
            updateInfo = pendingAppUpdate,
            onDownloadUpdate = {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                    context.startActivity(intent)
                }.onFailure {
                    viewModel.showMessage("Couldn't open the download link on this device.")
                }
            },
            onDismiss = viewModel::dismissAppUpdateDialog
        )
        return
    }

    when (state.authStage) {
        AuthStage.CHECKING -> {
            SplashLoadingScreen()
        }

        AuthStage.SIGNED_OUT -> {
            WelcomeScreen(
                isOffline = state.isOffline,
                onSignedIn = { viewModel.clearAuthError() },
                onContinueAsGuest = viewModel::continueAsGuest
            )
        }

        AuthStage.SIGNED_IN -> {
            val profile = state.userProfile
            if (profile == null) {
                SplashLoadingScreen("Loading your profile...")
            } else if (state.needsVaultPassphraseRestore) {
                VaultUnlockScreen(
                    displayName = profile.displayName,
                    hasRecoveryBackup = state.hasVaultRecoveryBackup,
                    busy = state.busyAction,
                    error = state.vaultError,
                    onRestoreFromGoogle = { viewModel.restoreKeyFromGoogle(context) },
                    onUnlockWithPassphrase = viewModel::restoreVaultWithPassphrase,
                    onImportRecoveryKey = { viewModel.importRecoveryKey(it) },
                    onStartFreshVault = viewModel::skipVaultRestoreAndStartFresh,
                    onSignOut = { viewModel.signOut(context) }
                )
            } else if (!profile.onboardingCompleted) {
                Box(modifier = Modifier.fillMaxSize()) {
                    OnboardingScreen(
                        userProfile = profile,
                        hasCircle = state.circles.isNotEmpty(),
                        busy = state.busyAction,
                        pdfImporting = state.pdfImporting,
                        isGuest = state.isGuest,
                        onSaveProfile = { name, color -> viewModel.saveProfile(name, color) },
                        onCreateCircle = { name, onDone ->
                            viewModel.createCircle(name) { onDone() }
                        },
                        onJoinCircle = { code, onDone ->
                            viewModel.joinCircleByCode(code) { onDone() }
                        },
                        onPickPdf = openPdfPicker,
                        onOpenAiCreator = { showAiCreatorDialog = true },
                        initialIdentity = extState.identity,
                        onSaveIdentity = extViewModel::saveIdentity,
                        onOpenFindPeople = { showFindPeopleDialog = true },
                        onFinishOnboarding = viewModel::completeOnboarding
                    )
                    if (showFindPeopleDialog) {
                        com.example.ui.visibility.FindPeopleDialog(
                            circleName = state.activeCircle?.name,
                            myHandle = profile.handle,
                            exactResult = phase2State.exactLookupResult,
                            exactPublicProfile = phase2State.exactLookupPublicProfile,
                            searchResults = phase2State.searchResults,
                            blockedUids = phase2State.blockedUids,
                            onSearch = phase2ViewModel::findPeople,
                            onInvitePerson = { rec ->
                                val c = state.activeCircle ?: return@FindPeopleDialog
                                val code = state.activeCircleInvites.firstOrNull { it.isActive() }?.code.orEmpty()
                                phase2ViewModel.sendDirectInvite(c.id, c.name, profile.uid, profile.displayName, rec.uid, code)
                            },
                            onToggleBlock = { targetUid, alreadyBlocked ->
                                if (alreadyBlocked) phase2ViewModel.unblockUser(profile.uid, targetUid)
                                else phase2ViewModel.blockUser(profile.uid, targetUid)
                            },
                            onReportPerson = { targetUid, reason ->
                                phase2ViewModel.submitReport(profile.uid, "PERSON", targetUid, reason)
                            },
                            onDismiss = { showFindPeopleDialog = false }
                        )
                    }
                    if (state.pdfImporting) {
                        AiParsingOverlay(label = state.aiParsingLabel)
                    }
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            } else {
                val useNavRail = LocalConfiguration.current.screenWidthDp >= 700
                val tokens = LocalSprintTokens.current
                val activeViewersAllCircles = remember(extState.ownerGrantsByCircle, state.circles) {
                    extState.activeViewersAcrossCircles(state.circles)
                }

                // Handle Android Back button cleanly when any Secondary Screen is open
                BackHandler(enabled = activeSecondary != null) {
                    activeSecondary = null
                }

                SprintCanvas {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useNavRail && activeSecondary == null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .windowInsetsPadding(
                                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.material3.Surface(
                                        color = tokens.surface.copy(alpha = 0.96f),
                                        shape = RoundedCornerShape(28.dp),
                                        shadowElevation = 14.dp,
                                        tonalElevation = 4.dp,
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            tokens.divider.copy(alpha = 0.9f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 460.dp)
                                            .height(64.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            val leftTabs = listOf(HomeTab.TODAY, HomeTab.PLAN)
                                            val rightTabs = listOf(HomeTab.CIRCLES, HomeTab.PROFILE)

                                            leftTabs.forEach { tab ->
                                                val selected = currentTab == tab
                                                val itemColor = if (selected) tokens.accent else tokens.textSecondary
                                                androidx.compose.material3.Surface(
                                                    color = if (selected) tokens.accentSubtle else Color.Transparent,
                                                    shape = RoundedCornerShape(20.dp),
                                                    onClick = {
                                                        if (!selected) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            currentTab = tab
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(50.dp)
                                                        .testTag(tab.testTag)
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = tab.icon,
                                                            contentDescription = tab.label,
                                                            tint = itemColor,
                                                            modifier = Modifier.height(21.dp)
                                                        )
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = tab.label,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                            color = itemColor
                                                        )
                                                    }
                                                }
                                            }

                                            // Elevated 5th Center AI Button (56dp circular button with soft glow)
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp)
                                                    .size(56.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                androidx.compose.material3.Surface(
                                                    color = tokens.accent,
                                                    shape = androidx.compose.foundation.shape.CircleShape,
                                                    shadowElevation = 10.dp,
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        showAiCreatorDialog = true
                                                    },
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .testTag("nav_center_ai_button")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.AutoAwesome,
                                                            contentDescription = "AI Assistant",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(26.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            rightTabs.forEach { tab ->
                                                val selected = currentTab == tab
                                                val itemColor = if (selected) tokens.accent else tokens.textSecondary
                                                androidx.compose.material3.Surface(
                                                    color = if (selected) tokens.accentSubtle else Color.Transparent,
                                                    shape = RoundedCornerShape(20.dp),
                                                    onClick = {
                                                        if (!selected) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            currentTab = tab
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(50.dp)
                                                        .testTag(tab.testTag)
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = tab.icon,
                                                            contentDescription = tab.label,
                                                            tint = itemColor,
                                                            modifier = Modifier.height(21.dp)
                                                        )
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = tab.label,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                            color = itemColor
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavRail) {
                                NavigationRail(containerColor = tokens.bgSecondary) {
                                    HomeTab.entries.forEach { tab ->
                                        val selected = activeSecondary == null && currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                activeSecondary = null
                                                currentTab = tab
                                            },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = tokens.accent,
                                                selectedTextColor = tokens.accent,
                                                indicatorColor = tokens.accentSubtle,
                                                unselectedIconColor = tokens.textSecondary,
                                                unselectedTextColor = tokens.textSecondary
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                OfflineBanner(isOffline = state.isOffline)

                                Box(modifier = Modifier.weight(1f)) {
                                    val routeKey = activeSecondary?.name ?: currentTab.name
                                    AnimatedContent(
                                        targetState = routeKey,
                                        transitionSpec = {
                                            fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                                        },
                                        label = "main_nav_transition"
                                    ) { _ ->
                                        when (activeSecondary) {
                                            SecondaryScreen.SPRINT -> SprintScreen(
                                                userProfile = profile,
                                                personalSprints = state.personalSprints,
                                                activeSprint = state.activeSprint,
                                                myActiveHabits = state.activeHabits,
                                                myDays = state.myDays,
                                                myStats = state.mySprintStats,
                                                circles = state.circles,
                                                activeCircle = state.activeCircle,
                                                activeCircleMembers = state.activeCircleMembers,
                                                myMemberInActiveCircle = state.myMemberInActiveCircle,
                                                peerBundles = state.activeCirclePeerBundles,
                                                activeCircleDefaultSprint = state.activeCircleDefaultSprint,
                                                cheersByOwnerDate = extState.cheersByOwnerDate,
                                                initialPeerUid = sprintInitialPeerUid,
                                                showBackButton = true,
                                                onBack = { activeSecondary = null },
                                                onObserveDayCheers = extViewModel::ensureObservingCheers,
                                                onToggleCheer = extViewModel::toggleDayCheer,
                                                onSelectSprint = viewModel::selectSprint,
                                                onCreateSprint = viewModel::createNewPersonalSprint,
                                                onDeleteSprint = viewModel::deletePersonalSprint,
                                                onToggleMyHabitOnDate = viewModel::toggleHabitDone,
                                                onSelectCircle = viewModel::selectCircle,
                                                onImportPdfClick = openPdfPicker,
                                                onOpenCircleTab = {
                                                    activeSecondary = null
                                                    currentTab = HomeTab.CIRCLES
                                                },
                                                onSendPartnerNudge = extViewModel::sendPartnerNudge,
                                                onSendPartnerQuestion = extViewModel::sendPartnerQuestion
                                            )

                                            SecondaryScreen.SCREEN_TIME -> ScreenTimeScreen(
                                                myUid = profile.uid,
                                                circles = state.circles,
                                                activeCircle = state.activeCircle,
                                                activeCircleMembers = state.activeCircleMembers,
                                                hasUsageAccess = extState.hasUsageAccess,
                                                refreshingUsage = extState.refreshingUsage,
                                                personalScreenTimeByDate = extState.personalScreenTimeByDate,
                                                activeViewersAllCircles = activeViewersAllCircles,
                                                ownerGrantsInActiveCircle = state.activeCircle?.let { extState.ownerGrantsByCircle[it.id] }.orEmpty(),
                                                viewerGrantsInActiveCircle = state.activeCircle?.let { extState.viewerGrantsByCircle[it.id] }.orEmpty(),
                                                peerSnapshots = extState.peerScreenTimeInActiveCircle,
                                                onBack = { activeSecondary = null },
                                                onSelectCircle = viewModel::selectCircle,
                                                onRefreshUsage = { extViewModel.refreshScreenTimeFromDevice(silent = false) },
                                                onRequestScreenTime = extViewModel::requestScreenTime,
                                                onUpdateGrant = extViewModel::updateScreenTimeGrant
                                            )

                                            SecondaryScreen.IDENTITY -> com.example.ui.identity.IdentityScreen(
                                                identity = extState.identity,
                                                pillarEvidence = extViewModel.computePillarEvidenceThisWeek(
                                                    habits = state.activeHabits,
                                                    daysByDate = state.myDays,
                                                    scheduleEvents = extState.personalSchedule
                                                ),
                                                weeklyReviews = extState.personalReviews.filter {
                                                    it.type() == com.example.data.model.GoalPeriodType.WEEKLY
                                                },
                                                thirtyDayStats = com.example.data.repository.IdentityAiDraftHelper.ThirtyDayStats(
                                                    activeHabitsCount = state.activeHabits.size,
                                                    completionPercent = state.mySprintStats.overallRatePercent,
                                                    streakDays = state.mySprintStats.currentStreak,
                                                    tasksDone = extState.personalTodos.count { it.done },
                                                    goalsCompleted = extState.personalGoals.count { it.effectiveProgress() >= 100 },
                                                    patternTags = extState.identity.patternTags
                                                ),
                                                isGuest = state.isGuest,
                                                onSaveIdentity = extViewModel::saveIdentity,
                                                onBack = { activeSecondary = null }
                                            )

                                            SecondaryScreen.PRIVACY_CENTER -> PrivacyCenterScreen(
                                                userProfile = profile,
                                                activeHabits = state.activeHabits,
                                                circles = state.circles,
                                                membersByCircle = state.membersByCircle,
                                                activeScreenTimeViewers = activeViewersAllCircles,
                                                ownerScreenTimeGrantsByCircle = extState.ownerGrantsByCircle,
                                                isGuest = state.isGuest,
                                                hasVaultBackup = state.hasVaultRecoveryBackup,
                                                hasGoogleKeyBackup = state.hasGoogleKeyBackup,
                                                busyVaultAction = state.busyAction,
                                                onBackupKeyToGoogle = { viewModel.backupKeyToGoogle(context) },
                                                onConnectGoogleAccount = connectGoogleFromGuest,
                                                onSaveVaultBackup = { viewModel.createVaultBackup(it) },
                                                onExportRecoveryKey = { viewModel.exportRecoveryKey() },
                                                onImportRecoveryKey = { viewModel.importRecoveryKey(it) },
                                                syncedLogsCount = state.myDays.size,
                                                syncedTodosCount = extState.personalTodos.size,
                                                syncedGoalsCount = extState.personalGoals.size,
                                                syncedScheduleCount = extState.personalSchedule.size,
                                                syncedReviewsCount = extState.personalReviews.size,
                                                onExportFullBackupJson = {
                                                    val root = org.json.JSONObject()
                                                    root.put("exportedAt", com.example.data.model.SprintDateUtils.todayIso())
                                                    root.put("profile", profile.displayName)
                                                    root.put("activeSprint", state.activeSprint?.title.orEmpty())
                                                    root.put("habits", org.json.JSONArray().apply {
                                                        state.activeHabits.forEach { h ->
                                                            put(org.json.JSONObject()
                                                                .put("id", h.id)
                                                                .put("name", h.name)
                                                                .put("type", h.type)
                                                                .put("category", h.category)
                                                                .put("repeatType", h.repeatType)
                                                                .put("repeatDays", org.json.JSONArray(h.repeatDays))
                                                                .put("target", h.target)
                                                                .put("identity", h.identity)
                                                                .put("privacy", h.privacy))
                                                        }
                                                    })
                                                    root.put("days", org.json.JSONArray().apply {
                                                        state.myDays.values.forEach { d ->
                                                            put(org.json.JSONObject()
                                                                .put("date", d.date)
                                                                .put("doneHabitIds", org.json.JSONArray(d.doneHabitIds))
                                                                .put("moodTag", d.moodTag)
                                                                .put("focusMinutes", d.focusMinutes ?: org.json.JSONObject.NULL)
                                                                .put("sleepHours", d.sleepHours ?: org.json.JSONObject.NULL)
                                                                .put("freshness", d.freshness ?: org.json.JSONObject.NULL)
                                                                .put("dayRating", d.dayRating ?: org.json.JSONObject.NULL)
                                                                .put("win", d.win)
                                                                .put("blocker", d.blocker)
                                                                .put("tomorrowFocus", d.tomorrowFocus))
                                                        }
                                                    })
                                                    root.put("todos", org.json.JSONArray().apply {
                                                        extState.personalTodos.forEach { t ->
                                                            put(org.json.JSONObject()
                                                                .put("id", t.id)
                                                                .put("title", t.title)
                                                                .put("dueDate", t.dueDate ?: org.json.JSONObject.NULL)
                                                                .put("done", t.done)
                                                                .put("category", t.category)
                                                                .put("linkedGoalId", t.linkedGoalId)
                                                                .put("repeatType", t.repeatType)
                                                                .put("repeatDays", org.json.JSONArray(t.repeatDays)))
                                                        }
                                                    })
                                                    root.put("goals", org.json.JSONArray().apply {
                                                        extState.personalGoals.forEach { g ->
                                                            put(org.json.JSONObject()
                                                                .put("id", g.id)
                                                                .put("title", g.title)
                                                                .put("category", g.category)
                                                                .put("periodType", g.periodType)
                                                                .put("periodKey", g.periodKey)
                                                                .put("progress", g.effectiveProgress())
                                                                .put("dueDate", g.dueDate ?: org.json.JSONObject.NULL)
                                                                .put("actionStep", g.actionStep))
                                                        }
                                                    })
                                                    root.put("scheduleEvents", org.json.JSONArray().apply {
                                                        extState.personalSchedule.forEach { e ->
                                                            put(org.json.JSONObject()
                                                                .put("id", e.id)
                                                                .put("title", e.title)
                                                                .put("date", e.date)
                                                                .put("startMinute", e.startMinute)
                                                                .put("endMinute", e.endMinute)
                                                                .put("category", e.category)
                                                                .put("linkedTodoId", e.linkedTodoId)
                                                                .put("linkedGoalId", e.linkedGoalId)
                                                                .put("repeatType", e.repeatType)
                                                                .put("repeatDays", org.json.JSONArray(e.repeatDays)))
                                                        }
                                                    })
                                                    root.put("reviews", org.json.JSONArray().apply {
                                                        extState.personalReviews.forEach { r ->
                                                            put(org.json.JSONObject()
                                                                .put("periodType", r.periodType)
                                                                .put("periodKey", r.periodKey)
                                                                .put("energyScore", r.energyScore ?: org.json.JSONObject.NULL)
                                                                .put("wins", r.wins)
                                                                .put("misses", r.misses)
                                                                .put("lesson", r.lesson)
                                                                .put("nextFocus", r.nextFocus))
                                                        }
                                                    })
                                                    root.toString(2)
                                                },
                                                onBack = { activeSecondary = null },
                                                onSetHabitPrivacy = viewModel::setHabitPrivacy,
                                                onUpdateCircleSharing = viewModel::updateCircleSharing,
                                                onUpdateScreenTimeGrant = extViewModel::updateScreenTimeGrant,
                                                identitySharing = phase2State.identitySharing,
                                                onSaveIdentitySharing = { next ->
                                                    val trend = extState.personalReviews
                                                        .filter { it.type() == com.example.data.model.GoalPeriodType.WEEKLY && it.identityAlignmentScore != null }
                                                        .sortedBy { it.periodKey }
                                                        .mapNotNull { it.identityAlignmentScore }
                                                    val ev = extViewModel.computePillarEvidenceThisWeek(state.activeHabits, state.myDays, extState.personalSchedule)
                                                    phase2ViewModel.saveIdentitySharing(
                                                        uid = profile.uid,
                                                        displayName = profile.displayName,
                                                        avatarColor = profile.avatarColor,
                                                        handle = profile.handle,
                                                        identity = extState.identity,
                                                        settings = next,
                                                        alignmentTrend = trend,
                                                        pillarEvidence = ev,
                                                        joinedCircleIds = state.circles.map { it.id }
                                                    )
                                                },
                                                onUnpublishPublicIdentity = { phase2ViewModel.unpublishPublicIdentity(profile.uid) }
                                            )

                                            SecondaryScreen.CIRCLE_CHAT -> {
                                                val chatCircle = chatState.openCircle
                                                if (chatCircle != null) {
                                                    com.example.ui.chat.CircleChatScreen(
                                                        circle = chatCircle,
                                                        members = state.membersByCircle[chatCircle.id].orEmpty(),
                                                        myUid = profile.uid,
                                                        isAdminOrOwner = chatCircle.isAdminOrOwner(profile.uid),
                                                        messages = chatState.messages,
                                                        blockedUids = phase2State.blockedUids,
                                                        loading = chatState.loading,
                                                        loadingOlder = chatState.loadingOlder,
                                                        hasMore = chatState.hasMore,
                                                        isOffline = chatState.isOffline,
                                                        sending = chatState.sending,
                                                        isMuted = chatCircle.id in chatState.meta.mutedCircleIds,
                                                        searchQuery = chatState.searchQuery,
                                                        replyTarget = chatState.replyTarget,
                                                        onBack = {
                                                            chatViewModel.closeChat()
                                                            activeSecondary = null
                                                        },
                                                        onToggleMute = {
                                                            chatViewModel.setCircleMuted(
                                                                chatCircle.id,
                                                                chatCircle.id !in chatState.meta.mutedCircleIds
                                                            )
                                                        },
                                                        onSearchQueryChange = chatViewModel::setSearchQuery,
                                                        onLoadOlder = chatViewModel::loadOlder,
                                                        onSendText = chatViewModel::sendText,
                                                        onSendNudge = chatViewModel::sendNudge,
                                                        onSendQuestion = chatViewModel::sendQuestion,
                                                        onSendQuestionReply = chatViewModel::sendQuestionReply,
                                                        onSendCheer = chatViewModel::sendCheer,
                                                        onSendShare = chatViewModel::sendShare,
                                                        onSetReplyTarget = chatViewModel::setReplyTarget,
                                                        onToggleReaction = chatViewModel::toggleReaction,
                                                        onDeleteMessage = chatViewModel::deleteMessage,
                                                        onBlockSender = { targetUid ->
                                                            phase2ViewModel.blockUser(profile.uid, targetUid)
                                                        },
                                                        onReportMessage = { targetUid, reason ->
                                                            phase2ViewModel.submitReport(profile.uid, "PERSON", targetUid, reason)
                                                        }
                                                    )
                                                }
                                            }

                                            null -> when (currentTab) {
                                                HomeTab.TODAY -> TodayScreen(
                                                    userProfile = profile,
                                                    activeSprint = state.activeSprint,
                                                    selectedDate = state.selectedDate,
                                                    activeHabits = state.activeHabits,
                                                    myDays = state.myDays,
                                                    stats = state.mySprintStats,
                                                    circlesCount = state.circles.size,
                                                    firstRunHintDismissed = state.firstRunHintDismissed,
                                                    partnerHintName = state.lastImportedPartnerHint,
                                                    onSelectDate = viewModel::selectDate,
                                                    onToggleHabit = { habitId -> viewModel.toggleHabitDone(habitId) },
                                                    onQuickAddHabit = viewModel::addHabit,
                                                    onUpdateHabit = viewModel::updateHabit,
                                                    onSetHabitPrivacy = viewModel::setHabitPrivacy,
                                                    onArchiveHabit = { habitId -> viewModel.archiveHabit(habitId, true) },
                                                    onDeleteHabit = viewModel::deleteHabit,
                                                    onSaveReflection = { f, r, w, mood, focusMins, sleepHrs, blocker, tomorrow ->
                                                        viewModel.saveDayReflection(f, r, w, mood, focusMins, sleepHrs, blocker, tomorrow)
                                                    },
                                                    onDismissFirstRunHint = viewModel::dismissFirstRunHint,
                                                    onDismissPartnerHint = viewModel::dismissPartnerHint,
                                                    onGoToCircleInvite = { currentTab = HomeTab.CIRCLES },
                                                    onImportPdfClick = openPdfPicker,
                                                    onOpenAiCreator = { showAiCreatorDialog = true },
                                                    onOpenSprintAnalytics = { openSprintAnalytics(null) },
                                                    onOpenScreenTime = { activeSecondary = SecondaryScreen.SCREEN_TIME },
                                                    onOpenProfile = { currentTab = HomeTab.PROFILE },
                                                    circleMemberOptions = circleMemberOptions,
                                                    incomingInteractions = extState.allIncomingActiveInteractions,
                                                    circleNameById = state.circles.associate { it.id to it.name },
                                                    goalsDueSoon = extState.personalGoals.filter {
                                                        it.isInReminderWindow(SprintDateUtils.todayIso())
                                                    },
                                                    onReplyInteraction = extViewModel::replyToPartnerInteraction,
                                                    onDismissInteraction = extViewModel::dismissPartnerInteraction,
                                                    onOpenGoals = { currentTab = HomeTab.GOALS },
                                                    showIdentityPromptCard = extState.identityLoaded &&
                                                        !extState.identity.hasAnyIdentity() &&
                                                        !extState.identity.todayCardDismissed,
                                                    onOpenIdentity = { activeSecondary = SecondaryScreen.IDENTITY },
                                                    onDismissIdentityCard = extViewModel::dismissTodayIdentityCard,
                                                    identityPillars = extState.identity.pillars,
                                                    goalsForLinking = extState.personalGoals,
                                                    onUpdateHabitExtras = viewModel::updateHabitExtras,
                                                    onSaveDailyNote = viewModel::saveDayNote,
                                                    onConvertNoteToHabit = { title ->
                                                        viewModel.addHabit(
                                                            name = title,
                                                            type = com.example.data.model.HabitType.TO_PURSUE,
                                                            identity = "",
                                                            target = "",
                                                            privacy = com.example.data.model.HabitPrivacy.PRIVATE
                                                        )
                                                        viewModel.showMessage("Added habit: $title")
                                                    },
                                                    onConvertNoteToGoal = { title ->
                                                        extViewModel.addGoal(
                                                            title = title,
                                                            periodType = com.example.data.model.GoalPeriodType.WEEKLY,
                                                            periodKey = com.example.data.model.PeriodUtils.currentWeekKey()
                                                        )
                                                        viewModel.showMessage("Added weekly goal: $title")
                                                    },
                                                    onConvertNoteToTask = { title ->
                                                        extViewModel.addPersonalTodo(
                                                            title = title,
                                                            dueDate = state.selectedDate
                                                        )
                                                        viewModel.showMessage("Added task: $title")
                                                    },
                                                    onOpenHelpBot = { showHelpBotDialog = true },
                                                    onSetDayExcluded = { excluded, reason ->
                                                        viewModel.setDayExcluded(excluded, reason)
                                                    },
                                                    overdueTodos = extState.personalTodos.filter {
                                                        !it.done && !it.dueDate.isNullOrBlank() && it.dueDate < SprintDateUtils.todayIso()
                                                    },
                                                    stalledGoals = extState.personalGoals.filter {
                                                        it.progress < 100 && (it.progress == 0 || it.isInReminderWindow(SprintDateUtils.todayIso()))
                                                    },
                                                    skippedItemsLog = skippedItemsLog,
                                                    onMarkOverdueTodoDone = { id ->
                                                        extViewModel.togglePersonalTodo(id, true)
                                                    },
                                                    onSnoozeOverdueTodoTomorrow = { todo ->
                                                        val tomorrow = java.time.LocalDate.now().plusDays(1).toString()
                                                        extViewModel.updatePersonalTodo(
                                                            todoId = todo.id,
                                                            title = todo.title,
                                                            dueDate = tomorrow,
                                                            visibleToCircle = todo.visibleToCircle,
                                                            category = todo.category,
                                                            linkedGoalId = todo.linkedGoalId,
                                                            repeatType = todo.repeatType,
                                                            repeatDays = todo.repeatDays
                                                        )
                                                        viewModel.showMessage("Moved to tomorrow: ${todo.title}")
                                                    },
                                                    onSkipMissedWithReason = { id, kind, title, reason ->
                                                        com.example.ui.today.MissedItemsLogStore.recordSkip(context, id, kind, title, reason)
                                                        skippedItemsLog = com.example.ui.today.MissedItemsLogStore.read(context)
                                                        viewModel.showMessage("Saved skip reason for $title")
                                                    },
                                                    aiSheetOpen = showAiCreatorDialog
                                                )

                                                HomeTab.PLAN -> PlanScreen(
                                                    userProfile = profile,
                                                    circles = state.circles,
                                                    activeCircle = state.activeCircle,
                                                    membersByCircle = state.membersByCircle,
                                                    personalTodos = extState.personalTodos,
                                                    circleTodosByCircle = extState.circleTodosByCircle,
                                                    peerTodosInActiveCircle = extState.peerTodosInActiveCircle,
                                                    personalGoals = extState.personalGoals,
                                                    personalSchedule = extState.personalSchedule,
                                                    peerScheduleInActiveCircle = extState.peerScheduleInActiveCircle,
                                                    onSelectCircle = viewModel::selectCircle,
                                                    onAddPersonalTodo = extViewModel::addPersonalTodo,
                                                    onUpdatePersonalTodo = extViewModel::updatePersonalTodo,
                                                    onTogglePersonalTodo = extViewModel::togglePersonalTodo,
                                                    onSetPersonalTodoVisibleToCircle = extViewModel::setPersonalTodoVisibleToCircle,
                                                    onDeletePersonalTodo = extViewModel::deletePersonalTodo,
                                                    onAddCircleTodo = extViewModel::addCircleTodo,
                                                    onUpdateCircleTodo = extViewModel::updateCircleTodo,
                                                    onToggleCircleTodo = extViewModel::toggleCircleTodo,
                                                    onDeleteCircleTodo = extViewModel::deleteCircleTodo,
                                                    onAddScheduleEvent = extViewModel::addScheduleEvent,
                                                    onUpdateScheduleEvent = extViewModel::updateScheduleEvent,
                                                    onDeleteScheduleEvent = extViewModel::deleteScheduleEvent,
                                                    onUpdateTasksSharing = { cid, tasksMode, tasksWith ->
                                                        val myMem = state.membersByCircle[cid]?.firstOrNull { it.memberUid() == profile.uid }
                                                        extViewModel.updateExtendedSharing(
                                                            circleId = cid,
                                                            shareGoals = myMem?.goalsShareMode() ?: ShareMode.NONE,
                                                            shareGoalsWith = myMem?.shareGoalsWith.orEmpty(),
                                                            shareReviews = myMem?.reviewsShareMode() ?: ShareMode.NONE,
                                                            shareReviewsWith = myMem?.shareReviewsWith.orEmpty(),
                                                            shareTasks = tasksMode,
                                                            shareTasksWith = tasksWith,
                                                            shareSchedule = myMem?.scheduleShareMode() ?: ScheduleShareMode.NONE,
                                                            shareScheduleAudience = myMem?.scheduleAudienceMode() ?: ShareMode.NONE,
                                                            shareScheduleWith = myMem?.shareScheduleWith.orEmpty()
                                                        )
                                                    },
                                                    onUpdateScheduleSharing = { cid, mode, audience, withUids ->
                                                        val myMem = state.membersByCircle[cid]?.firstOrNull { it.memberUid() == profile.uid }
                                                        extViewModel.updateExtendedSharing(
                                                            circleId = cid,
                                                            shareGoals = myMem?.goalsShareMode() ?: ShareMode.NONE,
                                                            shareGoalsWith = myMem?.shareGoalsWith.orEmpty(),
                                                            shareReviews = myMem?.reviewsShareMode() ?: ShareMode.NONE,
                                                            shareReviewsWith = myMem?.shareReviewsWith.orEmpty(),
                                                            shareTasks = myMem?.tasksShareMode() ?: ShareMode.NONE,
                                                            shareTasksWith = myMem?.shareTasksWith.orEmpty(),
                                                            shareSchedule = mode,
                                                            shareScheduleAudience = audience,
                                                            shareScheduleWith = withUids
                                                        )
                                                    },
                                                    onSendPartnerNudge = extViewModel::sendPartnerNudge,
                                                    onSendPartnerQuestion = extViewModel::sendPartnerQuestion
                                                )

                                                HomeTab.GOALS -> GoalsScreen(
                                                    userProfile = profile,
                                                    circles = state.circles,
                                                    activeCircle = state.activeCircle,
                                                    activeCircleMembers = state.activeCircleMembers,
                                                    personalGoals = extState.personalGoals,
                                                    personalReviews = extState.personalReviews,
                                                    personalTodos = extState.personalTodos,
                                                    personalSchedule = extState.personalSchedule,
                                                    peerGoalsInActiveCircle = extState.peerGoalsInActiveCircle,
                                                    peerReviewsInActiveCircle = extState.peerReviewsInActiveCircle,
                                                    onSelectCircle = viewModel::selectCircle,
                                                    onAddGoal = extViewModel::addGoal,
                                                    onUpdateGoal = extViewModel::updateGoal,
                                                    onToggleGoalMilestone = extViewModel::toggleGoalMilestone,
                                                    onUpdateGoalProgress = extViewModel::updateGoalProgress,
                                                    onDeleteGoal = extViewModel::deleteGoal,
                                                    onQuickCheer = extViewModel::toggleDayCheer,
                                                    onScheduleTimeForGoal = { title, date, startMin, endMin, notes, category, linkedTodoId, linkedGoalId ->
                                                        extViewModel.addScheduleEvent(
                                                            title = title,
                                                            date = date,
                                                            startMinute = startMin,
                                                            endMinute = endMin,
                                                            notes = notes,
                                                            category = category,
                                                            linkedTodoId = linkedTodoId,
                                                            linkedGoalId = linkedGoalId
                                                        )
                                                    },
                                                    onSavePeriodReview = extViewModel::savePeriodReview,
                                                    onSavePeriodReviewWithAlignment = { pt, pk, w, m, nf, es, l, align ->
                                                        extViewModel.savePeriodReview(pt, pk, w, m, nf, es, l, align)
                                                    },
                                                    personalHabits = state.activeHabits,
                                                    desiredIdentityStatement = extState.identity.desiredStatement,
                                                    identityPillars = extState.identity.pillars,
                                                    onOpenIdentity = { activeSecondary = SecondaryScreen.IDENTITY },
                                                    onAddLongTermGoal = extViewModel::addLongTermGoal,
                                                    onUpdateGoalsAndReviewsSharing = { cid, gm, gw, rm, rw ->
                                                        val myMem = state.membersByCircle[cid]?.firstOrNull { it.memberUid() == profile.uid }
                                                        extViewModel.updateExtendedSharing(
                                                            circleId = cid,
                                                            shareGoals = gm,
                                                            shareGoalsWith = gw,
                                                            shareReviews = rm,
                                                            shareReviewsWith = rw,
                                                            shareTasks = myMem?.tasksShareMode() ?: ShareMode.NONE,
                                                            shareTasksWith = myMem?.shareTasksWith.orEmpty(),
                                                            shareSchedule = myMem?.scheduleShareMode() ?: ScheduleShareMode.NONE,
                                                            shareScheduleAudience = myMem?.scheduleAudienceMode() ?: ShareMode.NONE,
                                                            shareScheduleWith = myMem?.shareScheduleWith.orEmpty()
                                                        )
                                                    }
                                                )

                                                HomeTab.CIRCLES -> CircleScreen(
                                                    userProfile = profile,
                                                    circles = state.circles,
                                                    activeCircle = state.activeCircle,
                                                    members = state.activeCircleMembers,
                                                    membersByCircle = state.membersByCircle,
                                                    peerSummariesByCircle = state.peerSummariesByCircle,
                                                    activeCircleTodos = state.activeCircle?.let { extState.circleTodosByCircle[it.id] }.orEmpty(),
                                                    myMember = state.myMemberInActiveCircle,
                                                    myStats = state.mySprintStats,
                                                    peerBundles = state.activeCirclePeerBundles,
                                                    joinRequests = state.activeCircleJoinRequests,
                                                    invites = state.activeCircleInvites,
                                                    busy = state.busyAction,
                                                    hasUsageAccess = extState.hasUsageAccess,
                                                    refreshingUsage = extState.refreshingUsage,
                                                    todayScreenTime = extState.todayScreenTime,
                                                    activeViewersAllCircles = activeViewersAllCircles,
                                                    ownerGrantsInActiveCircle = state.activeCircle?.let { extState.ownerGrantsByCircle[it.id] }.orEmpty(),
                                                    viewerGrantsInActiveCircle = state.activeCircle?.let { extState.viewerGrantsByCircle[it.id] }.orEmpty(),
                                                    peerScreenTimeSnapshots = extState.peerScreenTimeInActiveCircle,
                                                    onRefreshUsage = { extViewModel.refreshScreenTimeFromDevice(silent = false) },
                                                    onRequestScreenTime = extViewModel::requestScreenTime,
                                                    onUpdateScreenTimeGrant = extViewModel::updateScreenTimeGrant,
                                                    onToggleCircleTodo = extViewModel::toggleCircleTodo,
                                                    onOpenMemberSprint = { peerUid -> openSprintAnalytics(peerUid) },
                                                    onOpenScreenTime = { activeSecondary = SecondaryScreen.SCREEN_TIME },
                                                    onOpenPrivacyCenter = { activeSecondary = SecondaryScreen.PRIVACY_CENTER },
                                                    onSetLeaderboardOptIn = extViewModel::setLeaderboardOptIn,
                                                    onSelectCircle = viewModel::selectCircle,
                                                    onCreateCircle = { name -> viewModel.createCircle(name) },
                                                    onJoinCircle = { code -> viewModel.joinCircleByCode(code) },
                                                    onUpdateSharing = viewModel::updateCircleSharing,
                                                    onCreateInvite = viewModel::createInvite,
                                                    onRevokeInvite = viewModel::revokeInvite,
                                                    onUpdateCircleSettings = viewModel::updateCircleSettings,
                                                    onApproveJoinRequest = viewModel::approveJoinRequest,
                                                    onDeclineJoinRequest = viewModel::declineJoinRequest,
                                                    onPromoteToAdmin = viewModel::promoteToAdmin,
                                                    onDemoteAdmin = viewModel::demoteAdmin,
                                                    onTransferOwnership = viewModel::transferOwnership,
                                                    onRemoveMember = viewModel::removeMember,
                                                    onLeaveCircle = viewModel::leaveCircle,
                                                    onDeleteCircle = viewModel::deleteCircleAsOwner,
                                                    onShowMessage = viewModel::showMessage,
                                                    activeCircleDefaultSprint = state.activeCircleDefaultSprint,
                                                    onSaveCircleDefaultSprint = viewModel::saveCircleDefaultSprint,
                                                    onClearCircleDefaultSprint = viewModel::clearCircleDefaultSprint,
                                                    onApplyCircleDefaultSprint = { tpl ->
                                                        viewModel.applyCircleDefaultSprint(tpl)
                                                        currentTab = HomeTab.TODAY
                                                    },
                                                    isKeyExchangePending = state.activeCircle?.id?.let { it in state.missingKeyCircleIds } == true,
                                                    onRetryKeySync = viewModel::retryCircleKeySync,
                                                    latestReleaseUrl = state.latestReleaseUrl,
                                                    isGuest = state.isGuest,
                                                    onConnectGoogleAccount = connectGoogleFromGuest,
                                                    incomingInteractions = state.activeCircle?.let { extState.incomingInteractionsByCircle[it.id] }.orEmpty(),
                                                    sentInteractionsInActiveCircle = state.activeCircle?.let { extState.sentInteractionsByCircle[it.id] }.orEmpty(),
                                                    onSendPartnerNudge = extViewModel::sendPartnerNudge,
                                                    onSendPartnerQuestion = extViewModel::sendPartnerQuestion,
                                                    onReplyInteraction = extViewModel::replyToPartnerInteraction,
                                                    onDismissInteraction = extViewModel::dismissPartnerInteraction,
                                                    onQuickCheer = extViewModel::toggleDayCheer,
                                                    incomingCircleInvites = phase2State.incomingInvites,
                                                    onAcceptDirectInvite = { inv ->
                                                        if (inv.inviteCode.isNotBlank()) {
                                                            viewModel.joinCircleByCode(inv.inviteCode)
                                                        } else {
                                                            viewModel.showMessage("Ask ${inv.fromName} for the 6-character code for ${inv.circleName}.")
                                                        }
                                                        phase2ViewModel.declineDirectInvite(profile.uid, inv.id)
                                                    },
                                                    onDeclineDirectInvite = { inv -> phase2ViewModel.declineDirectInvite(profile.uid, inv.id) },
                                                    onOpenFindPeople = { showFindPeopleDialog = true },
                                                    onOpenDiscoverCircles = { showDiscoverDialog = true },
                                                    onOpenCircleDiscoverySettings = { c -> discoverySettingsCircle = c },
                                                    unreadChatCircleIds = chatState.unreadCircleIds,
                                                    onOpenCircleChat = { c ->
                                                        chatViewModel.openChat(c)
                                                        activeSecondary = SecondaryScreen.CIRCLE_CHAT
                                                    },
                                                    onOpenChatInbox = {
                                                        chatViewModel.refreshUnreadStates(state.circles.map { it.id })
                                                        showChatInboxDialog = true
                                                    }
                                                )

                                                HomeTab.PROFILE -> SettingsScreen(
                                                    userProfile = profile,
                                                    activeHabits = state.activeHabits,
                                                    circles = state.circles,
                                                    membersByCircle = state.membersByCircle,
                                                    themeMode = state.themeMode,
                                                    accentStyle = state.accentStyle,
                                                    myStats = state.mySprintStats,
                                                    hasUsageAccess = extState.hasUsageAccess,
                                                    todayScreenTime = extState.todayScreenTime,
                                                    reminderSettings = state.reminderSettings,
                                                    activeScreenTimeViewers = activeViewersAllCircles,
                                                    ownerScreenTimeGrantsByCircle = extState.ownerGrantsByCircle,
                                                    busy = state.busyAction,
                                                    showBackButton = false,
                                                    onOpenSprintAnalytics = { openSprintAnalytics(null) },
                                                    onOpenScreenTime = { activeSecondary = SecondaryScreen.SCREEN_TIME },
                                                    onOpenPrivacyCenter = { activeSecondary = SecondaryScreen.PRIVACY_CENTER },
                                                    onOpenIdentity = { activeSecondary = SecondaryScreen.IDENTITY },
                                                    identitySummary = extState.identity.desiredStatement,
                                                    onUpdateReminderSettings = viewModel::updateReminderSettings,
                                                    onSendTestNotification = viewModel::sendTestNotification,
                                                    onSetAccountVisibility = { vis ->
                                                        phase2ViewModel.setAccountVisibility(profile.uid, profile.handle, vis, profile.displayName, profile.avatarColor)
                                                    },
                                                    onClaimHandle = { h ->
                                                        phase2ViewModel.claimOrChangeHandle(
                                                            uid = profile.uid,
                                                            oldHandle = profile.handle,
                                                            newHandle = h,
                                                            visibility = com.example.data.model.AccountVisibility.fromRaw(profile.accountVisibility),
                                                            displayName = profile.displayName,
                                                            avatarColor = profile.avatarColor
                                                        )
                                                    },
                                                    onSaveProfile = { name, color -> viewModel.saveProfile(name, color) },
                                                    onSetHabitPrivacy = viewModel::setHabitPrivacy,
                                                    onUpdateCircleSharing = viewModel::updateCircleSharing,
                                                    onUpdateScreenTimeGrant = extViewModel::updateScreenTimeGrant,
                                                    onUpdateDailyReminder = viewModel::updateDailyReminder,
                                                    onUpdatePeerCompletionAlerts = viewModel::updatePeerCompletionAlerts,
                                                    chatNotificationsEnabled = chatState.meta.notificationsEnabled,
                                                    onToggleChatNotifications = chatViewModel::setNotificationsEnabled,
                                                    onSetThemeMode = viewModel::setThemeMode,
                                                    onSetAccentStyle = viewModel::setAccentStyle,
                                                    onImportPdf = openPdfPicker,
                                                    onOpenAiCreator = { showAiCreatorDialog = true },
                                                    isGuest = state.isGuest,
                                                    availableAppUpdate = state.availableAppUpdate,
                                                    checkingAppUpdate = state.checkingAppUpdate,
                                                    onCheckForUpdates = { viewModel.checkForAppUpdate(manual = true) },
                                                    onOpenHelpBot = { showHelpBotDialog = true },
                                                    onConnectGoogleAccount = connectGoogleFromGuest,
                                                    onExitGuestMode = viewModel::exitGuestMode,
                                                    onSignOut = { viewModel.signOut(context) },
                                                    onDeleteAccountAndData = { transfers ->
                                                        viewModel.deleteAccountAndData(context, transfers)
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Floating busy overlay when AI is reading a file or prompt
                                    if (state.pdfImporting) {
                                        AiParsingOverlay(label = state.aiParsingLabel)
                                    }

                                    if (showWhatsNewDialog) {
                                        com.example.ui.settings.WhatsNewDialog(
                                            needsIdentitySetup = extState.identityLoaded && !extState.identity.hasAnyIdentity(),
                                            onSetupIdentity = {
                                                com.example.ui.settings.WhatsNewPrefs.markSeen(context)
                                                showWhatsNewDialog = false
                                                activeSecondary = SecondaryScreen.IDENTITY
                                            },
                                            onDismiss = {
                                                com.example.ui.settings.WhatsNewPrefs.markSeen(context)
                                                showWhatsNewDialog = false
                                            }
                                        )
                                    }

                                    if (showHelpBotDialog) {
                                        com.example.ui.help.LocalHelpBotDialog(
                                            onDismiss = { showHelpBotDialog = false }
                                        )
                                    }

                                    if (showChatInboxDialog) {
                                        com.example.ui.chat.ChatInboxDialog(
                                            circles = state.circles,
                                            unreadCircleIds = chatState.unreadCircleIds,
                                            mutedCircleIds = chatState.meta.mutedCircleIds,
                                            messageRequests = phase2State.messageRequests,
                                            onRespondRequest = { fromUid, accept ->
                                                phase2ViewModel.respondMessageRequest(profile.uid, fromUid, accept)
                                            },
                                            onBlockRequestSender = { fromUid ->
                                                phase2ViewModel.blockUser(profile.uid, fromUid)
                                                phase2ViewModel.respondMessageRequest(profile.uid, fromUid, false)
                                            },
                                            onDismiss = { showChatInboxDialog = false },
                                            onOpenCircleChat = { c ->
                                                chatViewModel.openChat(c)
                                                activeSecondary = SecondaryScreen.CIRCLE_CHAT
                                            }
                                        )
                                    }

                                    if (showFindPeopleDialog) {
                                        com.example.ui.visibility.FindPeopleDialog(
                                            circleName = state.activeCircle?.name,
                                            myHandle = profile.handle,
                                            exactResult = phase2State.exactLookupResult,
                                            exactPublicProfile = phase2State.exactLookupPublicProfile,
                                            searchResults = phase2State.searchResults,
                                            blockedUids = phase2State.blockedUids,
                                            friends = phase2State.friends,
                                            onSearch = phase2ViewModel::findPeople,
                                            onInvitePerson = { rec ->
                                                val c = state.activeCircle ?: return@FindPeopleDialog
                                                val code = state.activeCircleInvites.firstOrNull { it.isActive() }?.code.orEmpty()
                                                phase2ViewModel.sendDirectInvite(c.id, c.name, profile.uid, profile.displayName, rec.uid, code)
                                            },
                                            onToggleFriend = { rec, isFriend ->
                                                if (isFriend) phase2ViewModel.removeFriend(profile.uid, rec.uid)
                                                else phase2ViewModel.addFriend(profile.uid, rec.uid, rec.displayName, rec.handle, rec.avatarColor)
                                            },
                                            onSendMessageRequest = { toUid, _, _, text ->
                                                phase2ViewModel.sendMessageRequest(toUid, profile.uid, profile.displayName, profile.handle, text)
                                            },
                                            onToggleBlock = { targetUid, alreadyBlocked ->
                                                if (alreadyBlocked) phase2ViewModel.unblockUser(profile.uid, targetUid)
                                                else phase2ViewModel.blockUser(profile.uid, targetUid)
                                            },
                                            onReportPerson = { targetUid, reason ->
                                                phase2ViewModel.submitReport(profile.uid, "PERSON", targetUid, reason)
                                            },
                                            onDismiss = { showFindPeopleDialog = false }
                                        )
                                    }

                                    if (showDiscoverDialog) {
                                        com.example.ui.visibility.DiscoverCirclesDialog(
                                            entries = phase2State.directoryEntries,
                                            loading = phase2State.directoryLoading,
                                            hasMore = phase2State.directoryHasMore,
                                            onRefresh = phase2ViewModel::loadDirectoryFirstPage,
                                            onLoadMore = phase2ViewModel::loadDirectoryNextPage,
                                            onJoinOpen = { entry ->
                                                viewModel.showMessage("Open circle '${entry.name}': ask an admin for the join code. Sharing defaults to None.")
                                            },
                                            onRequestApproval = { entry, note ->
                                                val suffix = if (note.isNotBlank()) " Note saved locally." else ""
                                                viewModel.showMessage("Request pending for '${entry.name}'.$suffix Ask an owner for a circle code to complete approval.")
                                            },
                                            onReportCircle = { cid, reason ->
                                                phase2ViewModel.submitReport(profile.uid, "CIRCLE", cid, reason)
                                            },
                                            onDismiss = { showDiscoverDialog = false }
                                        )
                                    }

                                    discoverySettingsCircle?.let { targetCircle ->
                                        LaunchedEffect(targetCircle.id) {
                                            phase2ViewModel.loadCircleDirectoryEntry(targetCircle.id)
                                        }
                                        val existingDir = phase2State.currentDirectoryEntry?.takeIf { it.circleId == targetCircle.id }
                                        com.example.ui.visibility.CircleDiscoverySettingsDialog(
                                            circleName = targetCircle.name,
                                            initialListed = existingDir != null,
                                            initialMode = existingDir?.mode() ?: com.example.data.model.CircleJoinMode.INVITE_ONLY,
                                            initialDescription = existingDir?.description.orEmpty(),
                                            initialCategories = existingDir?.categories.orEmpty(),
                                            onDismiss = { discoverySettingsCircle = null },
                                            onSave = { listed, mode, desc, cats ->
                                                val activeSprint = state.activeSprint
                                                val window = activeSprint?.let { "${it.startDate} – ${it.endDate}" }.orEmpty()
                                                val members = state.membersByCircle[targetCircle.id].orEmpty()
                                                val summaries = state.peerSummariesByCircle[targetCircle.id].orEmpty().values
                                                val avgStreak = if (summaries.isNotEmpty()) {
                                                    summaries.map { it.currentStreak }.average().toInt()
                                                } else 0
                                                phase2ViewModel.publishCircleDirectory(
                                                    circleId = targetCircle.id,
                                                    listed = listed,
                                                    name = targetCircle.name,
                                                    description = desc,
                                                    categories = cats,
                                                    joinMode = mode,
                                                    memberCount = targetCircle.memberUids.size.coerceAtLeast(1),
                                                    activeMembersCount = members.size.coerceAtLeast(targetCircle.memberUids.size),
                                                    sprintWindow = window,
                                                    avgStreakDays = avgStreak
                                                )
                                                discoverySettingsCircle = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiParsingOverlay(label: String) {
    val tokens = LocalSprintTokens.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        SprintSurface(
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = tokens.accent)
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(top = 14.dp)
                )
                Text(
                    text = "Only this prompt or file is processed via Firebase AI Logic. You'll review every habit before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun VaultUnlockScreen(
    displayName: String,
    hasRecoveryBackup: Boolean,
    busy: Boolean,
    error: String?,
    onRestoreFromGoogle: () -> Unit,
    onUnlockWithPassphrase: (String) -> Unit,
    onImportRecoveryKey: (String) -> Unit,
    onStartFreshVault: () -> Unit,
    onSignOut: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    var passphrase by remember { mutableStateOf("") }
    var recoveryKey by remember { mutableStateOf("") }
    var showManualCode by remember { mutableStateOf(false) }
    var confirmFresh by remember { mutableStateOf(false) }

    SprintCanvas {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            SprintSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = tokens.accent
                        )
                        Column {
                            Text(
                                text = "Restore Your Encrypted Backup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (displayName.isNotBlank()) "Signed in as $displayName" else "End-to-end encrypted",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    Text(
                        text = "Your SprintCircle data is encrypted end-to-end. Restore automatically from your Google Password Manager or enter your Backup PIN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )

                    if (!error.isNullOrBlank()) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.danger
                        )
                    }

                    Button(
                        onClick = onRestoreFromGoogle,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_unlock_google_pm_button")
                    ) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(if (busy) "Restoring…" else "Restore from Google")
                    }

                    if (hasRecoveryBackup) {
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text("Backup PIN or passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_unlock_passphrase_input")
                        )
                        OutlinedButton(
                            onClick = { onUnlockWithPassphrase(passphrase) },
                            enabled = !busy && passphrase.length >= 6,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_unlock_passphrase_button")
                        ) {
                            Text(if (busy) "Unlocking…" else "Unlock with Backup PIN / passphrase")
                        }
                    }

                    TextButton(
                        onClick = { showManualCode = !showManualCode },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = if (showManualCode) "Hide manual backup code" else "Advanced: Paste manual backup code",
                            color = tokens.textSecondary
                        )
                    }

                    if (showManualCode) {
                        OutlinedTextField(
                            value = recoveryKey,
                            onValueChange = { recoveryKey = it.trim() },
                            label = { Text("Paste SCKEY1:... backup code") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_unlock_recovery_key_input")
                        )
                        OutlinedButton(
                            onClick = { onImportRecoveryKey(recoveryKey) },
                            enabled = !busy && recoveryKey.startsWith("SCKEY1:"),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_unlock_recovery_key_button")
                        ) {
                            Text("Restore with backup code")
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    SprintDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { confirmFresh = true },
                            enabled = !busy
                        ) {
                            Text("Start fresh on this device", color = tokens.danger)
                        }
                        TextButton(
                            onClick = onSignOut,
                            enabled = !busy
                        ) {
                            Text("Sign out", color = tokens.textSecondary)
                        }
                    }
                }
            }
        }
    }

    if (confirmFresh) {
        AlertDialog(
            onDismissRequest = { confirmFresh = false },
            title = { Text("Start fresh on this device?") },
            text = {
                Text("Without your Google backup or Backup PIN, older encrypted records remain unreadable because SprintCircle never holds your key. Continue with a fresh encryption key on this device?")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmFresh = false
                    onStartFreshVault()
                }) { Text("Start fresh", color = tokens.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFresh = false }) { Text("Cancel") }
            }
        )
    }
}
