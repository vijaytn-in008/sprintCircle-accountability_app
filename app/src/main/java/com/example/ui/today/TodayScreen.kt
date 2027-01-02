package com.example.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountabilityPresets
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.PartnerInteraction
import com.example.data.model.PartnerReplyOption
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalSprint
import com.example.data.model.RepeatType
import com.example.data.model.SprintDateUtils
import com.example.data.model.SprintStats
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.appCategoryIcon
import com.example.ui.components.appCategoryTint
import com.example.ui.components.CircleMemberOption
import com.example.ui.components.HabitTemplatePickerDialog
import com.example.ui.components.HabitVisibilitySheet
import com.example.ui.components.IncomingPartnerInteractionsCard
import com.example.ui.components.RepeatBadge
import com.example.ui.components.RepeatRuleSelector
import com.example.ui.components.SprintCheckControl
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintEmptyState
import com.example.ui.components.SprintProgressRing
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.components.habitPrivacyDisplayLabel
import com.example.ui.components.habitPrivacyIcon
import com.example.ui.components.habitPrivacyTintBg
import com.example.ui.components.habitPrivacyTintFg
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    userProfile: UserProfile? = null,
    activeSprint: PersonalSprint?,
    selectedDate: String,
    activeHabits: List<PersonalHabit>,
    myDays: Map<String, PersonalDay>,
    stats: SprintStats,
    circlesCount: Int,
    firstRunHintDismissed: Boolean,
    partnerHintName: String?,
    onSelectDate: (String) -> Unit,
    onToggleHabit: (String) -> Unit,
    onQuickAddHabit: (name: String, type: HabitType, identity: String, target: String, privacy: HabitPrivacy, visibleToUids: List<String>, category: String, repeatType: String, repeatDays: List<Int>) -> Unit,
    onUpdateHabit: (habitId: String, name: String, type: HabitType, identity: String, target: String, privacy: HabitPrivacy, visibleToUids: List<String>, category: String, repeatType: String, repeatDays: List<Int>) -> Unit,
    onSetHabitPrivacy: (habitId: String, privacy: HabitPrivacy, visibleToUids: List<String>) -> Unit,
    onArchiveHabit: (habitId: String) -> Unit,
    onDeleteHabit: (habitId: String) -> Unit,
    onSaveReflection: (
        freshness: Int?,
        dayRating: Int?,
        win: String,
        moodTag: String,
        focusMinutes: Int?,
        sleepHours: Double?,
        blocker: String,
        tomorrowFocus: String
    ) -> Unit,
    onDismissFirstRunHint: () -> Unit,
    onDismissPartnerHint: () -> Unit,
    onGoToCircleInvite: () -> Unit,
    onImportPdfClick: () -> Unit,
    onOpenAiCreator: () -> Unit = {},
    onOpenSprintAnalytics: () -> Unit = {},
    onOpenScreenTime: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    showIdentityPromptCard: Boolean = false,
    onOpenIdentity: () -> Unit = {},
    onDismissIdentityCard: () -> Unit = {},
    identityPillars: List<com.example.data.model.IdentityPillar> = emptyList(),
    goalsForLinking: List<PersonalGoal> = emptyList(),
    onUpdateHabitExtras: (habitId: String, linkedGoalId: String, identityPillarId: String, reminders: com.example.data.model.ItemReminderConfig?) -> Unit = { _, _, _, _ -> },
    circleMemberOptions: List<CircleMemberOption> = emptyList(),
    incomingInteractions: List<PartnerInteraction> = emptyList(),
    circleNameById: Map<String, String> = emptyMap(),
    goalsDueSoon: List<PersonalGoal> = emptyList(),
    onReplyInteraction: (PartnerInteraction, PartnerReplyOption) -> Unit = { _, _ -> },
    onDismissInteraction: (PartnerInteraction) -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onSaveDailyNote: (String) -> Unit = {},
    onConvertNoteToHabit: (String) -> Unit = {},
    onConvertNoteToGoal: (String) -> Unit = {},
    onConvertNoteToTask: (String) -> Unit = {},
    onOpenHelpBot: () -> Unit = {},
    onSetDayExcluded: (excluded: Boolean, reason: String) -> Unit = { _, _ -> },
    overdueTodos: List<com.example.data.model.PersonalTodo> = emptyList(),
    stalledGoals: List<PersonalGoal> = emptyList(),
    skippedItemsLog: List<SkippedItemRecord> = emptyList(),
    onMarkOverdueTodoDone: (String) -> Unit = {},
    onSnoozeOverdueTodoTomorrow: (com.example.data.model.PersonalTodo) -> Unit = {},
    onSkipMissedWithReason: (itemId: String, kind: String, title: String, reason: String) -> Unit = { _, _, _, _ -> },
    aiSheetOpen: Boolean = false
) {
    val tokens = LocalSprintTokens.current
    val todayIso = remember { SprintDateUtils.todayIso() }
    val isFutureDate = selectedDate > todayIso
    val day = myDays[selectedDate] ?: PersonalDay(id = selectedDate, date = selectedDate)
    val doneIds = day.doneHabitIds.toSet()

    val sprintDates = remember(activeSprint?.startDate, activeSprint?.endDate) {
        if (activeSprint != null) SprintDateUtils.datesInRange(activeSprint.startDate, activeSprint.endDate)
        else listOf(selectedDate)
    }
    val dateIndex = sprintDates.indexOf(selectedDate).coerceAtLeast(0)

    // Quick-add state
    var quickName by rememberSaveable { mutableStateOf("") }
    var quickType by rememberSaveable { mutableStateOf(HabitType.TO_PURSUE) }
    var quickPrivacy by rememberSaveable { mutableStateOf(HabitPrivacy.SHARED) }
    var quickVisibleToUids by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var showQuickVisibilitySheet by remember { mutableStateOf(false) }
    var showMoreAddFields by rememberSaveable { mutableStateOf(false) }
    var showMoreLogFields by rememberSaveable { mutableStateOf(false) }
    var quickIdentity by rememberSaveable { mutableStateOf("") }
    var quickTarget by rememberSaveable { mutableStateOf("") }
    var quickCategory by rememberSaveable { mutableStateOf("") }
    var showQuickCategoryPicker by remember { mutableStateOf(false) }
    var quickRepeatType by rememberSaveable { mutableStateOf(RepeatType.EVERYDAY) }
    var quickRepeatDays by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }
    var showTemplatePicker by remember { mutableStateOf(false) }

    // Edit habit & per-habit visibility sheet state
    var editingHabit by remember { mutableStateOf<PersonalHabit?>(null) }
    var visibilityHabit by remember { mutableStateOf<PersonalHabit?>(null) }
    var showExcludeDayDialog by remember { mutableStateOf(false) }

    // Reflection local state (auto-saves smoothly)
    var freshnessVal by remember(selectedDate, day.freshness) {
        mutableFloatStateOf((day.freshness ?: 0).toFloat())
    }
    var dayRatingVal by remember(selectedDate, day.dayRating) {
        mutableFloatStateOf((day.dayRating ?: 0).toFloat())
    }
    var winText by remember(selectedDate) { mutableStateOf(day.win) }
    var moodTag by remember(selectedDate, day.moodTag) { mutableStateOf(day.moodTag) }
    var focusMinutes by remember(selectedDate, day.focusMinutes) { mutableStateOf(day.focusMinutes) }
    var sleepHours by remember(selectedDate, day.sleepHours) { mutableStateOf(day.sleepHours) }
    var blockerText by remember(selectedDate) { mutableStateOf(day.blocker) }
    var tomorrowFocusText by remember(selectedDate) { mutableStateOf(day.tomorrowFocus) }
    var dailyNoteText by remember(selectedDate) { mutableStateOf(day.dailyNoteText) }

    LaunchedEffect(day.dailyNoteText, selectedDate) {
        if (day.dailyNoteText != dailyNoteText && dailyNoteText.isBlank()) {
            dailyNoteText = day.dailyNoteText
        }
    }

    LaunchedEffect(day.win, selectedDate) {
        if (day.win != winText && winText.isBlank()) {
            winText = day.win
        }
    }
    LaunchedEffect(day.blocker, selectedDate) {
        if (day.blocker != blockerText && blockerText.isBlank()) {
            blockerText = day.blocker
        }
    }
    LaunchedEffect(day.tomorrowFocus, selectedDate) {
        if (day.tomorrowFocus != tomorrowFocusText && tomorrowFocusText.isBlank()) {
            tomorrowFocusText = day.tomorrowFocus
        }
    }

    val saveReflectionNow: () -> Unit = {
        if (!isFutureDate) {
            onSaveReflection(
                freshnessVal.roundToInt().takeIf { it in 1..10 },
                dayRatingVal.roundToInt().takeIf { it in 1..10 },
                winText,
                moodTag,
                focusMinutes,
                sleepHours,
                blockerText,
                tomorrowFocusText
            )
        }
    }

    LaunchedEffect(winText, blockerText, tomorrowFocusText, selectedDate) {
        val textChanged = winText != day.win ||
            blockerText != day.blocker ||
            tomorrowFocusText != day.tomorrowFocus
        if (textChanged && !isFutureDate) {
            delay(500)
            saveReflectionNow()
        }
    }

    val pursueHabits = remember(activeHabits, selectedDate) {
        activeHabits
            .filter { it.habitType() == HabitType.TO_PURSUE }
            .sortedByDescending { it.appliesToDate(selectedDate) }
    }
    val quitHabits = remember(activeHabits, selectedDate) {
        activeHabits
            .filter { it.habitType() == HabitType.TO_QUIT }
            .sortedByDescending { it.appliesToDate(selectedDate) }
    }
    val doneTodayCount = remember(activeHabits, doneIds) { activeHabits.count { it.id in doneIds } }

    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val firstName = userProfile?.displayName?.trim()?.substringBefore(" ").orEmpty()

    val motivationalLine = remember(doneTodayCount, activeHabits.size, isFutureDate, stats.currentStreak) {
        when {
            isFutureDate -> "Future date — locked until it arrives."
            activeHabits.isEmpty() -> "Add your first habit below to start tracking."
            doneTodayCount >= activeHabits.size -> "All habits complete. Momentum locked in."
            doneTodayCount == 0 -> "One small check-in gets the day moving."
            doneTodayCount * 2 >= activeHabits.size -> "Past halfway — keep the streak alive."
            else -> "${activeHabits.size - doneTodayCount} remaining for today."
        }
    }

    // Horizontal swipe to move between dates smoothly
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(dateIndex, sprintDates) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                    onDragEnd = {
                        if (dragAccum > 110f && dateIndex > 0) {
                            onSelectDate(sprintDates[dateIndex - 1])
                        } else if (dragAccum < -110f && dateIndex < sprintDates.lastIndex) {
                            onSelectDate(sprintDates[dateIndex + 1])
                        }
                        dragAccum = 0f
                    }
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. Upgraded Hero Header + Binary World Incursion + Frosted Action Dock
            item(key = "today_hero_header") {
                TodayHeroHeader(
                    userName = userProfile?.displayName.orEmpty(),
                    avatarColor = userProfile?.avatarColor.orEmpty(),
                    photoUrl = userProfile?.photoUrl,
                    onOpenHelp = onOpenHelpBot,
                    onOpenProfile = onOpenProfile
                )
            }
            item(key = "today_binary_hero_and_dock") {
                var selectedMetric by rememberSaveable { mutableStateOf(HeroMetric.PROGRESS) }
                val progressFraction = if (activeHabits.isNotEmpty()) {
                    (doneTodayCount.toFloat() / activeHabits.size.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val heroData = HeroMetricData(
                    streakDays = stats.currentStreak,
                    bestStreakDays = stats.currentStreak,
                    progressPercent = (progressFraction * 100f).toInt(),
                    focusMinutesToday = focusMinutes ?: 0,
                    habitsDone = doneTodayCount,
                    habitsTotal = activeHabits.size,
                    activeCirclesCount = circlesCount
                )
                val nextPending = activeHabits.firstOrNull { it.id !in doneIds }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BinaryIncursionHero(
                        progress = progressFraction,
                        metrics = heroData,
                        selectedMetric = selectedMetric,
                        aiSheetOpen = aiSheetOpen,
                        onSelectMetric = { selectedMetric = it }
                    )
                    FrostedActionDock(
                        selectedMetric = selectedMetric,
                        metrics = heroData,
                        nextPendingHabit = nextPending,
                        onViewStats = onOpenSprintAnalytics,
                        onOpenReview = onOpenGoals,
                        onStartFocus = onOpenAiCreator,
                        onCompleteHabit = onToggleHabit,
                        onOpenCircles = onGoToCircleInvite
                    )
                }
            }

            // 1. Personal Command Center Header
            item(key = "today_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (firstName.isNotBlank()) "$greeting, $firstName" else greeting,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = SprintDateUtils.formatPrettyDate(selectedDate) +
                                (activeSprint?.title?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = tokens.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenSprintAnalytics)
                                .testTag("today_open_sprint_analytics")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoGraph,
                                    contentDescription = "Sprint Analytics",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            color = tokens.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenScreenTime)
                                .testTag("today_open_screen_time")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Smartphone,
                                    contentDescription = "Screen Time",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (userProfile != null) {
                            AvatarBadge(
                                name = userProfile.displayName,
                                colorHex = userProfile.avatarColor,
                                photoUrl = userProfile.photoUrl,
                                size = 40.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onOpenProfile)
                                    .testTag("today_avatar_profile")
                            )
                        }
                    }
                }
            }

            // 2. Interactive Compact Date Strip (with locked future indicator)
            item(key = "today_date_strip") {
                val windowDates = remember(sprintDates, dateIndex) {
                    val start = (dateIndex - 3).coerceAtLeast(0)
                    val end = (start + 6).coerceAtMost(sprintDates.lastIndex)
                    val adjustedStart = (end - 6).coerceAtLeast(0)
                    sprintDates.subList(adjustedStart, end + 1)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { if (dateIndex > 0) onSelectDate(sprintDates[dateIndex - 1]) },
                        enabled = dateIndex > 0,
                        modifier = Modifier.size(34.dp).testTag("today_prev_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous day",
                            tint = if (dateIndex > 0) tokens.textSecondary else tokens.divider
                        )
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        windowDates.forEach { d ->
                            val isSelected = d == selectedDate
                            val isToday = d == todayIso
                            val isFuture = d > todayIso
                            val dayDone = myDays[d]?.doneHabitIds?.size ?: 0
                            val hasActivity = dayDone > 0

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSelected -> tokens.accent
                                            isToday -> tokens.surfaceVariant
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectDate(d) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = SprintDateUtils.formatWeekdayInitial(d),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White.copy(alpha = 0.85f) else tokens.textSecondary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = SprintDateUtils.formatDayNumber(d),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = when {
                                        isSelected -> Color.White
                                        isFuture -> tokens.textSecondary.copy(alpha = 0.45f)
                                        else -> tokens.textPrimary
                                    }
                                )
                                Spacer(Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> Color.White
                                                hasActivity -> tokens.accent
                                                else -> Color.Transparent
                                            }
                                        )
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { if (dateIndex < sprintDates.lastIndex) onSelectDate(sprintDates[dateIndex + 1]) },
                        enabled = dateIndex < sprintDates.lastIndex,
                        modifier = Modifier.size(34.dp).testTag("today_next_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next day",
                            tint = if (dateIndex < sprintDates.lastIndex) tokens.textSecondary else tokens.divider
                        )
                    }
                }
            }

            // Optional partner invite hint after PDF import
            if (!partnerHintName.isNullOrBlank()) {
                item(key = "partner_invite_hint") {
                    SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = tokens.accent)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Invite $partnerHintName?", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Create an invite code in Circles to share progress mutually.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            TextButton(onClick = {
                                onDismissPartnerHint()
                                onGoToCircleInvite()
                            }) { Text("Invite") }
                            IconButton(onClick = onDismissPartnerHint) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (overdueTodos.isNotEmpty() || stalledGoals.isNotEmpty() || skippedItemsLog.isNotEmpty()) {
                item(key = "missed_items_nudge_card") {
                    MissedItemsCard(
                        overdueTodos = overdueTodos,
                        stalledGoals = stalledGoals,
                        skippedLog = skippedItemsLog,
                        onMarkTodoDone = onMarkOverdueTodoDone,
                        onSnoozeTodoTomorrow = onSnoozeOverdueTodoTomorrow,
                        onSkipWithReason = onSkipMissedWithReason,
                        onOpenGoals = onOpenGoals
                    )
                }
            }

            item(key = "exclude_event_day_banner") {
                SprintSurface(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = if (day.isExcluded) {
                                    "Event / Off day${day.excludeReason.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}"
                                } else {
                                    "Have an event or off day?"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (day.isExcluded) tokens.accent else tokens.textPrimary
                            )
                            Text(
                                text = if (day.isExcluded) {
                                    "Not counted in sprint % and won't break your streak."
                                } else {
                                    "Mark this day to exclude it from sprint %."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        if (day.isExcluded) {
                            TextButton(
                                onClick = { onSetDayExcluded(false, "") },
                                modifier = Modifier.testTag("day_unexclude_button")
                            ) { Text("Count day") }
                        } else {
                            TextButton(
                                onClick = { showExcludeDayDialog = true },
                                modifier = Modifier.testTag("day_exclude_button")
                            ) { Text("Mark off", color = tokens.accent) }
                        }
                    }
                }
            }

            // Dismissible "Set your identity" card (existing users / onboarding skippers; dismiss = never again)
            if (showIdentityPromptCard && com.example.AppConfig.ENABLE_IDENTITY) {
                item(key = "set_identity_card") {
                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Set your identity",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Define who you are now and who you want to become (private & encrypted).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            TextButton(onClick = onOpenIdentity) {
                                Text("Set", maxLines = 1, softWrap = false)
                            }
                            IconButton(
                                onClick = onDismissIdentityCard,
                                modifier = Modifier.testTag("dismiss_identity_card")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // First-run privacy hint
            if (!firstRunHintDismissed) {
                item(key = "first_run_hint") {
                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = false,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Log your day once — everything auto-saves. Tap any habit's privacy badge to switch Shared, Masked, or Private.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissFirstRunHint,
                                modifier = Modifier.testTag("dismiss_first_run_hint")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss hint", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // 3. Hero Daily Progress Module (Apple Fitness ring + crisp stats + Sprint Analytics link)
            item(key = "hero_daily_progress") {
                SprintSurface(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        SprintProgressRing(
                            done = doneTodayCount,
                            total = activeHabits.size,
                            size = 108.dp,
                            strokeWidth = 10.dp
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SprintStatusBadge(
                                    label = "${stats.currentStreak}d streak",
                                    icon = Icons.Rounded.LocalFireDepartment,
                                    tint = if (stats.currentStreak > 0) tokens.warning else tokens.textSecondary,
                                    background = if (stats.currentStreak > 0) tokens.warningSubtle else tokens.surfaceVariant
                                )
                                SprintStatusBadge(
                                    label = if (circlesCount == 0) "Solo" else "$circlesCount circle${if (circlesCount == 1) "" else "s"}",
                                    tint = tokens.textSecondary,
                                    background = tokens.surfaceVariant
                                )
                            }

                            Text(
                                text = motivationalLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary
                            )

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenSprintAnalytics)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Sprint overview · ${stats.overallRatePercent}% overall",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    if (isFutureDate) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = tokens.warningSubtle,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.warning, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Future date locked — switch back to today to check off habits.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // 4. Sleek Inline Quick-Add Habit Strip
            item(key = "quick_add_bar") {
                val submitQuickHabit: () -> Unit = {
                    if (quickName.trim().isNotEmpty()) {
                        onQuickAddHabit(
                            quickName.trim(),
                            quickType,
                            quickIdentity.trim(),
                            quickTarget.trim(),
                            quickPrivacy,
                            quickVisibleToUids,
                            quickCategory,
                            quickRepeatType.name,
                            quickRepeatDays
                        )
                        quickName = ""
                        quickIdentity = ""
                        quickTarget = ""
                        quickCategory = ""
                        quickRepeatType = RepeatType.EVERYDAY
                        quickRepeatDays = emptyList()
                        showMoreAddFields = false
                    }
                }
                SprintSurface(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickName,
                            onValueChange = { quickName = it.take(100) },
                            placeholder = { Text("Quick-add habit…", color = tokens.textSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitQuickHabit() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("today_quick_add_input")
                        )
                        val quickCat = com.example.data.model.AppCategory.fromRaw(quickCategory)
                        Surface(
                            color = if (quickCat != null) appCategoryTint(quickCat.code).copy(alpha = 0.16f) else tokens.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("quick_add_category_button")
                                .clickable { showQuickCategoryPicker = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (quickCat != null) appCategoryIcon(quickCat.code) else Icons.Rounded.GridView,
                                    contentDescription = "Pick category: ${quickCat?.label ?: "None"}",
                                    tint = if (quickCat != null) appCategoryTint(quickCat.code) else tokens.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            color = privacyTintBg(quickPrivacy),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("quick_add_privacy_button")
                                .clickable { showQuickVisibilitySheet = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = privacyIcon(quickPrivacy),
                                    contentDescription = "Habit privacy: ${quickPrivacy.label}",
                                    tint = privacyTintFg(quickPrivacy),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            color = if (quickName.trim().isNotEmpty()) tokens.accent else tokens.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("today_quick_add_submit")
                                .clickable(enabled = quickName.trim().isNotEmpty(), onClick = submitQuickHabit)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add habit",
                                    tint = if (quickName.trim().isNotEmpty()) Color.White else tokens.textSecondary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "chip_pursue") {
                            FilterChip(
                                selected = quickType == HabitType.TO_PURSUE,
                                onClick = { quickType = HabitType.TO_PURSUE },
                                label = { Text("To Pursue", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("quick_add_pursue_chip")
                            )
                        }
                        item(key = "chip_quit") {
                            FilterChip(
                                selected = quickType == HabitType.TO_QUIT,
                                onClick = { quickType = HabitType.TO_QUIT },
                                label = { Text("To Quit", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("quick_add_quit_chip")
                            )
                        }
                        item(key = "chip_templates") {
                            FilterChip(
                                selected = false,
                                onClick = { showTemplatePicker = true },
                                leadingIcon = {
                                    Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Templates", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("quick_add_templates_button")
                            )
                        }
                        item(key = "chip_details") {
                            FilterChip(
                                selected = showMoreAddFields,
                                onClick = { showMoreAddFields = !showMoreAddFields },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(if (showMoreAddFields) "Less" else "Details", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("quick_add_more_toggle")
                            )
                        }
                        item(key = "chip_ai") {
                            FilterChip(
                                selected = false,
                                onClick = onOpenAiCreator,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        "Ask AI",
                                        color = tokens.accent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("today_open_ai_creator")
                            )
                        }
                        item(key = "chip_import") {
                            FilterChip(
                                selected = false,
                                onClick = onImportPdfClick,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Import", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("today_import_file_button")
                            )
                        }
                    }

                    AnimatedVisibility(visible = showMoreAddFields, enter = expandVertically() + fadeIn()) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Privacy: ${quickPrivacy.label} — ${quickPrivacy.description}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                            Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                            CategoryChipRow(
                                selectedCode = quickCategory,
                                onSelect = { quickCategory = it }
                            )
                            RepeatRuleSelector(
                                repeatType = quickRepeatType,
                                repeatDays = quickRepeatDays,
                                allowOnce = false,
                                onChange = { rType, rDays ->
                                    quickRepeatType = rType
                                    quickRepeatDays = rDays
                                }
                            )
                            OutlinedTextField(
                                value = quickIdentity,
                                onValueChange = { quickIdentity = it.take(80) },
                                label = { Text("Identity label (optional)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = quickTarget,
                                onValueChange = { quickTarget = it.take(40) },
                                label = { Text("Target (optional)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // 5. Empty State when no habits exist
            if (activeHabits.isEmpty()) {
                item(key = "empty_habits") {
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SprintEmptyState(
                                icon = Icons.Rounded.CheckCircle,
                                title = "Start your daily rhythm",
                                subtitle = "Add habits above, describe or speak your routine with AI, or import Excel, Word, PDF, or CSV trackers.",
                                actionLabel = "Create with AI",
                                onAction = onOpenAiCreator,
                                modifier = Modifier.testTag("today_empty_ai_creator")
                            )
                            TextButton(
                                onClick = onImportPdfClick,
                                modifier = Modifier.testTag("today_empty_import_pdf")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Import any tracker file")
                            }
                        }
                    }
                }
            }

            // 6. Compact Divided List: To Pursue
            if (pursueHabits.isNotEmpty()) {
                item(key = "section_pursue") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SprintSectionHeader(
                            title = "To Pursue",
                            trailingText = "${pursueHabits.count { it.id in doneIds }}/${pursueHabits.size}"
                        )
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            pursueHabits.forEachIndexed { idx, habit ->
                                CompactHabitRow(
                                    habit = habit,
                                    checked = habit.id in doneIds,
                                    enabled = !isFutureDate,
                                    onToggle = { onToggleHabit(habit.id) },
                                    onCyclePrivacy = { visibilityHabit = habit },
                                    onEdit = { editingHabit = habit }
                                )
                                if (idx < pursueHabits.lastIndex) {
                                    SprintDivider(modifier = Modifier.padding(start = 52.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 7. Compact Divided List: To Quit
            if (quitHabits.isNotEmpty()) {
                item(key = "section_quit") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SprintSectionHeader(
                            title = "To Quit · Tick when clean",
                            trailingText = "${quitHabits.count { it.id in doneIds }}/${quitHabits.size}"
                        )
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            quitHabits.forEachIndexed { idx, habit ->
                                CompactHabitRow(
                                    habit = habit,
                                    checked = habit.id in doneIds,
                                    enabled = !isFutureDate,
                                    onToggle = { onToggleHabit(habit.id) },
                                    onCyclePrivacy = { visibilityHabit = habit },
                                    onEdit = { editingHabit = habit }
                                )
                                if (idx < quitHabits.lastIndex) {
                                    SprintDivider(modifier = Modifier.padding(start = 52.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 8. Personal Journal: Daily Reflection
            if (incomingInteractions.isNotEmpty()) {
                item(key = "today_partner_interactions") {
                    IncomingPartnerInteractionsCard(
                        interactions = incomingInteractions,
                        circleNameById = circleNameById,
                        onReply = onReplyInteraction,
                        onDismiss = onDismissInteraction
                    )
                }
            }

            if (goalsDueSoon.isNotEmpty() && !isFutureDate) {
                item(key = "today_goal_action_reminder") {
                    val topGoal = goalsDueSoon.first()
                    val daysLeft = topGoal.daysUntilDue(todayIso)
                    val dueText = when {
                        daysLeft == null -> topGoal.dueDate.orEmpty()
                        daysLeft < 0 -> "Overdue by ${-daysLeft}d"
                        daysLeft == 0 -> "Due today"
                        daysLeft == 1 -> "Due tomorrow"
                        else -> "Due in ${daysLeft}d"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.warning.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenGoals)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = tokens.warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${topGoal.title} · $dueText",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                                val nextStep = topGoal.actionStep.ifBlank {
                                    topGoal.milestones.firstOrNull { !it.done }?.title
                                        ?: "Take a 10-minute step today."
                                }
                                Text(
                                    text = "Small action: $nextStep",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Goals",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.warning
                            )
                        }
                    }
                }
            }

            item(key = "daily_note_card") {
                com.example.ui.notes.DailyNoteCard(
                    noteText = dailyNoteText,
                    enabled = !isFutureDate,
                    onNoteChange = { dailyNoteText = it },
                    onSaveNow = { onSaveDailyNote(dailyNoteText) },
                    onConvertToHabit = onConvertNoteToHabit,
                    onConvertToGoal = onConvertNoteToGoal,
                    onConvertToTask = onConvertNoteToTask
                )
            }

            item(key = "daily_reflection_journal") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SprintSectionHeader(
                        title = "Daily Check-In & Log",
                        trailingText = "Auto-saved"
                    )
                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Text(
                            text = "Private by default — shared only in circles where you enable Reflections.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                        Spacer(Modifier.height(14.dp))

                        // 1. Mood / Energy Tag (1-tap)
                        Text("Mood & Energy", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AccountabilityPresets.MOOD_TAGS.forEach { (code, label) ->
                                val selected = moodTag == code
                                FilterChip(
                                    selected = selected,
                                    enabled = !isFutureDate,
                                    onClick = {
                                        moodTag = if (selected) "" else code
                                        saveReflectionNow()
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Overall Day Rating
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Overall Day Rating", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                            Text(
                                text = if (dayRatingVal.roundToInt() in 1..10) "${dayRatingVal.roundToInt()}/10" else "—",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = tokens.success
                            )
                        }
                        Slider(
                            value = dayRatingVal,
                            enabled = !isFutureDate,
                            onValueChange = { dayRatingVal = it },
                            onValueChangeFinished = { saveReflectionNow() },
                            valueRange = 0f..10f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = tokens.success,
                                activeTrackColor = tokens.success,
                                inactiveTrackColor = tokens.surfaceVariant
                            ),
                            modifier = Modifier.testTag("day_rating_slider")
                        )

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = winText,
                            enabled = !isFutureDate,
                            onValueChange = { winText = it.take(300) },
                            label = { Text("Small Daily Win") },
                            placeholder = { Text("Write one win or progress moment from today…") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("small_daily_win_input")
                        )

                        Spacer(Modifier.height(6.dp))

                        TextButton(
                            onClick = { showMoreLogFields = !showMoreLogFields },
                            modifier = Modifier.testTag("today_more_log_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (showMoreLogFields) "Hide extra details"
                                else "More check-in details (focus, sleep, blocker)"
                            )
                        }

                        AnimatedVisibility(visible = showMoreLogFields, enter = expandVertically() + fadeIn()) {
                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                // Deep Focus & Sleep Hours
                                Text("Deep Focus Time", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                                Spacer(Modifier.height(6.dp))
                                val focusOptions = listOf(0 to "0m", 30 to "30m", 60 to "1h", 120 to "2h", 180 to "3h+")
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    focusOptions.forEach { (mins, label) ->
                                        val selected = focusMinutes == mins
                                        FilterChip(
                                            selected = selected,
                                            enabled = !isFutureDate,
                                            onClick = {
                                                focusMinutes = if (selected) null else mins
                                                saveReflectionNow()
                                            },
                                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Sleep Duration", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = false,
                                            enabled = !isFutureDate,
                                            onClick = {
                                                val next = ((sleepHours ?: 7.5) - 0.5).coerceAtLeast(3.0)
                                                sleepHours = next
                                                saveReflectionNow()
                                            },
                                            label = { Text("−") }
                                        )
                                        Text(
                                            text = sleepHours?.let { String.format("%.1fh", it) } ?: "—",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = tokens.accent
                                        )
                                        FilterChip(
                                            selected = false,
                                            enabled = !isFutureDate,
                                            onClick = {
                                                val next = ((sleepHours ?: 7.0) + 0.5).coerceAtMost(12.0)
                                                sleepHours = next
                                                saveReflectionNow()
                                            },
                                            label = { Text("+") }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                // After-Sleep Freshness
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("After-Sleep Freshness", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                                    Text(
                                        text = if (freshnessVal.roundToInt() in 1..10) "${freshnessVal.roundToInt()}/10" else "—",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = tokens.accent
                                    )
                                }
                                Slider(
                                    value = freshnessVal,
                                    enabled = !isFutureDate,
                                    onValueChange = { freshnessVal = it },
                                    onValueChangeFinished = { saveReflectionNow() },
                                    valueRange = 0f..10f,
                                    steps = 9,
                                    colors = SliderDefaults.colors(
                                        thumbColor = tokens.accent,
                                        activeTrackColor = tokens.accent,
                                        inactiveTrackColor = tokens.surfaceVariant
                                    ),
                                    modifier = Modifier.testTag("freshness_slider")
                                )

                                Spacer(Modifier.height(10.dp))

                                Text("Main Blocker / Friction", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                                Spacer(Modifier.height(6.dp))
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AccountabilityPresets.BLOCKER_TAGS.forEach { (_, label) ->
                                        val selected = blockerText == label
                                        FilterChip(
                                            selected = selected,
                                            enabled = !isFutureDate,
                                            onClick = {
                                                blockerText = if (selected) "" else label
                                                saveReflectionNow()
                                            },
                                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = blockerText,
                                    enabled = !isFutureDate,
                                    onValueChange = { blockerText = it.take(240) },
                                    label = { Text("Blocker note (optional)") },
                                    placeholder = { Text("What slowed you down today?") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = tomorrowFocusText,
                                    enabled = !isFutureDate,
                                    onValueChange = { tomorrowFocusText = it.take(240) },
                                    label = { Text("Tomorrow's #1 Priority") },
                                    placeholder = { Text("One concrete thing that would make tomorrow a win") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tomorrow_focus_input")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingHabit?.let { habit ->
        EditHabitDialog(
            habit = habit,
            memberOptions = circleMemberOptions,
            goalsForLinking = goalsForLinking,
            identityPillars = identityPillars,
            onDismiss = { editingHabit = null },
            onSave = { name, type, identity, target, privacy, visibleToUids, category, repeatType, repeatDays, linkedGoalId, identityPillarId, reminders ->
                onUpdateHabit(habit.id, name, type, identity, target, privacy, visibleToUids, category, repeatType, repeatDays)
                onUpdateHabitExtras(habit.id, linkedGoalId, identityPillarId, reminders)
                editingHabit = null
            },
            onArchive = {
                onArchiveHabit(habit.id)
                editingHabit = null
            },
            onDelete = {
                onDeleteHabit(habit.id)
                editingHabit = null
            }
        )
    }

    if (showTemplatePicker) {
        HabitTemplatePickerDialog(
            onDismiss = { showTemplatePicker = false },
            onPickTemplate = { tpl ->
                onQuickAddHabit(
                    tpl.name,
                    tpl.type,
                    tpl.identity,
                    tpl.defaultTarget,
                    quickPrivacy,
                    quickVisibleToUids,
                    tpl.category.code,
                    tpl.repeatType.name,
                    tpl.repeatDays
                )
                showTemplatePicker = false
            },
            onCreateCustom = { type ->
                quickType = type
                showMoreAddFields = true
                showTemplatePicker = false
            }
        )
    }

    visibilityHabit?.let { habit ->
        HabitVisibilitySheet(
            habitName = habit.name,
            initialPrivacy = habit.habitPrivacy(),
            initialVisibleToUids = habit.visibleToUids,
            sharedLocked = habit.sharedLocked,
            memberOptions = circleMemberOptions,
            onSave = { privacy, visibleToUids ->
                onSetHabitPrivacy(habit.id, privacy, visibleToUids)
            },
            onDismiss = { visibilityHabit = null }
        )
    }

    if (showExcludeDayDialog) {
        val presets = listOf("Travel", "Event", "Sick day", "Rest day")
        var reason by remember { mutableStateOf(day.excludeReason.ifBlank { presets.first() }) }
        AlertDialog(
            onDismissRequest = { showExcludeDayDialog = false },
            title = { Text("Mark off / event day") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This day won't count against your sprint percentage or break your streak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        presets.forEach { p ->
                            FilterChip(
                                selected = reason == p,
                                onClick = { reason = p },
                                label = { Text(p, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(80) },
                        label = { Text("Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetDayExcluded(true, reason)
                        showExcludeDayDialog = false
                    }
                ) { Text("Mark off", color = tokens.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExcludeDayDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showQuickCategoryPicker) {
        AlertDialog(
            onDismissRequest = { showQuickCategoryPicker = false },
            title = { Text("Pick habit category") },
            text = {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = quickCategory.isBlank(),
                        onClick = {
                            quickCategory = ""
                            showQuickCategoryPicker = false
                        },
                        label = { Text("None", maxLines = 1, softWrap = false) }
                    )
                    com.example.data.model.AppCategory.entries.forEach { cat ->
                        val tint = appCategoryTint(cat.code)
                        val isSelected = com.example.data.model.AppCategory.fromRaw(quickCategory)?.code == cat.code
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                quickCategory = cat.code
                                showQuickCategoryPicker = false
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = appCategoryIcon(cat.code),
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(cat.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickCategoryPicker = false }) { Text("Done") }
            }
        )
    }

    if (showQuickVisibilitySheet) {
        HabitVisibilitySheet(
            habitName = quickName.trim().ifBlank { "New habit" },
            initialPrivacy = quickPrivacy,
            initialVisibleToUids = quickVisibleToUids,
            sharedLocked = false,
            memberOptions = circleMemberOptions,
            onSave = { privacy, visibleToUids ->
                quickPrivacy = privacy
                quickVisibleToUids = visibleToUids
            },
            onDismiss = { showQuickVisibilitySheet = false }
        )
    }
}

@Composable
private fun CompactHabitRow(
    habit: PersonalHabit,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onCyclePrivacy: () -> Unit,
    onEdit: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val privacy = habit.habitPrivacy()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("habit_card_${habit.id}")
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SprintCheckControl(
            checked = checked,
            enabled = enabled,
            onToggle = onToggle,
            contentDescription = if (checked) "Mark ${habit.name} not done" else "Mark ${habit.name} done",
            accentColor = if (habit.habitType() == HabitType.TO_QUIT) tokens.success else tokens.accent
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = habit.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (checked) tokens.textSecondary else tokens.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildList {
                if (habit.target.isNotBlank()) add(habit.target)
                if (habit.identity.isNotBlank()) add(habit.identity)
            }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (habit.category.isNotBlank() || habit.habitRepeatType() != RepeatType.EVERYDAY) {
                Spacer(Modifier.height(4.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (habit.category.isNotBlank()) {
                        CategoryIconBadge(habit.category)
                    }
                    if (habit.habitRepeatType() != RepeatType.EVERYDAY) {
                        RepeatBadge(habit.repeatType, habit.repeatDays)
                    }
                }
            }
        }

        // Tactile privacy pill (tap to open full visibility & Selected People picker)
        SprintStatusBadge(
            label = habitPrivacyDisplayLabel(privacy, habit.visibleToUids, habit.sharedLocked),
            icon = privacyIcon(privacy),
            tint = privacyTintFg(privacy),
            background = privacyTintBg(privacy),
            onClick = onCyclePrivacy,
            modifier = Modifier.testTag("habit_privacy_${habit.id}")
        )

        IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag("habit_edit_${habit.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit ${habit.name}",
                tint = tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditHabitDialog(
    habit: PersonalHabit,
    memberOptions: List<CircleMemberOption>,
    goalsForLinking: List<PersonalGoal> = emptyList(),
    identityPillars: List<com.example.data.model.IdentityPillar> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (name: String, type: HabitType, identity: String, target: String, privacy: HabitPrivacy, visibleToUids: List<String>, category: String, repeatType: String, repeatDays: List<Int>, linkedGoalId: String, identityPillarId: String, reminders: com.example.data.model.ItemReminderConfig?) -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    var name by remember { mutableStateOf(habit.name) }
    var type by remember { mutableStateOf(habit.habitType()) }
    var identity by remember { mutableStateOf(habit.identity) }
    var target by remember { mutableStateOf(habit.target) }
    var category by remember { mutableStateOf(habit.category) }
    var repeatType by remember { mutableStateOf(habit.habitRepeatType()) }
    var repeatDays by remember { mutableStateOf(habit.repeatDays) }
    var privacy by remember { mutableStateOf(habit.habitPrivacy()) }
    var visibleToUids by remember { mutableStateOf(habit.visibleToUids) }
    var linkedGoalId by remember { mutableStateOf(habit.linkedGoalId) }
    var identityPillarId by remember { mutableStateOf(habit.identityPillarId) }
    var reminderCfg by remember { mutableStateOf(habit.reminders ?: com.example.data.model.ItemReminderConfig()) }
    var showPeopleSheet by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit habit") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Habit name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == HabitType.TO_PURSUE,
                        onClick = { type = HabitType.TO_PURSUE },
                        label = { Text("To Pursue") }
                    )
                    FilterChip(
                        selected = type == HabitType.TO_QUIT,
                        onClick = { type = HabitType.TO_QUIT },
                        label = { Text("To Quit") }
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                CategoryChipRow(
                    selectedCode = category,
                    onSelect = { category = it }
                )
                RepeatRuleSelector(
                    repeatType = repeatType,
                    repeatDays = repeatDays,
                    allowOnce = false,
                    onChange = { rType, rDays ->
                        repeatType = rType
                        repeatDays = rDays
                    }
                )
                OutlinedTextField(
                    value = identity,
                    onValueChange = { identity = it.take(80) },
                    label = { Text("Identity label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it.take(40) },
                    label = { Text("Target (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                com.example.ui.components.GoalLinkChipRow(
                    goals = goalsForLinking,
                    selectedGoalId = linkedGoalId,
                    onSelect = { linkedGoalId = it }
                )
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
                        defaultMinute = 0,
                        showOffsets = false
                    )
                }
                Text("Privacy", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HabitPrivacy.entries.forEach { p ->
                        val chipEnabled = !habit.sharedLocked || p == HabitPrivacy.SHARED
                        FilterChip(
                            selected = if (habit.sharedLocked) p == HabitPrivacy.SHARED else privacy == p,
                            enabled = chipEnabled,
                            onClick = {
                                if (chipEnabled) {
                                    privacy = p
                                    if (p == HabitPrivacy.SELECTED) {
                                        showPeopleSheet = true
                                    }
                                }
                            },
                            label = { Text(p.shortLabel) }
                        )
                    }
                }
                if (privacy == HabitPrivacy.SELECTED && !habit.sharedLocked) {
                    TextButton(
                        onClick = { showPeopleSheet = true },
                        modifier = Modifier.testTag("edit_habit_choose_people")
                    ) {
                        Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (visibleToUids.isEmpty()) "Choose specific circle members"
                            else "Visible to ${visibleToUids.size} selected ${if (visibleToUids.size == 1) "person" else "people"} (Tap to edit)"
                        )
                    }
                }
                Text(
                    text = if (habit.sharedLocked) {
                        "Part of your circle's default sprint — you can edit details, while visibility stays Shared."
                    } else {
                        privacy.description
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onArchive) {
                        Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Archive")
                    }
                    TextButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        name.trim(),
                        type,
                        identity.trim(),
                        target.trim(),
                        privacy,
                        if (privacy == HabitPrivacy.SELECTED) visibleToUids else emptyList(),
                        category,
                        repeatType.name,
                        repeatDays,
                        linkedGoalId,
                        identityPillarId,
                        reminderCfg.takeIf { it.enabled }
                    )
                },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Done")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showPeopleSheet) {
        HabitVisibilitySheet(
            habitName = name.trim().ifBlank { habit.name },
            initialPrivacy = privacy,
            initialVisibleToUids = visibleToUids,
            sharedLocked = habit.sharedLocked,
            memberOptions = memberOptions,
            onSave = { newPrivacy, newUids ->
                privacy = newPrivacy
                visibleToUids = newUids
            },
            onDismiss = { showPeopleSheet = false }
        )
    }
}

@Composable
fun privacyIcon(privacy: HabitPrivacy): ImageVector = habitPrivacyIcon(privacy)

@Composable
fun privacyTintBg(privacy: HabitPrivacy): Color = habitPrivacyTintBg(privacy)

@Composable
fun privacyTintFg(privacy: HabitPrivacy): Color = habitPrivacyTintFg(privacy)
