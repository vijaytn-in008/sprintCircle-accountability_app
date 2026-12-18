package com.example.ui.pdf

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.ParsedTrackerImport
import com.example.ui.components.CircleMemberOption
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPillButton
import com.example.ui.components.HabitVisibilitySheet
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.habitPrivacyDisplayLabel
import com.example.ui.theme.LocalSprintTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfImportReviewScreen(
    draft: ParsedTrackerImport,
    busy: Boolean,
    canAddToActiveSprint: Boolean = false,
    activeSprintTitle: String = "",
    circleMemberOptions: List<CircleMemberOption> = emptyList(),
    onUpdateDraft: (ParsedTrackerImport) -> Unit,
    onConfirmImport: () -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)

    val tokens = LocalSprintTokens.current
    var editingHabitIndex by remember { mutableStateOf<Int?>(null) }
    val includedCount = draft.habits.count { it.included && it.name.isNotBlank() }
    val addingToExisting = canAddToActiveSprint && draft.addToActiveSprint

    LiquidBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCancel, modifier = Modifier.testTag("pdf_review_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Cancel import",
                            tint = tokens.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Review Habits",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        val daysPart = if (draft.days.isNotEmpty()) " · ${draft.days.size} logged day(s)" else ""
                        Text(
                            text = "$includedCount habits$daysPart · from ${draft.sourceLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "sprint_meta") {
                        GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
                            Text(
                                text = "Encrypted into your private habits",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Edit anything below, drop rows you don't want, and pick Shared, Selected People, Masked, or Private per habit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                            if (draft.partnerName.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Spotted partner name '${draft.partnerName}' — we'll offer a quick invite link after import (no account is created automatically).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.accentSecondary
                                )
                            }

                            if (canAddToActiveSprint) {
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = draft.addToActiveSprint,
                                        onClick = { onUpdateDraft(draft.copy(addToActiveSprint = true)) },
                                        label = {
                                            Text(
                                                text = if (activeSprintTitle.isNotBlank()) "Add to $activeSprintTitle" else "Add to current sprint",
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier.testTag("pdf_review_dest_active")
                                    )
                                    FilterChip(
                                        selected = !draft.addToActiveSprint,
                                        onClick = { onUpdateDraft(draft.copy(addToActiveSprint = false)) },
                                        label = { Text("New sprint") },
                                        modifier = Modifier.testTag("pdf_review_dest_new")
                                    )
                                }
                            }

                            if (addingToExisting) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "These habits will be added straight into your active sprint (${activeSprintTitle.ifBlank { "Current Sprint" }}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary
                                )
                            } else {
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = draft.sprintTitle,
                                    onValueChange = { onUpdateDraft(draft.copy(sprintTitle = it.take(80))) },
                                    label = { Text("Sprint title") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.startDate,
                                        onValueChange = { onUpdateDraft(draft.copy(startDate = it.take(10))) },
                                        label = { Text("Start") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = draft.endDate,
                                        onValueChange = { onUpdateDraft(draft.copy(endDate = it.take(10))) },
                                        label = { Text("End") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    itemsIndexed(draft.habits, key = { _, item -> item.tempId }) { index, habit ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (habit.included) "Habit #${index + 1}" else "Dropped",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (habit.included) tokens.accent else tokens.textSecondary
                                )
                                IconButton(
                                    onClick = {
                                        val updated = draft.habits.toMutableList()
                                        updated[index] = habit.copy(included = !habit.included)
                                        onUpdateDraft(draft.copy(habits = updated))
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (habit.included) Icons.Rounded.DeleteOutline else Icons.Rounded.RestoreFromTrash,
                                        contentDescription = if (habit.included) "Drop row" else "Restore row",
                                        tint = if (habit.included) tokens.danger else tokens.accent
                                    )
                                }
                            }

                            if (habit.included) {
                                OutlinedTextField(
                                    value = habit.name,
                                    onValueChange = { v ->
                                        val updated = draft.habits.toMutableList()
                                        updated[index] = habit.copy(name = v.take(100))
                                        onUpdateDraft(draft.copy(habits = updated))
                                    },
                                    label = { Text("Habit name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = habit.identity,
                                        onValueChange = { v ->
                                            val updated = draft.habits.toMutableList()
                                            updated[index] = habit.copy(identity = v.take(80))
                                            onUpdateDraft(draft.copy(habits = updated))
                                        },
                                        label = { Text("Identity") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    OutlinedTextField(
                                        value = habit.target,
                                        onValueChange = { v ->
                                            val updated = draft.habits.toMutableList()
                                            updated[index] = habit.copy(target = v.take(40))
                                            onUpdateDraft(draft.copy(habits = updated))
                                        },
                                        label = { Text("Target") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = habit.type == HabitType.TO_PURSUE,
                                        onClick = {
                                            val updated = draft.habits.toMutableList()
                                            updated[index] = habit.copy(type = HabitType.TO_PURSUE)
                                            onUpdateDraft(draft.copy(habits = updated))
                                        },
                                        label = { Text("To Pursue") }
                                    )
                                    FilterChip(
                                        selected = habit.type == HabitType.TO_QUIT,
                                        onClick = {
                                            val updated = draft.habits.toMutableList()
                                            updated[index] = habit.copy(type = HabitType.TO_QUIT)
                                            onUpdateDraft(draft.copy(habits = updated))
                                        },
                                        label = { Text("To Quit") }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    HabitPrivacy.entries.forEach { p ->
                                        FilterChip(
                                            selected = habit.privacy == p,
                                            onClick = {
                                                val updated = draft.habits.toMutableList()
                                                updated[index] = habit.copy(
                                                    privacy = p,
                                                    visibleToUids = if (p == HabitPrivacy.SELECTED) habit.visibleToUids else emptyList()
                                                )
                                                onUpdateDraft(draft.copy(habits = updated))
                                                if (p == HabitPrivacy.SELECTED) {
                                                    editingHabitIndex = index
                                                }
                                            },
                                            label = {
                                                Text(habitPrivacyDisplayLabel(p, habit.visibleToUids))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sticky bottom confirm bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    GradientPillButton(
                        text = if (addingToExisting) {
                            "Add to sprint ($includedCount habits)"
                        } else {
                            "Create sprint ($includedCount habits)"
                        },
                        icon = Icons.Rounded.Check,
                        onClick = onConfirmImport,
                        enabled = includedCount > 0,
                        loading = busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_review_create_sprint_button")
                    )
                }
            }
        }
    }

    editingHabitIndex?.let { idx ->
        val habit = draft.habits.getOrNull(idx)
        if (habit != null) {
            HabitVisibilitySheet(
                habitName = habit.name.ifBlank { "Habit #${idx + 1}" },
                initialPrivacy = habit.privacy,
                initialVisibleToUids = habit.visibleToUids,
                sharedLocked = false,
                memberOptions = circleMemberOptions,
                onSave = { privacy, visibleToUids ->
                    val updated = draft.habits.toMutableList()
                    if (idx in updated.indices) {
                        updated[idx] = updated[idx].copy(
                            privacy = privacy,
                            visibleToUids = visibleToUids
                        )
                        onUpdateDraft(draft.copy(habits = updated))
                    }
                    editingHabitIndex = null
                },
                onDismiss = { editingHabitIndex = null }
            )
        }
    }
}
