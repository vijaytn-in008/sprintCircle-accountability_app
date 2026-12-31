package com.example.ui.circle

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.FilterChip
import com.example.AppConfig
import com.example.data.model.Circle
import com.example.data.model.CircleDefaultSprint
import com.example.data.model.CircleInvite
import com.example.data.model.CircleMember
import com.example.data.model.CircleOverviewRanking
import com.example.data.model.CircleRole
import com.example.data.model.CircleTodo
import com.example.data.model.DefaultSprintHabitTemplate
import com.example.data.model.HabitType
import com.example.data.model.JoinRequest
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PartnerInteraction
import com.example.data.model.PartnerInteractionStatus
import com.example.data.model.PartnerNudgePreset
import com.example.data.model.PartnerQuestionPreset
import com.example.data.model.PartnerReplyOption
import com.example.data.model.PeerPublishedBundle
import com.example.data.model.PeerScreenTimeSnapshot
import com.example.data.model.PersonalScreenTime
import com.example.data.model.PublishedSummary
import com.example.data.model.ScreenTimeGrant
import com.example.data.model.ScreenTimeGrantStatus
import com.example.data.model.ScreenTimeLevel
import com.example.data.model.ShareMode
import com.example.data.model.SharingEvaluator
import com.example.data.model.SprintStats
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.IncomingPartnerInteractionsCard
import com.example.ui.components.PartnerInteractionSheet
import com.example.ui.components.QuickCheerReactionRow
import com.example.ui.components.SprintAvatarStack
import com.example.ui.components.SprintCheckControl
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintEmptyState
import com.example.ui.components.SprintPrimaryButton
import com.example.ui.components.SprintSecondaryButton
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintSegmentedControl
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.onboarding.MutualSharingSetupCard
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ActiveScreenTimeViewer
import kotlin.math.roundToInt

private enum class CircleHubMode(val label: String) {
    OVERVIEW("Overview"),
    DETAIL("Active Circle")
}

private enum class CircleDetailTab(val label: String) {
    FEED("Pulse"),
    MEMBERS("Members"),
    MANAGE("Manage")
}

@Composable
fun CircleScreen(
    userProfile: UserProfile,
    circles: List<Circle>,
    activeCircle: Circle?,
    members: List<CircleMember>,
    membersByCircle: Map<String, List<CircleMember>> = emptyMap(),
    peerSummariesByCircle: Map<String, Map<String, PublishedSummary>> = emptyMap(),
    activeCircleTodos: List<CircleTodo> = emptyList(),
    myMember: CircleMember?,
    myStats: SprintStats,
    peerBundles: Map<String, PeerPublishedBundle>,
    joinRequests: List<JoinRequest>,
    invites: List<CircleInvite>,
    busy: Boolean,
    // Prompt 3 Screen Time props (kept for compatibility + badges)
    hasUsageAccess: Boolean = false,
    refreshingUsage: Boolean = false,
    todayScreenTime: PersonalScreenTime? = null,
    activeViewersAllCircles: List<ActiveScreenTimeViewer> = emptyList(),
    ownerGrantsInActiveCircle: List<ScreenTimeGrant> = emptyList(),
    viewerGrantsInActiveCircle: List<ScreenTimeGrant> = emptyList(),
    peerScreenTimeSnapshots: Map<String, PeerScreenTimeSnapshot> = emptyMap(),
    onRefreshUsage: () -> Unit = {},
    onRequestScreenTime: (circleId: String, targetUid: String, targetName: String, shareMineToo: Boolean, myLevel: ScreenTimeLevel) -> Unit = { _, _, _, _, _ -> },
    onUpdateScreenTimeGrant: (circleId: String, grantId: String, status: ScreenTimeGrantStatus, level: ScreenTimeLevel) -> Unit = { _, _, _, _ -> },
    onToggleCircleTodo: (circleId: String, todoId: String, done: Boolean) -> Unit = { _, _, _ -> },
    onOpenMemberSprint: (peerUid: String?) -> Unit = {},
    onOpenScreenTime: () -> Unit = {},
    onOpenPrivacyCenter: () -> Unit = {},
    // Prompt 4 Leaderboard opt-in
    onSetLeaderboardOptIn: (circleId: String, optIn: Boolean) -> Unit = { _, _ -> },
    onSelectCircle: (String) -> Unit,
    onCreateCircle: (String) -> Unit,
    onJoinCircle: (String) -> Unit,
    onUpdateSharing: (
        circleId: String,
        shareProgress: ShareMode,
        shareProgressWith: List<String>,
        shareReflections: ShareMode,
        shareReflectionsWith: List<String>
    ) -> Unit,
    onCreateInvite: (circleId: String, maxUses: Int) -> Unit,
    onRevokeInvite: (circleId: String, code: String) -> Unit,
    onUpdateCircleSettings: (circleId: String, name: String, requireApproval: Boolean) -> Unit,
    onApproveJoinRequest: (circleId: String, request: JoinRequest) -> Unit,
    onDeclineJoinRequest: (circleId: String, requestUid: String) -> Unit,
    onPromoteToAdmin: (circleId: String, uid: String, name: String) -> Unit,
    onDemoteAdmin: (circleId: String, uid: String, name: String) -> Unit,
    onTransferOwnership: (circleId: String, newOwnerUid: String, name: String) -> Unit,
    onRemoveMember: (circleId: String, uid: String, name: String) -> Unit,
    onLeaveCircle: (circleId: String) -> Unit,
    onDeleteCircle: (circleId: String) -> Unit,
    onShowMessage: (String) -> Unit,
    activeCircleDefaultSprint: CircleDefaultSprint? = null,
    onSaveCircleDefaultSprint: (circleId: String, title: String, sprintType: String, durationDays: Int, habits: List<DefaultSprintHabitTemplate>) -> Unit = { _, _, _, _, _ -> },
    onClearCircleDefaultSprint: (circleId: String) -> Unit = {},
    onApplyCircleDefaultSprint: (CircleDefaultSprint) -> Unit = {},
    isKeyExchangePending: Boolean = false,
    onRetryKeySync: (circleId: String) -> Unit = {},
    latestReleaseUrl: String? = null,
    isGuest: Boolean = false,
    onConnectGoogleAccount: () -> Unit = {},
    incomingInteractions: List<PartnerInteraction> = emptyList(),
    sentInteractionsInActiveCircle: List<PartnerInteraction> = emptyList(),
    onSendPartnerNudge: (circleId: String, recipientUid: String, recipientName: String, preset: PartnerNudgePreset) -> Unit = { _, _, _, _ -> },
    onSendPartnerQuestion: (circleId: String, recipientUid: String, recipientName: String, preset: PartnerQuestionPreset) -> Unit = { _, _, _, _ -> },
    onReplyInteraction: (PartnerInteraction, PartnerReplyOption) -> Unit = { _, _ -> },
    onDismissInteraction: (PartnerInteraction) -> Unit = {},
    onQuickCheer: (circleId: String, ownerUid: String, date: String, emoji: String) -> Unit = { _, _, _, _ -> },
    incomingCircleInvites: List<com.example.data.model.DirectCircleInvite> = emptyList(),
    onAcceptDirectInvite: (com.example.data.model.DirectCircleInvite) -> Unit = {},
    onDeclineDirectInvite: (com.example.data.model.DirectCircleInvite) -> Unit = {},
    onOpenFindPeople: () -> Unit = {},
    onOpenDiscoverCircles: () -> Unit = {},
    onOpenCircleDiscoverySettings: (Circle) -> Unit = {},
    unreadChatCircleIds: Set<String> = emptySet(),
    onOpenCircleChat: (Circle) -> Unit = {},
    onOpenChatInbox: () -> Unit = {}
) {
    val tokens = LocalSprintTokens.current
    val context = LocalContext.current

    if (isGuest) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            SprintSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = tokens.accentSubtle,
                        shape = CircleShape,
                        modifier = Modifier.size(58.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "Circles",
                                tint = tokens.accent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Text(
                        text = "Circles require a Google Account",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "You're currently tracking solo as a Guest on this device. Connect your Google Account to create or join accountability circles — all of your Guest habits, check-ins, and plans will sync & encrypt automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    SprintPrimaryButton(
                        text = "Continue with Google",
                        icon = Icons.AutoMirrored.Rounded.Login,
                        enabled = !busy,
                        onClick = onConnectGoogleAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("circle_guest_connect_google_button")
                    )
                }
            }
        }
        return
    }

    var hubMode by rememberSaveable {
        mutableStateOf(if (circles.size > 1) CircleHubMode.OVERVIEW else CircleHubMode.DETAIL)
    }
    var detailTab by rememberSaveable(activeCircle?.id) { mutableStateOf(CircleDetailTab.FEED) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showSharingEditor by remember(activeCircle?.id) { mutableStateOf(false) }
    var interactionTarget by remember { mutableStateOf<CircleMember?>(null) }
    var showMultiUseInviteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDefaultSprintDialog by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmTransferMember by remember { mutableStateOf<CircleMember?>(null) }
    var confirmRemoveMember by remember { mutableStateOf<CircleMember?>(null) }

    val otherMembers = remember(members, userProfile.uid) {
        members.filter { it.memberUid() != userProfile.uid }
    }
    val isOwner = activeCircle?.ownerUid == userProfile.uid
    val isAdminOrOwner = activeCircle?.isAdminOrOwner(userProfile.uid) == true
    val activeInvites = remember(invites) { invites.filter { it.isActive() } }
    val pendingScreenTimeRequestsCount = remember(ownerGrantsInActiveCircle) {
        ownerGrantsInActiveCircle.count { it.grantStatus() == ScreenTimeGrantStatus.PENDING }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean Top Header + Join/Create Buttons
            item(key = "circles_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Circles",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "${circles.size}/${AppConfig.MAX_JOINED_CIRCLES} joined · mutual accountability",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (com.example.AppConfig.ENABLE_CIRCLE_CHAT) {
                                Surface(
                                    color = tokens.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, tokens.divider),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("circle_chat_inbox_button")
                                        .clickable { onOpenChatInbox() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Forum,
                                            contentDescription = "Circle chat inbox",
                                            tint = tokens.textPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (unreadChatCircleIds.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 8.dp, end = 8.dp)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.accent)
                                            )
                                        }
                                    }
                                }
                            }
                            Surface(
                                color = tokens.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, tokens.divider),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("circle_join_new_button")
                                    .clickable { showJoinDialog = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.GroupAdd,
                                        contentDescription = "Join circle with code",
                                        tint = tokens.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                color = tokens.accent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("circle_create_new_button")
                                    .clickable { showCreateDialog = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Create new circle",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (circles.isNotEmpty()) {
                        SprintSegmentedControl(
                            options = CircleHubMode.entries,
                            selected = hubMode,
                            labelFor = { mode ->
                                if (mode == CircleHubMode.DETAIL && activeCircle != null) {
                                    activeCircle.name
                                } else mode.label
                            },
                            onSelect = { hubMode = it }
                        )
                    }

                    // Phase 2: Find People / Discover Circles / Discovery settings
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (com.example.AppConfig.ENABLE_DIRECT_INVITES) {
                            OutlinedButton(
                                onClick = onOpenFindPeople,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Find people", maxLines = 1, softWrap = false)
                            }
                        }
                        if (com.example.AppConfig.ENABLE_CIRCLE_DISCOVERY) {
                            OutlinedButton(
                                onClick = onOpenDiscoverCircles,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Discover", maxLines = 1, softWrap = false)
                            }
                        }
                        val c = activeCircle
                        if (com.example.AppConfig.ENABLE_CIRCLE_DISCOVERY && c != null && myMember?.circleRole() in listOf(CircleRole.OWNER, CircleRole.ADMIN)) {
                            OutlinedButton(onClick = { onOpenCircleDiscoverySettings(c) }) {
                                Text("List", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    if (incomingCircleInvites.isNotEmpty()) {
                        com.example.ui.visibility.DirectInvitesInboxCard(
                            invites = incomingCircleInvites,
                            onAccept = onAcceptDirectInvite,
                            onDecline = onDeclineDirectInvite
                        )
                    }
                }
            }

            if (isKeyExchangePending && activeCircle != null && hubMode == CircleHubMode.DETAIL) {
                item(key = "e2ee_key_exchange_banner") {
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = tokens.accent
                            )
                            Text(
                                text = "Exchanging end-to-end encryption keys with your circle. Shared progress unlocks automatically as soon as an active member syncs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onRetryKeySync(activeCircle.id) },
                                enabled = !busy,
                                modifier = Modifier.testTag("circle_retry_key_sync_button")
                            ) {
                                Text("Sync")
                            }
                        }
                    }
                }
            }

            // Empty State
            if (circles.isEmpty() || activeCircle == null) {
                item(key = "no_circles_empty") {
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        SprintEmptyState(
                            icon = Icons.Rounded.Groups,
                            title = "Accountability works better together",
                            subtitle = "Create up to ${AppConfig.MAX_CREATED_CIRCLES} circles or join with a 6-character code. Your habits stay private unless you choose to share.",
                            actionLabel = "Create a circle",
                            onAction = { showCreateDialog = true }
                        )
                        Spacer(Modifier.height(8.dp))
                        SprintSecondaryButton(
                            text = "Join with invite code",
                            icon = Icons.Rounded.GroupAdd,
                            onClick = { showJoinDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else if (hubMode == CircleHubMode.OVERVIEW) {
                // OVERVIEW / COMPARISON MODE
                item(key = "circles_overview_ranking") {
                    val rankedCircles = remember(circles, membersByCircle, peerSummariesByCircle, myStats.weekAveragePercent, userProfile.uid) {
                        val unsorted = circles.map { circle ->
                            val cMembers = membersByCircle[circle.id].orEmpty()
                            val totalCount = cMembers.size.coerceAtLeast(circle.memberUids.size).coerceAtLeast(1)
                            val me = cMembers.firstOrNull { it.memberUid() == userProfile.uid }
                            val visibleRates = mutableListOf(myStats.weekAveragePercent)
                            if (me != null) {
                                cMembers.filter { it.memberUid() != userProfile.uid }.forEach { peer ->
                                    if (SharingEvaluator.evaluateProgress(me, peer).canView) {
                                        val summary = peerSummariesByCircle[circle.id]?.get(peer.memberUid())
                                        if (summary != null) {
                                            visibleRates += summary.weekAveragePercent
                                        }
                                    }
                                }
                            }
                            val avg = if (visibleRates.isNotEmpty()) visibleRates.average().roundToInt() else 0
                            CircleOverviewRanking(
                                circle = circle,
                                weekAveragePercent = avg,
                                includedMembersCount = visibleRates.size,
                                totalMembersCount = totalCount,
                                rank = 1
                            )
                        }.sortedByDescending { it.weekAveragePercent }

                        unsorted.mapIndexed { index, item -> item.copy(rank = index + 1) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SprintSectionHeader(
                            title = "My Circles This Week",
                            trailingText = "Ranked by avg"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rankedCircles.forEach { item ->
                                val cMembers = membersByCircle[item.circle.id].orEmpty()
                                val avatarTriples = remember(cMembers) {
                                    cMembers.map { Triple(it.displayName, it.avatarColor, it.photoUrl) }
                                }
                                val isSelected = item.circle.id == activeCircle.id

                                SprintSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("circle_overview_card_${item.circle.id}"),
                                    onClick = {
                                        onSelectCircle(item.circle.id)
                                        hubMode = CircleHubMode.DETAIL
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                color = if (item.rank == 1) tokens.accentSubtle else tokens.surfaceVariant,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "#${item.rank}",
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontFamily = MonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (item.rank == 1) tokens.accent else tokens.textPrimary
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = item.circle.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tokens.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "based on ${item.includedMembersCount} of ${item.totalMembersCount} members",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${item.weekAveragePercent}%",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSelected) tokens.accent else tokens.textPrimary
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(tokens.surfaceVariant)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction = (item.weekAveragePercent / 100f).coerceIn(0f, 1f))
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(if (item.weekAveragePercent >= 80) tokens.success else tokens.accent)
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        if (avatarTriples.isNotEmpty()) {
                                            SprintAvatarStack(members = avatarTriples, maxVisible = 5, avatarSize = 28.dp)
                                        } else {
                                            Text(
                                                text = "${item.totalMembersCount} members",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textSecondary
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (com.example.AppConfig.ENABLE_CIRCLE_CHAT) {
                                                val hasUnread = item.circle.id in unreadChatCircleIds
                                                Box {
                                                    IconButton(
                                                        onClick = { onOpenCircleChat(item.circle) },
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .testTag("circle_chat_icon_${item.circle.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Forum,
                                                            contentDescription = "Open ${item.circle.name} chat",
                                                            tint = if (hasUnread) tokens.accent else tokens.textSecondary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    if (hasUnread) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(4.dp)
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(tokens.accent)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "Your week ${myStats.weekAveragePercent}%",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = tokens.textSecondary
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ACTIVE CIRCLE DETAIL MODE
                if (circles.size > 1) {
                    item(key = "active_circle_chips") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(circles, key = { it.id }) { circle ->
                                val selected = circle.id == activeCircle.id
                                Surface(
                                    color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) tokens.accent else tokens.divider
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .testTag("circle_chip_${circle.id}")
                                        .clickable { onSelectCircle(circle.id) }
                                ) {
                                    Text(
                                        text = circle.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (myMember != null && (!myMember.sharingConfigured || showSharingEditor)) {
                    item(key = "circle_sharing_gate") {
                        MutualSharingSetupCard(
                            circleName = activeCircle.name,
                            myMember = myMember,
                            otherMembers = otherMembers,
                            isFirstTimeGate = !myMember.sharingConfigured,
                            onSaveSharing = { progMode, progWith, reflMode, reflWith ->
                                onUpdateSharing(activeCircle.id, progMode, progWith, reflMode, reflWith)
                                showSharingEditor = false
                            },
                            onCancel = if (myMember.sharingConfigured) {
                                { showSharingEditor = false }
                            } else null
                        )
                    }
                } else {
                    // Sub-navigation: Pulse | Members | Manage
                    item(key = "circle_detail_subtabs") {
                        SprintSegmentedControl(
                            options = CircleDetailTab.entries,
                            selected = detailTab,
                            labelFor = { tab ->
                                if (tab == CircleDetailTab.MANAGE && joinRequests.isNotEmpty() && isAdminOrOwner) {
                                    "${tab.label} (${joinRequests.size})"
                                } else tab.label
                            },
                            onSelect = { detailTab = it }
                        )
                    }

                    when (detailTab) {
                        CircleDetailTab.FEED -> {
                            // 1. My Sharing Bar
                            if (myMember != null) {
                                item(key = "my_sharing_summary") {
                                    SprintSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                        onClick = { showSharingEditor = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                color = tokens.successSubtle,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Shield,
                                                        contentDescription = null,
                                                        tint = tokens.success,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "My sharing in ${activeCircle.name}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.textPrimary
                                                )
                                                Text(
                                                    text = "Progress: ${myMember.progressShareMode().shortLabel} · Reflections: ${myMember.reflectionsShareMode().shortLabel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                            if (com.example.AppConfig.ENABLE_CIRCLE_CHAT) {
                                                Box {
                                                    IconButton(
                                                        onClick = { onOpenCircleChat(activeCircle) },
                                                        modifier = Modifier.testTag("circle_detail_chat_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Forum,
                                                            contentDescription = "Open circle chat",
                                                            tint = if (activeCircle.id in unreadChatCircleIds) tokens.accent else tokens.textPrimary
                                                        )
                                                    }
                                                    if (activeCircle.id in unreadChatCircleIds) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(8.dp)
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(tokens.accent)
                                                        )
                                                    }
                                                }
                                            }
                                            TextButton(
                                                onClick = { showSharingEditor = true },
                                                modifier = Modifier.testTag("circle_edit_sharing_button")
                                            ) {
                                                Text("Edit", color = tokens.accent)
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Quick Contextual Shortcuts: Sprint Analytics + Screen Time + Privacy
                            if (incomingInteractions.isNotEmpty()) {
                                item(key = "circle_incoming_interactions") {
                                    IncomingPartnerInteractionsCard(
                                        interactions = incomingInteractions,
                                        circleNameById = mapOf(activeCircle.id to activeCircle.name),
                                        onReply = onReplyInteraction,
                                        onDismiss = onDismissInteraction
                                    )
                                }
                            }

                            if (sentInteractionsInActiveCircle.isNotEmpty()) {
                                item(key = "circle_sent_interactions") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SprintSectionHeader(
                                            title = "Recent Nudges & Q&As",
                                            trailingText = "${sentInteractionsInActiveCircle.size} sent"
                                        )
                                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                sentInteractionsInActiveCircle.take(4).forEachIndexed { idx, sent ->
                                                    val replied = sent.status == PartnerInteractionStatus.ANSWERED.name
                                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        Text(
                                                            text = "To ${sent.recipientName}: ${sent.promptText}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = tokens.textPrimary
                                                        )
                                                        Text(
                                                            text = when {
                                                                replied && sent.replyText.isNotBlank() ->
                                                                    "Reply: \"${sent.replyText}\""
                                                                sent.status == PartnerInteractionStatus.DISMISSED.name ->
                                                                    "Acknowledged"
                                                                else -> "Waiting for response"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (replied) tokens.success else tokens.textSecondary
                                                        )
                                                    }
                                                    if (idx < sentInteractionsInActiveCircle.take(4).lastIndex) {
                                                        SprintDivider()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (isAdminOrOwner && members.size <= 1) {
                                item(key = "pulse_invite_solo_banner") {
                                    val firstInvite = activeInvites.firstOrNull()
                                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.GroupAdd,
                                                contentDescription = null,
                                                tint = tokens.accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Invite your accountability partner",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tokens.textPrimary
                                                )
                                                Text(
                                                    text = if (firstInvite != null) {
                                                        "Code: ${firstInvite.code} · Shares GitHub APK link + join steps."
                                                    } else {
                                                        "Generate an invite code to share the APK link and join steps."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        if (firstInvite != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                SprintPrimaryButton(
                                                    text = "Share APK & Code",
                                                    icon = Icons.Rounded.Share,
                                                    onClick = {
                                                        shareInviteMessage(
                                                            context,
                                                            activeCircle.name,
                                                            firstInvite.code,
                                                            latestReleaseUrl
                                                        )
                                                    },
                                                    modifier = Modifier.weight(1.3f)
                                                )
                                                SprintSecondaryButton(
                                                    text = firstInvite.code,
                                                    icon = Icons.Rounded.ContentCopy,
                                                    onClick = {
                                                        copyInviteCode(context, firstInvite.code)
                                                        onShowMessage("Invite code ${firstInvite.code} copied!")
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        } else {
                                            SprintPrimaryButton(
                                                text = "Generate invite code",
                                                icon = Icons.Rounded.Add,
                                                enabled = !busy,
                                                onClick = { onCreateInvite(activeCircle.id, AppConfig.DEFAULT_INVITE_MAX_USES) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "circle_quick_links") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SprintSurface(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(14.dp),
                                        onClick = { onOpenMemberSprint(null) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Insights,
                                            contentDescription = null,
                                            tint = tokens.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "Sprint Sheets",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = "Heatmaps & cheers",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }

                                    SprintSurface(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(14.dp),
                                        onClick = onOpenScreenTime
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Smartphone,
                                                contentDescription = null,
                                                tint = tokens.accentSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            if (pendingScreenTimeRequestsCount > 0) {
                                                SprintStatusBadge(
                                                    label = "$pendingScreenTimeRequestsCount req",
                                                    tint = tokens.accent,
                                                    background = tokens.accentSubtle
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "Screen Time",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = "Consent sharing",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }

                            // 2b. Circle Default Sprint Card (visible to all members when configured by Admin)
                            if (activeCircleDefaultSprint != null) {
                                item(key = "circle_default_sprint_banner") {
                                    SprintSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    color = tokens.accentSubtle,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.CalendarMonth,
                                                            contentDescription = null,
                                                            tint = tokens.accent,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                Column {
                                                    Text(
                                                        text = activeCircleDefaultSprint.title.ifBlank { activeCircleDefaultSprint.sprintType },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = tokens.textPrimary
                                                    )
                                                    Text(
                                                        text = "${activeCircleDefaultSprint.sprintType} · ${activeCircleDefaultSprint.habits.size} shared starter habits",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tokens.textSecondary
                                                    )
                                                }
                                            }
                                            SprintStatusBadge(
                                                label = "Circle Default",
                                                icon = Icons.Rounded.Public,
                                                tint = tokens.accent,
                                                background = tokens.accentSubtle
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "Edit habit details or add your own anytime — circle default habits stay Shared with ${activeCircle.name}.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        SprintPrimaryButton(
                                            text = "Start & Customize Sprint",
                                            icon = Icons.Rounded.Add,
                                            onClick = { onApplyCircleDefaultSprint(activeCircleDefaultSprint) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("circle_adopt_default_sprint_button")
                                        )
                                    }
                                }
                            }

                            // 3. Today's Circle Pulse (tap any unlocked member to inspect their Sprint!)
                            item(key = "circle_today_pulse") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SprintSectionHeader(
                                        title = "Today's Circle Pulse",
                                        trailingText = "${members.size} members"
                                    )
                                    SprintSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        members.forEachIndexed { idx, member ->
                                            val isMe = member.memberUid() == userProfile.uid
                                            val access = if (myMember != null && !isMe) {
                                                SharingEvaluator.evaluateProgress(myMember, member)
                                            } else null
                                            val unlocked = isMe || access?.canView == true
                                            val todayPct: Int? = when {
                                                isMe -> myStats.todayPercent
                                                access?.canView == true -> peerBundles[member.memberUid()]?.let { b ->
                                                    b.summary?.viewerAdjustedStats(userProfile.uid, b.days)?.todayPercent
                                                }
                                                else -> null
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = unlocked) {
                                                        onOpenMemberSprint(if (isMe) null else member.memberUid())
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                AvatarBadge(
                                                    name = member.displayName,
                                                    colorHex = member.avatarColor,
                                                    photoUrl = member.photoUrl,
                                                    size = 38.dp
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (isMe) "${member.displayName} (You)" else member.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = tokens.textPrimary
                                                    )
                                                    Text(
                                                        text = if (!unlocked) {
                                                            access?.reason ?: "Mutual sharing required"
                                                        } else if (todayPct != null) {
                                                            "Tap to view sprint & send cheers"
                                                        } else {
                                                            "Waiting for today's check-in"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tokens.textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (!isMe) {
                                                    IconButton(onClick = { interactionTarget = member }) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.NotificationsActive,
                                                            contentDescription = "Nudge or ask ${member.displayName}",
                                                            tint = tokens.accent,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                if (!unlocked) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lock,
                                                        contentDescription = "Locked",
                                                        tint = tokens.textSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = todayPct?.let { "$it%" } ?: "—",
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontFamily = MonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if ((todayPct ?: 0) >= 80) tokens.success else tokens.accent
                                                    )
                                                }
                                            }
                                            if (!isMe && unlocked) {
                                                QuickCheerReactionRow(
                                                    partnerName = member.displayName,
                                                    onReact = { emoji ->
                                                        onQuickCheer(
                                                            activeCircle.id,
                                                            member.memberUid(),
                                                            com.example.data.model.SprintDateUtils.todayIso(),
                                                            emoji
                                                        )
                                                    },
                                                    modifier = Modifier.padding(start = 66.dp, end = 16.dp, bottom = 10.dp)
                                                )
                                            }
                                            if (idx < members.lastIndex) {
                                                SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Shared Circle Tasks Preview (real data!)
                            if (activeCircleTodos.isNotEmpty()) {
                                item(key = "circle_shared_tasks_preview") {
                                    val openTasks = activeCircleTodos.filter { !it.done }.take(4)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SprintSectionHeader(
                                            title = "Shared Tasks",
                                            trailingText = "${activeCircleTodos.count { !it.done }} open"
                                        )
                                        SprintSurface(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            if (openTasks.isEmpty()) {
                                                Text(
                                                    text = "All shared tasks in ${activeCircle.name} are done.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.success,
                                                    modifier = Modifier.padding(16.dp)
                                                )
                                            } else {
                                                openTasks.forEachIndexed { idx, todo ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                onToggleCircleTodo(activeCircle.id, todo.id, !todo.done)
                                                            }
                                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        SprintCheckControl(
                                                            checked = todo.done,
                                                            enabled = true,
                                                            onToggle = {
                                                                onToggleCircleTodo(activeCircle.id, todo.id, !todo.done)
                                                            },
                                                            contentDescription = "Tick ${todo.title}"
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = todo.title,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = tokens.textPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (!todo.assigneeName.isNullOrBlank()) {
                                                                Text(
                                                                    text = "@${todo.assigneeName}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = tokens.textSecondary
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (idx < openTasks.lastIndex) {
                                                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        CircleDetailTab.MEMBERS -> {
                            // Members List Card
                            item(key = "members_list_card") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SprintSectionHeader(
                                        title = "Members",
                                        trailingText = "${members.size}"
                                    )
                                    SprintSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        members.forEachIndexed { idx, member ->
                                            val isMe = member.memberUid() == userProfile.uid
                                            val access = if (myMember != null && !isMe) {
                                                SharingEvaluator.evaluateProgress(myMember, member)
                                            } else null
                                            val todayPct: Int? = when {
                                                isMe -> myStats.todayPercent
                                                access?.canView == true -> peerBundles[member.memberUid()]?.let { b ->
                                                    b.summary?.viewerAdjustedStats(userProfile.uid, b.days)?.todayPercent
                                                }
                                                else -> null
                                            }

                                            MemberRow(
                                                member = member,
                                                isMe = isMe,
                                                todayPercent = todayPct,
                                                lockedReason = if (!isMe && access?.canView != true) access?.reason else null,
                                                callerIsOwner = isOwner,
                                                callerIsAdmin = isAdminOrOwner && !isOwner,
                                                onNudge = if (!isMe) { { interactionTarget = member } } else null,
                                                onTapSprint = if (isMe || access?.canView == true) {
                                                    { onOpenMemberSprint(if (isMe) null else member.memberUid()) }
                                                } else null,
                                                onPromote = { onPromoteToAdmin(activeCircle.id, member.memberUid(), member.displayName) },
                                                onDemote = { onDemoteAdmin(activeCircle.id, member.memberUid(), member.displayName) },
                                                onTransferOwnership = { confirmTransferMember = member },
                                                onRemove = { confirmRemoveMember = member }
                                            )
                                            if (idx < members.lastIndex) {
                                                SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            // Opt-In Within-Circle Leaderboard
                            if (myMember != null) {
                                item(key = "circle_opt_in_leaderboard") {
                                    val entries = remember(members, myMember, myStats, peerBundles, userProfile.uid) {
                                        buildList {
                                            if (myMember.leaderboardOptIn) {
                                                add(
                                                    LeaderboardEntry(
                                                        uid = userProfile.uid,
                                                        displayName = userProfile.displayName,
                                                        avatarColor = userProfile.avatarColor,
                                                        photoUrl = userProfile.photoUrl,
                                                        isMe = true,
                                                        weekAveragePercent = myStats.weekAveragePercent,
                                                        todayPercent = myStats.todayPercent,
                                                        currentStreak = myStats.currentStreak
                                                    )
                                                )
                                            }
                                            members.filter { it.memberUid() != userProfile.uid && it.leaderboardOptIn }.forEach { peer ->
                                                if (SharingEvaluator.evaluateProgress(myMember, peer).canView) {
                                                    val b = peerBundles[peer.memberUid()]
                                                    val s = b?.summary
                                                    if (s != null) {
                                                        val adj = s.viewerAdjustedStats(userProfile.uid, b.days)
                                                        add(
                                                            LeaderboardEntry(
                                                                uid = peer.memberUid(),
                                                                displayName = peer.displayName,
                                                                avatarColor = peer.avatarColor,
                                                                photoUrl = peer.photoUrl,
                                                                isMe = false,
                                                                weekAveragePercent = adj.weekAveragePercent,
                                                                todayPercent = adj.todayPercent,
                                                                currentStreak = adj.currentStreak
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }.sortedWith(
                                            compareByDescending<LeaderboardEntry> { it.weekAveragePercent }
                                                .thenByDescending { it.currentStreak }
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SprintSectionHeader(
                                            title = "Opt-In Leaderboard",
                                            trailingText = "This week"
                                        )
                                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                                    Text(
                                                        text = "Show me on the leaderboard",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = tokens.textPrimary
                                                    )
                                                    Text(
                                                        text = "Off by default · only mutually sharing members appear.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = tokens.textSecondary
                                                    )
                                                }
                                                Switch(
                                                    checked = myMember.leaderboardOptIn,
                                                    onCheckedChange = { optIn -> onSetLeaderboardOptIn(activeCircle.id, optIn) },
                                                    modifier = Modifier.testTag("circle_leaderboard_opt_in_switch")
                                                )
                                            }

                                            Spacer(Modifier.height(12.dp))
                                            SprintDivider()
                                            Spacer(Modifier.height(12.dp))

                                            if (entries.isEmpty()) {
                                                Text(
                                                    text = "No mutually sharing members have opted in yet.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                            } else {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    entries.forEachIndexed { idx, entry ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Text(
                                                                text = "#${idx + 1}",
                                                                style = MaterialTheme.typography.titleSmall.copy(
                                                                    fontFamily = MonoFontFamily,
                                                                    fontWeight = FontWeight.Bold
                                                                ),
                                                                color = if (idx == 0) tokens.accent else tokens.textSecondary,
                                                                modifier = Modifier.width(26.dp)
                                                            )
                                                            AvatarBadge(
                                                                name = entry.displayName,
                                                                colorHex = entry.avatarColor,
                                                                photoUrl = entry.photoUrl,
                                                                size = 34.dp
                                                            )
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = if (entry.isMe) "${entry.displayName} (You)" else entry.displayName,
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = tokens.textPrimary
                                                                )
                                                                Text(
                                                                    text = "Today ${entry.todayPercent}% · ${entry.currentStreak}d streak",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = tokens.textSecondary
                                                                )
                                                            }
                                                            Text(
                                                                text = "${entry.weekAveragePercent}%",
                                                                style = MaterialTheme.typography.titleMedium.copy(
                                                                    fontFamily = MonoFontFamily,
                                                                    fontWeight = FontWeight.Bold
                                                                ),
                                                                color = tokens.accent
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

                        CircleDetailTab.MANAGE -> {
                            // Pending Join Requests (Owner & Admin)
                            if (isAdminOrOwner && joinRequests.isNotEmpty()) {
                                item(key = "join_requests_card") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SprintSectionHeader(
                                            title = "Pending Join Requests",
                                            trailingText = "${joinRequests.size}"
                                        )
                                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                joinRequests.forEach { req ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        AvatarBadge(
                                                            name = req.displayName,
                                                            colorHex = req.avatarColor,
                                                            photoUrl = req.photoUrl,
                                                            size = 38.dp
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(req.displayName, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                                            Text(
                                                                text = "Code ${req.inviteCode}",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                                color = tokens.textSecondary
                                                            )
                                                        }
                                                        Surface(
                                                            color = tokens.success,
                                                            shape = CircleShape,
                                                            modifier = Modifier
                                                                .size(38.dp)
                                                                .clip(CircleShape)
                                                                .clickable { onApproveJoinRequest(activeCircle.id, req) }
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(Icons.Rounded.Check, contentDescription = "Approve", tint = Color.White, modifier = Modifier.size(18.dp))
                                                            }
                                                        }
                                                        Surface(
                                                            color = tokens.surfaceVariant,
                                                            shape = CircleShape,
                                                            modifier = Modifier
                                                                .size(38.dp)
                                                                .clip(CircleShape)
                                                                .clickable { onDeclineJoinRequest(activeCircle.id, req.uid) }
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(Icons.Rounded.Close, contentDescription = "Decline", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Invites Card (Owner & Admin)
                            if (isAdminOrOwner) {
                                item(key = "invites_card") {
                                    val primaryInvite = activeInvites.firstOrNull()
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SprintSectionHeader(title = "Invite Codes")
                                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "Reusable by default (${AppConfig.DEFAULT_INVITE_MAX_USES} uses · expires in ${AppConfig.INVITE_EXPIRY_DAYS} days).",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textSecondary
                                            )

                                            if (primaryInvite != null) {
                                                val daysLeft = primaryInvite.remainingDays()
                                                val metaLine = buildString {
                                                    append("${primaryInvite.remainingUses()} of ${primaryInvite.maxUses} left")
                                                    if (daysLeft != null) {
                                                        append(" · ${daysLeft}d left")
                                                    }
                                                }
                                                Spacer(Modifier.height(14.dp))
                                                Surface(
                                                    color = tokens.bgSecondary,
                                                    shape = RoundedCornerShape(14.dp),
                                                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(16.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Text(
                                                            text = primaryInvite.code.chunked(3).joinToString(" "),
                                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                                fontFamily = MonoFontFamily,
                                                                letterSpacing = 6.sp,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = tokens.accent,
                                                            modifier = Modifier.testTag("circle_primary_invite_code")
                                                        )
                                                        Spacer(Modifier.height(4.dp))
                                                        Text(
                                                            text = metaLine,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                            color = tokens.textSecondary
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(12.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    SprintPrimaryButton(
                                                        text = "Share invite",
                                                        icon = Icons.Rounded.Share,
                                                        onClick = {
                                                            shareInviteMessage(
                                                                context,
                                                                activeCircle.name,
                                                                primaryInvite.code,
                                                                latestReleaseUrl
                                                            )
                                                        },
                                                        modifier = Modifier
                                                            .weight(1.2f)
                                                            .testTag("circle_share_invite_button")
                                                    )
                                                    SprintSecondaryButton(
                                                        text = "Copy",
                                                        icon = Icons.Rounded.ContentCopy,
                                                        onClick = {
                                                            copyInviteCode(context, primaryInvite.code)
                                                            onShowMessage("Invite code ${primaryInvite.code} copied!")
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("circle_copy_invite_button")
                                                    )
                                                }
                                            } else {
                                                Spacer(Modifier.height(12.dp))
                                                Surface(
                                                    color = tokens.bgSecondary,
                                                    shape = RoundedCornerShape(14.dp),
                                                    border = BorderStroke(1.dp, tokens.divider),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(14.dp),
                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Text(
                                                            text = "No active invite code right now. Previous codes were used up, expired, or turned off.",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = tokens.textSecondary
                                                        )
                                                        SprintPrimaryButton(
                                                            text = "Generate invite code",
                                                            icon = Icons.Rounded.Refresh,
                                                            enabled = !busy,
                                                            onClick = {
                                                                onCreateInvite(activeCircle.id, AppConfig.DEFAULT_INVITE_MAX_USES)
                                                            },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("circle_refresh_invite_button")
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.height(12.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { onCreateInvite(activeCircle.id, 1) },
                                                    enabled = !busy,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("circle_new_single_invite")
                                                ) {
                                                    Text("New 1-use")
                                                }
                                                OutlinedButton(
                                                    onClick = { showMultiUseInviteDialog = true },
                                                    enabled = !busy,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("circle_new_multi_invite")
                                                ) {
                                                    Text("Custom (up to ${AppConfig.MAX_INVITE_USES})")
                                                }
                                            }

                                            if (activeInvites.isNotEmpty()) {
                                                Spacer(Modifier.height(14.dp))
                                                SprintDivider()
                                                Spacer(Modifier.height(10.dp))
                                                activeInvites.forEach { inv ->
                                                    val invDays = inv.remainingDays()
                                                    val invStatus = if (invDays != null) {
                                                        "${inv.remainingUses()}/${inv.maxUses} left · ${invDays}d"
                                                    } else {
                                                        "${inv.remainingUses()}/${inv.maxUses} left"
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = inv.code,
                                                                style = MaterialTheme.typography.titleSmall.copy(
                                                                    fontFamily = MonoFontFamily,
                                                                    fontWeight = FontWeight.Bold
                                                                ),
                                                                color = tokens.textPrimary
                                                            )
                                                            Text(
                                                                text = invStatus,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = tokens.textSecondary
                                                            )
                                                        }
                                                        Row {
                                                            IconButton(onClick = {
                                                                shareInviteMessage(
                                                                    context,
                                                                    activeCircle.name,
                                                                    inv.code,
                                                                    latestReleaseUrl
                                                                )
                                                            }) {
                                                                Icon(Icons.Rounded.Share, contentDescription = "Share ${inv.code}", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                                            }
                                                            IconButton(onClick = { onRevokeInvite(activeCircle.id, inv.code) }) {
                                                                Icon(Icons.Rounded.Block, contentDescription = "Revoke ${inv.code}", tint = tokens.danger, modifier = Modifier.size(18.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Default Sprint Template Card (Owner & Admin)
                            if (isAdminOrOwner) {
                                item(key = "circle_default_sprint_manage") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SprintSectionHeader(
                                            title = "Default Circle Sprint",
                                            trailingText = "Admin control"
                                        )
                                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                            if (activeCircleDefaultSprint == null) {
                                                Text(
                                                    text = "Set a default sprint type and starter habits for everyone in ${activeCircle.name}. Members can edit details or add habits, while default habits stay Shared.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                                Spacer(Modifier.height(12.dp))
                                                SprintPrimaryButton(
                                                    text = "Set Default Sprint",
                                                    icon = Icons.Rounded.CalendarMonth,
                                                    onClick = { showDefaultSprintDialog = true },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("circle_set_default_sprint_button")
                                                )
                                            } else {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = activeCircleDefaultSprint.title,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = tokens.textPrimary
                                                        )
                                                        Text(
                                                            text = "${activeCircleDefaultSprint.sprintType} · ${activeCircleDefaultSprint.durationDays}d · ${activeCircleDefaultSprint.habits.size} shared habits",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = tokens.textSecondary
                                                        )
                                                    }
                                                    SprintStatusBadge(
                                                        label = "Shared Only",
                                                        icon = Icons.Rounded.Public,
                                                        tint = tokens.accent,
                                                        background = tokens.accentSubtle
                                                    )
                                                }
                                                Spacer(Modifier.height(10.dp))
                                                activeCircleDefaultSprint.habits.take(5).forEach { h ->
                                                    Text(
                                                        text = "• ${h.name}" + if (h.target.isNotBlank()) " (${h.target})" else "",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = tokens.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (activeCircleDefaultSprint.habits.size > 5) {
                                                    Text(
                                                        text = "+${activeCircleDefaultSprint.habits.size - 5} more habits",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tokens.textSecondary
                                                    )
                                                }
                                                Spacer(Modifier.height(12.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    SprintSecondaryButton(
                                                        text = "Edit Default",
                                                        icon = Icons.Rounded.Edit,
                                                        onClick = { showDefaultSprintDialog = true },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("circle_edit_default_sprint_button")
                                                    )
                                                    SprintSecondaryButton(
                                                        text = "Clear",
                                                        icon = Icons.Rounded.DeleteOutline,
                                                        destructive = true,
                                                        onClick = { onClearCircleDefaultSprint(activeCircle.id) },
                                                        modifier = Modifier
                                                            .weight(0.75f)
                                                            .testTag("circle_clear_default_sprint_button")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Circle Settings Card
                            item(key = "circle_settings_card") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SprintSectionHeader(title = "Circle Controls")
                                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(onClick = onOpenPrivacyCenter)
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = tokens.success, modifier = Modifier.size(20.dp))
                                                Column {
                                                    Text("Open Privacy Center", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                                    Text("Inspect mutual visibility matrix", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                                }
                                            }
                                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tokens.textSecondary)
                                        }

                                        if (isOwner) {
                                            Spacer(Modifier.height(8.dp))
                                            SprintDivider()
                                            Spacer(Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { showRenameDialog = true }
                                                    .padding(vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Circle name", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                                    Text(activeCircle.name, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                                }
                                                Icon(Icons.Rounded.Edit, contentDescription = "Rename circle", tint = tokens.textSecondary, modifier = Modifier.size(19.dp))
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                    Text("Require approval", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                                    Text(
                                                        text = "Approve new join requests manually",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = tokens.textSecondary
                                                    )
                                                }
                                                Switch(
                                                    checked = activeCircle.requireApproval,
                                                    onCheckedChange = { checked ->
                                                        onUpdateCircleSettings(activeCircle.id, activeCircle.name, checked)
                                                    },
                                                    modifier = Modifier.testTag("circle_require_approval_switch")
                                                )
                                            }

                                            Spacer(Modifier.height(12.dp))
                                            SprintSecondaryButton(
                                                text = "Delete circle",
                                                icon = Icons.Rounded.DeleteForever,
                                                destructive = true,
                                                onClick = { confirmDelete = true },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("circle_delete_button")
                                            )
                                        } else {
                                            Spacer(Modifier.height(12.dp))
                                            SprintSecondaryButton(
                                                text = "Leave circle",
                                                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                                                destructive = true,
                                                onClick = { confirmLeave = true },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("circle_leave_button")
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

    // Dialogs
    if (showCreateDialog) {
        CreateCircleDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name ->
                onCreateCircle(name)
                showCreateDialog = false
            }
        )
    }

    if (showJoinDialog) {
        JoinCircleDialog(
            onDismiss = { showJoinDialog = false },
            onJoin = { code ->
                onJoinCircle(code)
                showJoinDialog = false
            }
        )
    }

    if (showMultiUseInviteDialog && activeCircle != null) {
        MultiUseInviteDialog(
            onDismiss = { showMultiUseInviteDialog = false },
            onCreate = { uses ->
                onCreateInvite(activeCircle.id, uses)
                showMultiUseInviteDialog = false
            }
        )
    }

    if (showRenameDialog && activeCircle != null) {
        RenameCircleDialog(
            currentName = activeCircle.name,
            onDismiss = { showRenameDialog = false },
            onRename = { newName ->
                onUpdateCircleSettings(activeCircle.id, newName, activeCircle.requireApproval)
                showRenameDialog = false
            }
        )
    }

    if (showDefaultSprintDialog && activeCircle != null) {
        CircleDefaultSprintDialog(
            circleName = activeCircle.name,
            existing = activeCircleDefaultSprint,
            onDismiss = { showDefaultSprintDialog = false },
            onSave = { title, sprintType, durationDays, habits ->
                onSaveCircleDefaultSprint(activeCircle.id, title, sprintType, durationDays, habits)
                showDefaultSprintDialog = false
            }
        )
    }

    if (confirmLeave && activeCircle != null) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave ${activeCircle.name}?") },
            text = {
                Text("Your published progress and reflections in this circle will be deleted right away. Your private habits stay completely safe.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onLeaveCircle(activeCircle.id)
                    confirmLeave = false
                }) {
                    Text("Leave", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDelete && activeCircle != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${activeCircle.name}?") },
            text = {
                Text("This removes the circle and all invites for everyone. Members keep all of their own private habits.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCircle(activeCircle.id)
                    confirmDelete = false
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }

    confirmTransferMember?.let { target ->
        if (activeCircle != null) {
            AlertDialog(
                onDismissRequest = { confirmTransferMember = null },
                title = { Text("Transfer ownership to ${target.displayName}?") },
                text = {
                    Text("${target.displayName} will become the Owner of ${activeCircle.name}, and your role will change to Admin.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        onTransferOwnership(activeCircle.id, target.memberUid(), target.displayName)
                        confirmTransferMember = null
                    }) {
                        Text("Transfer")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmTransferMember = null }) { Text("Cancel") }
                }
            )
        }
    }

    confirmRemoveMember?.let { target ->
        if (activeCircle != null) {
            AlertDialog(
                onDismissRequest = { confirmRemoveMember = null },
                title = { Text("Remove ${target.displayName}?") },
                text = {
                    Text("Their access to ${activeCircle.name} will be revoked immediately. Their private habits remain untouched.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        onRemoveMember(activeCircle.id, target.memberUid(), target.displayName)
                        confirmRemoveMember = null
                    }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmRemoveMember = null }) { Text("Cancel") }
                }
            )
        }
    }

    interactionTarget?.let { partner ->
        if (activeCircle != null) {
            PartnerInteractionSheet(
                partnerName = partner.displayName,
                partnerColorHex = partner.avatarColor,
                partnerPhotoUrl = partner.photoUrl,
                circleName = activeCircle.name,
                onDismiss = { interactionTarget = null },
                onSendNudge = { preset ->
                    onSendPartnerNudge(activeCircle.id, partner.memberUid(), partner.displayName, preset)
                    interactionTarget = null
                },
                onSendQuestion = { preset ->
                    onSendPartnerQuestion(activeCircle.id, partner.memberUid(), partner.displayName, preset)
                    interactionTarget = null
                }
            )
        }
    }
}

@Composable
private fun MemberRow(
    member: CircleMember,
    isMe: Boolean,
    todayPercent: Int?,
    lockedReason: String?,
    callerIsOwner: Boolean,
    callerIsAdmin: Boolean,
    onNudge: (() -> Unit)? = null,
    onTapSprint: (() -> Unit)?,
    onPromote: () -> Unit,
    onDemote: () -> Unit,
    onTransferOwnership: () -> Unit,
    onRemove: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val role = member.circleRole()
    var menuExpanded by remember { mutableStateOf(false) }

    val canManage = !isMe && (
        callerIsOwner ||
            (callerIsAdmin && role == CircleRole.MEMBER)
        )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onTapSprint != null) it.clickable(onClick = onTapSprint) else it }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvatarBadge(
            name = member.displayName,
            colorHex = member.avatarColor,
            photoUrl = member.photoUrl,
            size = 40.dp
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isMe) "${member.displayName} (You)" else member.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SprintStatusBadge(
                    label = role.label,
                    tint = when (role) {
                        CircleRole.OWNER -> tokens.accent
                        CircleRole.ADMIN -> tokens.warning
                        CircleRole.MEMBER -> tokens.textSecondary
                    },
                    background = when (role) {
                        CircleRole.OWNER -> tokens.accentSubtle
                        CircleRole.ADMIN -> tokens.warningSubtle
                        CircleRole.MEMBER -> tokens.surfaceVariant
                    }
                )
            }

            if (onNudge != null) {
            IconButton(onClick = onNudge) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = "Nudge or ask ${member.displayName}",
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (lockedReason != null) {
                Text(
                    text = lockedReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    maxLines = 2
                )
            } else {
                Text(
                    text = if (todayPercent != null) "Today $todayPercent% · View sprint →" else "Waiting for check-in",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = tokens.accent
                )
            }
        }

        if (onNudge != null) {
            IconButton(onClick = onNudge) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = "Nudge or ask ${member.displayName}",
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (lockedReason != null) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Mutual sharing required",
                tint = tokens.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        if (canManage) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Member actions", tint = tokens.textSecondary)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (callerIsOwner && role == CircleRole.MEMBER) {
                        DropdownMenuItem(
                            text = { Text("Promote to Admin") },
                            leadingIcon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPromote()
                            }
                        )
                    }
                    if (callerIsOwner && role == CircleRole.ADMIN) {
                        DropdownMenuItem(
                            text = { Text("Demote to Member") },
                            leadingIcon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDemote()
                            }
                        )
                    }
                    if (callerIsOwner) {
                        DropdownMenuItem(
                            text = { Text("Transfer ownership") },
                            leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onTransferOwnership()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Remove from circle", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateCircleDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create a circle") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Circle name") },
                placeholder = { Text("e.g. Morning Crew") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name.trim()) }, enabled = name.trim().isNotEmpty()) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun JoinCircleDialog(onDismiss: () -> Unit, onJoin: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    val lookalikes = remember(code) { AppConfig.findLookalikeChars(code) }
    val isValidFormat = remember(code) { AppConfig.isValidInviteCodeFormat(code) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join with invite code") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { raw ->
                    code = AppConfig.sanitizeInviteCodeInput(raw)
                },
                label = { Text("6-character code") },
                placeholder = { Text("ABC234") },
                singleLine = true,
                isError = lookalikes.isNotEmpty(),
                supportingText = {
                    val hint = if (lookalikes.isNotEmpty()) {
                        "Codes never contain ${lookalikes.sorted().joinToString(", ")}. Double-check the invite code you received."
                    } else {
                        "Enter the 6-character code shared with you (0, O, 1, I are never used)."
                    }
                    Text(hint)
                },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_circle_code_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onJoin(code) },
                enabled = isValidFormat,
                modifier = Modifier.testTag("join_circle_confirm_button")
            ) {
                Text("Join")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MultiUseInviteDialog(onDismiss: () -> Unit, onCreate: (Int) -> Unit) {
    var uses by remember { mutableFloatStateOf(AppConfig.DEFAULT_INVITE_MAX_USES.toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create multi-use invite") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Allow up to ${uses.roundToInt()} people to join with this code (expires in ${AppConfig.INVITE_EXPIRY_DAYS} days).")
                Slider(
                    value = uses,
                    onValueChange = { uses = it },
                    valueRange = 2f..AppConfig.MAX_INVITE_USES.toFloat(),
                    steps = AppConfig.MAX_INVITE_USES - 3
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(uses.roundToInt()) }) { Text("Generate") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RenameCircleDialog(currentName: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename circle") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Circle name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(name.trim()) }, enabled = name.trim().isNotEmpty()) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun shareInviteMessage(
    context: Context,
    circleName: String,
    code: String,
    releaseUrl: String? = null
) {
    val safeUrl = releaseUrl?.takeIf { AppConfig.isSafeHttpsUrl(it) }
    val message = if (safeUrl != null) {
        "Join my accountability circle '$circleName' on SprintCircle!\n" +
            "1) Download APK (allow 'Install unknown apps' if prompted): $safeUrl\n" +
            "2) Sign in with Google\n" +
            "3) Go to Circles → Join with invite code: $code"
    } else {
        "Join my accountability circle '$circleName' on SprintCircle!\n" +
            "1) Open SprintCircle & sign in with Google\n" +
            "2) Go to Circles → Join with invite code\n" +
            "3) Enter code: $code"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Share SprintCircle invite"))
}

private fun copyInviteCode(context: Context, code: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("SprintCircle Invite Code", code))
}

@Composable
private fun CircleDefaultSprintDialog(
    circleName: String,
    existing: CircleDefaultSprint?,
    onDismiss: () -> Unit,
    onSave: (title: String, sprintType: String, durationDays: Int, habits: List<DefaultSprintHabitTemplate>) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val presets = remember {
        listOf(
            "7-Day Reset" to 7,
            "14-Day Sprint" to 14,
            "21-Day Builder" to 21,
            "30-Day Challenge" to 30
        )
    }
    var selectedType by remember { mutableStateOf(existing?.sprintType ?: "14-Day Sprint") }
    var durationText by remember { mutableStateOf((existing?.durationDays ?: 14).toString()) }
    var title by remember { mutableStateOf(existing?.title ?: "$circleName Sprint") }
    var habits by remember {
        mutableStateOf(
            existing?.habits ?: listOf(
                DefaultSprintHabitTemplate(name = "Daily Core Habit", type = HabitType.TO_PURSUE.name, target = "30m")
            )
        )
    }
    var newHabitName by remember { mutableStateOf("") }
    var newHabitTarget by remember { mutableStateOf("") }
    var newHabitType by remember { mutableStateOf(HabitType.TO_PURSUE) }

    val parsedDays = durationText.toIntOrNull()?.coerceIn(1, 90) ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Default Circle Sprint") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Members can adopt and edit details or add their own habits, while starter habits stay Shared.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Default sprint title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Sprint type & length", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets.size) { idx ->
                        val (label, days) = presets[idx]
                        FilterChip(
                            selected = selectedType == label,
                            onClick = {
                                selectedType = label
                                durationText = days.toString()
                            },
                            label = { Text(label) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = presets.none { it.first == selectedType },
                            onClick = { selectedType = "Custom Sprint" },
                            label = { Text("Custom") }
                        )
                    }
                }

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw ->
                        durationText = raw.filter { it.isDigit() }.take(2)
                    },
                    label = { Text("Duration (1–90 days)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SprintDivider()
                Text("Shared starter habits (${habits.size})", style = MaterialTheme.typography.labelLarge)

                habits.forEachIndexed { idx, h ->
                    Surface(
                        color = tokens.bgSecondary,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, tokens.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = h.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "${h.habitType().shortLabel}${if (h.target.isNotBlank()) " · ${h.target}" else ""} · Shared only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent
                                )
                            }
                            IconButton(
                                onClick = { habits = habits.filterIndexed { i, _ -> i != idx } }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove habit",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newHabitName,
                    onValueChange = { newHabitName = it.take(100) },
                    label = { Text("Add starter habit") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newHabitTarget,
                        onValueChange = { newHabitTarget = it.take(40) },
                        label = { Text("Target (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = newHabitType == HabitType.TO_PURSUE,
                        onClick = { newHabitType = HabitType.TO_PURSUE },
                        label = { Text("Pursue") }
                    )
                    FilterChip(
                        selected = newHabitType == HabitType.TO_QUIT,
                        onClick = { newHabitType = HabitType.TO_QUIT },
                        label = { Text("Quit") }
                    )
                }
                OutlinedButton(
                    onClick = {
                        val clean = newHabitName.trim()
                        if (clean.isNotEmpty() && habits.size < 30) {
                            habits = habits + DefaultSprintHabitTemplate(
                                name = clean,
                                type = newHabitType.name,
                                target = newHabitTarget.trim()
                            )
                            newHabitName = ""
                            newHabitTarget = ""
                        }
                    },
                    enabled = newHabitName.trim().isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Shared Starter Habit")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalHabits = if (newHabitName.trim().isNotEmpty()) {
                        habits + DefaultSprintHabitTemplate(
                            name = newHabitName.trim(),
                            type = newHabitType.name,
                            target = newHabitTarget.trim()
                        )
                    } else habits
                    onSave(title.trim(), selectedType, parsedDays, finalHabits)
                },
                enabled = title.trim().isNotEmpty() && parsedDays in 1..90 &&
                    (habits.isNotEmpty() || newHabitName.trim().isNotEmpty())
            ) {
                Text("Save Default")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
