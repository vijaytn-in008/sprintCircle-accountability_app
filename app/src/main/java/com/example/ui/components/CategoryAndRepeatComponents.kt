package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppCategory
import com.example.data.model.PeriodUtils
import com.example.data.model.RepeatScheduleHelper
import com.example.data.model.RepeatType
import com.example.ui.theme.LocalSprintTokens

fun appCategoryIcon(raw: String?): ImageVector = when (AppCategory.fromRaw(raw)) {
    AppCategory.WORKOUT -> Icons.Rounded.FitnessCenter
    AppCategory.HEALTH -> Icons.Rounded.Favorite
    AppCategory.STUDIES -> Icons.Rounded.School
    AppCategory.WORK -> Icons.Rounded.Work
    AppCategory.PEOPLE -> Icons.Rounded.Groups
    AppCategory.PERSONAL -> Icons.Rounded.Person
    AppCategory.MEETINGS -> Icons.Rounded.Event
    AppCategory.PLAYING -> Icons.Rounded.SportsEsports
    AppCategory.TRAVEL -> Icons.Rounded.DirectionsCar
    AppCategory.REST -> Icons.Rounded.Bedtime
    AppCategory.FOOD -> Icons.Rounded.Restaurant
    AppCategory.HOME -> Icons.Rounded.Home
    AppCategory.FINANCE -> Icons.Rounded.AccountBalanceWallet
    AppCategory.QUITTING -> Icons.Rounded.Block
    null -> Icons.Rounded.Person
}

fun appCategoryTint(raw: String?): Color = when (AppCategory.fromRaw(raw)) {
    AppCategory.WORKOUT -> Color(0xFF22C58B)
    AppCategory.HEALTH -> Color(0xFFFB7185)
    AppCategory.STUDIES -> Color(0xFF60A5FA)
    AppCategory.WORK -> Color(0xFFF59E0B)
    AppCategory.PEOPLE -> Color(0xFFFB923C)
    AppCategory.PERSONAL -> Color(0xFF2DD4BF)
    AppCategory.MEETINGS -> Color(0xFFA78BFA)
    AppCategory.PLAYING -> Color(0xFFF472B6)
    AppCategory.TRAVEL -> Color(0xFF38BDF8)
    AppCategory.REST -> Color(0xFF818CF8)
    AppCategory.FOOD -> Color(0xFF4ADE80)
    AppCategory.HOME -> Color(0xFFFBBF24)
    AppCategory.FINANCE -> Color(0xFF34D399)
    AppCategory.QUITTING -> Color(0xFFF87171)
    null -> Color(0xFF94A3B8)
}

@Composable
fun CategoryIconBadge(
    categoryCode: String,
    modifier: Modifier = Modifier
) {
    val cat = AppCategory.fromRaw(categoryCode) ?: return
    val tint = appCategoryTint(cat.code)
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = appCategoryIcon(cat.code),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = cat.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun CategoryChipRow(
    selectedCode: String,
    onSelect: (String) -> Unit,
    includeAllOption: Boolean = false,
    allLabel: String = "All",
    modifier: Modifier = Modifier
) {
    val normalizedSelected = AppCategory.fromRaw(selectedCode)?.code.orEmpty()
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "cat_none_or_all") {
            FilterChip(
                selected = normalizedSelected.isBlank(),
                onClick = { onSelect("") },
                label = { Text(if (includeAllOption) allLabel else "None") }
            )
        }
        items(AppCategory.entries, key = { it.code }) { cat ->
            val tint = appCategoryTint(cat.code)
            val isSelected = normalizedSelected == cat.code
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) "" else cat.code) },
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

@Composable
fun RepeatBadge(
    repeatType: String,
    repeatDays: List<Int>,
    modifier: Modifier = Modifier
) {
    val type = RepeatType.fromRaw(repeatType, RepeatType.ONCE)
    if (type == RepeatType.ONCE) return
    val tokens = LocalSprintTokens.current
    Surface(
        color = tokens.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Repeat,
                contentDescription = null,
                tint = tokens.textSecondary,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = RepeatScheduleHelper.shortLabel(repeatType, repeatDays),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun RepeatRuleSelector(
    repeatType: RepeatType,
    repeatDays: List<Int>,
    allowOnce: Boolean,
    onChange: (RepeatType, List<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val options = if (allowOnce) RepeatType.entries else RepeatType.entries.filter { it != RepeatType.ONCE }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Repeat",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textPrimary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(options, key = { it.name }) { opt ->
                FilterChip(
                    selected = repeatType == opt,
                    onClick = {
                        val nextDays = when (opt) {
                            RepeatType.WEEKDAYS -> listOf(1, 2, 3, 4, 5)
                            RepeatType.WEEKENDS -> listOf(6, 7)
                            RepeatType.SPECIFIC_DAYS -> if (repeatDays.isNotEmpty()) repeatDays else listOf(1, 3, 5)
                            else -> emptyList()
                        }
                        onChange(opt, nextDays)
                    },
                    label = { Text(opt.label) }
                )
            }
        }

        if (repeatType == RepeatType.SPECIFIC_DAYS) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RepeatScheduleHelper.DAY_SHORT_LABELS.forEach { (isoDay, letter) ->
                    val active = isoDay in repeatDays
                    Surface(
                        color = if (active) tokens.accent else tokens.bgSecondary,
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (active) tokens.accent else tokens.divider
                        ),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                val next = if (active) {
                                    (repeatDays - isoDay).ifEmpty { listOf(isoDay) }
                                } else {
                                    (repeatDays + isoDay).distinct().sorted()
                                }
                                onChange(RepeatType.SPECIFIC_DAYS, next)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else tokens.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact 1-tap encouraging reactions strip usable in Circle, Sprint, and Goals views.
 */
@Composable
fun QuickCheerReactionRow(
    partnerName: String,
    selectedEmoji: String? = null,
    onReact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Cheer",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textSecondary
        )
        Spacer(Modifier.width(2.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PeriodUtils.CHEER_EMOJIS, key = { it }) { emoji ->
                val isSelected = selectedEmoji == emoji
                Surface(
                    color = if (isSelected) tokens.accentSubtle else tokens.bgSecondary,
                    shape = CircleShape,
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) tokens.accent else tokens.divider
                    ),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { onReact(emoji) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = emoji, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}
