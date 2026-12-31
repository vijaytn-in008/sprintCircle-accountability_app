package com.example.ui.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountabilityPresets
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.CircleTodo
import com.example.data.model.ExtendedSharingEvaluator
import com.example.data.model.PartnerNudgePreset
import com.example.data.model.PartnerQuestionPreset
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalTodo
import com.example.data.model.PublishedScheduleEvent
import com.example.data.model.PublishedTodo
import com.example.data.model.RepeatType
import com.example.data.model.ScheduleEvent
import com.example.data.model.ScheduleShareMode
import com.example.data.model.ShareMode
import com.example.data.model.SprintDateUtils
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.PartnerInteractionSheet
import com.example.ui.components.RepeatBadge
import com.example.ui.components.RepeatRuleSelector
import com.example.ui.components.SprintCheckControl
import com.example.ui.components.SprintClockPickerDialog
import com.example.ui.components.SprintDatePickerDialog
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintEmptyState
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintSegmentedControl
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private enum class PlanSection(val label: String) {
    TODOS("Tasks"),
    SCHEDULE("Schedule")
}

private enum class TaskFilter(val label: String) {
    ALL("All"),
    INBOX("Inbox"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue"),
    COMPLETED("Done")
}

private enum class CalendarViewMode(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month")
}

private data class DisplayScheduleItem(
    val id: String,
    val title: String,
    val date: String,
    val startMinute: Int,
    val endMinute: Int,
    val notes: String,
    val category: String = "",
    val linkedTodoId: String = "",
    val linkedGoalId: String = "",
    val repeatType: String = RepeatType.ONCE.name,
    val repeatDays: List<Int> = emptyList(),
    val busyOnly: Boolean,
    val canDelete: Boolean
)

@Composable
fun PlanScreen(
    userProfile: UserProfile,
    circles: List<Circle>,
    activeCircle: Circle?,
    membersByCircle: Map<String, List<CircleMember>>,
    personalTodos: List<PersonalTodo>,
    circleTodosByCircle: Map<String, List<CircleTodo>>,
    peerTodosInActiveCircle: Map<String, List<PublishedTodo>> = emptyMap(),
    personalGoals: List<PersonalGoal> = emptyList(),
    personalSchedule: List<ScheduleEvent>,
    peerScheduleInActiveCircle: Map<String, List<PublishedScheduleEvent>>,
    onSelectCircle: (String) -> Unit,
    onAddPersonalTodo: (title: String, dueDate: String?, visibleToCircle: Boolean, category: String, linkedGoalId: String, repeatType: String, repeatDays: List<Int>) -> Unit,
    onUpdatePersonalTodo: (todoId: String, title: String, dueDate: String?, visibleToCircle: Boolean, category: String, linkedGoalId: String, repeatType: String, repeatDays: List<Int>) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onTogglePersonalTodo: (todoId: String, done: Boolean) -> Unit,
    onSetPersonalTodoVisibleToCircle: (todoId: String, visible: Boolean) -> Unit = { _, _ -> },
    onDeletePersonalTodo: (todoId: String) -> Unit,
    onAddCircleTodo: (circleId: String, title: String, assigneeUid: String?, assigneeName: String?, dueDate: String?, category: String) -> Unit,
    onUpdateCircleTodo: (circleId: String, todoId: String, title: String, assigneeUid: String?, assigneeName: String?, dueDate: String?, category: String) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleCircleTodo: (circleId: String, todoId: String, done: Boolean) -> Unit,
    onDeleteCircleTodo: (circleId: String, todoId: String) -> Unit,
    onAddScheduleEvent: (title: String, date: String, startMinute: Int, endMinute: Int, notes: String, category: String, linkedTodoId: String, linkedGoalId: String, repeatType: String, repeatDays: List<Int>) -> Unit,
    onUpdateScheduleEvent: (eventId: String, title: String, date: String, startMinute: Int, endMinute: Int, notes: String, category: String, linkedTodoId: String, linkedGoalId: String, repeatType: String, repeatDays: List<Int>) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteScheduleEvent: (eventId: String) -> Unit,
    onUpdateTasksSharing: (circleId: String, shareTasks: ShareMode, shareTasksWith: List<String>) -> Unit = { _, _, _ -> },
    onUpdateScheduleSharing: (
        circleId: String,
        shareSchedule: ScheduleShareMode,
        shareScheduleAudience: ShareMode,
        shareScheduleWith: List<String>
    ) -> Unit,
    onSendPartnerNudge: (circleId: String, recipientUid: String, recipientName: String, preset: PartnerNudgePreset) -> Unit = { _, _, _, _ -> },
    onSendPartnerQuestion: (circleId: String, recipientUid: String, recipientName: String, preset: PartnerQuestionPreset) -> Unit = { _, _, _, _ -> }
) {
    val tokens = LocalSprintTokens.current
    val todayIso = remember { SprintDateUtils.todayIso() }

    var section by rememberSaveable { mutableStateOf(PlanSection.TODOS) }
    var taskFilter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf("") }
    var calendarMode by rememberSaveable { mutableStateOf(CalendarViewMode.WEEK) }
    var selectedCalDateIso by rememberSaveable { mutableStateOf(todayIso) }

    var showAddTodoDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var editingPersonalTodo by remember { mutableStateOf<PersonalTodo?>(null) }
    var editingCircleTodo by remember { mutableStateOf<Pair<String, CircleTodo>?>(null) }
    var allocateTimeForTodo by remember { mutableStateOf<PersonalTodo?>(null) }
    var editingScheduleEvent by remember { mutableStateOf<ScheduleEvent?>(null) }
    var showTasksSharingDialog by remember { mutableStateOf(false) }
    var showScheduleSharingDialog by remember { mutableStateOf(false) }
    var viewingTaskPeerUid by rememberSaveable(activeCircle?.id) { mutableStateOf<String?>(null) }
    var viewingSchedulePeerUid by rememberSaveable(activeCircle?.id) { mutableStateOf<String?>(null) }
    var interactionTargetPeer by remember { mutableStateOf<CircleMember?>(null) }

    val activeMembers = remember(activeCircle?.id, membersByCircle) {
        activeCircle?.let { membersByCircle[it.id] }.orEmpty()
    }
    val myMember = remember(activeMembers, userProfile.uid) {
        activeMembers.firstOrNull { it.memberUid() == userProfile.uid }
    }
    val otherMembers = remember(activeMembers, userProfile.uid) {
        activeMembers.filter { it.memberUid() != userProfile.uid }
    }
    val activeCircleTodos = remember(activeCircle?.id, circleTodosByCircle) {
        activeCircle?.let { circleTodosByCircle[it.id] }.orEmpty()
    }
    val goalTitleById = remember(personalGoals) {
        personalGoals.associate { it.id to it.title }
    }
    val todoTitleById = remember(personalTodos) {
        personalTodos.associate { it.id to it.title }
    }

    val filteredPersonalTodos = remember(personalTodos, taskFilter, selectedCategoryFilter, todayIso) {
        personalTodos.filter {
            matchesTaskFilter(it.done, it.dueDate, taskFilter, todayIso) &&
                (selectedCategoryFilter.isBlank() || it.category == selectedCategoryFilter)
        }
    }
    val filteredCircleTodos = remember(activeCircleTodos, taskFilter, selectedCategoryFilter, todayIso) {
        activeCircleTodos.filter {
            matchesTaskFilter(it.done, it.dueDate, taskFilter, todayIso) &&
                (selectedCategoryFilter.isBlank() || it.category == selectedCategoryFilter)
        }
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
            // 1. Clean Top Header + Tasks/Schedule Segmented Control
            item(key = "plan_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Plan",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (section == PlanSection.TODOS) {
                                    "${personalTodos.count { !it.done }} private · ${activeCircleTodos.count { !it.done }} shared open"
                                } else {
                                    "Private by default · share Busy/Free or Full per circle"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        val viewingTaskPeer = otherMembers.firstOrNull { it.memberUid() == viewingTaskPeerUid }
                        if (viewingTaskPeer == null) {
                            Surface(
                                color = tokens.accent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag(if (section == PlanSection.TODOS) "plan_add_todo_button" else "plan_add_event_button")
                                    .clickable {
                                        if (section == PlanSection.TODOS) showAddTodoDialog = true
                                        else showAddEventDialog = true
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = if (section == PlanSection.TODOS) "Add task" else "Add schedule event",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        } else if (section == PlanSection.TODOS && activeCircle != null) {
                            Surface(
                                color = tokens.accentSubtle,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { interactionTargetPeer = viewingTaskPeer }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Nudge",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.accent
                                    )
                                }
                            }
                        }
                    }

                    SprintSegmentedControl(
                        options = PlanSection.entries,
                        selected = section,
                        labelFor = { it.label },
                        onSelect = { section = it }
                    )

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
                                            viewingTaskPeerUid = null
                                            viewingSchedulePeerUid = null
                                        }
                                ) {
                                    Text(
                                        text = c.name,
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
            }

            if (section == PlanSection.TODOS) {
                // View-Only Tasks Accountability Sharing Bar & Member Selector
                if (activeCircle != null && myMember != null) {
                    item(key = "tasks_sharing_bar") {
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            onClick = { showTasksSharingDialog = true }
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
                                            imageVector = Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            tint = tokens.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Task visibility (view-only) · ${activeCircle.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Show my tasks: ${myMember.tasksShareMode().shortLabel} · Peers can view only",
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
                                        .testTag("plan_tasks_sharing_button")
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    item(key = "tasks_member_pills") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "tasks_me") {
                                val selected = viewingTaskPeerUid == null
                                Surface(
                                    color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) tokens.accent else tokens.divider
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewingTaskPeerUid = null }
                                ) {
                                    Text(
                                        text = "My Tasks",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            items(otherMembers, key = { it.memberUid() }) { peer ->
                                val access = ExtendedSharingEvaluator.evaluateTasks(myMember, peer)
                                val selected = viewingTaskPeerUid == peer.memberUid()
                                Surface(
                                    color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) tokens.accent else tokens.divider
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewingTaskPeerUid = peer.memberUid() }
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
                                        if (!access.canView) {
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

                val selectedTaskPeer = otherMembers.firstOrNull { it.memberUid() == viewingTaskPeerUid }
                if (selectedTaskPeer != null && myMember != null && activeCircle != null) {
                    val taskAccess = ExtendedSharingEvaluator.evaluateTasks(myMember, selectedTaskPeer)
                    item(key = "peer_tasks_card") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SprintSectionHeader(
                                title = "${selectedTaskPeer.displayName}'s Tasks (View-Only)",
                                trailingText = if (taskAccess.canView) {
                                    "${peerTodosInActiveCircle[selectedTaskPeer.memberUid()].orEmpty().size}"
                                } else null
                            )
                            SprintSurface(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                if (!taskAccess.canView) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.accent)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${selectedTaskPeer.displayName}'s tasks are private",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.textPrimary
                                            )
                                            Text(
                                                text = taskAccess.reason,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textSecondary
                                            )
                                        }
                                    }
                                } else {
                                    val peerTodos = peerTodosInActiveCircle[selectedTaskPeer.memberUid()].orEmpty()
                                        .filter { matchesTaskFilter(it.done, it.dueDate, taskFilter, todayIso) }
                                    if (peerTodos.isEmpty()) {
                                        SprintEmptyState(
                                            icon = Icons.Rounded.CheckCircleOutline,
                                            title = "No visible tasks yet",
                                            subtitle = "${selectedTaskPeer.displayName} hasn't marked any personal tasks visible to the circle."
                                        )
                                    } else {
                                        peerTodos.forEachIndexed { idx, pTodo ->
                                            FlatTaskRow(
                                                title = pTodo.title,
                                                done = pTodo.done,
                                                dueDate = pTodo.dueDate,
                                                todayIso = todayIso,
                                                badgeLabel = "View-only",
                                                badgeIsShared = true,
                                                assigneeName = null,
                                                readOnly = true,
                                                onToggle = {},
                                                onDelete = null
                                            )
                                            if (idx < peerTodos.lastIndex) {
                                                SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                // Task Filter Chips (Today / Upcoming / Overdue / Done / All)
                item(key = "task_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskFilter.entries, key = { it.name }) { filter ->
                            val selected = taskFilter == filter
                            val overdueCount = if (filter == TaskFilter.OVERDUE) {
                                personalTodos.count { matchesTaskFilter(it.done, it.dueDate, TaskFilter.OVERDUE, todayIso) } +
                                    activeCircleTodos.count { matchesTaskFilter(it.done, it.dueDate, TaskFilter.OVERDUE, todayIso) }
                            } else 0
                            val activeBg = if (tokens.isDark) tokens.accentSubtle else tokens.accent
                            val activeFg = if (tokens.isDark) tokens.accent else Color.White
                            Surface(
                                color = if (selected) activeBg else tokens.bgSecondary,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) tokens.accent else tokens.divider
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .testTag("plan_filter_${filter.name.lowercase()}")
                                    .clickable { taskFilter = filter }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) activeFg else tokens.textSecondary
                                    )
                                    if (overdueCount > 0) {
                                        Text(
                                            text = "$overdueCount",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (selected && !tokens.isDark) Color.White else tokens.danger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 1-Tap Quick-Add Task bar (lands in Inbox by default, optional Calendar due date)
                item(key = "quick_add_task_inbox") {
                    var quickTaskTitle by rememberSaveable { mutableStateOf("") }
                    var quickTaskDue by rememberSaveable { mutableStateOf<String?>(null) }
                    var showQuickTaskDatePicker by remember { mutableStateOf(false) }
                    val submitQuickTask: () -> Unit = {
                        if (quickTaskTitle.trim().isNotEmpty()) {
                            onAddPersonalTodo(
                                quickTaskTitle.trim(),
                                quickTaskDue,
                                false,
                                selectedCategoryFilter,
                                "",
                                RepeatType.ONCE.name,
                                emptyList()
                            )
                            quickTaskTitle = ""
                            quickTaskDue = null
                        }
                    }

                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = quickTaskTitle,
                                onValueChange = { quickTaskTitle = it.take(140) },
                                placeholder = {
                                    Text(
                                        text = if (quickTaskDue != null) "Add task due $quickTaskDue…" else "Quick-add to Inbox…",
                                        color = tokens.textSecondary
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitQuickTask() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("plan_quick_add_task_input")
                            )
                            Surface(
                                color = if (quickTaskDue != null) tokens.accentSubtle else tokens.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showQuickTaskDatePicker = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Pick due date",
                                        tint = if (quickTaskDue != null) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                color = if (quickTaskTitle.trim().isNotEmpty()) tokens.accent else tokens.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("plan_quick_add_task_submit")
                                    .clickable(enabled = quickTaskTitle.trim().isNotEmpty(), onClick = submitQuickTask)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add task",
                                        tint = if (quickTaskTitle.trim().isNotEmpty()) Color.White else tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (showQuickTaskDatePicker) {
                        SprintDatePickerDialog(
                            initialDateIso = quickTaskDue ?: todayIso,
                            onDismiss = { showQuickTaskDatePicker = false },
                            onDateSelected = {
                                quickTaskDue = it
                                showQuickTaskDatePicker = false
                            }
                        )
                    }
                }

                // Category filter chips (icon-based, no emojis)
                item(key = "category_filter_row") {
                    CategoryChipRow(
                        selectedCode = selectedCategoryFilter,
                        onSelect = { selectedCategoryFilter = it },
                        includeAllOption = true,
                        allLabel = "All"
                    )
                }

                // 1. MY TASKS (Private or View-Only to Accountability Circle)
                item(key = "private_todos_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(
                            title = "My Tasks",
                            trailingText = "${filteredPersonalTodos.size}"
                        )
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            if (filteredPersonalTodos.isEmpty()) {
                                SprintEmptyState(
                                    icon = Icons.Rounded.CheckCircleOutline,
                                    title = if (personalTodos.isEmpty()) "No personal tasks yet" else "Nothing in ${taskFilter.label}",
                                    subtitle = if (personalTodos.isEmpty()) {
                                        "Tasks stay private unless you mark them View-only for your circle. Tap + to add one."
                                    } else {
                                        "Switch filters above or add a new task."
                                    },
                                    actionLabel = if (personalTodos.isEmpty()) "Add task" else null,
                                    onAction = if (personalTodos.isEmpty()) ({ showAddTodoDialog = true }) else null
                                )
                            } else {
                                filteredPersonalTodos.forEachIndexed { idx, todo ->
                                    val scheduledMins = personalSchedule
                                        .filter { it.linkedTodoId == todo.id }
                                        .sumOf { (it.endMinute - it.startMinute).coerceAtLeast(0) }
                                    FlatTaskRow(
                                        title = todo.title,
                                        done = todo.done,
                                        dueDate = todo.dueDate,
                                        todayIso = todayIso,
                                        categoryCode = todo.category,
                                        repeatType = todo.repeatType,
                                        repeatDays = todo.repeatDays,
                                        linkedGoalTitle = goalTitleById[todo.linkedGoalId],
                                        scheduledMinutes = scheduledMins,
                                        badgeLabel = if (todo.visibleToCircle) "Visible (View-only)" else "Private",
                                        badgeIsShared = todo.visibleToCircle,
                                        assigneeName = null,
                                        onBadgeClick = {
                                            onSetPersonalTodoVisibleToCircle(todo.id, !todo.visibleToCircle)
                                        },
                                        onToggle = { onTogglePersonalTodo(todo.id, !todo.done) },
                                        onAllocateTime = { allocateTimeForTodo = todo },
                                        onEdit = { editingPersonalTodo = todo },
                                        onDelete = { onDeletePersonalTodo(todo.id) }
                                    )
                                    if (idx < filteredPersonalTodos.lastIndex) {
                                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. CIRCLE-SHARED TASKS
                item(key = "circle_todos_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(
                            title = if (activeCircle != null) "Shared · ${activeCircle.name}" else "Circle Shared Tasks",
                            trailingText = if (activeCircle != null) "${filteredCircleTodos.size}" else null
                        )
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            if (activeCircle == null) {
                                Text(
                                    text = "Join or create a circle to share tasks that any member can tick.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else if (filteredCircleTodos.isEmpty()) {
                                Text(
                                    text = if (activeCircleTodos.isEmpty()) {
                                        "No shared tasks in ${activeCircle.name} yet. Tap + and pick this circle to collaborate."
                                    } else {
                                        "No shared tasks match current filters."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                filteredCircleTodos.forEachIndexed { idx, todo ->
                                    val canManage = todo.createdBy == userProfile.uid ||
                                        activeCircle.isAdminOrOwner(userProfile.uid)
                                    FlatTaskRow(
                                        title = todo.title,
                                        done = todo.done,
                                        dueDate = todo.dueDate,
                                        todayIso = todayIso,
                                        categoryCode = todo.category,
                                        badgeLabel = activeCircle.name,
                                        badgeIsShared = true,
                                        assigneeName = todo.assigneeName,
                                        onToggle = { onToggleCircleTodo(activeCircle.id, todo.id, !todo.done) },
                                        onEdit = if (canManage) ({ editingCircleTodo = activeCircle.id to todo }) else null,
                                        onDelete = if (canManage) ({ onDeleteCircleTodo(activeCircle.id, todo.id) }) else null
                                    )
                                    if (idx < filteredCircleTodos.lastIndex) {
                                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                } // end else (My Tasks + Circle Shared Tasks)
            } else {
                // SCHEDULE SECTION
                if (activeCircle != null && myMember != null) {
                    item(key = "schedule_sharing_bar") {
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            onClick = { showScheduleSharingDialog = true }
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
                                        text = "Schedule sharing · ${activeCircle.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textPrimary
                                    )
                                    val desc = when (myMember.scheduleShareMode()) {
                                        ScheduleShareMode.NONE -> "Private — hidden from circle"
                                        ScheduleShareMode.BUSY_ONLY -> "Busy/Free only · ${myMember.scheduleAudienceMode().shortLabel}"
                                        ScheduleShareMode.FULL -> "Full details · ${myMember.scheduleAudienceMode().shortLabel}"
                                    }
                                    Text(
                                        text = desc,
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
                                        .testTag("plan_schedule_sharing_button")
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Member selector for Schedule
                    item(key = "schedule_member_pills") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "sched_me") {
                                val selected = viewingSchedulePeerUid == null
                                Surface(
                                    color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) tokens.accent else tokens.divider
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewingSchedulePeerUid = null }
                                ) {
                                    Text(
                                        text = "My Schedule",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            items(otherMembers, key = { it.memberUid() }) { peer ->
                                val access = ExtendedSharingEvaluator.evaluateSchedule(myMember, peer)
                                val selected = viewingSchedulePeerUid == peer.memberUid()
                                Surface(
                                    color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) tokens.accent else tokens.divider
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewingSchedulePeerUid = peer.memberUid() }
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
                                        if (!access.canView) {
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

                val selectedPeer = otherMembers.firstOrNull { it.memberUid() == viewingSchedulePeerUid }
                val peerAccess = if (selectedPeer != null && myMember != null) {
                    ExtendedSharingEvaluator.evaluateSchedule(myMember, selectedPeer)
                } else null

                if (selectedPeer != null && peerAccess != null && !peerAccess.canView) {
                    item(key = "peer_schedule_locked") {
                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = tokens.accent
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${selectedPeer.displayName}'s schedule is private",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = peerAccess.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val displayEvents: List<DisplayScheduleItem> = if (selectedPeer == null) {
                        val selectedLocal = SprintDateUtils.parseOrNull(selectedCalDateIso) ?: LocalDate.now()
                        val monthStart = selectedLocal.withDayOfMonth(1)
                        val monthEnd = selectedLocal.withDayOfMonth(selectedLocal.lengthOfMonth())
                        val weekStart = selectedLocal.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        val weekEnd = weekStart.plusDays(6)
                        val rangeStart = if (weekStart.isBefore(monthStart)) weekStart else monthStart
                        val rangeEnd = if (weekEnd.isAfter(monthEnd)) weekEnd else monthEnd
                        val allDates = SprintDateUtils.datesInRange(rangeStart.toString(), rangeEnd.toString())

                        personalSchedule.flatMap { ev ->
                            val rType = ev.eventRepeatType()
                            if (rType == RepeatType.ONCE) {
                                listOf(
                                    DisplayScheduleItem(
                                        id = ev.id,
                                        title = ev.title,
                                        date = ev.date,
                                        startMinute = ev.startMinute,
                                        endMinute = ev.endMinute,
                                        notes = ev.notes,
                                        category = ev.category,
                                        linkedTodoId = ev.linkedTodoId,
                                        linkedGoalId = ev.linkedGoalId,
                                        repeatType = ev.repeatType,
                                        repeatDays = ev.repeatDays,
                                        busyOnly = false,
                                        canDelete = true
                                    )
                                )
                            } else {
                                allDates.filter { d -> ev.appliesToDate(d) }.map { d ->
                                    DisplayScheduleItem(
                                        id = ev.id,
                                        title = ev.title,
                                        date = d,
                                        startMinute = ev.startMinute,
                                        endMinute = ev.endMinute,
                                        notes = ev.notes,
                                        category = ev.category,
                                        linkedTodoId = ev.linkedTodoId,
                                        linkedGoalId = ev.linkedGoalId,
                                        repeatType = ev.repeatType,
                                        repeatDays = ev.repeatDays,
                                        busyOnly = false,
                                        canDelete = true
                                    )
                                }
                            }
                        }
                    } else {
                        peerScheduleInActiveCircle[selectedPeer.memberUid()].orEmpty().map { ev ->
                            DisplayScheduleItem(
                                id = ev.id,
                                title = if (ev.busyOnly) "Busy" else ev.title,
                                date = ev.date,
                                startMinute = ev.startMinute,
                                endMinute = ev.endMinute,
                                notes = if (ev.busyOnly) "" else ev.notes,
                                category = if (ev.busyOnly) "" else ev.category,
                                busyOnly = ev.busyOnly,
                                canDelete = false
                            )
                        }
                    }

                    // Day / Week / Month Switcher + Interactive Calendar Surface
                    item(key = "calendar_control_surface") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SprintSegmentedControl(
                                options = CalendarViewMode.entries,
                                selected = calendarMode,
                                labelFor = { it.label },
                                onSelect = { calendarMode = it }
                            )

                            CalendarNavigatorSurface(
                                mode = calendarMode,
                                selectedDateIso = selectedCalDateIso,
                                todayIso = todayIso,
                                eventsByDate = displayEvents.groupBy { it.date },
                                onSelectDate = { selectedCalDateIso = it }
                            )
                        }
                    }

                    // Filtered Schedule Blocks for Selected Day / Week / Month
                    item(key = "calendar_events_list") {
                        val selectedLocal = remember(selectedCalDateIso) {
                            SprintDateUtils.parseOrNull(selectedCalDateIso) ?: LocalDate.now()
                        }
                        val visibleEvents = remember(displayEvents, calendarMode, selectedCalDateIso) {
                            when (calendarMode) {
                                CalendarViewMode.DAY, CalendarViewMode.MONTH -> {
                                    displayEvents.filter { it.date == selectedCalDateIso }
                                        .sortedBy { it.startMinute }
                                }
                                CalendarViewMode.WEEK -> {
                                    val weekStart = selectedLocal.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                    val weekEnd = weekStart.plusDays(6)
                                    val sIso = weekStart.toString()
                                    val eIso = weekEnd.toString()
                                    displayEvents.filter { it.date in sIso..eIso }
                                        .sortedWith(compareBy<DisplayScheduleItem> { it.date }.thenBy { it.startMinute })
                                }
                            }
                        }

                        val listTitle = when (calendarMode) {
                            CalendarViewMode.DAY, CalendarViewMode.MONTH ->
                                SprintDateUtils.formatPrettyDate(selectedCalDateIso)
                            CalendarViewMode.WEEK -> "This Week's Blocks"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SprintSectionHeader(
                                title = listTitle,
                                trailingText = "${visibleEvents.size} blocks"
                            )
                            SprintSurface(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                if (visibleEvents.isEmpty()) {
                                    SprintEmptyState(
                                        icon = Icons.Rounded.CalendarMonth,
                                        title = "Open schedule",
                                        subtitle = if (selectedPeer == null) {
                                            "No blocks on this date. Tap + to schedule deep work, workouts, or appointments."
                                        } else {
                                            "No shared blocks for ${selectedPeer.displayName} in this range."
                                        },
                                        actionLabel = if (selectedPeer == null) "Add block" else null,
                                        onAction = if (selectedPeer == null) ({ showAddEventDialog = true }) else null
                                    )
                                } else {
                                    visibleEvents.forEachIndexed { idx, ev ->
                                        val sourceEvent = if (ev.canDelete) {
                                            personalSchedule.firstOrNull { it.id == ev.id }
                                        } else null
                                        ScheduleTimelineRow(
                                            item = ev,
                                            showDateHeader = calendarMode == CalendarViewMode.WEEK,
                                            categoryCode = ev.category,
                                            linkedTodoTitle = todoTitleById[ev.linkedTodoId],
                                            linkedGoalTitle = goalTitleById[ev.linkedGoalId],
                                            onEdit = sourceEvent?.let { src -> { editingScheduleEvent = src } },
                                            onDelete = if (ev.canDelete) ({ onDeleteScheduleEvent(ev.id) }) else null
                                        )
                                        if (idx < visibleEvents.lastIndex) {
                                            SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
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

    if (showAddTodoDialog) {
        TodoEditorDialog(
            dialogTitle = "New Task",
            confirmLabel = "Add",
            circles = circles,
            defaultCircleId = activeCircle?.id,
            membersByCircle = membersByCircle,
            personalGoals = personalGoals,
            existingPersonalTodo = null,
            existingCircleTodo = null,
            defaultCategory = selectedCategoryFilter,
            onDismiss = { showAddTodoDialog = false },
            onSavePersonal = { title, due, visibleToCircle, category, linkedGoalId, repeatType, repeatDays ->
                onAddPersonalTodo(title, due, visibleToCircle, category, linkedGoalId, repeatType, repeatDays)
                showAddTodoDialog = false
            },
            onSaveCircle = { cid, title, assigneeUid, assigneeName, due, category ->
                onAddCircleTodo(cid, title, assigneeUid, assigneeName, due, category)
                showAddTodoDialog = false
            }
        )
    }

    editingPersonalTodo?.let { targetTodo ->
        TodoEditorDialog(
            dialogTitle = "Edit Task",
            confirmLabel = "Save",
            circles = circles,
            defaultCircleId = activeCircle?.id,
            membersByCircle = membersByCircle,
            personalGoals = personalGoals,
            existingPersonalTodo = targetTodo,
            existingCircleTodo = null,
            onDismiss = { editingPersonalTodo = null },
            onSavePersonal = { title, due, visibleToCircle, category, linkedGoalId, repeatType, repeatDays ->
                onUpdatePersonalTodo(targetTodo.id, title, due, visibleToCircle, category, linkedGoalId, repeatType, repeatDays)
                editingPersonalTodo = null
            },
            onSaveCircle = { _, _, _, _, _, _ -> editingPersonalTodo = null }
        )
    }

    editingCircleTodo?.let { (cid, targetTodo) ->
        TodoEditorDialog(
            dialogTitle = "Edit Circle Task",
            confirmLabel = "Save",
            circles = circles,
            defaultCircleId = cid,
            membersByCircle = membersByCircle,
            personalGoals = personalGoals,
            existingPersonalTodo = null,
            existingCircleTodo = targetTodo,
            onDismiss = { editingCircleTodo = null },
            onSavePersonal = { _, _, _, _, _, _, _ -> editingCircleTodo = null },
            onSaveCircle = { targetCid, title, assigneeUid, assigneeName, due, category ->
                onUpdateCircleTodo(targetCid, targetTodo.id, title, assigneeUid, assigneeName, due, category)
                editingCircleTodo = null
            }
        )
    }

    allocateTimeForTodo?.let { todo ->
        ScheduleEventEditorDialog(
            dialogTitle = "Allocate Time for Task",
            confirmLabel = "Schedule",
            defaultDate = todo.dueDate ?: selectedCalDateIso,
            personalTodos = personalTodos,
            personalGoals = personalGoals,
            existingEvent = null,
            prefillTitle = todo.title,
            prefillCategory = todo.category,
            prefillLinkedTodoId = todo.id,
            prefillLinkedGoalId = todo.linkedGoalId,
            onDismiss = { allocateTimeForTodo = null },
            onSave = { title, date, startMin, endMin, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays ->
                onAddScheduleEvent(title, date, startMin, endMin, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays)
                selectedCalDateIso = date
                allocateTimeForTodo = null
            }
        )
    }

    if (showTasksSharingDialog && activeCircle != null && myMember != null) {
        TasksSharingDialog(
            circleName = activeCircle.name,
            currentMode = myMember.tasksShareMode(),
            currentSelectedUids = myMember.shareTasksWith,
            otherMembers = otherMembers,
            onDismiss = { showTasksSharingDialog = false },
            onSave = { mode, uids ->
                onUpdateTasksSharing(activeCircle.id, mode, uids)
                showTasksSharingDialog = false
            }
        )
    }

    interactionTargetPeer?.let { target ->
        val cid = activeCircle?.id
        if (cid != null) {
            PartnerInteractionSheet(
                partnerName = target.displayName,
                partnerColorHex = target.avatarColor,
                partnerPhotoUrl = target.photoUrl,
                circleName = activeCircle.name,
                onDismiss = { interactionTargetPeer = null },
                onSendNudge = { preset ->
                    onSendPartnerNudge(cid, target.memberUid(), target.displayName, preset)
                },
                onSendQuestion = { preset ->
                    onSendPartnerQuestion(cid, target.memberUid(), target.displayName, preset)
                }
            )
        }
    }

    if (showAddEventDialog) {
        ScheduleEventEditorDialog(
            dialogTitle = "Add Schedule Block",
            confirmLabel = "Add",
            defaultDate = selectedCalDateIso,
            personalTodos = personalTodos,
            personalGoals = personalGoals,
            existingEvent = null,
            onDismiss = { showAddEventDialog = false },
            onSave = { title, date, startMin, endMin, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays ->
                onAddScheduleEvent(title, date, startMin, endMin, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays)
                selectedCalDateIso = date
                showAddEventDialog = false
            }
        )
    }

    editingScheduleEvent?.let { targetEvent ->
        ScheduleEventEditorDialog(
            dialogTitle = "Edit Schedule Block",
            confirmLabel = "Save",
            defaultDate = targetEvent.date,
            personalTodos = personalTodos,
            personalGoals = personalGoals,
            existingEvent = targetEvent,
            onDismiss = { editingScheduleEvent = null },
            onSave = { title, date, startMin, endMin, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays ->
                onUpdateScheduleEvent(targetEvent.id, title, date, startMin, endMin, notes, category, linkedTodoId, linkedGoalId, repeatType, repeatDays)
                selectedCalDateIso = date
                editingScheduleEvent = null
            }
        )
    }

    if (showScheduleSharingDialog && activeCircle != null && myMember != null) {
        ScheduleSharingDialog(
            circleName = activeCircle.name,
            currentMode = myMember.scheduleShareMode(),
            currentAudience = myMember.scheduleAudienceMode(),
            currentSelectedUids = myMember.shareScheduleWith,
            otherMembers = otherMembers,
            onDismiss = { showScheduleSharingDialog = false },
            onSave = { mode, audience, uids ->
                onUpdateScheduleSharing(activeCircle.id, mode, audience, uids)
                showScheduleSharingDialog = false
            }
        )
    }
}

private fun matchesTaskFilter(
    done: Boolean,
    dueDate: String?,
    filter: TaskFilter,
    todayIso: String
): Boolean {
    return when (filter) {
        TaskFilter.ALL -> true
        TaskFilter.INBOX -> !done && dueDate.isNullOrBlank()
        TaskFilter.COMPLETED -> done
        TaskFilter.TODAY -> !done && dueDate == todayIso
        TaskFilter.OVERDUE -> !done && !dueDate.isNullOrBlank() && dueDate < todayIso
        TaskFilter.UPCOMING -> !done && !dueDate.isNullOrBlank() && dueDate > todayIso
    }
}

@Composable
private fun FlatTaskRow(
    title: String,
    done: Boolean,
    dueDate: String?,
    todayIso: String,
    categoryCode: String = "",
    repeatType: String = RepeatType.ONCE.name,
    repeatDays: List<Int> = emptyList(),
    linkedGoalTitle: String? = null,
    scheduledMinutes: Int = 0,
    badgeLabel: String,
    badgeIsShared: Boolean,
    assigneeName: String?,
    readOnly: Boolean = false,
    onBadgeClick: (() -> Unit)? = null,
    onToggle: () -> Unit,
    onAllocateTime: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)?
) {
    val tokens = LocalSprintTokens.current
    val isOverdue = !done && !dueDate.isNullOrBlank() && dueDate < todayIso
    val isDueToday = !done && dueDate == todayIso

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!readOnly) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SprintCheckControl(
            checked = done,
            enabled = !readOnly,
            onToggle = onToggle,
            contentDescription = if (readOnly) title else "Toggle $title",
            accentColor = if (badgeIsShared) tokens.accentSecondary else tokens.accent
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (done) tokens.textSecondary else tokens.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            LazyRow(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (categoryCode.isNotBlank()) {
                    item(key = "cat") {
                        CategoryIconBadge(categoryCode)
                    }
                }
                if (RepeatType.fromRaw(repeatType, RepeatType.ONCE) != RepeatType.ONCE) {
                    item(key = "rep") {
                        RepeatBadge(repeatType, repeatDays)
                    }
                }
                if (!dueDate.isNullOrBlank()) {
                    item(key = "due") {
                        val dueTint = when {
                            isOverdue -> tokens.danger
                            isDueToday -> tokens.accent
                            else -> tokens.textSecondary
                        }
                        val dueBg = when {
                            isOverdue -> tokens.dangerSubtle
                            isDueToday -> tokens.accentSubtle
                            else -> tokens.surfaceVariant
                        }
                        SprintStatusBadge(
                            label = when {
                                isDueToday -> "Today"
                                isOverdue -> "Overdue · $dueDate"
                                else -> dueDate
                            },
                            tint = dueTint,
                            background = dueBg
                        )
                    }
                }

                if (!linkedGoalTitle.isNullOrBlank()) {
                    item(key = "goal") {
                        SprintStatusBadge(
                            label = linkedGoalTitle,
                            icon = Icons.Rounded.Flag,
                            tint = tokens.accent,
                            background = tokens.accentSubtle
                        )
                    }
                }

                if (scheduledMinutes > 0) {
                    item(key = "sched") {
                        SprintStatusBadge(
                            label = PeriodUtils.formatDurationMinutes(scheduledMinutes),
                            icon = Icons.Rounded.AccessTime,
                            tint = tokens.success,
                            background = tokens.successSubtle
                        )
                    }
                }

                item(key = "vis") {
                    SprintStatusBadge(
                        label = badgeLabel,
                        icon = if (badgeIsShared) Icons.Rounded.Visibility else Icons.Rounded.Lock,
                        tint = if (badgeIsShared) tokens.accent else tokens.textSecondary,
                        background = if (badgeIsShared) tokens.accentSubtle else tokens.surfaceVariant,
                        onClick = onBadgeClick
                    )
                }

                if (!assigneeName.isNullOrBlank()) {
                    item(key = "assignee") {
                        Text(
                            text = "@${assigneeName.split(" ").firstOrNull() ?: assigneeName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (onAllocateTime != null) {
            IconButton(onClick = onAllocateTime, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.AccessTime,
                    contentDescription = "Allocate schedule time for $title",
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (onEdit != null) {
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit $title",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete $title",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CalendarNavigatorSurface(
    mode: CalendarViewMode,
    selectedDateIso: String,
    todayIso: String,
    eventsByDate: Map<String, List<DisplayScheduleItem>>,
    onSelectDate: (String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val selectedDate = remember(selectedDateIso) {
        SprintDateUtils.parseOrNull(selectedDateIso) ?: LocalDate.now()
    }
    val yearMonth = remember(selectedDate) { YearMonth.from(selectedDate) }

    SprintSurface(modifier = Modifier.fillMaxWidth()) {
        // Navigation Bar (Prev / Label / Next)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    val prev = when (mode) {
                        CalendarViewMode.DAY -> selectedDate.minusDays(1)
                        CalendarViewMode.WEEK -> selectedDate.minusWeeks(1)
                        CalendarViewMode.MONTH -> selectedDate.minusMonths(1)
                    }
                    onSelectDate(prev.toString())
                }
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous", tint = tokens.textPrimary)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when (mode) {
                        CalendarViewMode.DAY -> SprintDateUtils.formatPrettyDate(selectedDateIso)
                        CalendarViewMode.WEEK -> {
                            val mon = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                            val sun = mon.plusDays(6)
                            "${SprintDateUtils.formatPrettyDate(mon.toString())} – ${SprintDateUtils.formatPrettyDate(sun.toString())}"
                        }
                        CalendarViewMode.MONTH ->
                            "${yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${yearMonth.year}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary
                )
                if (selectedDateIso != todayIso) {
                    Text(
                        text = "Jump to Today",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelectDate(todayIso) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            IconButton(
                onClick = {
                    val next = when (mode) {
                        CalendarViewMode.DAY -> selectedDate.plusDays(1)
                        CalendarViewMode.WEEK -> selectedDate.plusWeeks(1)
                        CalendarViewMode.MONTH -> selectedDate.plusMonths(1)
                    }
                    onSelectDate(next.toString())
                }
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = tokens.textPrimary)
            }
        }

        if (mode == CalendarViewMode.WEEK) {
            Spacer(Modifier.height(8.dp))
            val weekStart = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (i in 0..6) {
                    val d = weekStart.plusDays(i.toLong())
                    val iso = d.toString()
                    val isSelected = iso == selectedDateIso
                    val isToday = iso == todayIso
                    val hasEvents = !eventsByDate[iso].isNullOrEmpty()

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) tokens.accent else Color.Transparent)
                            .border(
                                width = if (isToday && !isSelected) 1.dp else 0.dp,
                                color = if (isToday && !isSelected) tokens.accent else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectDate(iso) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else tokens.textSecondary
                        )
                        Text(
                            text = "${d.dayOfMonth}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isSelected) Color.White else tokens.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !hasEvents -> Color.Transparent
                                        isSelected -> Color.White
                                        else -> tokens.accent
                                    }
                                )
                        )
                    }
                }
            }
        } else if (mode == CalendarViewMode.MONTH) {
            Spacer(Modifier.height(8.dp))
            // Weekday headers M T W T F S S
            val dayHeaders = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { lbl ->
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            val firstDay = yearMonth.atDay(1)
            val leadingBlanks = firstDay.dayOfWeek.value - 1 // Monday=1 -> 0 blanks
            val daysInMonth = yearMonth.lengthOfMonth()
            val cells = buildList<LocalDate?> {
                repeat(leadingBlanks) { add(null) }
                for (day in 1..daysInMonth) add(yearMonth.atDay(day))
                while (size % 7 != 0) add(null)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(7).forEach { weekRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        weekRow.forEach { d ->
                            if (d == null) {
                                Spacer(Modifier.weight(1f).height(38.dp))
                            } else {
                                val iso = d.toString()
                                val isSelected = iso == selectedDateIso
                                val isToday = iso == todayIso
                                val hasEvents = !eventsByDate[iso].isNullOrEmpty()
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (isSelected) tokens.accent else Color.Transparent)
                                        .border(
                                            width = if (isToday && !isSelected) 1.dp else 0.dp,
                                            color = if (isToday && !isSelected) tokens.accent else Color.Transparent,
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                        .clickable { onSelectDate(iso) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${d.dayOfMonth}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) Color.White else tokens.textPrimary
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    !hasEvents -> Color.Transparent
                                                    isSelected -> Color.White
                                                    else -> tokens.accent
                                                }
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

@Composable
private fun ScheduleTimelineRow(
    item: DisplayScheduleItem,
    showDateHeader: Boolean,
    categoryCode: String = "",
    linkedTodoTitle: String? = null,
    linkedGoalTitle: String? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)?
) {
    val tokens = LocalSprintTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (item.busyOnly) tokens.warning else tokens.accent)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.busyOnly) {
                    SprintStatusBadge(
                        label = "Busy",
                        tint = tokens.warning,
                        background = tokens.warningSubtle
                    )
                }
            }
            Text(
                text = buildString {
                    if (showDateHeader) {
                        append(SprintDateUtils.formatPrettyDate(item.date))
                        append(" · ")
                    }
                    append(PeriodUtils.formatMinutesOfDay(item.startMinute))
                    append(" – ")
                    append(PeriodUtils.formatMinutesOfDay(item.endMinute))
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = tokens.accent
            )
            val hasRepeat = RepeatType.fromRaw(item.repeatType, RepeatType.ONCE) != RepeatType.ONCE
            if (categoryCode.isNotBlank() || hasRepeat || !linkedTodoTitle.isNullOrBlank() || !linkedGoalTitle.isNullOrBlank()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (categoryCode.isNotBlank()) {
                        item(key = "cat") {
                            CategoryIconBadge(categoryCode)
                        }
                    }
                    if (hasRepeat) {
                        item(key = "rep") {
                            RepeatBadge(item.repeatType, item.repeatDays)
                        }
                    }
                    if (!linkedTodoTitle.isNullOrBlank()) {
                        item(key = "todo") {
                            SprintStatusBadge(
                                label = linkedTodoTitle,
                                icon = Icons.Rounded.CheckCircleOutline,
                                tint = tokens.success,
                                background = tokens.successSubtle
                            )
                        }
                    }
                    if (!linkedGoalTitle.isNullOrBlank()) {
                        item(key = "goal") {
                            SprintStatusBadge(
                                label = linkedGoalTitle,
                                icon = Icons.Rounded.Flag,
                                tint = tokens.accent,
                                background = tokens.accentSubtle
                            )
                        }
                    }
                }
            }
            if (item.notes.isNotBlank()) {
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onEdit != null) {
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit event",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete event",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private enum class TodoVisibilityChoice {
    PRIVATE,
    VIEW_ONLY_CIRCLE,
    COLLABORATIVE_CIRCLE
}

@Composable
private fun TodoEditorDialog(
    dialogTitle: String,
    confirmLabel: String,
    circles: List<Circle>,
    defaultCircleId: String?,
    membersByCircle: Map<String, List<CircleMember>>,
    personalGoals: List<PersonalGoal>,
    existingPersonalTodo: PersonalTodo?,
    existingCircleTodo: CircleTodo?,
    defaultCategory: String = "",
    onDismiss: () -> Unit,
    onSavePersonal: (title: String, dueDate: String?, visibleToCircle: Boolean, category: String, linkedGoalId: String, repeatType: String, repeatDays: List<Int>) -> Unit,
    onSaveCircle: (circleId: String, title: String, assigneeUid: String?, assigneeName: String?, dueDate: String?, category: String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val isEditingCircle = existingCircleTodo != null
    val isEditingPersonal = existingPersonalTodo != null
    var title by remember {
        mutableStateOf(existingPersonalTodo?.title ?: existingCircleTodo?.title.orEmpty())
    }
    var dueDate by remember {
        mutableStateOf(existingPersonalTodo?.dueDate ?: existingCircleTodo?.dueDate)
    }
    var category by remember {
        mutableStateOf(existingPersonalTodo?.category ?: existingCircleTodo?.category ?: defaultCategory)
    }
    var linkedGoalId by remember {
        mutableStateOf(existingPersonalTodo?.linkedGoalId.orEmpty())
    }
    var repeatType by remember {
        mutableStateOf(existingPersonalTodo?.todoRepeatType() ?: RepeatType.ONCE)
    }
    var repeatDays by remember {
        mutableStateOf(existingPersonalTodo?.repeatDays.orEmpty())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var visMode by remember {
        mutableStateOf(
            when {
                isEditingCircle -> TodoVisibilityChoice.COLLABORATIVE_CIRCLE
                existingPersonalTodo?.visibleToCircle == true -> TodoVisibilityChoice.VIEW_ONLY_CIRCLE
                else -> TodoVisibilityChoice.PRIVATE
            }
        )
    }
    var targetCircleId by remember { mutableStateOf(defaultCircleId ?: circles.firstOrNull()?.id) }
    var selectedAssigneeUid by remember { mutableStateOf(existingCircleTodo?.assigneeUid) }

    val todayIso = remember { SprintDateUtils.todayIso() }
    val tomorrowIso = remember { LocalDate.now().plusDays(1).toString() }

    val circleMembers = remember(targetCircleId, membersByCircle) {
        targetCircleId?.let { membersByCircle[it] }.orEmpty()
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
                    label = { Text("What needs doing?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("todo_title_input")
                )

                Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                CategoryChipRow(
                    selectedCode = category,
                    onSelect = { category = it }
                )

                if (!isEditingCircle) {
                    RepeatRuleSelector(
                        repeatType = repeatType,
                        repeatDays = repeatDays,
                        allowOnce = true,
                        onChange = { rType, rDays ->
                            repeatType = rType
                            repeatDays = rDays
                        }
                    )
                }

                Text("Due date (optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "due_none") {
                        FilterChip(
                            selected = dueDate == null,
                            onClick = { dueDate = null },
                            label = { Text("No date") }
                        )
                    }
                    item(key = "due_today") {
                        FilterChip(
                            selected = dueDate == todayIso,
                            onClick = { dueDate = todayIso },
                            label = { Text("Today") }
                        )
                    }
                    item(key = "due_tomorrow") {
                        FilterChip(
                            selected = dueDate == tomorrowIso,
                            onClick = { dueDate = tomorrowIso },
                            label = { Text("Tomorrow") }
                        )
                    }
                    item(key = "due_pick") {
                        val customPicked = dueDate != null && dueDate != todayIso && dueDate != tomorrowIso
                        FilterChip(
                            selected = customPicked,
                            onClick = { showDatePicker = true },
                            leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (customPicked) dueDate!! else "Pick date") }
                        )
                    }
                }

                if (!isEditingCircle && personalGoals.isNotEmpty()) {
                    Text("Connect to goal (optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "goal_none") {
                            FilterChip(
                                selected = linkedGoalId.isBlank(),
                                onClick = { linkedGoalId = "" },
                                label = { Text("No goal") }
                            )
                        }
                        items(personalGoals, key = { it.id }) { g ->
                            FilterChip(
                                selected = linkedGoalId == g.id,
                                onClick = { linkedGoalId = if (linkedGoalId == g.id) "" else g.id },
                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = {
                                    val suffix = if (g.goalHorizon() == com.example.data.model.GoalHorizon.LONG_TERM) " · LT" else ""
                                    Text("${g.title}$suffix", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            )
                        }
                    }
                }

                if (!isEditingPersonal && !isEditingCircle) {
                    Text("Visibility", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = visMode == TodoVisibilityChoice.PRIVATE,
                            onClick = {
                                visMode = TodoVisibilityChoice.PRIVATE
                                selectedAssigneeUid = null
                            },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Private (only me)") }
                        )
                        if (circles.isNotEmpty()) {
                            FilterChip(
                                selected = visMode == TodoVisibilityChoice.VIEW_ONLY_CIRCLE,
                                onClick = {
                                    visMode = TodoVisibilityChoice.VIEW_ONLY_CIRCLE
                                    selectedAssigneeUid = null
                                },
                                leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Show to circle (view-only)") }
                            )
                            FilterChip(
                                selected = visMode == TodoVisibilityChoice.COLLABORATIVE_CIRCLE,
                                onClick = { visMode = TodoVisibilityChoice.COLLABORATIVE_CIRCLE },
                                leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Shared circle task (anyone can tick)") }
                            )
                        }
                    }
                } else if (isEditingPersonal && circles.isNotEmpty()) {
                    FilterChip(
                        selected = visMode == TodoVisibilityChoice.VIEW_ONLY_CIRCLE,
                        onClick = {
                            visMode = if (visMode == TodoVisibilityChoice.VIEW_ONLY_CIRCLE) {
                                TodoVisibilityChoice.PRIVATE
                            } else {
                                TodoVisibilityChoice.VIEW_ONLY_CIRCLE
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Show to circle (view-only)") }
                    )
                }

                if (visMode == TodoVisibilityChoice.COLLABORATIVE_CIRCLE && circles.isNotEmpty()) {
                    if (!isEditingCircle) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(circles, key = { it.id }) { c ->
                                FilterChip(
                                    selected = targetCircleId == c.id,
                                    onClick = {
                                        targetCircleId = c.id
                                        selectedAssigneeUid = null
                                    },
                                    label = { Text(c.name) }
                                )
                            }
                        }
                    }
                    if (circleMembers.isNotEmpty()) {
                        Text("Assignee (optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "assignee_any") {
                                FilterChip(
                                    selected = selectedAssigneeUid == null,
                                    onClick = { selectedAssigneeUid = null },
                                    label = { Text("Anyone") }
                                )
                            }
                            items(circleMembers, key = { it.memberUid() }) { m ->
                                FilterChip(
                                    selected = selectedAssigneeUid == m.memberUid(),
                                    onClick = { selectedAssigneeUid = m.memberUid() },
                                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(m.displayName) }
                                )
                            }
                        }
                    }
                } else if (visMode == TodoVisibilityChoice.VIEW_ONLY_CIRCLE) {
                    Text(
                        text = "Circle partners can view this task when mutual task visibility is enabled, but only you can tick or delete it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanTitle = title.trim()
                    if (visMode == TodoVisibilityChoice.COLLABORATIVE_CIRCLE && targetCircleId != null) {
                        val cid = targetCircleId!!
                        val assignee = circleMembers.firstOrNull { it.memberUid() == selectedAssigneeUid }
                        onSaveCircle(cid, cleanTitle, assignee?.memberUid(), assignee?.displayName, dueDate, category)
                    } else {
                        onSavePersonal(
                            cleanTitle,
                            dueDate,
                            visMode == TodoVisibilityChoice.VIEW_ONLY_CIRCLE,
                            category,
                            linkedGoalId,
                            repeatType.name,
                            repeatDays
                        )
                    }
                },
                enabled = title.trim().isNotEmpty()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        SprintDatePickerDialog(
            initialDateIso = dueDate ?: todayIso,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked -> dueDate = picked }
        )
    }
}

@Composable
private fun ScheduleEventEditorDialog(
    dialogTitle: String,
    confirmLabel: String,
    defaultDate: String = SprintDateUtils.todayIso(),
    personalTodos: List<PersonalTodo> = emptyList(),
    personalGoals: List<PersonalGoal> = emptyList(),
    existingEvent: ScheduleEvent? = null,
    prefillTitle: String = "",
    prefillCategory: String = "",
    prefillLinkedTodoId: String = "",
    prefillLinkedGoalId: String = "",
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        category: String,
        linkedTodoId: String,
        linkedGoalId: String,
        repeatType: String,
        repeatDays: List<Int>
    ) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var title by remember { mutableStateOf(existingEvent?.title ?: prefillTitle) }
    var date by remember { mutableStateOf(existingEvent?.date ?: defaultDate) }
    var startMinute by remember { mutableIntStateOf(existingEvent?.startMinute ?: (9 * 60)) }
    var endMinute by remember { mutableIntStateOf(existingEvent?.endMinute ?: (10 * 60)) }
    var notes by remember { mutableStateOf(existingEvent?.notes.orEmpty()) }
    var category by remember { mutableStateOf(existingEvent?.category ?: prefillCategory) }
    var linkedTodoId by remember { mutableStateOf(existingEvent?.linkedTodoId ?: prefillLinkedTodoId) }
    var linkedGoalId by remember { mutableStateOf(existingEvent?.linkedGoalId ?: prefillLinkedGoalId) }
    var repeatType by remember { mutableStateOf(existingEvent?.eventRepeatType() ?: RepeatType.ONCE) }
    var repeatDays by remember { mutableStateOf(existingEvent?.repeatDays.orEmpty()) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showStartClock by remember { mutableStateOf(false) }
    var showEndClock by remember { mutableStateOf(false) }

    val todayIso = remember { SprintDateUtils.todayIso() }
    val tomorrowIso = remember { LocalDate.now().plusDays(1).toString() }
    val durationMins = (endMinute - startMinute).coerceAtLeast(0)
    val openTodos = remember(personalTodos, linkedTodoId) {
        personalTodos.filter { !it.done || it.id == linkedTodoId }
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
                    onValueChange = { title = it.take(120) },
                    label = { Text("Event title (private unless you share Full)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_title_input")
                )

                Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                CategoryChipRow(
                    selectedCode = category,
                    onSelect = { category = it }
                )

                RepeatRuleSelector(
                    repeatType = repeatType,
                    repeatDays = repeatDays,
                    allowOnce = true,
                    onChange = { rType, rDays ->
                        repeatType = rType
                        repeatDays = rDays
                    }
                )

                // Calendar Date Selector
                Surface(
                    color = tokens.bgSecondary,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, tokens.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = SprintDateUtils.formatPrettyDate(date),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (date != todayIso) {
                                Text(
                                    text = "Today",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { date = todayIso }
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            } else if (date != tomorrowIso) {
                                Text(
                                    text = "Tomorrow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { date = tomorrowIso }
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "Change",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.accent
                            )
                        }
                    }
                }

                // Interactive Clock Start / End Pickers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = tokens.bgSecondary,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("schedule_start_clock_button")
                            .clickable { showStartClock = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(14.dp))
                                Text("START", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                            Text(
                                text = PeriodUtils.formatMinutesOfDay(startMinute),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary
                            )
                        }
                    }

                    Surface(
                        color = tokens.bgSecondary,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("schedule_end_clock_button")
                            .clickable { showEndClock = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(14.dp))
                                Text("END", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                            Text(
                                text = PeriodUtils.formatMinutesOfDay(endMinute.coerceAtMost(1439)),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary
                            )
                        }
                    }
                }

                // Quick duration helper pills + duration summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = PeriodUtils.formatDurationMinutes(durationMins),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        color = tokens.accent,
                        modifier = Modifier.weight(1f)
                    )
                    listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = durationMins == mins,
                            onClick = {
                                endMinute = (startMinute + mins).coerceAtMost(1440)
                            },
                            label = { Text(lbl) }
                        )
                    }
                }

                if (openTodos.isNotEmpty()) {
                    Text("Connect task (optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "todo_none") {
                            FilterChip(
                                selected = linkedTodoId.isBlank(),
                                onClick = { linkedTodoId = "" },
                                label = { Text("None") }
                            )
                        }
                        items(openTodos, key = { it.id }) { t ->
                            FilterChip(
                                selected = linkedTodoId == t.id,
                                onClick = {
                                    if (linkedTodoId == t.id) {
                                        linkedTodoId = ""
                                    } else {
                                        linkedTodoId = t.id
                                        if (title.isBlank()) title = t.title.take(120)
                                        if (category.isBlank() && t.category.isNotBlank()) category = t.category
                                        if (linkedGoalId.isBlank() && t.linkedGoalId.isNotBlank()) linkedGoalId = t.linkedGoalId
                                    }
                                },
                                label = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                if (personalGoals.isNotEmpty()) {
                    Text("Connect goal (optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "goal_none") {
                            FilterChip(
                                selected = linkedGoalId.isBlank(),
                                onClick = { linkedGoalId = "" },
                                label = { Text("None") }
                            )
                        }
                        items(personalGoals, key = { it.id }) { g ->
                            FilterChip(
                                selected = linkedGoalId == g.id,
                                onClick = {
                                    if (linkedGoalId == g.id) {
                                        linkedGoalId = ""
                                    } else {
                                        linkedGoalId = g.id
                                        if (title.isBlank()) title = "Work on: ${g.title}".take(120)
                                        if (category.isBlank() && g.category.isNotBlank()) category = g.category
                                    }
                                },
                                label = {
                                    val suffix = if (g.goalHorizon() == com.example.data.model.GoalHorizon.LONG_TERM) " · LT" else ""
                                    Text("${g.title}$suffix", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val safeEnd = endMinute.coerceIn(startMinute + 15, 1440)
                    onSave(
                        title.trim(),
                        date,
                        startMinute,
                        safeEnd,
                        notes.trim(),
                        category,
                        linkedTodoId,
                        linkedGoalId,
                        repeatType.name,
                        repeatDays
                    )
                },
                enabled = title.trim().isNotEmpty() && endMinute > startMinute
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        SprintDatePickerDialog(
            initialDateIso = date,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked -> date = picked }
        )
    }

    if (showStartClock) {
        SprintClockPickerDialog(
            title = "Start time",
            initialMinuteOfDay = startMinute,
            onDismiss = { showStartClock = false },
            onTimeSelected = { pickedMin ->
                val prevDuration = (endMinute - startMinute).coerceIn(15, 8 * 60)
                startMinute = pickedMin.coerceAtMost(1425)
                endMinute = (startMinute + prevDuration).coerceAtMost(1440)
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
            }
        )
    }
}

@Composable
private fun TasksSharingDialog(
    circleName: String,
    currentMode: ShareMode,
    currentSelectedUids: List<String>,
    otherMembers: List<CircleMember>,
    onDismiss: () -> Unit,
    onSave: (ShareMode, List<String>) -> Unit
) {
    var mode by remember { mutableStateOf(currentMode) }
    val selectedUids = remember { mutableStateListOf<String>().apply { addAll(currentSelectedUids) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Task visibility in $circleName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mutual & view-only: partners only see tasks you mark \"Visible to circle\", and they can never edit or tick your list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ShareMode.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { mode = option },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == option, onClick = { mode = option })
                        Text(option.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (mode == ShareMode.SELECTED && otherMembers.isNotEmpty()) {
                    otherMembers.forEach { m ->
                        val uid = m.memberUid()
                        val checked = uid in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedUids.remove(uid) else selectedUids.add(uid)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (it) selectedUids.add(uid) else selectedUids.remove(uid) }
                            )
                            Text(m.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(mode, selectedUids.toList()) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ScheduleSharingDialog(
    circleName: String,
    currentMode: ScheduleShareMode,
    currentAudience: ShareMode,
    currentSelectedUids: List<String>,
    otherMembers: List<CircleMember>,
    onDismiss: () -> Unit,
    onSave: (ScheduleShareMode, ShareMode, List<String>) -> Unit
) {
    var mode by remember { mutableStateOf(currentMode) }
    var audience by remember { mutableStateOf(if (currentAudience == ShareMode.NONE) ShareMode.ALL else currentAudience) }
    val selectedUids = remember { mutableStateListOf<String>().apply { addAll(currentSelectedUids) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule sharing in $circleName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sharing is mutual: you see a member's schedule only when you share yours with them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ScheduleShareMode.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { mode = option },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == option, onClick = { mode = option })
                        Text(option.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (mode != ScheduleShareMode.NONE) {
                    Spacer(Modifier.height(4.dp))
                    Text("Who in $circleName can see it?", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = audience == ShareMode.ALL,
                            onClick = { audience = ShareMode.ALL },
                            label = { Text("Everyone") }
                        )
                        FilterChip(
                            selected = audience == ShareMode.SELECTED,
                            onClick = { audience = ShareMode.SELECTED },
                            label = { Text("Selected") }
                        )
                    }
                    if (audience == ShareMode.SELECTED) {
                        if (otherMembers.isEmpty()) {
                            Text("No other members in this circle yet.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            otherMembers.forEach { m ->
                                val uid = m.memberUid()
                                val checked = uid in selectedUids
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (checked) selectedUids.remove(uid) else selectedUids.add(uid)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { if (it) selectedUids.add(uid) else selectedUids.remove(uid) }
                                    )
                                    Text(m.displayName, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val effectiveAudience = if (mode == ScheduleShareMode.NONE) ShareMode.NONE else audience
                onSave(mode, effectiveAudience, selectedUids.toList())
            }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
