package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountabilityPresets
import com.example.data.model.PartnerInteraction
import com.example.data.model.PartnerInteractionKind
import com.example.data.model.PartnerInteractionStatus
import com.example.data.model.PartnerNudgePreset
import com.example.data.model.PartnerQuestionPreset
import com.example.data.model.PartnerReplyOption
import com.example.data.model.SprintDateUtils
import com.example.ui.theme.LocalSprintTokens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Material 3 calendar date picker returning an ISO YYYY-MM-DD date string.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SprintDatePickerDialog(
    initialDateIso: String?,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val initialMillis = remember(initialDateIso) {
        val local = initialDateIso?.let { SprintDateUtils.parseOrNull(it) } ?: LocalDate.now()
        local.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onDateSelected(picked.toString())
                    }
                    onDismiss()
                }
            ) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

/**
 * Material 3 interactive analog/digital clock picker returning minute-of-day (0..1439).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SprintClockPickerDialog(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onTimeSelected: (Int) -> Unit
) {
    val safeMin = initialMinuteOfDay.coerceIn(0, 1439)
    val state = rememberTimePickerState(
        initialHour = safeMin / 60,
        initialMinute = safeMin % 60,
        is24Hour = false
    )
    var useKeyboardInput by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                    Icon(
                        imageVector = if (useKeyboardInput) Icons.Rounded.AccessTime else Icons.Rounded.Keyboard,
                        contentDescription = if (useKeyboardInput) "Switch to clock dial" else "Switch to keyboard input"
                    )
                }
            }
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (useKeyboardInput) {
                    TimeInput(state = state)
                } else {
                    TimePicker(state = state)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onTimeSelected((state.hour * 60 + state.minute).coerceIn(0, 1439))
                    onDismiss()
                },
                modifier = Modifier.testTag("clock_picker_confirm")
            ) {
                Text("Set time")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Bottom sheet for sending zero-typing accountability nudges & quick preset check-in questions
 * to a circle partner.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerInteractionSheet(
    partnerName: String,
    partnerColorHex: String,
    partnerPhotoUrl: String?,
    circleName: String,
    onDismiss: () -> Unit,
    onSendNudge: (PartnerNudgePreset) -> Unit,
    onSendQuestion: (PartnerQuestionPreset) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val firstName = partnerName.trim().split(" ").firstOrNull().orEmpty().ifBlank { partnerName }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarBadge(
                    name = partnerName,
                    colorHex = partnerColorHex,
                    photoUrl = partnerPhotoUrl,
                    size = 42.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nudge or ask $firstName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Encrypted preset check-ins in $circleName — no typing needed",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "QUICK NUDGES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accent
                    )
                }

                AccountabilityPresets.NUDGES.forEach { preset ->
                    Surface(
                        color = tokens.bgSecondary,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tokens.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("preset_nudge_${preset.id}")
                            .clickable {
                                onSendNudge(preset)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(text = preset.emoji, style = MaterialTheme.typography.titleMedium)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = preset.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Send",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.accent
                            )
                        }
                    }
                }
            }

            SprintDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = null,
                        tint = tokens.accentSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "QUICK CHECK-IN QUESTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accentSecondary
                    )
                }

                AccountabilityPresets.QUESTIONS.forEach { q ->
                    Surface(
                        color = tokens.bgSecondary,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tokens.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("preset_question_${q.id}")
                            .clickable {
                                onSendQuestion(q)
                                onDismiss()
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(text = q.emoji, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = q.question,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Ask",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.accent
                                )
                            }
                            Text(
                                text = "1-tap replies: ${q.options.joinToString(" · ") { it.label }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Displays incoming partner nudges & quick questions with 1-tap preset reply buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomingPartnerInteractionsCard(
    interactions: List<PartnerInteraction>,
    circleNameById: Map<String, String>,
    onReply: (PartnerInteraction, PartnerReplyOption) -> Unit,
    onDismiss: (PartnerInteraction) -> Unit
) {
    val active = interactions.filter { it.interactionStatus() == PartnerInteractionStatus.SENT }
    if (active.isEmpty()) return

    val tokens = LocalSprintTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SprintSectionHeader(
            title = "Partner Check-Ins",
            trailingText = "${active.size} new"
        )
        active.take(4).forEach { item ->
            val circleLabel = circleNameById[item.circleId].orEmpty()
            val presetQuestion = if (item.interactionKind() == PartnerInteractionKind.QUESTION) {
                AccountabilityPresets.questionById(item.templateId)
            } else null

            SprintSurface(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(tokens.accentSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (presetQuestion != null) Icons.Rounded.Forum else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildString {
                                append(item.senderName.ifBlank { "Partner" })
                                if (circleLabel.isNotBlank()) append(" · $circleLabel")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.accent
                        )
                        Text(
                            text = item.promptText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                    }
                    IconButton(
                        onClick = { onDismiss(item) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (presetQuestion != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetQuestion.options.forEach { opt ->
                            Surface(
                                color = tokens.bgSecondary,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onReply(item, opt) }
                            ) {
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val quickAck = PartnerReplyOption("on_it", "On it! 💪")
                        Surface(
                            color = tokens.accentSubtle,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onReply(item, quickAck) }
                        ) {
                            Text(
                                text = quickAck.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            color = tokens.bgSecondary,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onDismiss(item) }
                        ) {
                            Text(
                                text = "Got it",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
