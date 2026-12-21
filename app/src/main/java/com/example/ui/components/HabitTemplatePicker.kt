package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppCategory
import com.example.data.model.HabitCatalog
import com.example.data.model.HabitTemplate
import com.example.data.model.HabitType
import com.example.data.model.RepeatScheduleHelper
import com.example.ui.theme.LocalSprintTokens

@Composable
fun HabitTemplatePickerDialog(
    onDismiss: () -> Unit,
    onPickTemplate: (HabitTemplate) -> Unit,
    onCreateCustom: (HabitType) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var activeType by remember { mutableStateOf(HabitType.TO_PURSUE) }
    var selectedCategory by remember(activeType) {
        mutableStateOf(
            if (activeType == HabitType.TO_QUIT) AppCategory.QUITTING else AppCategory.WORKOUT
        )
    }

    val categories = remember(activeType) { HabitCatalog.categoriesFor(activeType) }
    val templates = remember(activeType, selectedCategory) {
        HabitCatalog.byType(activeType).filter { it.category == selectedCategory }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = tokens.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, tokens.divider),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pick a habit",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onCreateCustom(activeType) }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Create own",
                                color = tokens.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = tokens.textSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Build / Quit segmented tabs
                SprintSegmentedControl(
                    options = listOf(HabitType.TO_PURSUE, HabitType.TO_QUIT),
                    selected = activeType,
                    labelFor = { if (it == HabitType.TO_PURSUE) "Build" else "Quit" },
                    onSelect = { activeType = it }
                )

                // Clean icon-driven category row (no emojis)
                if (categories.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories, key = { it.code }) { cat ->
                            val tint = appCategoryTint(cat.code)
                            val selected = selectedCategory == cat
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategory = cat },
                                leadingIcon = {
                                    Icon(
                                        imageVector = appCategoryIcon(cat.code),
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Clean 1-tap list of curated habits
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(templates, key = { it.id }) { tpl ->
                        val tint = appCategoryTint(tpl.category.code)
                        val repeatText = RepeatScheduleHelper.shortLabel(tpl.repeatType.name, tpl.repeatDays)
                        Surface(
                            color = tokens.bgSecondary,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onPickTemplate(tpl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = tint.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = appCategoryIcon(tpl.category.code),
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = tpl.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildString {
                                        append(repeatText)
                                        if (tpl.defaultTarget.isNotBlank()) {
                                            append(" · ")
                                            append(tpl.defaultTarget)
                                        }
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary
                                    )
                                }
                                Surface(
                                    color = Color.Transparent,
                                    shape = CircleShape,
                                    border = BorderStroke(1.2.dp, tint),
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { onPickTemplate(tpl) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add ${tpl.name}",
                                            tint = tint,
                                            modifier = Modifier.size(18.dp)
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
}
