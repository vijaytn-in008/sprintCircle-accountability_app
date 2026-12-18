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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.CircleTodo
import com.example.data.model.ExtendedSharingEvaluator
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalTodo
import com.example.data.model.PublishedScheduleEvent
import com.example.data.model.ScheduleEvent
import com.example.data.model.ScheduleShareMode
import com.example.data.model.ShareMode
import com.example.data.model.SprintDateUtils
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.SprintCheckControl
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
    personalSchedule: List<ScheduleEvent>,
    peerScheduleInActiveCircle: Map<String, List<PublishedScheduleEvent>>,
    onSelectCircle: (String) -> Unit,
    onAddPersonalTodo: (title: String, dueDate: String?) -> Unit,
    onTogglePersonalTodo: (todoId: String, done: Boolean) -> Unit,
    onDeletePersonalTodo: (todoId: String) -> Unit,
    onAddCircleTodo: (circleId: String, title: String, assigneeUid: String?, assigneeName: String?, dueDate: String?) -> Unit,
    onToggleCircleTodo: (circleId: String, todoId: String, done: Boolean) -> Unit,
    onDeleteCircleTodo: (circleId: String, todoId: String) -> Unit,
    onAddScheduleEvent: (title: String, date: String, startMinute: Int, endMinute: Int, notes: String) -> Unit,
    onDeleteScheduleEvent: (eventId: String) -> Unit,
    onUpdateScheduleSharing: (
        circleId: String,
        shareSchedule: ScheduleShareMode,
        shareScheduleAudience: ShareMode,
        shareScheduleWith: List<String>
    ) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val todayIso = remember { SprintDateUtils.todayIso() }

    var section by rememberSaveable { mutableStateOf(PlanSection.TODOS) }
    var taskFilter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }
    var calendarMode by rememberSaveable { mutableStateOf(CalendarViewMode.WEEK) }
    var selectedCalDateIso by rememberSaveable { mutableStateOf(todayIso) }

    var showAddTodoDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var showScheduleSharingDialog by remember { mutableStateOf(false) }
    var viewingSchedulePeerUid by rememberSaveable(activeCircle?.id) { mutableStateOf<String?>(null) }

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

    val filteredPersonalTodos = remember(personalTodos, taskFilter, todayIso) {
        personalTodos.filter { matchesTaskFilter(it.done, it.dueDate, taskFilter, todayIso) }
    }
    val filteredCircleTodos = remember(activeCircleTodos, taskFilter, todayIso) {
        activeCircleTodos.filter { matchesTaskFilter(it.done, it.dueDate, taskFilter, todayIso) }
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

                // 1. PRIVATE TASKS
                item(key = "private_todos_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(
                            title = "Private Tasks",
                            trailingText = "${filteredPersonalTodos.size}"
                        )
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            if (filteredPersonalTodos.isEmpty()) {
                                SprintEmptyState(
                                    icon = Icons.Rounded.CheckCircleOutline,
                                    title = if (personalTodos.isEmpty()) "No private tasks yet" else "Nothing in ${taskFilter.label}",
                                    subtitle = if (personalTodos.isEmpty()) {
                                        "Tasks stay private by default. Tap + to capture your next action."
                                    } else {
                                        "Switch filters above or add a new task."
                                    },
                                    actionLabel = if (personalTodos.isEmpty()) "Add task" else null,
                                    onAction = if (personalTodos.isEmpty()) ({ showAddTodoDialog = true }) else null
                                )
                            } else {
                                filteredPersonalTodos.forEachIndexed { idx, todo ->
                                    FlatTaskRow(
                                        title = todo.title,
                                        done = todo.done,
                                        dueDate = todo.dueDate,
                                        todayIso = todayIso,
                                        badgeLabel = "Private",
                                        badgeIsShared = false,
                                        assigneeName = null,
                                        onToggle = { onTogglePersonalTodo(todo.id, !todo.done) },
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
                                        "No shared tasks match ${taskFilter.label}."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                filteredCircleTodos.forEachIndexed { idx, todo ->
                                    val canDelete = todo.createdBy == userProfile.uid ||
                                        activeCircle.isAdminOrOwner(userProfile.uid)
                                    FlatTaskRow(
                                        title = todo.title,
                                        done = todo.done,
                                        dueDate = todo.dueDate,
                                        todayIso = todayIso,
                                        badgeLabel = activeCircle.name,
                                        badgeIsShared = true,
                                        assigneeName = todo.assigneeName,
                                        onToggle = { onToggleCircleTodo(activeCircle.id, todo.id, !todo.done) },
                                        onDelete = if (canDelete) ({ onDeleteCircleTodo(activeCircle.id, todo.id) }) else null
                                    )
                                    if (idx < filteredCircleTodos.lastIndex) {
                                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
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
                        personalSchedule.map { ev ->
                            DisplayScheduleItem(
                                id = ev.id,
                                title = ev.title,
                                date = ev.date,
                                startMinute = ev.startMinute,
                                endMinute = ev.endMinute,
                                notes = ev.notes,
                                busyOnly = false,
                                canDelete = true
                            )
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
                                        ScheduleTimelineRow(
                                            item = ev,
                                            showDateHeader = calendarMode == CalendarViewMode.WEEK,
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
        AddTodoDialog(
            circles = circles,
            defaultCircleId = activeCircle?.id,
            membersByCircle = membersByCircle,
            onDismiss = { showAddTodoDialog = false },
            onAddPrivate = { title, due ->
                onAddPersonalTodo(title, due)
                showAddTodoDialog = false
            },
            onAddCircle = { cid, title, assigneeUid, assigneeName, due ->
                onAddCircleTodo(cid, title, assigneeUid, assigneeName, due)
                showAddTodoDialog = false
            }
        )
    }

    if (showAddEventDialog) {
        AddScheduleEventDialog(
            defaultDate = selectedCalDateIso,
            onDismiss = { showAddEventDialog = false },
            onAdd = { title, date, startMin, endMin, notes ->
                onAddScheduleEvent(title, date, startMin, endMin, notes)
                selectedCalDateIso = date
                showAddEventDialog = false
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
    badgeLabel: String,
    badgeIsShared: Boolean,
    assigneeName: String?,
    onToggle: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val tokens = LocalSprintTokens.current
    val isOverdue = !done && !dueDate.isNullOrBlank() && dueDate < todayIso
    val isDueToday = !done && dueDate == todayIso

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SprintCheckControl(
            checked = done,
            enabled = true,
            onToggle = onToggle,
            contentDescription = "Toggle $title",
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!dueDate.isNullOrBlank()) {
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

                SprintStatusBadge(
                    label = badgeLabel,
                    icon = if (badgeIsShared) Icons.Rounded.Groups else Icons.Rounded.Lock,
                    tint = if (badgeIsShared) tokens.accent else tokens.textSecondary,
                    background = if (badgeIsShared) tokens.accentSubtle else tokens.surfaceVariant
                )

                if (!assigneeName.isNullOrBlank()) {
                    Text(
                        text = "@${assigneeName.split(" ").firstOrNull() ?: assigneeName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete $title",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(19.dp)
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
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                    overflow = TextOverflow.Ellipsis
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
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete event",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun AddTodoDialog(
    circles: List<Circle>,
    defaultCircleId: String?,
    membersByCircle: Map<String, List<CircleMember>>,
    onDismiss: () -> Unit,
    onAddPrivate: (title: String, dueDate: String?) -> Unit,
    onAddCircle: (circleId: String, title: String, assigneeUid: String?, assigneeName: String?, dueDate: String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }
    // null means Private (default!)
    var targetCircleId by remember { mutableStateOf<String?>(null) }
    var selectedAssigneeUid by remember { mutableStateOf<String?>(null) }

    val circleMembers = remember(targetCircleId, membersByCircle) {
        targetCircleId?.let { membersByCircle[it] }.orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("What needs doing?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("todo_title_input")
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it.take(10) },
                    label = { Text("Due date (optional, YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Visibility", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "vis_private") {
                        FilterChip(
                            selected = targetCircleId == null,
                            onClick = {
                                targetCircleId = null
                                selectedAssigneeUid = null
                            },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Private") }
                        )
                    }
                    items(circles, key = { it.id }) { c ->
                        FilterChip(
                            selected = targetCircleId == c.id,
                            onClick = {
                                targetCircleId = c.id
                                selectedAssigneeUid = null
                            },
                            leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(c.name) }
                        )
                    }
                }

                if (targetCircleId != null && circleMembers.isNotEmpty()) {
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanDue = dueDate.trim().ifBlank { null }
                    val cid = targetCircleId
                    if (cid == null) {
                        onAddPrivate(cleanTitle, cleanDue)
                    } else {
                        val assignee = circleMembers.firstOrNull { it.memberUid() == selectedAssigneeUid }
                        onAddCircle(cid, cleanTitle, assignee?.memberUid(), assignee?.displayName, cleanDue)
                    }
                },
                enabled = title.trim().isNotEmpty()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddScheduleEventDialog(
    defaultDate: String = SprintDateUtils.todayIso(),
    onDismiss: () -> Unit,
    onAdd: (title: String, date: String, startMinute: Int, endMinute: Int, notes: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(defaultDate) }
    var startHour by remember { mutableIntStateOf(9) }
    var durationHours by remember { mutableIntStateOf(1) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add schedule block") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Event title (private unless you share Full)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_title_input")
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it.take(10) },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Start: ${PeriodUtils.formatMinutesOfDay(startHour * 60)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour - 1).coerceAtLeast(0) }) { Text("-") }
                        OutlinedButton(onClick = { startHour = (startHour + 1).coerceAtMost(22) }) { Text("+") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Duration: ${durationHours}h",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { durationHours = (durationHours - 1).coerceAtLeast(1) }) { Text("-") }
                        OutlinedButton(onClick = { durationHours = (durationHours + 1).coerceAtMost(8) }) { Text("+") }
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
                    val startMin = startHour * 60
                    val endMin = ((startHour + durationHours) * 60).coerceAtMost(1440)
                    onAdd(title.trim(), date.trim().ifBlank { SprintDateUtils.todayIso() }, startMin, endMin, notes.trim())
                },
                enabled = title.trim().isNotEmpty() && SprintDateUtils.parseOrNull(date) != null
            ) { Text("Add") }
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
