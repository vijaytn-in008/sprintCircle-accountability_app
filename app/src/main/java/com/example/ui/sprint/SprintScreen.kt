package com.example.ui.sprint

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Circle
import com.example.data.model.CircleDefaultSprint
import com.example.data.model.CircleMember
import com.example.data.model.DayCheer
import com.example.data.model.HabitType
import com.example.data.model.PartnerNudgePreset
import com.example.data.model.PartnerQuestionPreset
import com.example.data.model.PeerPublishedBundle
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalSprint
import com.example.data.model.PublishedDay
import com.example.data.model.PublishedHabit
import com.example.data.model.PublishedReflection
import com.example.data.model.SharingEvaluator
import com.example.data.model.SprintDateUtils
import com.example.data.model.SprintStats
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.PartnerInteractionSheet
import com.example.ui.components.QuickCheerReactionRow
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintEmptyState
import com.example.ui.components.SprintPrimaryButton
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SprintScreen(
    userProfile: UserProfile,
    personalSprints: List<PersonalSprint>,
    activeSprint: PersonalSprint?,
    myActiveHabits: List<PersonalHabit>,
    myDays: Map<String, PersonalDay>,
    myStats: SprintStats,
    circles: List<Circle>,
    activeCircle: Circle?,
    activeCircleMembers: List<CircleMember>,
    myMemberInActiveCircle: CircleMember?,
    peerBundles: Map<String, PeerPublishedBundle>,
    activeCircleDefaultSprint: CircleDefaultSprint? = null,
    cheersByOwnerDate: Map<String, List<DayCheer>> = emptyMap(),
    initialPeerUid: String? = null,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onObserveDayCheers: (circleId: String, ownerUid: String, date: String) -> Unit = { _, _, _ -> },
    onToggleCheer: (circleId: String, ownerUid: String, date: String, emoji: String) -> Unit = { _, _, _, _ -> },
    onSelectSprint: (String) -> Unit,
    onCreateSprint: (title: String, startDate: String, endDate: String, copyFromCurrent: Boolean, useCircleDefault: Boolean) -> Unit,
    onDeleteSprint: (String) -> Unit = {},
    onToggleMyHabitOnDate: (habitId: String, date: String) -> Unit,
    onSelectCircle: (String) -> Unit,
    onImportPdfClick: () -> Unit,
    onOpenCircleTab: () -> Unit,
    onSendPartnerNudge: (circleId: String, recipientUid: String, recipientName: String, preset: PartnerNudgePreset) -> Unit = { _, _, _, _ -> },
    onSendPartnerQuestion: (circleId: String, recipientUid: String, recipientName: String, preset: PartnerQuestionPreset) -> Unit = { _, _, _, _ -> }
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    val todayIso = remember { SprintDateUtils.todayIso() }

    // null means viewing "Me"; otherwise a peer UID in activeCircle
    var viewingPeerUid by rememberSaveable(activeCircle?.id, initialPeerUid) {
        mutableStateOf(initialPeerUid)
    }
    var showSprintSwitcher by remember { mutableStateOf(false) }
    var showNewSprintDialog by remember { mutableStateOf(false) }
    var sprintPendingDelete by remember { mutableStateOf<PersonalSprint?>(null) }
    var showPartnerInteractionSheet by remember { mutableStateOf(false) }

    val selectedPeer = remember(viewingPeerUid, activeCircleMembers) {
        viewingPeerUid?.let { pid -> activeCircleMembers.firstOrNull { it.memberUid() == pid } }
    }
    val viewingMe = selectedPeer == null
    val mySprintDates = remember(activeSprint?.startDate, activeSprint?.endDate) {
        if (activeSprint != null) {
            SprintDateUtils.datesInRange(activeSprint.startDate, activeSprint.endDate)
        } else emptyList()
    }
    val myWinsLoggedCount = remember(mySprintDates, myDays) {
        mySprintDates.count { d -> myDays[d]?.win?.isNotBlank() == true }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Clean Top Header Bar
            item(key = "sprint_top_bar") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (showBackButton) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("sprint_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = tokens.textPrimary
                                    )
                                }
                            }
                            Box {
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            enabled = personalSprints.isNotEmpty() && viewingMe,
                                            onClick = { showSprintSwitcher = true },
                                            onLongClick = {
                                                if (activeSprint != null) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    sprintPendingDelete = activeSprint
                                                }
                                            }
                                        )
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("sprint_selector_dropdown")
                                ) {
                                    Text(
                                        text = if (viewingMe) "SPRINT ANALYTICS" else "${selectedPeer?.displayName?.uppercase()}'S SPRINT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tokens.accent
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (viewingMe) {
                                                activeSprint?.title ?: "No Sprint"
                                            } else {
                                                peerBundles[selectedPeer?.memberUid()]?.summary?.sprintTitle
                                                    ?: "Shared Sprint"
                                            },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (viewingMe && personalSprints.isNotEmpty()) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Switch or manage sprints",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (viewingMe) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = tokens.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, tokens.divider),
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("sprint_import_pdf_button")
                                        .clickable(onClick = onImportPdfClick)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = "Import tracker file",
                                            tint = tokens.textPrimary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = tokens.accent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("sprint_new_button")
                                        .clickable { showNewSprintDialog = true }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Create new sprint",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        } else if (selectedPeer != null && activeCircle != null) {
                            FilterChip(
                                selected = false,
                                onClick = { showPartnerInteractionSheet = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Nudge / Ask") }
                            )
                        }
                    }

                    // Multi-circle pill strip + Avatar Member Selector
                    if (circles.isNotEmpty()) {
                        if (circles.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(circles, key = { it.id }) { circle ->
                                    val selected = circle.id == activeCircle?.id
                                    Surface(
                                        color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) tokens.accent.copy(alpha = 0.55f) else tokens.divider
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onSelectCircle(circle.id)
                                                viewingPeerUid = null
                                            }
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

                        // Avatar Member Selector
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            item(key = "avatar_me") {
                                MemberAvatarSelectorItem(
                                    name = "Me",
                                    colorHex = userProfile.avatarColor,
                                    photoUrl = userProfile.photoUrl,
                                    selected = viewingMe,
                                    locked = false,
                                    onClick = { viewingPeerUid = null },
                                    modifier = Modifier.testTag("sprint_member_me")
                                )
                            }
                            val otherMembers = activeCircleMembers.filter { it.memberUid() != userProfile.uid }
                            items(otherMembers, key = { it.memberUid() }) { peer ->
                                val unlocked = myMemberInActiveCircle != null &&
                                    SharingEvaluator.evaluateProgress(myMemberInActiveCircle, peer).canView
                                MemberAvatarSelectorItem(
                                    name = peer.displayName.split(" ").firstOrNull().orEmpty().ifBlank { peer.displayName },
                                    colorHex = peer.avatarColor,
                                    photoUrl = peer.photoUrl,
                                    selected = viewingPeerUid == peer.memberUid(),
                                    locked = !unlocked,
                                    onClick = { viewingPeerUid = peer.memberUid() },
                                    modifier = Modifier.testTag("sprint_member_${peer.memberUid()}")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Main Content: ME vs PEER
            if (viewingMe) {
                val dates = mySprintDates
                val winsLoggedCount = myWinsLoggedCount

                // Overview Metrics Strip (2x3 structured hairline grid)
                item(key = "my_metrics_strip") {
                    SprintMetricsStrip(
                        overallPercent = myStats.overallRatePercent,
                        totalDone = myStats.totalDone,
                        totalPossible = myStats.totalPossible,
                        streakDays = myStats.currentStreak,
                        activeHabitsCount = myActiveHabits.size,
                        winsLogged = winsLoggedCount,
                        sprintDays = dates.size
                    )
                }

                if (activeSprint != null && myActiveHabits.isNotEmpty() && dates.isNotEmpty()) {
                    // GitHub-Style Activity Heatmap + Tappable Selected Day Drawer
                    item(key = "my_heatmap") {
                        var selectedHeatDate by rememberSaveable(activeSprint.id) {
                            mutableStateOf(if (todayIso in dates) todayIso else dates.last())
                        }
                        val cid = activeCircle?.id
                        if (cid != null) {
                            LaunchedEffect(cid, userProfile.uid, selectedHeatDate) {
                                onObserveDayCheers(cid, userProfile.uid, selectedHeatDate)
                            }
                        }
                        val dayObj = myDays[selectedHeatDate]
                        val doneCount = myActiveHabits.count { it.id in (dayObj?.doneHabitIds.orEmpty()) }
                        val cheersForDate = cheersByOwnerDate["${userProfile.uid}:$selectedHeatDate"].orEmpty()

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SprintSectionHeader(
                                title = "Contribution Heatmap",
                                trailingText = "${dates.size} days"
                            )
                            SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                ContributionHeatmap(
                                    dates = dates,
                                    todayIso = todayIso,
                                    selectedDate = selectedHeatDate,
                                    ratioForDate = { d ->
                                        val count = myActiveHabits.count { it.id in (myDays[d]?.doneHabitIds.orEmpty()) }
                                        if (myActiveHabits.isNotEmpty()) count.toFloat() / myActiveHabits.size else 0f
                                    },
                                    onSelectDate = { selectedHeatDate = it }
                                )

                                Spacer(Modifier.height(14.dp))
                                SprintDivider()
                                Spacer(Modifier.height(12.dp))

                                // Selected Day Summary Drawer
                                SelectedDaySummaryBlock(
                                    date = selectedHeatDate,
                                    doneCount = doneCount,
                                    totalHabits = myActiveHabits.size,
                                    freshness = dayObj?.freshness,
                                    dayRating = dayObj?.dayRating,
                                    win = dayObj?.win.orEmpty(),
                                    cheers = cheersForDate,
                                    circleName = activeCircle?.name
                                )
                            }
                        }
                    }

                    // Sticky-Column Habit Spreadsheet with Completion Summary
                    item(key = "my_spreadsheet") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SprintSectionHeader(
                                title = "Habit Matrix",
                                trailingText = "Tap cells to log"
                            )
                            SprintSurface(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                PersonalHabitMatrix(
                                    habits = myActiveHabits,
                                    dates = dates,
                                    todayIso = todayIso,
                                    daysByDate = myDays,
                                    onToggleCell = onToggleMyHabitOnDate
                                )
                            }
                        }
                    }

                    // Daily Activity Timeline (Reflections & Wins)
                    item(key = "my_timeline") {
                        val entries = remember(dates, myDays) {
                            dates.reversed().mapNotNull { d ->
                                val day = myDays[d]
                                if (day != null && (day.freshness != null || day.dayRating != null || day.win.isNotBlank())) {
                                    TimelineEntry(d, day.freshness, day.dayRating, day.win)
                                } else null
                            }
                        }
                        DailyActivityTimeline(
                            title = "Daily Reflections",
                            entries = entries,
                            emptyHint = "Log sleep freshness, day rating, or a daily win on the Today tab to build your timeline."
                        )
                    }
                } else {
                    item(key = "empty_sprint_me") {
                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                            SprintEmptyState(
                                icon = Icons.Rounded.Insights,
                                title = "No habits in this sprint yet",
                                subtitle = "Add habits on the Today tab or import any Excel, Word, PDF, or CSV tracker to light up your heatmap and spreadsheet.",
                                actionLabel = "Import tracker file",
                                onAction = onImportPdfClick
                            )
                        }
                    }
                }
            } else if (selectedPeer != null && myMemberInActiveCircle != null) {
                val progressAccess = SharingEvaluator.evaluateProgress(myMemberInActiveCircle, selectedPeer)
                val reflectionsAccess = SharingEvaluator.evaluateReflections(myMemberInActiveCircle, selectedPeer)
                val bundle = peerBundles[selectedPeer.memberUid()]

                if (!progressAccess.canView) {
                    item(key = "peer_progress_locked") {
                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AvatarBadge(
                                    name = selectedPeer.displayName,
                                    colorHex = selectedPeer.avatarColor,
                                    photoUrl = selectedPeer.photoUrl,
                                    size = 50.dp
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = tokens.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${selectedPeer.displayName}'s progress is private",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.textPrimary
                                        )
                                    }
                                    Text(
                                        text = progressAccess.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                            if (!progressAccess.viewerSharesWithPeer) {
                                Spacer(Modifier.height(14.dp))
                                SprintPrimaryButton(
                                    text = "Update sharing in ${activeCircle?.name ?: "Circle"}",
                                    icon = Icons.Rounded.Shield,
                                    onClick = onOpenCircleTab,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    val summary = bundle?.summary
                    if (summary == null) {
                        item(key = "peer_no_published_yet") {
                            SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                val peerSubtitle = if (!selectedPeer.sharingConfigured) {
                                    "${selectedPeer.displayName} hasn't confirmed sharing preferences in this circle yet."
                                } else {
                                    "Syncing end-to-end encryption keys or waiting for ${selectedPeer.displayName}'s first published check-in in this circle."
                                }
                                SprintEmptyState(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "${selectedPeer.displayName} hasn't published yet",
                                    subtitle = peerSubtitle
                                )
                            }
                        }
                    } else {
                        val peerDates = SprintDateUtils.datesInRange(summary.startDate, summary.endDate)
                        val visiblePeerHabits = summary.visibleHabitsFor(userProfile.uid)
                        val peerStats = summary.viewerAdjustedStats(userProfile.uid, bundle.days, todayIso)
                        val peerWinsCount = if (reflectionsAccess.canView) {
                            peerDates.count { d -> bundle.reflections[d]?.win?.isNotBlank() == true }
                        } else 0

                        item(key = "peer_metrics_strip") {
                            SprintMetricsStrip(
                                overallPercent = peerStats.overallRatePercent,
                                totalDone = peerStats.totalDone,
                                totalPossible = peerStats.totalPossible,
                                streakDays = peerStats.currentStreak,
                                activeHabitsCount = visiblePeerHabits.size,
                                winsLogged = peerWinsCount,
                                sprintDays = peerDates.size
                            )
                        }

                        if (activeCircle != null) {
                            item(key = "peer_quick_cheer_strip") {
                                val todayCheers = cheersByOwnerDate["${selectedPeer.memberUid()}:$todayIso"].orEmpty()
                                val myTodayEmoji = todayCheers.firstOrNull { it.cheererUid == userProfile.uid }?.emoji
                                SprintSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    QuickCheerReactionRow(
                                        partnerName = selectedPeer.displayName,
                                        selectedEmoji = myTodayEmoji,
                                        onReact = { emoji ->
                                            onToggleCheer(
                                                activeCircle.id,
                                                selectedPeer.memberUid(),
                                                todayIso,
                                                emoji
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (peerDates.isNotEmpty()) {
                            // Peer Heatmap + Interactive Day Cheers Drawer
                            item(key = "peer_heatmap_${selectedPeer.memberUid()}") {
                                val defaultDate = remember(peerDates) {
                                    if (todayIso in peerDates) todayIso else peerDates.last()
                                }
                                var selectedPeerDate by rememberSaveable(activeCircle?.id, selectedPeer.memberUid()) {
                                    mutableStateOf(defaultDate)
                                }
                                if (activeCircle != null) {
                                    LaunchedEffect(activeCircle.id, selectedPeer.memberUid(), selectedPeerDate) {
                                        onObserveDayCheers(activeCircle.id, selectedPeer.memberUid(), selectedPeerDate)
                                    }
                                }
                                val dayCheers = cheersByOwnerDate["${selectedPeer.memberUid()}:$selectedPeerDate"].orEmpty()
                                val myCurrentEmoji = dayCheers.firstOrNull { it.cheererUid == userProfile.uid }?.emoji
                                val doneCount = visiblePeerHabits.count {
                                    it.id in (bundle.days[selectedPeerDate]?.doneHabitIds.orEmpty())
                                }
                                val peerRefl = if (reflectionsAccess.canView) bundle.reflections[selectedPeerDate] else null

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SprintSectionHeader(
                                        title = "${selectedPeer.displayName}'s Activity",
                                        trailingText = "Tap a day to cheer"
                                    )
                                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                        ContributionHeatmap(
                                            dates = peerDates,
                                            todayIso = todayIso,
                                            selectedDate = selectedPeerDate,
                                            ratioForDate = { d ->
                                                val count = visiblePeerHabits.count {
                                                    it.id in (bundle.days[d]?.doneHabitIds.orEmpty())
                                                }
                                                if (visiblePeerHabits.isNotEmpty()) count.toFloat() / visiblePeerHabits.size else 0f
                                            },
                                            onSelectDate = { selectedPeerDate = it }
                                        )

                                        Spacer(Modifier.height(14.dp))
                                        SprintDivider()
                                        Spacer(Modifier.height(12.dp))

                                        SelectedDaySummaryBlock(
                                            date = selectedPeerDate,
                                            doneCount = doneCount,
                                            totalHabits = visiblePeerHabits.size,
                                            freshness = peerRefl?.freshness,
                                            dayRating = peerRefl?.dayRating,
                                            win = peerRefl?.win.orEmpty(),
                                            moodTag = peerRefl?.moodTag.orEmpty(),
                                            focusMinutes = peerRefl?.focusMinutes,
                                            sleepHours = peerRefl?.sleepHours,
                                            tomorrowFocus = peerRefl?.tomorrowFocus.orEmpty(),
                                            cheers = dayCheers,
                                            circleName = activeCircle?.name
                                        )

                                        // Interactive Cheer Reaction Bar
                                        if (activeCircle != null) {
                                            Spacer(Modifier.height(12.dp))
                                            Text(
                                                text = "Cheer ${selectedPeer.displayName} for ${SprintDateUtils.formatPrettyDate(selectedPeerDate)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textSecondary
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(PeriodUtils.CHEER_EMOJIS, key = { it }) { emoji ->
                                                    val chosen = myCurrentEmoji == emoji
                                                    Surface(
                                                        color = if (chosen) tokens.accentSubtle else tokens.bgSecondary,
                                                        shape = CircleShape,
                                                        border = BorderStroke(
                                                            if (chosen) 1.5.dp else 1.dp,
                                                            if (chosen) tokens.accent else tokens.divider
                                                        ),
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(CircleShape)
                                                            .testTag("cheer_emoji_$emoji")
                                                            .clickable {
                                                                onToggleCheer(
                                                                    activeCircle.id,
                                                                    selectedPeer.memberUid(),
                                                                    selectedPeerDate,
                                                                    emoji
                                                                )
                                                            }
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(text = emoji, fontSize = 20.sp)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Peer Read-Only Habit Matrix
                            item(key = "peer_matrix") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SprintSectionHeader(
                                        title = "Shared Habit Matrix",
                                        trailingText = "Read-only"
                                    )
                                    SprintSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(14.dp)
                                    ) {
                                        Text(
                                            text = "Private or unselected habits stay hidden; masked habits show as \"Private habit\".",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        PublishedHabitMatrix(
                                            habits = visiblePeerHabits,
                                            dates = peerDates,
                                            todayIso = todayIso,
                                            daysByDate = bundle.days
                                        )
                                    }
                                }
                            }

                            // Peer Reflections Timeline or Locked State
                            item(key = "peer_reflections") {
                                if (reflectionsAccess.canView) {
                                    val entries = peerDates.reversed().mapNotNull { d ->
                                        val r = bundle.reflections[d]
                                        if (r != null && (r.freshness != null || r.dayRating != null || r.win.isNotBlank())) {
                                            TimelineEntry(d, r.freshness, r.dayRating, r.win)
                                        } else null
                                    }
                                    DailyActivityTimeline(
                                        title = "${selectedPeer.displayName}'s Reflections",
                                        entries = entries,
                                        emptyHint = "No reflections logged in this sprint yet."
                                    )
                                } else {
                                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Reflections are private",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.textPrimary
                                                )
                                                Text(
                                                    text = reflectionsAccess.reason,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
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
    }

    if (showSprintSwitcher) {
        SprintSwitcherDialog(
            sprints = personalSprints,
            activeSprintId = activeSprint?.id,
            onSelect = { sp ->
                onSelectSprint(sp.id)
                showSprintSwitcher = false
            },
            onLongPressDelete = { sp ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showSprintSwitcher = false
                sprintPendingDelete = sp
            },
            onCreateNew = {
                showSprintSwitcher = false
                showNewSprintDialog = true
            },
            onDismiss = { showSprintSwitcher = false }
        )
    }

    sprintPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { sprintPendingDelete = null },
            containerColor = tokens.surface,
            title = {
                Text(
                    text = "Delete '${target.title}'?",
                    color = tokens.textPrimary
                )
            },
            text = {
                Text(
                    text = "This permanently deletes this sprint (${target.startDate} – ${target.endDate}), its habits, and its daily check-ins.",
                    color = tokens.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSprint(target.id)
                        sprintPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_sprint_button")
                ) {
                    Text("Delete", color = tokens.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { sprintPendingDelete = null }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }

    if (showNewSprintDialog) {
        NewSprintDialog(
            previousSprint = activeSprint,
            existingSprints = personalSprints,
            circleDefaultSprint = activeCircleDefaultSprint,
            onDismiss = { showNewSprintDialog = false },
            onCreate = { title, start, end, copy, useDefault ->
                onCreateSprint(title, start, end, copy, useDefault)
                showNewSprintDialog = false
            }
        )
    }

    if (showPartnerInteractionSheet && selectedPeer != null && activeCircle != null) {
        PartnerInteractionSheet(
            partnerName = selectedPeer.displayName,
            partnerColorHex = selectedPeer.avatarColor,
            partnerPhotoUrl = selectedPeer.photoUrl,
            circleName = activeCircle.name,
            onDismiss = { showPartnerInteractionSheet = false },
            onSendNudge = { preset ->
                onSendPartnerNudge(activeCircle.id, selectedPeer.memberUid(), selectedPeer.displayName, preset)
                showPartnerInteractionSheet = false
            },
            onSendQuestion = { preset ->
                onSendPartnerQuestion(activeCircle.id, selectedPeer.memberUid(), selectedPeer.displayName, preset)
                showPartnerInteractionSheet = false
            }
        )
    }
}

@Composable
private fun MemberAvatarSelectorItem(
    name: String,
    colorHex: String,
    photoUrl: String?,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .width(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) tokens.accent else tokens.divider,
                        shape = CircleShape
                    )
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                AvatarBadge(
                    name = name,
                    colorHex = colorHex,
                    photoUrl = photoUrl,
                    size = 38.dp
                )
            }
            if (locked) {
                Surface(
                    color = tokens.surfaceVariant,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, tokens.bgPrimary),
                    modifier = Modifier.size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) tokens.textPrimary else tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SprintMetricsStrip(
    overallPercent: Int,
    totalDone: Int,
    totalPossible: Int,
    streakDays: Int,
    activeHabitsCount: Int,
    winsLogged: Int,
    sprintDays: Int
) {
    val tokens = LocalSprintTokens.current
    SprintSurface(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp)
    ) {
        // Top Row: Overall %, Check-ins, Streak
        Row(modifier = Modifier.fillMaxWidth()) {
            MetricCell(
                label = "OVERALL",
                value = "$overallPercent%",
                valueColor = tokens.accent,
                modifier = Modifier.weight(1f)
            )
            VerticalMetricDivider()
            MetricCell(
                label = "CHECK-INS",
                value = "$totalDone/$totalPossible",
                valueColor = tokens.textPrimary,
                modifier = Modifier.weight(1f)
            )
            VerticalMetricDivider()
            MetricCell(
                label = "STREAK",
                value = "${streakDays}d",
                valueColor = tokens.success,
                modifier = Modifier.weight(1f)
            )
        }
        SprintDivider()
        // Bottom Row: Active Habits, Wins Logged, Sprint Days
        Row(modifier = Modifier.fillMaxWidth()) {
            MetricCell(
                label = "HABITS",
                value = "$activeHabitsCount",
                valueColor = tokens.textPrimary,
                modifier = Modifier.weight(1f)
            )
            VerticalMetricDivider()
            MetricCell(
                label = "WINS LOGGED",
                value = "$winsLogged",
                valueColor = tokens.warning,
                modifier = Modifier.weight(1f)
            )
            VerticalMetricDivider()
            MetricCell(
                label = "DURATION",
                value = "${sprintDays}d",
                valueColor = tokens.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.6.sp,
                fontSize = 10.sp
            ),
            color = tokens.textSecondary,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun VerticalMetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(66.dp)
            .background(LocalSprintTokens.current.divider)
    )
}

@Composable
private fun ContributionHeatmap(
    dates: List<String>,
    todayIso: String,
    selectedDate: String,
    ratioForDate: (String) -> Float,
    onSelectDate: (String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    val rows = remember(dates) { dates.chunked(7) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { weekDates ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                weekDates.forEach { date ->
                    val isFuture = date > todayIso
                    val ratio = if (isFuture) 0f else ratioForDate(date)
                    val level = when {
                        isFuture || ratio <= 0f -> 0
                        ratio < 0.34f -> 1
                        ratio < 0.67f -> 2
                        ratio < 0.99f -> 3
                        else -> 4
                    }
                    val isSelected = date == selectedDate
                    val isToday = date == todayIso
                    val cellBg = tokens.heatmapLevels[level]

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isFuture) tokens.bgSecondary.copy(alpha = 0.6f) else cellBg)
                            .border(
                                width = if (isSelected) 2.dp else if (isToday) 1.dp else 0.5.dp,
                                color = when {
                                    isSelected -> tokens.textPrimary
                                    isToday -> tokens.accent
                                    else -> tokens.divider.copy(alpha = 0.5f)
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectDate(date)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = SprintDateUtils.formatDayNumber(date),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = when {
                                level >= 3 -> Color.White
                                isFuture -> tokens.textSecondary.copy(alpha = 0.4f)
                                else -> tokens.textPrimary
                            }
                        )
                    }
                }
                // Fill remaining slots in partial last row so cell sizes stay identical
                repeat(7 - weekDates.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Compact legend
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Less",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
            Spacer(Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tokens.heatmapLevels.forEach { lvlColor ->
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(lvlColor)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "More",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
private fun SelectedDaySummaryBlock(
    date: String,
    doneCount: Int,
    totalHabits: Int,
    freshness: Int?,
    dayRating: Int?,
    win: String,
    moodTag: String = "",
    focusMinutes: Int? = null,
    sleepHours: Double? = null,
    tomorrowFocus: String = "",
    cheers: List<DayCheer>,
    circleName: String?
) {
    val tokens = LocalSprintTokens.current
    val pct = if (totalHabits > 0) ((doneCount.toFloat() / totalHabits) * 100f).toInt() else 0

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = SprintDateUtils.formatPrettyDate(date),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary
            )
            SprintStatusBadge(
                label = "$doneCount/$totalHabits · $pct%",
                tint = if (pct >= 100) tokens.success else tokens.accent,
                background = if (pct >= 100) tokens.successSubtle else tokens.accentSubtle
            )
        }

        if (freshness != null || dayRating != null || moodTag.isNotBlank() || focusMinutes != null || sleepHours != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (moodTag.isNotBlank()) {
                    SprintStatusBadge(
                        label = moodTag,
                        tint = tokens.accent,
                        background = tokens.accentSubtle
                    )
                }
                if (focusMinutes != null) {
                    SprintStatusBadge(
                        label = "Focus ${focusMinutes}m",
                        tint = tokens.textPrimary,
                        background = tokens.surfaceVariant
                    )
                }
                if (sleepHours != null) {
                    SprintStatusBadge(
                        label = String.format("%.1fh sleep", sleepHours),
                        tint = tokens.textPrimary,
                        background = tokens.surfaceVariant
                    )
                }
                if (freshness != null) {
                    SprintStatusBadge(
                        label = "Fresh $freshness/10",
                        tint = tokens.textPrimary,
                        background = tokens.surfaceVariant
                    )
                }
                if (dayRating != null) {
                    SprintStatusBadge(
                        label = "Day $dayRating/10",
                        tint = tokens.textPrimary,
                        background = tokens.surfaceVariant
                    )
                }
            }
        }

        if (win.isNotBlank()) {
            Text(
                text = "“$win”",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textPrimary
            )
        }
        if (tomorrowFocus.isNotBlank()) {
            Text(
                text = "Next: $tomorrowFocus",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }

        if (cheers.isNotEmpty()) {
            Text(
                text = (circleName?.let { "$it cheers: " } ?: "Cheers: ") +
                    cheers.joinToString("  ·  ") { "${it.emoji} ${it.cheererName}" },
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accent
            )
        }
    }
}

@Composable
private fun PersonalHabitMatrix(
    habits: List<PersonalHabit>,
    dates: List<String>,
    todayIso: String,
    daysByDate: Map<String, PersonalDay>,
    onToggleCell: (habitId: String, date: String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    val hScroll = rememberScrollState()
    val pastOrTodayCount = remember(dates, todayIso) {
        dates.count { it <= todayIso }.coerceAtLeast(1)
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        // Sticky left habit column
        Column(modifier = Modifier.width(128.dp)) {
            Box(modifier = Modifier.height(38.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = "HABIT",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                    fontWeight = FontWeight.Bold,
                    color = tokens.textSecondary
                )
            }
            habits.forEach { habit ->
                val isQuit = habit.habitType() == HabitType.TO_QUIT
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isQuit) tokens.accentSecondary else tokens.accent)
                            )
                            Text(
                                text = habit.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (habit.sharedLocked) "Circle Shared" else habit.habitPrivacy().shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (habit.sharedLocked) tokens.accent else tokens.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Scrollable date grid + completion summary column at end
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dates.forEach { date ->
                    val isToday = date == todayIso
                    Column(
                        modifier = Modifier
                            .width(34.dp)
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isToday) tokens.accentSubtle else Color.Transparent),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = SprintDateUtils.formatWeekdayInitial(date),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = tokens.textSecondary
                        )
                        Text(
                            text = SprintDateUtils.formatDayNumber(date),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isToday) tokens.accent else tokens.textPrimary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .height(38.dp)
                        .padding(start = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "RATE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                        fontWeight = FontWeight.Bold,
                        color = tokens.textSecondary
                    )
                }
            }

            habits.forEach { habit ->
                val doneTotal = dates.count { d -> habit.id in (daysByDate[d]?.doneHabitIds.orEmpty()) }
                val pct = ((doneTotal.toFloat() / pastOrTodayCount) * 100f).toInt().coerceIn(0, 100)

                Row(
                    modifier = Modifier.height(44.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dates.forEach { date ->
                        val isFuture = date > todayIso
                        val done = habit.id in (daysByDate[date]?.doneHabitIds.orEmpty())
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    when {
                                        done -> tokens.accent
                                        isFuture -> tokens.bgSecondary.copy(alpha = 0.5f)
                                        else -> tokens.surfaceVariant
                                    }
                                )
                                .clickable(enabled = !isFuture) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleCell(habit.id, date)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Done",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Trailing summary: count + % + mini bar
                    Column(
                        modifier = Modifier
                            .width(86.dp)
                            .padding(start = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$doneTotal/${dates.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 10.sp),
                                color = tokens.textSecondary
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = if (pct >= 80) tokens.success else tokens.textPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(tokens.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = (pct / 100f).coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (pct >= 80) tokens.success else tokens.accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PublishedHabitMatrix(
    habits: List<PublishedHabit>,
    dates: List<String>,
    todayIso: String,
    daysByDate: Map<String, PublishedDay>
) {
    val tokens = LocalSprintTokens.current
    val hScroll = rememberScrollState()
    val pastOrTodayCount = remember(dates, todayIso) {
        dates.count { it <= todayIso }.coerceAtLeast(1)
    }

    if (habits.isEmpty()) {
        Text(
            text = "No shared habits in this sprint.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary
        )
        return
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.width(128.dp)) {
            Box(modifier = Modifier.height(38.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = "HABIT",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                    fontWeight = FontWeight.Bold,
                    color = tokens.textSecondary
                )
            }
            habits.forEach { habit ->
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (habit.masked) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = "Masked habit",
                                    tint = tokens.warning,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = habit.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = habit.habitType().shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dates.forEach { date ->
                    val isToday = date == todayIso
                    Column(
                        modifier = Modifier
                            .width(34.dp)
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isToday) tokens.accentSubtle else Color.Transparent),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = SprintDateUtils.formatWeekdayInitial(date),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = tokens.textSecondary
                        )
                        Text(
                            text = SprintDateUtils.formatDayNumber(date),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isToday) tokens.accent else tokens.textPrimary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .height(38.dp)
                        .padding(start = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "RATE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                        fontWeight = FontWeight.Bold,
                        color = tokens.textSecondary
                    )
                }
            }

            habits.forEach { habit ->
                val doneTotal = dates.count { d -> habit.id in (daysByDate[d]?.doneHabitIds.orEmpty()) }
                val pct = ((doneTotal.toFloat() / pastOrTodayCount) * 100f).toInt().coerceIn(0, 100)

                Row(
                    modifier = Modifier.height(44.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dates.forEach { date ->
                        val done = habit.id in (daysByDate[date]?.doneHabitIds.orEmpty())
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (done) tokens.accent else tokens.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Done",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .width(86.dp)
                            .padding(start = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$doneTotal/${dates.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 10.sp),
                                color = tokens.textSecondary
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = if (pct >= 80) tokens.success else tokens.textPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(tokens.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = (pct / 100f).coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (pct >= 80) tokens.success else tokens.accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class TimelineEntry(
    val date: String,
    val freshness: Int?,
    val dayRating: Int?,
    val win: String
)

@Composable
private fun DailyActivityTimeline(
    title: String,
    entries: List<TimelineEntry>,
    emptyHint: String
) {
    val tokens = LocalSprintTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SprintSectionHeader(
            title = title,
            trailingText = "${entries.size} logged"
        )
        SprintSurface(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(0.dp)
        ) {
            if (entries.isEmpty()) {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                entries.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(tokens.accent)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = SprintDateUtils.formatPrettyDate(item.date),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (item.freshness != null) {
                                        Text(
                                            text = "Sleep ${item.freshness}/10",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = tokens.textSecondary
                                        )
                                    }
                                    if (item.dayRating != null) {
                                        Text(
                                            text = "Day ${item.dayRating}/10",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = tokens.accent
                                        )
                                    }
                                }
                            }
                            if (item.win.isNotBlank()) {
                                Text(
                                    text = item.win,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                    if (idx < entries.lastIndex) {
                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SprintSwitcherDialog(
    sprints: List<PersonalSprint>,
    activeSprintId: String?,
    onSelect: (PersonalSprint) -> Unit,
    onLongPressDelete: (PersonalSprint) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    Dialog(onDismissRequest = onDismiss) {
        SprintSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Your Sprints",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Tap to open · Long-press any sprint to delete",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
                Surface(
                    color = tokens.accent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCreateNew)
                        .testTag("switcher_new_sprint_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Sprint",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            SprintDivider()
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sprints.forEach { sp ->
                    val isSelected = sp.id == activeSprintId
                    val daysCount = SprintDateUtils.datesInRange(sp.startDate, sp.endDate).size
                    Surface(
                        color = if (isSelected) tokens.accentSubtle else tokens.bgSecondary,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) tokens.accent.copy(alpha = 0.65f) else tokens.divider
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = { onSelect(sp) },
                                onLongClick = { onLongPressDelete(sp) }
                            )
                            .testTag("sprint_switcher_row_${sp.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = sp.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${sp.startDate} → ${sp.endDate} · ${daysCount}d",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = tokens.textSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active sprint",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = tokens.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun NewSprintDialog(
    previousSprint: PersonalSprint?,
    existingSprints: List<PersonalSprint>,
    circleDefaultSprint: CircleDefaultSprint?,
    onDismiss: () -> Unit,
    onCreate: (title: String, startDate: String, endDate: String, copyHabits: Boolean, useCircleDefault: Boolean) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }

    val defaultPair = remember(previousSprint?.id, existingSprints.size) {
        SprintDateUtils.nextAvailableSprintDates(
            existingSprints = existingSprints,
            previous = previousSprint,
            durationDays = circleDefaultSprint?.durationDays ?: 16
        )
    }
    val initialStart = remember(defaultPair) {
        SprintDateUtils.parseOrNull(defaultPair.first)?.let {
            if (it.isBefore(today)) today else it
        } ?: today
    }
    val initialEnd = remember(defaultPair, initialStart) {
        SprintDateUtils.parseOrNull(defaultPair.second)?.let {
            if (it.isBefore(initialStart)) initialStart.plusDays(13) else it
        } ?: initialStart.plusDays(13)
    }

    var startDate by remember { mutableStateOf<LocalDate?>(initialStart) }
    var endDate by remember { mutableStateOf<LocalDate?>(initialEnd) }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(initialStart)) }

    var useCircleDefault by remember { mutableStateOf(false) }
    var copyHabits by remember { mutableStateOf(previousSprint != null) }

    val autoTitle = remember(startDate, endDate, useCircleDefault, circleDefaultSprint?.title) {
        val s = startDate
        val e = endDate
        when {
            useCircleDefault && !circleDefaultSprint?.title.isNullOrBlank() -> circleDefaultSprint!!.title
            s != null && e != null -> SprintDateUtils.formatSprintTitle(s, e)
            else -> "New Sprint"
        }
    }
    var titleEditedManually by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(autoTitle) }
    LaunchedEffect(autoTitle) {
        if (!titleEditedManually) {
            title = autoTitle
        }
    }

    val startIso = startDate?.let(SprintDateUtils::formatIso)
    val endIso = endDate?.let(SprintDateUtils::formatIso)
    val isDuplicateDates = startIso != null && endIso != null &&
        existingSprints.any { it.startDate == startIso && it.endDate == endIso }
    val datesValid = startDate != null && endDate != null &&
        !startDate!!.isBefore(today) &&
        !endDate!!.isBefore(startDate!!) &&
        !isDuplicateDates

    val selectedDaysCount = if (startDate != null && endDate != null && !endDate!!.isBefore(startDate!!)) {
        ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1
    } else 0

    val existingDateSet = remember(existingSprints) {
        existingSprints.flatMap { sp ->
            SprintDateUtils.datesInRange(sp.startDate, sp.endDate)
        }.toSet()
    }

    Dialog(onDismissRequest = onDismiss) {
        SprintSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = tokens.accentSubtle,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "New Sprint",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Pick today or upcoming dates on the calendar",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                // Sprint Title Input
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        titleEditedManually = true
                        title = it.take(80)
                    },
                    label = { Text("Sprint title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_sprint_title_input")
                )

                // Start & End Date Summary Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateSummaryPill(
                        label = "START",
                        date = startDate,
                        highlighted = startDate != null && endDate == null,
                        modifier = Modifier.weight(1f)
                    )
                    DateSummaryPill(
                        label = if (selectedDaysCount > 0) "END · ${selectedDaysCount}D" else "END",
                        date = endDate,
                        highlighted = endDate != null,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Modern Themed Month Calendar Range Selector (past days disabled)
                SprintCalendarRangePicker(
                    displayedMonth = displayedMonth,
                    today = today,
                    selectedStart = startDate,
                    selectedEnd = endDate,
                    existingDatesIso = existingDateSet,
                    onPrevMonth = {
                        val prev = displayedMonth.minusMonths(1)
                        if (!prev.isBefore(YearMonth.from(today))) {
                            displayedMonth = prev
                        }
                    },
                    onNextMonth = { displayedMonth = displayedMonth.plusMonths(1) },
                    onTapDate = { tapped ->
                        if (tapped.isBefore(today)) return@SprintCalendarRangePicker
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val curStart = startDate
                        val curEnd = endDate
                        when {
                            curStart == null || curEnd != null || tapped.isBefore(curStart) -> {
                                startDate = tapped
                                endDate = null
                            }
                            else -> {
                                val maxEnd = curStart.plusDays(89)
                                endDate = if (tapped.isAfter(maxEnd)) maxEnd else tapped
                            }
                        }
                    }
                )

                // Quick Duration Chips
                val quickDurations = listOf(7, 14, 16, 21, 30)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickDurations.forEach { days ->
                        val active = selectedDaysCount == days
                        Surface(
                            color = if (active) tokens.accentSubtle else tokens.bgSecondary,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, if (active) tokens.accent else tokens.divider),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    val anchor = (startDate ?: today).let { if (it.isBefore(today)) today else it }
                                    startDate = anchor
                                    endDate = anchor.plusDays((days - 1).toLong())
                                    displayedMonth = YearMonth.from(anchor)
                                }
                        ) {
                            Text(
                                text = "${days}d",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) tokens.accent else tokens.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Duplicate Dates Error Banner
                if (isDuplicateDates) {
                    Surface(
                        color = tokens.dangerSubtle,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "A sprint with these exact start and end dates already exists. Choose different dates.",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.danger,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Optional Circle Default Sprint Starter Habits
                if (circleDefaultSprint != null && circleDefaultSprint.habits.isNotEmpty()) {
                    Surface(
                        color = if (useCircleDefault) tokens.accentSubtle else tokens.bgSecondary,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (useCircleDefault) tokens.accent else tokens.divider
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val next = !useCircleDefault
                                useCircleDefault = next
                                if (next) {
                                    copyHabits = false
                                    val anchor = (startDate ?: today).let { if (it.isBefore(today)) today else it }
                                    startDate = anchor
                                    endDate = anchor.plusDays((circleDefaultSprint.durationDays.coerceIn(1, 90) - 1).toLong())
                                    if (!titleEditedManually && circleDefaultSprint.title.isNotBlank()) {
                                        title = circleDefaultSprint.title
                                    }
                                }
                            }
                            .testTag("new_sprint_use_circle_default")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = useCircleDefault,
                                onCheckedChange = null
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Use circle default: ${circleDefaultSprint.sprintType}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "${circleDefaultSprint.habits.size} shared habits · editable after creating",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (previousSprint != null && !useCircleDefault) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { copyHabits = !copyHabits }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = copyHabits, onCheckedChange = { copyHabits = it })
                        Text(
                            text = "Copy habits from '${previousSprint.title}'",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary
                        )
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = tokens.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    SprintPrimaryButton(
                        text = "Create Sprint",
                        enabled = title.trim().isNotEmpty() && datesValid,
                        onClick = {
                            val s = startIso ?: return@SprintPrimaryButton
                            val e = endIso ?: return@SprintPrimaryButton
                            onCreate(title.trim(), s, e, copyHabits, useCircleDefault)
                        },
                        modifier = Modifier.testTag("create_sprint_confirm_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun DateSummaryPill(
    label: String,
    date: LocalDate?,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val fmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()) }
    Surface(
        color = if (highlighted) tokens.accentSubtle else tokens.bgSecondary,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (highlighted) tokens.accent.copy(alpha = 0.55f) else tokens.divider
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                fontWeight = FontWeight.Bold,
                color = if (highlighted) tokens.accent else tokens.textSecondary
            )
            Text(
                text = date?.format(fmt) ?: "Select date",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.SemiBold,
                color = if (date != null) tokens.textPrimary else tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SprintCalendarRangePicker(
    displayedMonth: YearMonth,
    today: LocalDate,
    selectedStart: LocalDate?,
    selectedEnd: LocalDate?,
    existingDatesIso: Set<String>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onTapDate: (LocalDate) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    val currentMonth = remember(today) { YearMonth.from(today) }
    val canGoPrev = displayedMonth.isAfter(currentMonth)

    val firstOfMonth = displayedMonth.atDay(1)
    val leadingBlanks = (firstOfMonth.dayOfWeek.value - 1) % 7 // Mon = 0 .. Sun = 6
    val totalDays = displayedMonth.lengthOfMonth()
    val cells = remember(displayedMonth) {
        buildList<LocalDate?> {
            repeat(leadingBlanks) { add(null) }
            for (day in 1..totalDays) add(displayedMonth.atDay(day))
            while (size % 7 != 0) add(null)
        }
    }
    val weeks = remember(cells) { cells.chunked(7) }
    val weekdayLabels = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

    Surface(
        color = tokens.bgSecondary,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, tokens.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Month Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPrevMonth,
                    enabled = canGoPrev,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = if (canGoPrev) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.28f)
                    )
                }
                Text(
                    text = displayedMonth.format(monthFormatter),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary
                )
                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = tokens.textPrimary
                    )
                }
            }

            // Weekday Labels
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { lbl ->
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Day Cells
            weeks.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(modifier = Modifier.weight(1f).height(38.dp))
                        } else {
                            val isPast = date.isBefore(today)
                            val isToday = date == today
                            val isStart = date == selectedStart
                            val isEnd = date == selectedEnd
                            val inRange = selectedStart != null && selectedEnd != null &&
                                date.isAfter(selectedStart) && date.isBefore(selectedEnd)
                            val iso = remember(date) { SprintDateUtils.formatIso(date) }
                            val inExistingSprint = iso in existingDatesIso

                            val cellBg = when {
                                isStart || isEnd -> tokens.accent
                                inRange -> tokens.accentSubtle
                                else -> Color.Transparent
                            }
                            val textColor = when {
                                isPast -> tokens.textSecondary.copy(alpha = 0.26f)
                                isStart || isEnd -> Color.White
                                inRange -> tokens.textPrimary
                                isToday -> tokens.accent
                                else -> tokens.textPrimary
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cellBg)
                                    .then(
                                        if (isToday && !isStart && !isEnd) {
                                            Modifier.border(1.dp, tokens.accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                        } else Modifier
                                    )
                                    .clickable(enabled = !isPast) { onTapDate(date) }
                                    .testTag("calendar_day_$iso"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = if (isStart || isEnd || isToday) FontWeight.Bold else FontWeight.Medium,
                                            textDecoration = if (isPast) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = textColor
                                    )
                                    if (inExistingSprint && !isStart && !isEnd) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isPast) tokens.textSecondary.copy(alpha = 0.25f) else tokens.accentSecondary
                                                )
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
