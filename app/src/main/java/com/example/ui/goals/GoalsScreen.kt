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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.ExtendedSharingEvaluator
import com.example.data.model.GoalPeriodType
import com.example.data.model.PeriodReview
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalGoal
import com.example.data.model.PublishedGoal
import com.example.data.model.PublishedReview
import com.example.data.model.ShareMode
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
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
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(
    userProfile: UserProfile,
    circles: List<Circle>,
    activeCircle: Circle?,
    activeCircleMembers: List<CircleMember>,
    personalGoals: List<PersonalGoal>,
    personalReviews: List<PeriodReview>,
    peerGoalsInActiveCircle: Map<String, List<PublishedGoal>>,
    peerReviewsInActiveCircle: Map<String, List<PublishedReview>>,
    onSelectCircle: (String) -> Unit,
    onAddGoal: (title: String, periodType: GoalPeriodType, periodKey: String) -> Unit,
    onUpdateGoalProgress: (goalId: String, progress: Int) -> Unit,
    onDeleteGoal: (goalId: String) -> Unit,
    onSavePeriodReview: (periodType: GoalPeriodType, periodKey: String, wins: String, misses: String, nextFocus: String) -> Unit,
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
    var viewingPeerUid by rememberSaveable(activeCircle?.id) { mutableStateOf<String?>(null) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var showSharingDialog by remember { mutableStateOf(false) }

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

    val myFilteredGoals = remember(personalGoals, periodType, currentPeriodKey) {
        personalGoals.filter { it.type() == periodType && it.periodKey == currentPeriodKey }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header + Weekly/Monthly Segmented Control + Circle/Member Selector
            item(key = "goals_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                text = PeriodUtils.prettyPeriodLabel(periodType, currentPeriodKey),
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
                                    .clickable { showAddGoalDialog = true }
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

                    SprintSegmentedControl(
                        options = GoalPeriodType.entries,
                        selected = periodType,
                        labelFor = { it.label },
                        onSelect = { periodType = it }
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
                        if (myFilteredGoals.isEmpty()) 0 else myFilteredGoals.map { it.progress }.average().roundToInt()
                    }
                    val completedCount = remember(myFilteredGoals) {
                        myFilteredGoals.count { it.progress >= 100 }
                    }
                    GoalsGrowthSummaryCard(
                        periodLabel = periodType.label,
                        avgPercent = avgPct,
                        completedCount = completedCount,
                        totalCount = myFilteredGoals.size
                    )
                }

                // MY GOALS LIST
                item(key = "my_goals_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SprintSectionHeader(
                            title = "${periodType.label} Objectives",
                            trailingText = "${myFilteredGoals.size} active"
                        )
                        if (myFilteredGoals.isEmpty()) {
                            SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                SprintEmptyState(
                                    icon = Icons.Rounded.Flag,
                                    title = "No ${periodType.label.lowercase()} goals yet",
                                    subtitle = "Set 2–3 clear outcomes for this ${periodType.label.lowercase().removeSuffix("ly")} and slide progress as you go.",
                                    actionLabel = "Add ${periodType.label} Goal",
                                    onAction = { showAddGoalDialog = true }
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                myFilteredGoals.forEach { goal ->
                                    EditableGoalCard(
                                        goal = goal,
                                        sharingLabel = myMember?.goalsShareMode()?.shortLabel ?: "Private",
                                        onProgressChange = { pct -> onUpdateGoalProgress(goal.id, pct) },
                                        onDelete = { onDeleteGoal(goal.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // MY JOURNAL-STYLE END-OF-PERIOD REVIEW (AUTO-SAVES)
                item(key = "my_period_review_${periodType.name}_$currentPeriodKey") {
                    EditablePeriodReviewCard(
                        periodType = periodType,
                        periodKey = currentPeriodKey,
                        existing = myCurrentReview,
                        onAutoSave = { wins, misses, nextFocus ->
                            onSavePeriodReview(periodType, currentPeriodKey, wins, misses, nextFocus)
                        }
                    )
                }
            } else if (myMember != null) {
                val goalsAccess = ExtendedSharingEvaluator.evaluateGoals(myMember, selectedPeer)
                val reviewsAccess = ExtendedSharingEvaluator.evaluateReviews(myMember, selectedPeer)

                item(key = "peer_goals_card") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(title = "${selectedPeer.displayName}'s ${periodType.label} Goals")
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
                                            val done = g.progress >= 100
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
                                                        text = "${g.progress}%",
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontFamily = MonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (done) tokens.success else tokens.accent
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
                                                            .fillMaxWidth(fraction = (g.progress / 100f).coerceIn(0f, 1f))
                                                            .height(6.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(if (done) tokens.success else tokens.accent)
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
                                if (review == null || (review.wins.isBlank() && review.misses.isBlank() && review.nextFocus.isBlank())) {
                                    Text(
                                        text = "No review written for this period yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        if (review.wins.isNotBlank()) {
                                            ReviewReadBlock("Wins", review.wins, tokens.success)
                                        }
                                        if (review.misses.isNotBlank()) {
                                            ReviewReadBlock("Misses", review.misses, tokens.warning)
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

    if (showAddGoalDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddGoalDialog = false },
            title = { Text("New ${periodType.label} Goal") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Goal title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_title_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddGoal(title.trim(), periodType, currentPeriodKey)
                        showAddGoalDialog = false
                    },
                    enabled = title.trim().isNotEmpty()
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddGoalDialog = false }) { Text("Cancel") }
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
    totalCount: Int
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
                        "Add an objective to track your progress."
                    } else {
                        "$completedCount of $totalCount goals completed · $avgPercent% average progress"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                if (completedCount > 0) {
                    SprintStatusBadge(
                        label = "$completedCount completed",
                        icon = Icons.Rounded.CheckCircle,
                        tint = tokens.success,
                        background = tokens.successSubtle
                    )
                }
            }
        }
    }
}

@Composable
private fun EditableGoalCard(
    goal: PersonalGoal,
    sharingLabel: String,
    onProgressChange: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    var sliderValue by remember(goal.id, goal.progress) { mutableFloatStateOf(goal.progress.toFloat()) }
    val pct = sliderValue.roundToInt()
    val isComplete = pct >= 100

    SprintSurface(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                SprintStatusBadge(
                    label = sharingLabel,
                    tint = tokens.textSecondary,
                    background = tokens.surfaceVariant
                )
            }
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isComplete) tokens.success else tokens.accent
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete goal",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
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
    }
}

@Composable
private fun EditablePeriodReviewCard(
    periodType: GoalPeriodType,
    periodKey: String,
    existing: PeriodReview?,
    onAutoSave: (wins: String, misses: String, nextFocus: String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var wins by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.wins.orEmpty()) }
    var misses by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.misses.orEmpty()) }
    var nextFocus by remember(periodType, periodKey, existing?.id) { mutableStateOf(existing?.nextFocus.orEmpty()) }

    LaunchedEffect(wins, misses, nextFocus) {
        val changed = wins != (existing?.wins.orEmpty()) ||
            misses != (existing?.misses.orEmpty()) ||
            nextFocus != (existing?.nextFocus.orEmpty())
        if (changed) {
            delay(800)
            onAutoSave(wins, misses, nextFocus)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SprintSectionHeader(
            title = "${periodType.label} Reflection",
            trailingText = "Auto-saves"
        )
        SprintSurface(modifier = Modifier.fillMaxWidth()) {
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
                label = "Misses",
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
                label = "Next Focus",
                placeholder = "One clear priority for the next period",
                accentColor = tokens.accent,
                value = nextFocus,
                onValueChange = { nextFocus = it.take(600) },
                modifier = Modifier.testTag("review_next_focus_input")
            )
        }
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
