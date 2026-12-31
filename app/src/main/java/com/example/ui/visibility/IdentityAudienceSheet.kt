package com.example.ui.visibility

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.data.model.Circle
import com.example.data.model.IdentityAudience
import com.example.data.model.IdentityAudienceType
import com.example.data.model.IdentitySharingSettings
import com.example.data.model.IdentityVisibilityEvaluator
import com.example.ui.components.CircleMemberOption
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens

@Composable
fun IdentityVisibilityOverviewCard(
    settings: IdentitySharingSettings,
    onManage: () -> Unit,
    onUnpublishPublic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val rows = remember(settings) { IdentityVisibilityEvaluator.summarize(settings) }
    SprintSurface(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                Text("Who can see my identity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
            }
            TextButton(onClick = onManage) {
                Text("Edit", maxLines = 1, softWrap = false)
            }
        }
        Spacer(Modifier.height(6.dp))
        rows.forEachIndexed { idx, row ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(row.sectionLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = tokens.textPrimary)
                    SprintStatusBadge(
                        label = row.audienceLabel,
                        icon = if (row.isPublicPlaintext) Icons.Rounded.Public else Icons.Rounded.Lock,
                        tint = if (row.isPublicPlaintext) tokens.warning else tokens.textSecondary,
                        background = if (row.isPublicPlaintext) tokens.warning.copy(alpha = 0.14f) else tokens.surfaceVariant
                    )
                }
                Text(row.reason, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
            }
            if (idx < rows.lastIndex) SprintDivider()
        }
        if (settings.hasAnyPublicField()) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onUnpublishPublic) {
                Text("Unpublish public profile", color = tokens.danger, maxLines = 1, softWrap = false)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdentityAudienceDialog(
    initial: IdentitySharingSettings,
    circles: List<Circle>,
    memberOptions: List<CircleMemberOption>,
    onDismiss: () -> Unit,
    onSave: (IdentitySharingSettings) -> Unit
) {
    var current by remember { mutableStateOf(initial.current) }
    var desired by remember { mutableStateOf(initial.desiredAndPillars) }
    var progress by remember { mutableStateOf(initial.progress) }
    var pendingPublicConfirm by remember { mutableStateOf(false) }

    val nextSettings = IdentitySharingSettings(current = current, desiredAndPillars = desired, progress = progress)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Identity visibility") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AudienceSectionPicker("Who I am now", current, circles, memberOptions) { current = it }
                AudienceSectionPicker("Who I'm becoming & pillars", desired, circles, memberOptions) { desired = it }
                AudienceSectionPicker("Progress & alignment trend", progress, circles, memberOptions) { progress = it }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "'If I continue' and Checkpoints are always Only me (no sharing option).",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val turningPublic = nextSettings.hasAnyPublicField() && !initial.hasAnyPublicField()
                    if (turningPublic) {
                        pendingPublicConfirm = true
                    } else {
                        onSave(nextSettings)
                    }
                }
            ) { Text("Save", maxLines = 1, softWrap = false) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (pendingPublicConfirm) {
        AlertDialog(
            onDismissRequest = { pendingPublicConfirm = false },
            icon = { Icon(Icons.Rounded.Public, contentDescription = null) },
            title = { Text("Make selected fields public?") },
            text = {
                Text(
                    "Anyone using SprintCircle can read this; it is not end-to-end encrypted. You can unpublish any time."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPublicConfirm = false
                        onSave(nextSettings)
                    }
                ) { Text("Publish publicly") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPublicConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudienceSectionPicker(
    title: String,
    audience: IdentityAudience,
    circles: List<Circle>,
    memberOptions: List<CircleMemberOption>,
    onChange: (IdentityAudience) -> Unit
) {
    val activeType = audience.audienceType()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IdentityAudienceType.entries.forEach { t ->
                FilterChip(
                    selected = activeType == t,
                    onClick = { onChange(audience.copy(type = t.name)) },
                    label = { Text(t.shortLabel, maxLines = 1, softWrap = false) }
                )
            }
        }
        if (activeType == IdentityAudienceType.CIRCLES && circles.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                circles.forEach { c ->
                    val sel = c.id in audience.circleIds
                    FilterChip(
                        selected = sel,
                        onClick = {
                            val next = if (sel) audience.circleIds - c.id else (audience.circleIds + c.id).distinct()
                            onChange(audience.copy(circleIds = next))
                        },
                        label = { Text(c.name, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
        if (activeType == IdentityAudienceType.SELECTED_PEOPLE && memberOptions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                memberOptions.forEach { m ->
                    val sel = m.uid in audience.selectedUids
                    FilterChip(
                        selected = sel,
                        onClick = {
                            val next = if (sel) audience.selectedUids - m.uid else (audience.selectedUids + m.uid).distinct()
                            onChange(audience.copy(selectedUids = next))
                        },
                        label = { Text(m.displayName, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
    }
}
