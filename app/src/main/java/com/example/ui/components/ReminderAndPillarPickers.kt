package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.GoalHorizon
import com.example.data.model.IdentityPillar
import com.example.data.model.ItemReminderConfig
import com.example.data.model.PersonalGoal
import com.example.data.model.ReminderOffset
import com.example.ui.theme.LocalSprintTokens

@Composable
fun IdentityPillarChipRow(
    pillars: List<IdentityPillar>,
    selectedPillarId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pillars.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Identity pillar (optional)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = LocalSprintTokens.current.textPrimary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item(key = "pil_none") {
                FilterChip(
                    selected = selectedPillarId.isBlank(),
                    onClick = { onSelect("") },
                    label = { Text("None", maxLines = 1, softWrap = false) }
                )
            }
            items(pillars, key = { it.id }) { p ->
                val tint = appCategoryTint(p.iconName)
                val selected = selectedPillarId == p.id
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(if (selected) "" else p.id) },
                    leadingIcon = {
                        Icon(
                            imageVector = appCategoryIcon(p.iconName),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(p.label, maxLines = 1, softWrap = false) }
                )
            }
        }
    }
}

@Composable
fun GoalLinkChipRow(
    goals: List<PersonalGoal>,
    selectedGoalId: String,
    onSelect: (String) -> Unit,
    label: String = "Link to goal (optional)",
    includeShortTermOnly: Boolean = false,
    includeLongTermOnly: Boolean = false,
    excludeGoalId: String? = null,
    modifier: Modifier = Modifier
) {
    val filtered = remember(goals, includeShortTermOnly, includeLongTermOnly, excludeGoalId) {
        goals.filter { g ->
            g.id != excludeGoalId &&
                (!includeShortTermOnly || g.goalHorizon() == GoalHorizon.SHORT_TERM) &&
                (!includeLongTermOnly || g.goalHorizon() == GoalHorizon.LONG_TERM)
        }.sortedWith(
            compareBy<PersonalGoal> { if (it.goalHorizon() == GoalHorizon.LONG_TERM) 0 else 1 }
                .thenBy { it.title.lowercase() }
        )
    }
    if (filtered.isEmpty()) return
    val tokens = LocalSprintTokens.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textPrimary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item(key = "goal_none") {
                FilterChip(
                    selected = selectedGoalId.isBlank(),
                    onClick = { onSelect("") },
                    label = { Text("None", maxLines = 1, softWrap = false) }
                )
            }
            items(filtered, key = { it.id }) { g ->
                val isLong = g.goalHorizon() == GoalHorizon.LONG_TERM
                val selected = selectedGoalId == g.id
                val badge = if (isLong) " · LT" else ""
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(if (selected) "" else g.id) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = if (isLong) tokens.warning else tokens.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text("${g.title.take(22)}$badge", maxLines = 1, softWrap = false) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderConfigEditor(
    config: ItemReminderConfig,
    onChange: (ItemReminderConfig) -> Unit,
    defaultHour: Int = 9,
    defaultMinute: Int = 0,
    showOffsets: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    var showClock by remember { mutableStateOf(false) }
    val activeHour = config.customHour ?: defaultHour
    val activeMinute = config.customMinute ?: defaultMinute

    Surface(
        color = tokens.bgSecondary,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.divider),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (config.enabled) tokens.accent else tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Reminders",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { enabled ->
                        val nextOffsets = if (enabled && config.offsets.isEmpty()) {
                            listOf(ReminderOffset.AT_TIME.name)
                        } else config.offsets
                        onChange(config.copy(enabled = enabled, offsets = nextOffsets))
                    }
                )
            }

            AnimatedVisibility(visible = config.enabled, enter = expandVertically() + fadeIn()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showOffsets) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ReminderOffset.entries.forEach { offset ->
                                val selected = offset.name in config.offsets
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) {
                                            config.offsets - offset.name
                                        } else {
                                            (config.offsets + offset.name).distinct()
                                        }
                                        onChange(config.copy(offsets = next))
                                    },
                                    label = { Text(offset.label, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(onClick = { showClock = true }) {
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(String.format("%02d:%02d", activeHour, activeMinute), maxLines = 1, softWrap = false)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.clickable {
                                onChange(config.copy(bypassQuietHours = !config.bypassQuietHours))
                            }
                        ) {
                            Text(
                                text = "Ignore quiet hrs",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Switch(
                                checked = config.bypassQuietHours,
                                onCheckedChange = { onChange(config.copy(bypassQuietHours = it)) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClock) {
        SprintClockPickerDialog(
            title = "Reminder time",
            initialMinuteOfDay = activeHour * 60 + activeMinute,
            onDismiss = { showClock = false },
            onTimeSelected = { totalMinutes ->
                onChange(
                    config.copy(
                        customHour = (totalMinutes / 60).coerceIn(0, 23),
                        customMinute = (totalMinutes % 60).coerceIn(0, 59)
                    )
                )
                showClock = false
            }
        )
    }
}
