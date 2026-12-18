package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.HabitPrivacy
import com.example.ui.theme.LocalSprintTokens

data class CircleMemberOption(
    val uid: String,
    val displayName: String,
    val avatarColor: String,
    val photoUrl: String?,
    val circleNames: List<String>
)

fun extractCircleMemberOptions(
    myUid: String,
    circles: List<Circle>,
    membersByCircle: Map<String, List<CircleMember>>
): List<CircleMemberOption> {
    val circleNamesById = circles.associate { it.id to it.name }
    val grouped = linkedMapOf<String, MutableList<Pair<CircleMember, String>>>()
    circles.forEach { circle ->
        val cName = circleNamesById[circle.id].orEmpty()
        membersByCircle[circle.id].orEmpty().forEach { member ->
            val mUid = member.memberUid()
            if (mUid.isNotBlank() && mUid != myUid) {
                grouped.getOrPut(mUid) { mutableListOf() }.add(member to cName)
            }
        }
    }
    return grouped.map { (uid, list) ->
        val first = list.first().first
        CircleMemberOption(
            uid = uid,
            displayName = first.displayName.ifBlank { "Member" },
            avatarColor = first.avatarColor,
            photoUrl = first.photoUrl,
            circleNames = list.map { it.second }.filter { it.isNotBlank() }.distinct()
        )
    }.sortedBy { it.displayName.lowercase() }
}

@Composable
fun habitPrivacyIcon(privacy: HabitPrivacy): ImageVector = when (privacy) {
    HabitPrivacy.SHARED -> Icons.Rounded.Public
    HabitPrivacy.SELECTED -> Icons.Rounded.Group
    HabitPrivacy.MASKED -> Icons.Rounded.VisibilityOff
    HabitPrivacy.PRIVATE -> Icons.Rounded.Lock
}

@Composable
fun habitPrivacyTintBg(privacy: HabitPrivacy): Color {
    val tokens = LocalSprintTokens.current
    return when (privacy) {
        HabitPrivacy.SHARED -> tokens.accentSubtle
        HabitPrivacy.SELECTED -> tokens.successSubtle
        HabitPrivacy.MASKED -> tokens.warningSubtle
        HabitPrivacy.PRIVATE -> tokens.surfaceVariant
    }
}

@Composable
fun habitPrivacyTintFg(privacy: HabitPrivacy): Color {
    val tokens = LocalSprintTokens.current
    return when (privacy) {
        HabitPrivacy.SHARED -> tokens.accent
        HabitPrivacy.SELECTED -> tokens.success
        HabitPrivacy.MASKED -> tokens.warning
        HabitPrivacy.PRIVATE -> tokens.textSecondary
    }
}

fun habitPrivacyDisplayLabel(privacy: HabitPrivacy, visibleToUids: List<String>, sharedLocked: Boolean = false): String {
    if (sharedLocked) return "Circle Shared"
    return when (privacy) {
        HabitPrivacy.SELECTED -> if (visibleToUids.isEmpty()) "Selected" else "Selected (${visibleToUids.size})"
        else -> privacy.shortLabel
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitVisibilitySheet(
    habitName: String,
    initialPrivacy: HabitPrivacy,
    initialVisibleToUids: List<String>,
    sharedLocked: Boolean,
    memberOptions: List<CircleMemberOption>,
    onSave: (privacy: HabitPrivacy, visibleToUids: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    var selectedPrivacy by remember(habitName, initialPrivacy) {
        mutableStateOf(if (sharedLocked) HabitPrivacy.SHARED else initialPrivacy)
    }
    var selectedUids by remember(habitName, initialVisibleToUids) {
        mutableStateOf(initialVisibleToUids.toSet())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Who can see \"$habitName\"",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (sharedLocked) {
                        "Part of your circle's default sprint — visibility stays Shared."
                    } else {
                        "Choose whether all circle members, specific people, or only you see this habit."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HabitPrivacy.entries.forEach { mode ->
                    val isSelected = selectedPrivacy == mode
                    val isEnabled = !sharedLocked || mode == HabitPrivacy.SHARED
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.015f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                        label = "vis_scale_${mode.name}"
                    )
                    val cardBg by animateColorAsState(
                        targetValue = if (isSelected) habitPrivacyTintBg(mode) else tokens.bgSecondary,
                        label = "vis_bg_${mode.name}"
                    )
                    val fg = habitPrivacyTintFg(mode)

                    Surface(
                        color = cardBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) fg.copy(alpha = 0.65f) else tokens.divider
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(scale)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = isEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedPrivacy = mode
                            }
                            .testTag("habit_vis_option_${mode.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = if (isSelected) fg else tokens.surface,
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = habitPrivacyIcon(mode),
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else fg,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isEnabled) tokens.textPrimary else tokens.textSecondary
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = fg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Smoothly expanded People Picker when Selected People is active
                AnimatedVisibility(
                    visible = selectedPrivacy == HabitPrivacy.SELECTED && !sharedLocked,
                    enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    SprintSurface(
                        cornerRadius = 16.dp,
                        elevated = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Choose who can see it (${selectedUids.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            if (memberOptions.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedUids = memberOptions.map { it.uid }.toSet()
                                        }
                                    ) {
                                        Text("All")
                                    }
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedUids = emptySet()
                                        }
                                    ) {
                                        Text("Clear", color = tokens.textSecondary)
                                    }
                                }
                            }
                        }

                        if (memberOptions.isEmpty()) {
                            Text(
                                text = "No circle teammates found yet. Join or create a Circle (with a Google account) to pick specific members — or save now and pick people later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                memberOptions.forEach { member ->
                                    val checked = member.uid in selectedUids
                                    val pillScale by animateFloatAsState(
                                        targetValue = if (checked) 1.0f else 0.96f,
                                        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                                        label = "member_scale_${member.uid}"
                                    )
                                    val pillBg by animateColorAsState(
                                        targetValue = if (checked) tokens.successSubtle else tokens.surface,
                                        label = "member_bg_${member.uid}"
                                    )
                                    Surface(
                                        color = pillBg,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (checked) tokens.success.copy(alpha = 0.6f) else tokens.divider
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .scale(pillScale)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedUids = if (checked) {
                                                    selectedUids - member.uid
                                                } else {
                                                    selectedUids + member.uid
                                                }
                                            }
                                            .testTag("habit_vis_member_${member.uid}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            AvatarBadge(
                                                name = member.displayName,
                                                colorHex = member.avatarColor,
                                                photoUrl = member.photoUrl,
                                                size = 34.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = member.displayName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (member.circleNames.isNotEmpty()) {
                                                    Text(
                                                        text = member.circleNames.joinToString(" · "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tokens.textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = if (checked) tokens.success else tokens.surfaceVariant,
                                                shape = CircleShape,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (checked) tokens.success else tokens.divider
                                                ),
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (checked) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "Selected",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (selectedUids.isEmpty()) {
                                Text(
                                    text = "Pick at least 1 person above — otherwise nobody in your circles will see this habit.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.warning,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Summary + Confirm Button
            val audienceSummary = when {
                sharedLocked || selectedPrivacy == HabitPrivacy.SHARED -> "Visible to everyone in your circles."
                selectedPrivacy == HabitPrivacy.PRIVATE -> "Visible only to you."
                selectedPrivacy == HabitPrivacy.MASKED -> "Circles see \"Private habit\" + check-ins."
                selectedUids.isEmpty() -> "No circle members selected yet."
                else -> {
                    val pickedNames = memberOptions.filter { it.uid in selectedUids }.map { it.displayName }
                    when (pickedNames.size) {
                        0 -> "Selected (${selectedUids.size})"
                        1 -> "Only ${pickedNames.first()} will see this habit."
                        2 -> "Only ${pickedNames[0]} & ${pickedNames[1]} will see this habit."
                        else -> "Only ${pickedNames.first()} & ${pickedNames.size - 1} others will see this habit."
                    }
                }
            }

            Text(
                text = audienceSummary,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary
            )

            SprintPrimaryButton(
                text = if (sharedLocked) "Close" else "Save Visibility",
                onClick = {
                    if (!sharedLocked) {
                        onSave(
                            selectedPrivacy,
                            if (selectedPrivacy == HabitPrivacy.SELECTED) selectedUids.toList() else emptyList()
                        )
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_vis_save_button")
            )
        }
    }
}
