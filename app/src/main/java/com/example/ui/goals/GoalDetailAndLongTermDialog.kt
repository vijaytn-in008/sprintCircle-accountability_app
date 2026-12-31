package com.example.ui.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GoalHorizon
import com.example.data.model.GoalMilestone
import com.example.data.model.IdentityPillar
import com.example.data.model.ItemReminderConfig
import com.example.data.model.LongTermPreset
import com.example.data.model.LongTermProgressCalculator
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalTodo
import com.example.data.model.ScheduleEvent
import com.example.data.model.SprintDateUtils
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.IdentityPillarChipRow
import com.example.ui.components.ReminderConfigEditor
import com.example.ui.components.SprintDatePickerDialog
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.components.appCategoryIcon
import com.example.ui.components.appCategoryTint
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun BecomingStrip(
    desiredStatement: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (desiredStatement.isBlank()) return
    val tokens = LocalSprintTokens.current
    Surface(
        color = tokens.accentSubtle,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Flag, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
            Text(
                text = "Becoming: $desiredStatement",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun LongTermGoalCard(
    goal: PersonalGoal,
    allGoals: List<PersonalGoal>,
    linkedTodos: List<PersonalTodo>,
    linkedEvents: List<ScheduleEvent>,
    linkedHabits: List<PersonalHabit>,
    pillars: List<IdentityPillar>,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val pct = remember(goal, allGoals) { LongTermProgressCalculator.compute(goal, allGoals) }
    val linkedShortTerm = remember(goal.id, allGoals) {
        allGoals.filter { it.parentGoalId == goal.id && it.goalHorizon() == GoalHorizon.SHORT_TERM }
    }
    val pillar = pillars.firstOrNull { it.id == goal.identityPillarId }
    val targetDate = goal.effectiveTargetDate()

    SprintSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SprintStatusBadge(
                        label = "Long-term",
                        tint = tokens.warning,
                        background = tokens.warning.copy(alpha = 0.14f)
                    )
                    if (!targetDate.isNullOrBlank()) {
                        Text(
                            text = "Target $targetDate",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                    pillar?.let { p ->
                        Icon(
                            imageVector = appCategoryIcon(p.iconName),
                            contentDescription = p.label,
                            tint = appCategoryTint(p.iconName),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                color = if (pct >= 100) tokens.success else tokens.accent
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${goal.title}", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { pct / 100f },
            color = if (pct >= 100) tokens.success else tokens.accent,
            trackColor = tokens.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${goal.milestones.count { it.done }}/${goal.milestones.size} milestones · ${linkedShortTerm.size} short-term · ${linkedTodos.size} tasks · ${linkedEvents.size} blocks · ${linkedHabits.size} habits",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary
        )
    }
}

@Composable
fun GoalDetailDialog(
    goal: PersonalGoal,
    allGoals: List<PersonalGoal>,
    todos: List<PersonalTodo>,
    events: List<ScheduleEvent>,
    habits: List<PersonalHabit>,
    pillars: List<IdentityPillar>,
    onScheduleBlockForGoal: (PersonalGoal) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val linkedTodos = remember(goal.id, todos) { todos.filter { it.linkedGoalId == goal.id } }
    val linkedEvents = remember(goal.id, events) { events.filter { it.linkedGoalId == goal.id } }
    val linkedHabits = remember(goal.id, habits) { habits.filter { it.linkedGoalId == goal.id } }
    val linkedShort = remember(goal.id, allGoals) {
        allGoals.filter { it.parentGoalId == goal.id && it.goalHorizon() == GoalHorizon.SHORT_TERM }
    }
    val pct = remember(goal, allGoals) { LongTermProgressCalculator.compute(goal, allGoals) }

    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekEnd = weekStart.plusDays(6)
    val minutesThisWeek = remember(linkedEvents, weekStart, weekEnd) {
        linkedEvents.sumOf { ev ->
            val d = SprintDateUtils.parseOrNull(ev.date)
            if (d != null && !d.isBefore(weekStart) && !d.isAfter(weekEnd)) {
                (ev.endMinute - ev.startMinute).coerceAtLeast(0)
            } else 0
        }
    }
    val nextEvent = remember(linkedEvents, today) {
        linkedEvents
            .filter {
                val d = SprintDateUtils.parseOrNull(it.date)
                d != null && !d.isBefore(today)
            }
            .minWithOrNull(compareBy<ScheduleEvent> { it.date }.thenBy { it.startMinute })
    }
    val pillar = pillars.firstOrNull { it.id == goal.identityPillarId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, tint = tokens.accent)
                Text(goal.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SprintStatusBadge(
                        label = goal.goalHorizon().label,
                        tint = if (goal.goalHorizon() == GoalHorizon.LONG_TERM) tokens.warning else tokens.accent,
                        background = if (goal.goalHorizon() == GoalHorizon.LONG_TERM) tokens.warning.copy(alpha = 0.14f) else tokens.accentSubtle
                    )
                    SprintStatusBadge(
                        label = "$pct%",
                        tint = if (pct >= 100) tokens.success else tokens.accent,
                        background = if (pct >= 100) tokens.successSubtle else tokens.accentSubtle
                    )
                    pillar?.let { p ->
                        SprintStatusBadge(
                            label = p.label,
                            icon = appCategoryIcon(p.iconName),
                            tint = appCategoryTint(p.iconName),
                            background = appCategoryTint(p.iconName).copy(alpha = 0.14f)
                        )
                    }
                }
                if (goal.goalHorizon() == GoalHorizon.LONG_TERM) {
                    Text(
                        text = "Progress = average of milestone % and linked short-term goals %.",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
                if (goal.effectiveTargetDate() != null) {
                    Text("Target date: ${goal.effectiveTargetDate()}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }
                if (goal.description.isNotBlank()) {
                    Text(goal.description, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                }

                // Weekly scheduled time & next item
                Surface(color = tokens.bgSecondary, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Scheduled this week: ${PeriodUtils.formatDurationMinutes(minutesThisWeek)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Event, contentDescription = null, tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (nextEvent != null) {
                                    "Next: ${nextEvent.title} (${nextEvent.date} · ${PeriodUtils.formatMinutesOfDay(nextEvent.startMinute)})"
                                } else {
                                    "No upcoming block scheduled yet"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }

                // Linked items summary
                Text(
                    text = "Tasks (${linkedTodos.count { it.done }}/${linkedTodos.size} done)",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary
                )
                if (linkedTodos.isEmpty()) {
                    Text("No linked tasks yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                } else {
                    linkedTodos.take(6).forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (t.done) tokens.success else tokens.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(t.title, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Text(
                    text = "Habits (${linkedHabits.size} linked)",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary
                )
                if (linkedHabits.isEmpty()) {
                    Text("No linked habits yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                } else {
                    linkedHabits.take(6).forEach { h ->
                        Text("• ${h.name}", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                    }
                }

                Text(
                    text = "Schedule blocks (${linkedEvents.size} linked)",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary
                )
                if (linkedShort.isNotEmpty()) {
                    Text(
                        text = "Short-term goals (${linkedShort.size}): " + linkedShort.joinToString(", ") { "${it.title} (${it.effectiveProgress()}%)" },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }

                Button(
                    onClick = { onScheduleBlockForGoal(goal) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Schedule a block for this goal", maxLines = 1, softWrap = false)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) { Text("Edit") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddLongTermGoalDialog(
    pillars: List<IdentityPillar>,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        description: String,
        targetDate: String,
        category: String,
        identityPillarId: String,
        actionStep: String,
        reminders: ItemReminderConfig?
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var actionStep by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var pillarId by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf(LocalDate.now().plusMonths(3).toString()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var reminderCfg by remember { mutableStateOf(ItemReminderConfig()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New long-term goal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Goal title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Target horizon", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LongTermPreset.entries.forEach { preset ->
                        val presetDate = LocalDate.now().plusMonths(preset.months).toString()
                        FilterChip(
                            selected = targetDate == presetDate,
                            onClick = { targetDate = presetDate },
                            label = { Text(preset.label, maxLines = 1, softWrap = false) }
                        )
                    }
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(targetDate, maxLines = 1, softWrap = false)
                    }
                }
                CategoryChipRow(selectedCode = category, onSelect = { category = it })
                IdentityPillarChipRow(pillars = pillars, selectedPillarId = pillarId, onSelect = { pillarId = it })
                OutlinedTextField(
                    value = actionStep,
                    onValueChange = { actionStep = it.take(140) },
                    label = { Text("Next small step (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Why this matters (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                ReminderConfigEditor(
                    config = reminderCfg,
                    onChange = { reminderCfg = it },
                    defaultHour = 9,
                    defaultMinute = 0
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    onCreate(
                        title.trim(),
                        description.trim(),
                        targetDate,
                        category,
                        pillarId,
                        actionStep.trim(),
                        reminderCfg.takeIf { it.enabled }
                    )
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        SprintDatePickerDialog(
            initialDateIso = targetDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked ->
                targetDate = picked
                showDatePicker = false
            }
        )
    }
}
