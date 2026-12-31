package com.example.ui.identity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.AppConfig
import com.example.data.model.AppCategory
import com.example.data.model.IdentityPillar
import com.example.data.model.PeriodReview
import com.example.data.model.PersonalIdentity
import com.example.data.model.PillarEvidence
import com.example.data.repository.IdentityAiDraftHelper
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.components.appCategoryIcon
import com.example.ui.components.appCategoryTint
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdentityScreen(
    identity: PersonalIdentity,
    pillarEvidence: List<PillarEvidence>,
    weeklyReviews: List<PeriodReview>,
    thirtyDayStats: IdentityAiDraftHelper.ThirtyDayStats,
    isGuest: Boolean,
    onSaveIdentity: (PersonalIdentity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val scope = rememberCoroutineScope()

    var currentStatement by remember(identity.currentStatement) { mutableStateOf(identity.currentStatement) }
    var ifContinueText by remember(identity.ifContinueText) { mutableStateOf(identity.ifContinueText) }
    var isAiDraft by remember(identity.ifContinueIsAiDraft) { mutableStateOf(identity.ifContinueIsAiDraft) }
    var desiredStatement by remember(identity.desiredStatement) { mutableStateOf(identity.desiredStatement) }
    val patternTags = remember(identity.patternTags) {
        mutableStateListOf<String>().apply { addAll(identity.patternTags) }
    }
    val pillars = remember(identity.pillars) {
        mutableStateListOf<IdentityPillar>().apply { addAll(identity.pillars) }
    }

    var newTagInput by remember { mutableStateOf("") }
    var newPillarLabel by remember { mutableStateOf("") }
    var newPillarWhy by remember { mutableStateOf("") }
    var newPillarIcon by remember { mutableStateOf(AppCategory.WORKOUT.code) }

    var draftingAi by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }

    val saveAll = {
        var cps = identity.checkpoints
        cps = PersonalIdentity.appendCheckpointIfChanged(
            existing = cps,
            kind = "CURRENT",
            previousStatement = identity.currentStatement,
            newStatement = currentStatement
        )
        cps = PersonalIdentity.appendCheckpointIfChanged(
            existing = cps,
            kind = "DESIRED",
            previousStatement = identity.desiredStatement,
            newStatement = desiredStatement
        )
        onSaveIdentity(
            identity.copy(
                currentStatement = currentStatement.trim().take(280),
                patternTags = patternTags.toList().take(PersonalIdentity.MAX_PATTERN_TAGS),
                ifContinueText = ifContinueText.trim().take(600),
                ifContinueIsAiDraft = isAiDraft,
                desiredStatement = desiredStatement.trim().take(280),
                pillars = pillars.toList().take(PersonalIdentity.MAX_PILLARS),
                checkpoints = cps
            )
        )
    }

    val alignmentTrend = remember(weeklyReviews) {
        weeklyReviews
            .filter { it.identityAlignmentScore != null }
            .sortedByDescending { it.periodKey }
            .take(8)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "id_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My identity",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = if (isGuest) "Saved privately on this device (migrates on sign-in)"
                            else "Private · End-to-end encrypted in your vault",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                    Button(onClick = saveAll) {
                        Text("Save", maxLines = 1, softWrap = false)
                    }
                }
            }

            // Current Identity
            item(key = "id_current") {
                SprintSectionHeader(title = "Current identity")
                Spacer(Modifier.height(6.dp))
                SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    OutlinedTextField(
                        value = currentStatement,
                        onValueChange = { currentStatement = it.take(280) },
                        label = { Text("Right now I am someone who…") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Pattern tags (${patternTags.size}/${PersonalIdentity.MAX_PATTERN_TAGS})",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        patternTags.forEach { tag ->
                            FilterChip(
                                selected = true,
                                onClick = { patternTags.remove(tag) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove $tag", modifier = Modifier.size(14.dp))
                                },
                                label = { Text(tag, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    if (patternTags.size < PersonalIdentity.MAX_PATTERN_TAGS) {
                        Spacer(Modifier.height(6.dp))
                        val addTag = {
                            val clean = newTagInput.trim().take(32)
                            if (clean.isNotEmpty() && clean !in patternTags && patternTags.size < PersonalIdentity.MAX_PATTERN_TAGS) {
                                patternTags.add(clean)
                                newTagInput = ""
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newTagInput,
                                onValueChange = { newTagInput = it.take(32) },
                                placeholder = { Text("e.g. consistent, night owl") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addTag() }),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = addTag) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add tag", tint = tokens.accent)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = ifContinueText,
                        onValueChange = {
                            ifContinueText = it.take(600)
                            isAiDraft = false
                        },
                        label = { Text("If I continue like this (1-year view)") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isAiDraft) {
                        Spacer(Modifier.height(4.dp))
                        SprintStatusBadge(
                            label = "AI draft, not a prediction",
                            tint = tokens.warning,
                            background = tokens.warning.copy(alpha = 0.14f)
                        )
                    }
                    if (AppConfig.ENABLE_IDENTITY_AI_DRAFT && !isGuest) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                enabled = !draftingAi,
                                onClick = {
                                    aiError = null
                                    draftingAi = true
                                    scope.launch {
                                        val res = IdentityAiDraftHelper.draftIfContinue(
                                            thirtyDayStats.copy(patternTags = patternTags.toList())
                                        )
                                        draftingAi = false
                                        res.onSuccess { draft ->
                                            ifContinueText = draft
                                            isAiDraft = true
                                        }.onFailure { err ->
                                            aiError = err.message ?: "Couldn't generate AI draft right now."
                                        }
                                    }
                                }
                            ) {
                                if (draftingAi) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Draft with AI", maxLines = 1, softWrap = false)
                            }
                            Text(
                                text = "Uses last 30d stats only · editable",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        aiError?.let { msg ->
                            Spacer(Modifier.height(4.dp))
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = tokens.danger)
                        }
                    }
                }
            }

            // Desired Identity & Pillars
            item(key = "id_desired") {
                SprintSectionHeader(title = "Desired identity")
                Spacer(Modifier.height(6.dp))
                SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    OutlinedTextField(
                        value = desiredStatement,
                        onValueChange = { desiredStatement = it.take(280) },
                        label = { Text("I want to become someone who…") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Identity pillars (${pillars.size}/${PersonalIdentity.MAX_PILLARS})",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    pillars.forEach { p ->
                        val tint = appCategoryTint(p.iconName)
                        Surface(
                            color = tokens.bgSecondary,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = appCategoryIcon(p.iconName),
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                                    if (p.why.isNotBlank()) {
                                        Text(p.why, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    }
                                }
                                IconButton(onClick = { pillars.removeAll { it.id == p.id } }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove ${p.label}", tint = tokens.textSecondary)
                                }
                            }
                        }
                    }

                    if (pillars.size < PersonalIdentity.MAX_PILLARS) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AppCategory.entries, key = { it.code }) { cat ->
                                val tint = appCategoryTint(cat.code)
                                FilterChip(
                                    selected = newPillarIcon == cat.code,
                                    onClick = { newPillarIcon = cat.code },
                                    leadingIcon = {
                                        Icon(appCategoryIcon(cat.code), contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(cat.label, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = newPillarLabel,
                            onValueChange = { newPillarLabel = it.take(40) },
                            label = { Text("Pillar label (e.g. Athlete & Energized)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        val addPillar = {
                            val lbl = newPillarLabel.trim()
                            if (lbl.isNotEmpty() && pillars.size < PersonalIdentity.MAX_PILLARS) {
                                pillars.add(
                                    IdentityPillar(
                                        id = "pil_${UUID.randomUUID().toString().take(8)}",
                                        label = lbl,
                                        iconName = newPillarIcon,
                                        why = newPillarWhy.trim().take(140)
                                    )
                                )
                                newPillarLabel = ""
                                newPillarWhy = ""
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newPillarWhy,
                                onValueChange = { newPillarWhy = it.take(140) },
                                label = { Text("One-line why (optional)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addPillar() }),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                enabled = newPillarLabel.isNotBlank(),
                                onClick = addPillar
                            ) {
                                Text("Add", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // Pillar Evidence (this week)
            if (pillarEvidence.isNotEmpty()) {
                item(key = "id_evidence") {
                    SprintSectionHeader(title = "This week's evidence")
                    Spacer(Modifier.height(6.dp))
                    SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        pillarEvidence.forEach { ev ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = appCategoryIcon(ev.pillar.iconName),
                                    contentDescription = null,
                                    tint = appCategoryTint(ev.pillar.iconName),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.pillar.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                                    Text(
                                        text = "${ev.habitsTickedThisWeek} habits · ${ev.tasksDoneThisWeek} tasks · ${ev.blocksCompletedThisWeek} blocks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                                Text(
                                    text = "${ev.totalActions}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = if (ev.totalActions > 0) tokens.success else tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Weekly alignment trend
            if (alignmentTrend.isNotEmpty()) {
                item(key = "id_alignment") {
                    SprintSectionHeader(title = "Alignment trend")
                    Spacer(Modifier.height(6.dp))
                    SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Text("Weekly review alignment (1–10)", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(alignmentTrend.reversed(), key = { it.periodKey }) { rev ->
                                Surface(
                                    color = tokens.accentSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "${rev.identityAlignmentScore}/10",
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = tokens.accent
                                        )
                                        Text(
                                            text = rev.periodKey.takeLast(3),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Checkpoints Timeline
            if (identity.checkpoints.isNotEmpty()) {
                item(key = "id_checkpoints") {
                    SprintSectionHeader(title = "Identity checkpoints (${identity.checkpoints.size})")
                    Spacer(Modifier.height(6.dp))
                    SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        identity.checkpoints.asReversed().forEach { cp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = tokens.textSecondary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        SprintStatusBadge(
                                            label = if (cp.kind == "DESIRED") "Desired" else "Current",
                                            tint = if (cp.kind == "DESIRED") tokens.accent else tokens.textSecondary,
                                            background = if (cp.kind == "DESIRED") tokens.accentSubtle else tokens.surfaceVariant
                                        )
                                        Text(cp.savedAtIso, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(cp.statement, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
