package com.example.ui.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PersonalHabit
import com.example.ui.components.AvatarBadge
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar

@Composable
fun TodayHeroHeader(
    userName: String,
    avatarColor: String,
    photoUrl: String?,
    onOpenHelp: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
    val firstName = userName.trim().substringBefore(" ").ifBlank { "there" }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Small circular themed planet badge
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.85f), tokens.accentSecondary, tokens.accent)
                        )
                    )
                    .border(1.dp, tokens.textPrimary.copy(alpha = 0.3f), CircleShape)
            )
            Column {
                Text(
                    text = "SprintCircle",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = "$greeting, $firstName",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = tokens.textPrimary.copy(alpha = 0.70f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Circular frosted-glass '?' Help Desk button
            Surface(
                color = tokens.surface,
                shape = CircleShape,
                border = BorderStroke(1.dp, tokens.divider),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenHelp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = "Help Desk & Tutorials",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            // User avatar with glowing 1.5dp primaryAccent ring
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, tokens.accent, CircleShape)
                    .padding(2.dp)
                    .clickable(onClick = onOpenProfile),
                contentAlignment = Alignment.Center
            ) {
                AvatarBadge(
                    name = userName.ifBlank { "Member" },
                    colorHex = avatarColor,
                    photoUrl = photoUrl,
                    size = 36.dp
                )
            }
        }
    }
}

/**
 * Frosted-glass Action Dock beneath the Binary Incursion hero.
 * Dynamically reflects the selected shooting star metric via [AnimatedContent].
 */
@Composable
fun FrostedActionDock(
    selectedMetric: HeroMetric,
    metrics: HeroMetricData,
    nextPendingHabit: PersonalHabit?,
    onViewStats: () -> Unit,
    onOpenReview: () -> Unit,
    onStartFocus: () -> Unit,
    onCompleteHabit: (String) -> Unit,
    onOpenCircles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current

    Surface(
        color = tokens.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        AnimatedContent(
            targetState = selectedMetric,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "action_dock_metric"
        ) { metric ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                when (metric) {
                    HeroMetric.STREAK -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                            Column {
                                Text("${metrics.streakDays} day streak", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                                Text("Best: ${metrics.bestStreakDays}d · Keep the chain alive", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                        }
                        DockActionPill(label = "View Stats", onClick = onViewStats)
                    }

                    HeroMetric.PROGRESS -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.TrackChanges, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    "${metrics.habitsDone} of ${metrics.habitsTotal} aligned today",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    "${metrics.progressPercent}% daily completion",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        DockActionPill(label = "Review", onClick = onOpenReview)
                    }

                    HeroMetric.FOCUS -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                            Column {
                                Text("${metrics.focusMinutesToday}m focused today", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                                Text("Lock in with a clean focus block", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                        }
                        DockActionPill(label = "Start Focus", onClick = onStartFocus)
                    }

                    HeroMetric.HABITS -> {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = nextPendingHabit?.name ?: "All habits complete!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = nextPendingHabit?.let {
                                    it.target.ifBlank { "Next pending habit" }
                                } ?: "Spheres fused at 100%",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (nextPendingHabit != null) {
                            DockActionPill(
                                label = "Complete",
                                icon = Icons.Rounded.Check,
                                onClick = { onCompleteHabit(nextPendingHabit.id) }
                            )
                        } else {
                            DockActionPill(label = "Review", onClick = onOpenReview)
                        }
                    }

                    HeroMetric.CIRCLES -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                            Column {
                                Text("${metrics.activeCirclesCount} active circle(s)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                                Text("Join focus or send a quick nudge", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                        }
                        DockActionPill(label = "Join Focus", onClick = onOpenCircles)
                    }
                }
            }
        }
    }
}

@Composable
private fun DockActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.accent,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier.height(38.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
