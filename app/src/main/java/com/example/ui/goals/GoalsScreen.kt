package com.example.ui.goals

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountabilityPresets
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.ExtendedSharingEvaluator
import com.example.data.model.GoalMilestone
import com.example.data.model.GoalPeriodType
import com.example.data.model.PeriodReview
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalTodo
import com.example.data.model.PublishedGoal
import com.example.data.model.PublishedReview
import com.example.data.model.ScheduleEvent
import com.example.data.model.ShareMode
import com.example.data.model.SprintDateUtils
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.QuickCheerReactionRow
import com.example.ui.components.SprintClockPickerDialog
import com.example.ui.components.SprintDatePickerDialog
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintEmptyState
import com.example.ui.components.SprintProgressRing
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintSegmentedControl
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(
    userProfile: UserProfile,
    circles: List<Circle>,
    activeCircle: Circle?,
    activeCircleMembers: List<CircleMember>,
    personalGoals: List<PersonalGoal>,
    personalReviews: List<PeriodReview>,
    personalTodos: List<PersonalTodo> = emptyList(),
    personalSchedule: List<ScheduleEvent> = emptyList(),
    personalHabits: List<com.example.data.model.PersonalHabit> = emptyList(),
    desiredIdentityStatement: String = "",
    identityPillars: List<com.example.data.model.IdentityPillar> = emptyList(),
    onOpenIdentity: () -> Unit = {},
    onAddLongTermGoal: (
        title: String,
        description: String,
        targetDate: String,
        category: String,
        identityPillarId: String,
        actionStep: String,
        reminders: com.example.data.model.ItemReminderConfig?
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onSavePeriodReviewWithAlignment: ((
        periodType: GoalPeriodType,
        periodKey: String,
        wins: String,
        misses: String,
        nextFocus: String,
        energyScore: Int?,
        lesson: String,
        identityAlignmentScore: Int?
    ) -> Unit)? = null,
    peerGoalsInActiveCircle: Map<String, List<PublishedGoal>>,
    peerReviewsInActiveCircle: Map<String, List<PublishedReview>>,
    onSelectCircle: (String) -> Unit,
    onAddGoal: (
        title: String,
        periodType: GoalPeriodType,
        periodKey: String,
        description: String,
        dueDate: String?,
        reminderDaysBefore: Int,
        actionStep: String,
        milestones: List<GoalMilestone>,
        category: String
    ) -> Unit,
    onUpdateGoal: (PersonalGoal) -> Unit = {},
    onToggleGoalMilestone: (PersonalGoal, String) -> Unit = { _, _ -> },
    onUpdateGoalProgress: (goalId: String, progress: Int) -> Unit,
    onDeleteGoal: (goalId: String) -> Unit,
    onQuickCheer: (circleId: String, ownerUid: String, date: String, emoji: String) -> Unit = { _, _, _, _ -> },
    onScheduleTimeForGoal: (title: String, date: String, startMinute: Int, endMinute: Int, notes: String, category: String, linkedTodoId: String, linkedGoalId: String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onSavePeriodReview: (
        periodType: GoalPeriodType,
        periodKey: String,
        wins: String,
        misses: String,
        nextFocus: String,
        energyScore: Int?,
        lesson: String
    ) -> Unit,
    onUpdateGoalsAndReviewsSharing: (
        circleId: String,
        shareGoals: ShareMode,
        shareGoalsWith: List<String>,
        shareReviews: ShareMode,
        shareReviewsWith: List<String>
    ) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var periodType by rememberSaveable { mutableStateOf(GoalPeriodType.WEEKLY) }
    var showLongTermSegment by rememberSaveable { mutableStateOf(false) }
    var viewingPeerUid by rememberSaveable(activeCircle?.id) { mutableStateOf<String?>(null) }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf("") }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var showAddLongTermDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<PersonalGoal?>(null) }
    var detailGoal by remember { mutableStateOf<PersonalGoal?>(null) }
    var schedulingGoal by remember { mutableStateOf<PersonalGoal?>(null) }
    var showSharingDialog by remember { mutableStateOf(false) }
    val todayIso = remember { SprintDateUtils.todayIso() }

    val currentPeriodKey = remember(periodType) {
        if (periodType == GoalPeriodType.WEEKLY) PeriodUtils.currentWeekKey()
        else PeriodUtils.currentMonthKey()
    }

    val myMember = remember(activeCircleMembers, userProfile.uid) {
        activeCircleMembers.firstOrNull { it.memberUid() == userProfile.uid }
    }
    val otherMembers = remember(activeCircleMembers, userProfile.uid) {
        activeCircleMembers.filter { it.memberUid() != userProfile.uid }
    }
    val selectedPeer = remember(viewingPeerUid, otherMembers) {
        otherMembers.firstOrNull { it.memberUid() == viewingPeerUid }
    }

    val myFilteredGoals = remember(personalGoals, periodType, currentPeriodKey, selectedCategoryFilter) {
        personalGoals.filter { g ->
            g.goalHorizon() != com.example.data.model.GoalHorizon.LONG_TERM &&
                g.type() == periodType &&
                g.periodKey == currentPeriodKey &&
                (selectedCategoryFilter.isBlank() || g.category == selectedCategoryFilter)
        }
    }
    val myLongTermGoals = remember(personalGoals, selectedCategoryFilter) {
        personalGoals.filter { g ->
            g.goalHorizon() == com.example.data.model.GoalHorizon.LONG_TERM &&
                (selectedCategoryFilter.isBlank() || g.category == selectedCategoryFilter)
        }
    }
    val myCurrentReview = remember(personalReviews, periodType, currentPeriodKey) {
        personalReviews.firstOrNull { it.type() == periodType && it.periodKey == currentPeriodKey }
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
            // 1. Header + Weekly/Monthly/Long-term Segmented Control + Circle/Member Selector
            item(key = "goals_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (com.example.AppConfig.ENABLE_IDENTITY && desiredIdentityStatement.isNotBlank()) {
                        BecomingStrip(
                            desiredStatement = desiredIdentityStatement,
                            onClick = onOpenIdentity
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Goals",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (showLongTermSegment) "Long-term horizon" else PeriodUtils.prettyPeriodLabel(periodType, currentPeriodKey),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.accent
                            )
                        }
                        if (selectedPeer == null) {
                            Surface(
                                color = tokens.accent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("goals_add_button")
                                    .clickable {
                                        if (showLongTermSegment) showAddLongTermDialog = true
                                        else showAddGoalDialog = true
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add goal",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    val segOptions = if (com.example.AppConfig.ENABLE_LONG_TERM_GOALS) {
                        listOf("Weekly", "Monthly", "Long-term")
                    } else {
                        listOf("Weekly", "Monthly")
                    }
                    val activeSeg = when {
                        showLongTermSegment && com.example.AppConfig.ENABLE_LONG_TERM_GOALS -> "Long-term"
                        periodType == GoalPeriodType.MONTHLY -> "Monthly"
                        else -> "Weekly"
                    }
                    SprintSegmentedControl(
                        options = segOptions,
                        selected = activeSeg,
                        labelFor = { it },
                        onSelect = { sel ->
                            when (sel) {
                                "Long-term" -> showLongTermSegment = true
                                "Monthly" -> {
                                    showLongTermSegment = false
                                    periodType = GoalPeriodType.MONTHLY
                                }
                                else -> {
                                    showLongTermSegment = false
                                    periodType = GoalPeriodType.WEEKLY
                                }
                            }
                        }
                    )

                    if (circles.isNotEmpty()) {
                        if (circles.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(circles, key = { it.id }) { c ->
                                    val selected = c.id == activeCircle?.id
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
                                                onSelectCircle(c.id)
                                                viewingPeerUid = null
                                            }
                                    ) {
                                        Text(
                                            text = c.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) tokens.accent else tokens.textSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Avatar Member Strip
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "goals_member_me") {
                                val selected = selectedPeer == null
                                Surface(
                                    color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) tokens.accent else tokens.divider),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewingPeerUid = null }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AvatarBadge(
                                            name = userProfile.displayName,
                                            colorHex = userProfile.avatarColor,
                                            photoUrl = userProfile.photoUrl,
                                            size = 20.dp
                                        )
                                        Text(
                                            text = "Me",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) tokens.accent else tokens.textPrimary
                                        )
                                    }
                                }
                            }
                            items(otherMembers, key = { it.memberUid() }) { peer ->
                                val unlocked = myMember != null &&
                                    (ExtendedSharingEvaluator.evaluateGoals(myMember, peer).canView ||
                                        ExtendedSharingEvaluator.evaluateReviews(myMember, peer).canView)
                                val selected = viewingPeerUid == peer.memberUid()
                                Surface(
                                    color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) tokens.accent else tokens.divider),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewingPeerUid = peer.memberUid() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AvatarBadge(
                                            name = peer.displayName,
                                            colorHex = peer.avatarColor,
                                            photoUrl = peer.photoUrl,
                                            size = 20.dp
                                        )
                                        Text(
                                            text = peer.displayName.split(" ").firstOrNull() ?: peer.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) tokens.accent else tokens.textPrimary
                                        )
                                        if (!unlocked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Locked",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sharing Control Bar
            if (activeCircle != null && myMember != null) {
                item(key = "goals_sharing_summary") {
                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        onClick = { showSharingDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = tokens.accentSubtle,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sharing · ${activeCircle.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Goals: ${myMember.goalsShareMode().shortLabel} · Reviews: ${myMember.reviewsShareMode().shortLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.accent,
                                modifier = Modifier
                                    .testTag("goals_edit_sharing_button")
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (selectedPeer == null) {
                // Growth Summary Strip
                item(key = "my_goals_growth_hero") {
                    val avgPct = remember(myFilteredGoals) {
                        if (myFilteredGoals.isEmpty()) 0 else myFilteredGoals.map { it.effectiveProgress() }.average().roundToInt()
                    }
                    val completedCount = remember(myFilteredGoals) {
                        myFilteredGoals.count { it.effectiveProgress() >= 100 }
                    }
                    val dueSoonCount = remember(myFilteredGoals, todayIso) {
                        myFilteredGoals.count { it.isInReminderWindow(todayIso) }
                    }
                    GoalsGrowthSummaryCard(
                        periodLabel = periodType.label,
                        avgPercent = avgPct,
                        completedCount = completedCount,
                        totalCount = myFilteredGoals.size,
                        dueSoonCount = dueSoonCount
                    )
                }

                // MY GOALS LIST
                item(key = "my_goals_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SprintSectionHeader(
                            title = "${periodType.label} Objectives",
                            trailingText = "${myFilteredGoals.size} active"
                        )
                        CategoryChipRow(
                            selectedCode = selectedCategoryFilter,
                            onSelect = { selectedCategoryFilter = it },
                            includeAllOption = true,
                            allLabel = "All"
                        )
                        if (showLongTermSegment && com.example.AppConfig.ENABLE_LONG_TERM_GOALS) {
                            if (myLongTermGoals.isEmpty()) {
                                SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                    SprintEmptyState(
                                        icon = Icons.Rounded.Flag,
                                        title = "No long-term goals yet",
                                        subtitle = "Set 3-month, 6-month, 1-year, or custom-date outcomes and link weekly/monthly goals, tasks, blocks, and habits.",
                                        actionLabel = "Add Long-term Goal",
                                        onAction = { showAddLongTermDialog = true }
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    myLongTermGoals.forEach { goal ->
                                        LongTermGoalCard(
                                            goal = goal,
                                            allGoals = personalGoals,
                                            linkedTodos = personalTodos.filter { it.linkedGoalId == goal.id },
                                            linkedEvents = personalSchedule.filter { it.linkedGoalId == goal.id },
                                            linkedHabits = personalHabits.filter { it.linkedGoalId == goal.id },
                                            pillars = identityPillars,
                                            onOpenDetail = { detailGoal = goal },
                                            onEdit = { editingGoal = goal }
                                        )
                                    }
                                }
                            }
                        } else if (myFilteredGoals.isEmpty()) {
                            SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                SprintEmptyState(
                                    icon = Icons.Rounded.Flag,
                                    title = "No ${periodType.label.lowercase()} goals yet",
                                    subtitle = "Set clear outcomes with categories, milestones, due-date reminders, and scheduled focus blocks.",
                                    actionLabel = "Add ${periodType.label} Goal",
                                    onAction = { showAddGoalDialog = true }
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                myFilteredGoals.forEach { goal ->
                                    val linkedTodos = personalTodos.filter { it.linkedGoalId == goal.id }
                                    val linkedTodoIds = linkedTodos.map { it.id }.toSet()
                                    val scheduledMins = personalSchedule
                                        .filter { it.linkedGoalId == goal.id || it.linkedTodoId in linkedTodoIds }
                                        .sumOf { (it.endMinute - it.startMinute).coerceAtLeast(0) }
                                    EditableGoalCard(
                                        goal = goal,
                                        todayIso = todayIso,
                                        sharingLabel = myMember?.goalsShareMode()?.shortLabel ?: "Private",
                                        linkedTasksDone = linkedTodos.count { it.done },
                                        linkedTasksTotal = linkedTodos.size,
                                        scheduledMinutes = scheduledMins,
                                        onProgressChange = { pct -> onUpdateGoalProgress(goal.id, pct) },
                                        onToggleMilestone = { milestoneId -> onToggleGoalMilestone(goal, milestoneId) },
                                        onScheduleTime = { schedulingGoal = goal },
                                        onEdit = { detailGoal = goal },
                                        onDelete = { onDeleteGoal(goal.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // MY JOURNAL-STYLE END-OF-PERIOD REVIEW (AUTO-SAVES)
                if (!showLongTermSegment) {
                    item(key = "my_period_review_${periodType.name}_$currentPeriodKey") {
                        val trend = remember(personalReviews, periodType) {
                            personalReviews
                                .filter { it.type() == periodType && it.identityAlignmentScore != null }
                                .sortedBy { it.periodKey }
                                .takeLast(6)
                        }
                        EditablePeriodReviewCard(
                            periodType = periodType,
                            periodKey = currentPeriodKey,
                            existing = myCurrentReview,
                            alignmentTrend = trend,
                            onAutoSave = { wins, misses, nextFocus, energyScore, lesson, alignmentScore ->
                                if (onSavePeriodReviewWithAlignment != null) {
                                    onSavePeriodReviewWithAlignment(periodType, currentPeriodKey, wins, misses, nextFocus, energyScore, lesson, alignmentScore)
                                } else {
                                    onSavePeriodReview(periodType, currentPeriodKey, wins, misses, nextFocus, energyScore, lesson)
                                }
                            }
                        )
                    }
                }
            } else if (myMember != null) {
                val goalsAccess = ExtendedSharingEvaluator.evaluateGoals(myMember, selectedPeer)
                val reviewsAccess = ExtendedSharingEvaluator.evaluateReviews(myMember, selectedPeer)

                item(key = "peer_goals_card") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(title = "${selectedPeer.displayName}'s ${periodType.label} Goals")
                        if (activeCircle != null) {
                            SprintSurface(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                QuickCheerReactionRow(
                                    partnerName = selectedPeer.displayName,
                                    onReact = { emoji ->
                                        onQuickCheer(activeCircle.id, selectedPeer.memberUid(), todayIso, emoji)
                                    }
                                )
                            }
                        }
                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                            if (!goalsAccess.canView) {
                                LockedBanner(
                                    title = "${selectedPeer.displayName}'s goals are private",
                                    reason = goalsAccess.reason
                                )
                            } else {
                                val peerGoals = peerGoalsInActiveCircle[selectedPeer.memberUid()].orEmpty()
                                    .filter { it.type() == periodType && it.periodKey == currentPeriodKey }
                                if (peerGoals.isEmpty()) {
                                    Text(
                                        text = "No ${periodType.label.lowercase()} goals shared for this period yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        peerGoals.forEach { g ->
                                            val eff = g.effectiveProgress()
                                            val done = eff >= 100
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = g.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = tokens.textPrimary,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Text(
                                                        text = "$eff%",
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontFamily = MonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (done) tokens.success else tokens.accent
                                                    )
                                                }
                                                if (g.description.isNotBlank()) {
                                                    Text(
                                                        text = g.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = tokens.textSecondary
                                                    )
                                                }
                                                if (!g.dueDate.isNullOrBlank()) {
                                                    Text(
                                                        text = "Due ${g.dueDate}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tokens.accent
                                                    )
                                                }
                                                if (g.actionStep.isNotBlank()) {
                                                    Text(
                                                        text = "Next action: ${g.actionStep}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = tokens.textSecondary
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(tokens.surfaceVariant)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(fraction = (eff / 100f).coerceIn(0f, 1f))
                                                            .height(6.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(if (done) tokens.success else tokens.accent)
                                                    )
                                                }
                                                if (g.milestones.isNotEmpty()) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        g.milestones.forEach { m ->
                                                            Text(
                                                                text = "${if (m.done) "✓" else "○"} ${m.title}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (m.done) tokens.success else tokens.textSecondary,
                                                                textDecoration = if (m.done) TextDecoration.LineThrough else null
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

                item(key = "peer_review_card") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(title = "${selectedPeer.displayName}'s ${periodType.label} Review")
                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                            if (!reviewsAccess.canView) {
                                LockedBanner(
                                    title = "${selectedPeer.displayName}'s review is private",
                                    reason = reviewsAccess.reason
                                )
                            } else {
                                val review = peerReviewsInActiveCircle[selectedPeer.memberUid()].orEmpty()
                                    .firstOrNull { it.type() == periodType && it.periodKey == currentPeriodKey }
                                val hasContent = review != null && (
                                    review.wins.isNotBlank() ||
                                        review.misses.isNotBlank() ||
                                        review.nextFocus.isNotBlank() ||
                                        review.lesson.isNotBlank() ||
                                        review.energyScore != null
                                    )
                                if (!hasContent || review == null) {
                                    Text(
                                        text = "No review written for this period yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        review.energyScore?.let { score ->
                                            SprintStatusBadge(
                                                label = "Energy & focus: $score/10",
                                                tint = tokens.accent,
                                                background = tokens.accentSubtle
                                            )
                                        }
                                        if (review.wins.isNotBlank()) {
                                            ReviewReadBlock("Wins", review.wins, tokens.success)
                                        }
                                        if (review.misses.isNotBlank()) {
                                            ReviewReadBlock("Misses", review.misses, tokens.warning)
                                        }
                                        if (review.lesson.isNotBlank()) {
                                            ReviewReadBlock("Key Lesson", review.lesson, tokens.accentSecondary)
                                        }
                                        if (review.nextFocus.isNotBlank()) {
                                            ReviewReadBlock("Next Focus", review.nextFocus, tokens.accent)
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

    if (showAddLongTermDialog) {
        AddLongTermGoalDialog(
            pillars = identityPillars,
            onDismiss = { showAddLongTermDialog = false },
            onCreate = { title, desc, targetDate, category, pillarId, actionStep, reminders ->
                onAddLongTermGoal(title, desc, targetDate, category, pillarId, actionStep, reminders)
                showAddLongTermDialog = false
            }
        )
    }

    detailGoal?.let { g ->
        GoalDetailDialog(
            goal = g,
            allGoals = personalGoals,
            todos = personalTodos,
            events = personalSchedule,
            habits = personalHabits,
            pillars = identityPillars,
            onScheduleBlockForGoal = {
                detailGoal = null
                schedulingGoal = it
            },
            onEdit = {
                detailGoal = null
                editingGoal = g
            },
            onDismiss = { detailGoal = null }
        )
    }

    if (showAddGoalDialog) {
        GoalEditorDialog(
            dialogTitle = "New ${periodType.label} Goal",
            confirmLabel = "Create Goal",
            periodType = periodType,
            existingGoal = null,
            defaultCategory = selectedCategoryFilter,
            onDismiss = { showAddGoalDialog = false },
            onSave = { title, description, dueDate, reminderDaysBefore, actionStep, milestones, category ->
                onAddGoal(
                    title,
                    periodType,
                    currentPeriodKey,
                    description,
                    dueDate,
                    reminderDaysBefore,
                    actionStep,
                    milestones,
                    category
                )
                showAddGoalDialog = false
            }
        )
    }

    editingGoal?.let { targetGoal ->
        GoalEditorDialog(
            dialogTitle = "Edit ${if (targetGoal.goalHorizon() == com.example.data.model.GoalHorizon.LONG_TERM) "Long-term" else periodType.label} Goal",
            confirmLabel = "Save",
            periodType = periodType,
            existingGoal = targetGoal,
            allGoals = personalGoals,
            identityPillars = identityPillars,
            onDismiss = { editingGoal = null },
            onSave = { title, description, dueDate, reminderDaysBefore, actionStep, milestones, category ->
                val recomputedProgress = if (milestones.isNotEmpty()) {
                    ((milestones.count { it.done } * 100f) / milestones.size).roundToInt().coerceIn(0, 100)
                } else {
                    targetGoal.progress
                }
                onUpdateGoal(
                    targetGoal.copy(
                        title = title,
                        category = category,
                        description = description,
                        dueDate = dueDate,
                        targetDate = if (targetGoal.goalHorizon() == com.example.data.model.GoalHorizon.LONG_TERM) dueDate else targetGoal.targetDate,
                        reminderDaysBefore = reminderDaysBefore,
                        actionStep = actionStep,
                        milestones = milestones,
                        progress = recomputedProgress
                    )
                )
                editingGoal = null
            },
            onSaveExtras = { parentGoalId, identityPillarId, reminders ->
                onUpdateGoal(
                    targetGoal.copy(
                        parentGoalId = parentGoalId,
                        identityPillarId = identityPillarId,
                        reminders = reminders
                    )
                )
            }
        )
    }

    schedulingGoal?.let { goal ->
        val goalTodos = personalTodos.filter { it.linkedGoalId == goal.id && !it.done }
        AllocateGoalTimeDialog(
            goal = goal,
            goalTodos = goalTodos,
            todayIso = todayIso,
            onDismiss = { schedulingGoal = null },
            onConfirm = { title, date, startMin, endMin, notes, linkedTodoId ->
                onScheduleTimeForGoal(
                    title,
                    date,
                    startMin,
                    endMin,
                    notes,
                    goal.category,
                    linkedTodoId,
                    goal.id
                )
                schedulingGoal = null
            }
        )
    }

    if (showSharingDialog && activeCircle != null && myMember != null) {
        GoalsAndReviewsSharingDialog(
            circleName = activeCircle.name,
            myMember = myMember,
            otherMembers = otherMembers,
            onDismiss = { showSharingDialog = false },
            onSave = { gm, gw, rm, rw ->
                onUpdateGoalsAndReviewsSharing(activeCircle.id, gm, gw, rm, rw)
                showSharingDialog = false
            }
        )
    }
}

@Composable
private fun GoalsGrowthSummaryCard(
    periodLabel: String,
    avgPercent: Int,
    completedCount: Int,
    totalCount: Int,
    dueSoonCount: Int = 0
) {
    val tokens = LocalSprintTokens.current
    SprintSurface(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SprintProgressRing(
                done = avgPercent,
                total = 100,
                size = 86.dp,
                strokeWidth = 8.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$periodLabel Momentum",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary
                )
                Text(
                    text = if (totalCount == 0) {
                        "Add an objective with milestones and a due-date reminder."
                    } else {
                        "$completedCount of $totalCount goals completed · $avgPercent% average progress"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (completedCount > 0) {
                        SprintStatusBadge(
                            label = "$completedCount completed",
                            icon = Icons.Rounded.CheckCircle,
                            tint = tokens.success,
                            background = tokens.successSubtle
                        )
                    }
                    if (dueSoonCount > 0) {
                        SprintStatusBadge(
                            label = "$dueSoonCount due soon",
                            icon = Icons.Rounded.NotificationsActive,
                            tint = tokens.warning,
                            background = tokens.warning.copy(alpha = 0.14f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableGoalCard(
    goal: PersonalGoal,
    todayIso: String,
    sharingLabel: String,
    linkedTasksDone: Int = 0,
    linkedTasksTotal: Int = 0,
    scheduledMinutes: Int = 0,
    onProgressChange: (Int) -> Unit,
    onToggleMilestone: (String) -> Unit,
    onScheduleTime: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val hasMilestones = goal.milestones.isNotEmpty()
    val effectivePct = goal.effectiveProgress()
    var sliderValue by remember(goal.id, effectivePct) { mutableFloatStateOf(effectivePct.toFloat()) }
    val pct = if (hasMilestones) effectivePct else sliderValue.roundToInt()
    val isComplete = pct >= 100
    val daysLeft = goal.daysUntilDue(todayIso)
    val inReminderWindow = goal.isInReminderWindow(todayIso)

    SprintSurface(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (goal.description.isNotBlank()) {
                    Text(
                        text = goal.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (goal.category.isNotBlank()) {
                        item(key = "cat") {
                            CategoryIconBadge(goal.category)
                        }
                    }
                    item(key = "share") {
                        SprintStatusBadge(
                            label = sharingLabel,
                            tint = tokens.textSecondary,
                            background = tokens.surfaceVariant
                        )
                    }
                    if (!goal.dueDate.isNullOrBlank()) {
                        item(key = "due") {
                            val dueLabel = when {
                                daysLeft == null -> "Due ${goal.dueDate}"
                                daysLeft < 0 -> "Overdue (${-daysLeft}d)"
                                daysLeft == 0 -> "Due today"
                                daysLeft == 1 -> "Due tomorrow"
                                else -> "Due in ${daysLeft}d"
                            }
                            val dueTint = when {
                                isComplete -> tokens.success
                                daysLeft != null && daysLeft <= 0 -> tokens.warning
                                inReminderWindow -> tokens.accent
                                else -> tokens.textSecondary
                            }
                            SprintStatusBadge(
                                label = dueLabel,
                                icon = Icons.Rounded.CalendarMonth,
                                tint = dueTint,
                                background = dueTint.copy(alpha = 0.14f)
                            )
                        }
                    }
                    if (scheduledMinutes > 0) {
                        item(key = "alloc_time") {
                            SprintStatusBadge(
                                label = "${PeriodUtils.formatDurationMinutes(scheduledMinutes)} scheduled",
                                icon = Icons.Rounded.AccessTime,
                                tint = tokens.accent,
                                background = tokens.accentSubtle
                            )
                        }
                    }
                    if (linkedTasksTotal > 0) {
                        item(key = "linked_tasks") {
                            SprintStatusBadge(
                                label = "$linkedTasksDone/$linkedTasksTotal tasks",
                                tint = tokens.success,
                                background = tokens.successSubtle
                            )
                        }
                    }
                }
            }
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isComplete) tokens.success else tokens.accent
            )
            IconButton(onClick = onScheduleTime) {
                Icon(
                    imageVector = Icons.Rounded.AccessTime,
                    contentDescription = "Allocate schedule time",
                    tint = tokens.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit goal",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete goal",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (inReminderWindow && !isComplete) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tokens.warning.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = tokens.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Take a small step today",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.warning
                        )
                        val hintText = goal.actionStep.ifBlank {
                            goal.milestones.firstOrNull { !it.done }?.title
                                ?: "Spend 10–15 minutes moving this goal forward."
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        } else if (goal.actionStep.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Small action: ${goal.actionStep}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.accent
            )
        }

        Spacer(Modifier.height(10.dp))
        // Crisp proportional bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(tokens.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (pct / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isComplete) tokens.success else tokens.accent)
            )
        }

        if (hasMilestones) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Milestones (${goal.milestones.count { it.done }}/${goal.milestones.size} done · auto-progress)",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
                goal.milestones.forEach { milestone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleMilestone(milestone.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = milestone.done,
                            onCheckedChange = { onToggleMilestone(milestone.id) }
                        )
                        Text(
                            text = milestone.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (milestone.done) tokens.textSecondary else tokens.textPrimary,
                            textDecoration = if (milestone.done) TextDecoration.LineThrough else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = { onProgressChange(sliderValue.roundToInt()) },
                valueRange = 0f..100f,
                steps = 19,
                colors = SliderDefaults.colors(
                    thumbColor = if (isComplete) tokens.success else tokens.accent,
                    activeTrackColor = if (isComplete) tokens.success else tokens.accent,
                    inactiveTrackColor = tokens.surfaceVariant
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                if (pct < 100) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val next = (pct + 25).coerceAtMost(100)
                            sliderValue = next.toFloat()
                            onProgressChange(next)
                        },
                        label = { Text("+25%") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            sliderValue = 100f
                            onProgressChange(100)
                        },
                        label = { Text("Mark 100%") }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditablePeriodReviewCard(
    periodType: GoalPeriodType,
    periodKey: String,
    existing: PeriodReview?,
    alignmentTrend: List<PeriodReview> = emptyList(),
    onAutoSave: (wins: String, misses: String, nextFocus: String, energyScore: Int?, lesson: String, identityAlignmentScore: Int?) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var wins by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.wins.orEmpty()) }
    var misses by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.misses.orEmpty()) }
    var nextFocus by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.nextFocus.orEmpty()) }
    var energyScore by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.energyScore) }
    var lesson by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.lesson.orEmpty()) }
    var alignmentScore by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.identityAlignmentScore) }

    LaunchedEffect(wins, misses, nextFocus, energyScore, lesson, alignmentScore) {
        val changed = wins != (existing?.wins.orEmpty()) ||
            misses != (existing?.misses.orEmpty()) ||
            nextFocus != (existing?.nextFocus.orEmpty()) ||
            energyScore != existing?.energyScore ||
            lesson != (existing?.lesson.orEmpty()) ||
            alignmentScore != existing?.identityAlignmentScore
        if (changed) {
            delay(800)
            onAutoSave(wins, misses, nextFocus, energyScore, lesson, alignmentScore)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SprintSectionHeader(
            title = "${periodType.label} Reflection",
            trailingText = "Auto-saves"
        )
        SprintSurface(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "ENERGY & FOCUS THIS PERIOD",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = tokens.accent
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items((1..10).toList()) { score ->
                    val selected = energyScore == score
                    FilterChip(
                        selected = selected,
                        onClick = { energyScore = if (selected) null else score },
                        label = {
                            Text(
                                text = "$score",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SprintDivider()
            Spacer(Modifier.height(12.dp))
            JournalPromptField(
                label = "Wins",
                placeholder = "What moved the needle this period?",
                accentColor = tokens.success,
                value = wins,
                onValueChange = { wins = it.take(600) },
                modifier = Modifier.testTag("review_wins_input")
            )
            Spacer(Modifier.height(12.dp))
            SprintDivider()
            Spacer(Modifier.height(12.dp))
            JournalPromptField(
                label = "Misses & Friction",
                placeholder = "What created friction or got missed?",
                accentColor = tokens.warning,
                value = misses,
                onValueChange = { misses = it.take(600) },
                modifier = Modifier.testTag("review_misses_input")
            )
            Spacer(Modifier.height(12.dp))
            SprintDivider()
            Spacer(Modifier.height(12.dp))
            JournalPromptField(
                label = "Key Lesson",
                placeholder = "What takeaway or adjustment will you apply next?",
                accentColor = tokens.accentSecondary,
                value = lesson,
                onValueChange = { lesson = it.take(600) },
                modifier = Modifier.testTag("review_lesson_input")
            )
            Spacer(Modifier.height(12.dp))
            SprintDivider()
            Spacer(Modifier.height(12.dp))
            JournalPromptField(
                label = "Next Focus",
                placeholder = "One clear priority for the next period",
                accentColor = tokens.accent,
                value = nextFocus,
                onValueChange = { nextFocus = it.take(600) },
                modifier = Modifier.testTag("review_next_focus_input")
            )
            if (com.example.AppConfig.ENABLE_IDENTITY && periodType == GoalPeriodType.WEEKLY) {
                Spacer(Modifier.height(12.dp))
                SprintDivider()
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "How close am I to my desired identity?",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = alignmentScore?.let { "$it/10" } ?: "—",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = tokens.accent
                    )
                }
                Slider(
                    value = (alignmentScore ?: 5).toFloat(),
                    onValueChange = { alignmentScore = it.roundToInt().coerceIn(1, 10) },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.accent,
                        activeTrackColor = tokens.accent,
                        inactiveTrackColor = tokens.surfaceVariant
                    )
                )
                if (alignmentTrend.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(alignmentTrend, key = { it.periodKey }) { rev ->
                            SprintStatusBadge(
                                label = "${rev.periodKey.takeLast(3)}: ${rev.identityAlignmentScore}/10",
                                tint = tokens.accent,
                                background = tokens.accentSubtle
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalEditorDialog(
    dialogTitle: String,
    confirmLabel: String,
    periodType: GoalPeriodType,
    existingGoal: PersonalGoal?,
    defaultCategory: String = "",
    allGoals: List<PersonalGoal> = emptyList(),
    identityPillars: List<com.example.data.model.IdentityPillar> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        dueDate: String?,
        reminderDaysBefore: Int,
        actionStep: String,
        milestones: List<GoalMilestone>,
        category: String
    ) -> Unit,
    onSaveExtras: ((parentGoalId: String, identityPillarId: String, reminders: com.example.data.model.ItemReminderConfig?) -> Unit)? = null
) {
    val tokens = LocalSprintTokens.current
    var title by remember { mutableStateOf(existingGoal?.title.orEmpty()) }
    var category by remember { mutableStateOf(existingGoal?.category ?: defaultCategory) }
    var description by remember { mutableStateOf(existingGoal?.description.orEmpty()) }
    var actionStep by remember { mutableStateOf(existingGoal?.actionStep.orEmpty()) }
    var dueDate by remember { mutableStateOf(existingGoal?.effectiveTargetDate()) }
    var reminderDaysBefore by remember { mutableIntStateOf(existingGoal?.reminderDaysBefore ?: 3) }
    var parentGoalId by remember { mutableStateOf(existingGoal?.parentGoalId.orEmpty()) }
    var identityPillarId by remember { mutableStateOf(existingGoal?.identityPillarId.orEmpty()) }
    var reminderCfg by remember {
        mutableStateOf(
            existingGoal?.effectiveReminders() ?: com.example.data.model.ItemReminderConfig()
        )
    }
    var newMilestoneText by remember { mutableStateOf("") }
    val milestones = remember {
        mutableStateListOf<GoalMilestone>().apply {
            addAll(existingGoal?.milestones.orEmpty())
        }
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val endOfWeekIso = remember(today) {
        today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toString()
    }
    val endOfMonthIso = remember(today) {
        today.withDayOfMonth(today.lengthOfMonth()).toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Goal title") },
                    placeholder = { Text("e.g., Ship v1 onboarding flow") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_title_input")
                )
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                CategoryChipRow(
                    selectedCode = category,
                    onSelect = { category = it }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Why this matters (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = actionStep,
                    onValueChange = { actionStep = it.take(180) },
                    label = { Text("Small action step for reminders") },
                    placeholder = { Text("e.g., Spend 15 mins drafting spec") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Due Date",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = dueDate == null,
                            onClick = { dueDate = null },
                            label = { Text("None") }
                        )
                    }
                    item {
                        val threeDays = today.plusDays(3).toString()
                        FilterChip(
                            selected = dueDate == threeDays,
                            onClick = { dueDate = threeDays },
                            label = { Text("In 3d") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = dueDate == endOfWeekIso,
                            onClick = { dueDate = endOfWeekIso },
                            label = { Text("End of week") }
                        )
                    }
                    if (periodType == GoalPeriodType.MONTHLY) {
                        item {
                            FilterChip(
                                selected = dueDate == endOfMonthIso,
                                onClick = { dueDate = endOfMonthIso },
                                label = { Text("End of month") }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(dueDate?.let { "Target date: $it" } ?: "Pick due date on calendar")
                }

                if (dueDate != null) {
                    Text(
                        text = "Remind me before due date",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(0, 1, 2, 3, 5, 7)) { days ->
                            FilterChip(
                                selected = reminderDaysBefore == days,
                                onClick = { reminderDaysBefore = days },
                                label = { Text(if (days == 0) "On due day" else "${days}d before") }
                            )
                        }
                    }
                }
                if (existingGoal != null && existingGoal.goalHorizon() != com.example.data.model.GoalHorizon.LONG_TERM) {
                    com.example.ui.components.GoalLinkChipRow(
                        goals = allGoals,
                        selectedGoalId = parentGoalId,
                        onSelect = { parentGoalId = it },
                        label = "Parent long-term goal (optional)",
                        includeLongTermOnly = true,
                        excludeGoalId = existingGoal.id
                    )
                }
                com.example.ui.components.IdentityPillarChipRow(
                    pillars = identityPillars,
                    selectedPillarId = identityPillarId,
                    onSelect = { identityPillarId = it }
                )
                if (com.example.AppConfig.ENABLE_ENHANCED_REMINDERS) {
                    com.example.ui.components.ReminderConfigEditor(
                        config = reminderCfg,
                        onChange = { reminderCfg = it },
                        defaultHour = 9,
                        defaultMinute = 0
                    )
                }

                Text(
                    text = "Milestones (auto-calculate %)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newMilestoneText,
                        onValueChange = { newMilestoneText = it.take(100) },
                        placeholder = { Text("Add milestone step") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val trimmed = newMilestoneText.trim()
                            if (trimmed.isNotEmpty()) {
                                milestones.add(
                                    GoalMilestone(
                                        id = UUID.randomUUID().toString(),
                                        title = trimmed,
                                        done = false
                                    )
                                )
                                newMilestoneText = ""
                            }
                        },
                        enabled = newMilestoneText.trim().isNotEmpty()
                    ) { Text("Add") }
                }
                milestones.forEachIndexed { idx, milestone ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}. ${milestone.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { milestones.removeAt(idx) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove milestone",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trailing = newMilestoneText.trim()
                    val finalMilestones = if (trailing.isNotEmpty()) {
                        milestones.toList() + GoalMilestone(
                            id = UUID.randomUUID().toString(),
                            title = trailing,
                            done = false
                        )
                    } else {
                        milestones.toList()
                    }
                    onSaveExtras?.invoke(parentGoalId, identityPillarId, reminderCfg.takeIf { it.enabled })
                    onSave(
                        title.trim(),
                        description.trim(),
                        dueDate,
                        reminderDaysBefore,
                        actionStep.trim(),
                        finalMilestones,
                        category
                    )
                },
                enabled = title.trim().isNotEmpty()
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        SprintDatePickerDialog(
            initialDateIso = dueDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                dueDate = it
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun AllocateGoalTimeDialog(
    goal: PersonalGoal,
    goalTodos: List<PersonalTodo>,
    todayIso: String,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        linkedTodoId: String
    ) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var title by remember { mutableStateOf("Work on: ${goal.title}".take(120)) }
    var date by remember { mutableStateOf(todayIso) }
    var startMinute by remember { mutableIntStateOf(9 * 60) }
    var endMinute by remember { mutableIntStateOf(10 * 60) }
    var notes by remember { mutableStateOf(goal.actionStep) }
    var linkedTodoId by remember { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showStartClock by remember { mutableStateOf(false) }
    var showEndClock by remember { mutableStateOf(false) }
    val durationMins = (endMinute - startMinute).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allocate Schedule Time") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Goal: ${goal.title}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accent
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Focus block title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (goalTodos.isNotEmpty()) {
                    Text("Connect task (optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "todo_none") {
                            FilterChip(
                                selected = linkedTodoId.isBlank(),
                                onClick = { linkedTodoId = "" },
                                label = { Text("General goal work") }
                            )
                        }
                        items(goalTodos, key = { it.id }) { t ->
                            FilterChip(
                                selected = linkedTodoId == t.id,
                                onClick = {
                                    linkedTodoId = t.id
                                    if (title.startsWith("Work on: ")) {
                                        title = t.title.take(120)
                                    }
                                },
                                label = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(SprintDateUtils.formatPrettyDate(date))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { showStartClock = true }, modifier = Modifier.weight(1f)) {
                        Text("Start ${PeriodUtils.formatMinutesOfDay(startMinute)}")
                    }
                    OutlinedButton(onClick = { showEndClock = true }, modifier = Modifier.weight(1f)) {
                        Text("End ${PeriodUtils.formatMinutesOfDay(endMinute.coerceAtMost(1439))}")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h")) { (mins, lbl) ->
                        FilterChip(
                            selected = durationMins == mins,
                            onClick = { endMinute = (startMinute + mins).coerceAtMost(1440) },
                            label = { Text(lbl) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(240) },
                    label = { Text("Focus note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val safeEnd = endMinute.coerceIn(startMinute + 15, 1440)
                    onConfirm(title.trim(), date, startMinute, safeEnd, notes.trim(), linkedTodoId)
                },
                enabled = title.trim().isNotEmpty() && endMinute > startMinute
            ) { Text("Schedule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        SprintDatePickerDialog(
            initialDateIso = date,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                date = it
                showDatePicker = false
            }
        )
    }
    if (showStartClock) {
        SprintClockPickerDialog(
            title = "Start time",
            initialMinuteOfDay = startMinute,
            onDismiss = { showStartClock = false },
            onTimeSelected = { pickedMin ->
                val prevDur = (endMinute - startMinute).coerceIn(15, 8 * 60)
                startMinute = pickedMin.coerceAtMost(1425)
                endMinute = (startMinute + prevDur).coerceAtMost(1440)
                showStartClock = false
            }
        )
    }
    if (showEndClock) {
        SprintClockPickerDialog(
            title = "End time",
            initialMinuteOfDay = endMinute.coerceAtMost(1439),
            onDismiss = { showEndClock = false },
            onTimeSelected = { pickedMin ->
                endMinute = if (pickedMin <= startMinute) {
                    (startMinute + 30).coerceAtMost(1440)
                } else {
                    pickedMin.coerceAtMost(1440)
                }
                showEndClock = false
            }
        )
    }
}

@Composable
private fun JournalPromptField(
    label: String,
    placeholder: String,
    accentColor: Color,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary.copy(alpha = 0.7f)
                )
            },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = tokens.divider,
                focusedContainerColor = tokens.bgSecondary,
                unfocusedContainerColor = tokens.bgSecondary
            ),
            modifier = modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ReviewReadBlock(label: String, body: String, accentColor: Color) {
    val tokens = LocalSprintTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.7.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textPrimary
            )
        }
    }
}

@Composable
private fun LockedBanner(title: String, reason: String) {
    val tokens = LocalSprintTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.accent)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            Text(reason, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
    }
}

@Composable
fun GoalsAndReviewsSharingDialog(
    circleName: String,
    myMember: CircleMember,
    otherMembers: List<CircleMember>,
    onDismiss: () -> Unit,
    onSave: (ShareMode, List<String>, ShareMode, List<String>) -> Unit
) {
    var goalsMode by remember { mutableStateOf(myMember.goalsShareMode()) }
    val goalsWith = remember { mutableStateListOf<String>().apply { addAll(myMember.shareGoalsWith) } }
    var reviewsMode by remember { mutableStateOf(myMember.reviewsShareMode()) }
    val reviewsWith = remember { mutableStateListOf<String>().apply { addAll(myMember.shareReviewsWith) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Goals & Reviews in $circleName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Each has its own mutual audience. You see a member's goals/reviews only if you also share yours with them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AudiencePickerBlock(
                    label = "Weekly & Monthly Goals",
                    mode = goalsMode,
                    onModeChange = { goalsMode = it },
                    selectedUids = goalsWith,
                    otherMembers = otherMembers
                )
                AudiencePickerBlock(
                    label = "End-of-Period Reviews",
                    mode = reviewsMode,
                    onModeChange = { reviewsMode = it },
                    selectedUids = reviewsWith,
                    otherMembers = otherMembers
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(goalsMode, goalsWith.toList(), reviewsMode, reviewsWith.toList()) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AudiencePickerBlock(
    label: String,
    mode: ShareMode,
    onModeChange: (ShareMode) -> Unit,
    selectedUids: MutableList<String>,
    otherMembers: List<CircleMember>
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ShareMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { onModeChange(m) },
                    label = { Text(m.shortLabel) }
                )
            }
        }
        if (mode == ShareMode.SELECTED) {
            otherMembers.forEach { peer ->
                val uid = peer.memberUid()
                val checked = uid in selectedUids
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (checked) selectedUids.remove(uid) else selectedUids.add(uid) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { if (it) selectedUids.add(uid) else selectedUids.remove(uid) }
                    )
                    Text(peer.displayName, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
