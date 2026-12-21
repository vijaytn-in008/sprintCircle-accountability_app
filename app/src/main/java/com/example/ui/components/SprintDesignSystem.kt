package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily

/**
 * Refined matte canvas with a subtle top-edge radial accent glow (no distracting floating blobs).
 */
@Composable
fun SprintCanvas(
    modifier: Modifier = Modifier,
    withSubtleGlow: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalSprintTokens.current
    CompositionLocalProvider(LocalContentColor provides tokens.textPrimary) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(tokens.bgPrimary)
                .then(
                    if (withSubtleGlow) {
                        Modifier.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        tokens.accent.copy(alpha = if (tokens.isDark) 0.10f else 0.05f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.85f, size.height * 0.04f),
                                    radius = size.width * 0.82f
                                ),
                                center = Offset(size.width * 0.85f, size.height * 0.04f),
                                radius = size.width * 0.82f
                            )
                        }
                    } else Modifier
                ),
            content = content
        )
    }
}

/**
 * Clean elevated container with a single 1dp hairline border and restrained 16dp corners.
 */
@Composable
fun SprintSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    elevated: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalSprintTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (elevated) tokens.surface else tokens.bgSecondary

    Surface(
        color = bg,
        shape = shape,
        border = BorderStroke(1.dp, tokens.divider),
        modifier = modifier.let {
            if (onClick != null) it.clip(shape).clickable(onClick = onClick) else it
        }
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Primary action button: crisp 14dp rounded rectangle, vibrant Sprint Pink fill, subtle press scale + haptics.
 */
@Composable
fun SprintPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(14.dp)
    val bg = if (enabled) tokens.accent else tokens.accent.copy(alpha = 0.35f)

    Box(
        modifier = modifier
            .scale(scale)
            .height(50.dp)
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                enabled = enabled && !loading
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Color.White,
                strokeWidth = 2.2.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Secondary outlined button with subtle hairline border and clean typography.
 */
@Composable
fun SprintSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    val tokens = LocalSprintTokens.current
    val shape = RoundedCornerShape(14.dp)
    val contentColor = if (destructive) tokens.danger else tokens.textPrimary
    val borderColor = if (destructive) tokens.danger.copy(alpha = 0.45f) else tokens.divider

    Surface(
        color = if (destructive) tokens.dangerSubtle else tokens.surfaceVariant.copy(alpha = 0.55f),
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Sleek Linear/iOS-style segmented control inside a compact recessed track.
 */
@Composable
fun <T> SprintSegmentedControl(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current

    Surface(
        color = tokens.bgSecondary,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.divider),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val activeBg = if (tokens.isDark) tokens.accentSubtle else tokens.accent
                val activeFg = if (tokens.isDark) tokens.accent else Color.White
                val bg by animateColorAsState(
                    targetValue = if (isSelected) activeBg else Color.Transparent,
                    label = "seg_bg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) activeFg else tokens.textSecondary,
                    label = "seg_fg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg)
                        .then(
                            if (isSelected && tokens.isDark) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = tokens.accent.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(9.dp)
                                )
                            } else Modifier
                        )
                        .clickable {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(option)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Clean section header with refined typography, optional count, and optional trailing action.
 */
@Composable
fun SprintSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val tokens = LocalSprintTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = tokens.textSecondary
        )
        if (trailingAction != null) {
            trailingAction()
        } else if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = tokens.accent
            )
        }
    }
}

/**
 * Crisp 1dp hairline divider matching the SprintCircle palette.
 */
@Composable
fun SprintDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = LocalSprintTokens.current.divider
    )
}

/**
 * Apple Fitness-inspired precision progress ring with spring animation and tabular center readout.
 */
@Composable
fun SprintProgressRing(
    done: Int,
    total: Int,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    strokeWidth: Dp = 10.dp
) {
    val tokens = LocalSprintTokens.current
    val targetFraction = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "sprint_ring_arc"
    )
    val pct = if (total > 0) ((done.toFloat() / total) * 100f).toInt() else 0
    val isComplete = total > 0 && done >= total

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)

            // Subtle track ring
            drawArc(
                color = tokens.surfaceVariant,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Active progress arc
            if (animatedFraction > 0.002f) {
                drawArc(
                    brush = if (isComplete) {
                        Brush.sweepGradient(listOf(tokens.success, tokens.accent, tokens.success))
                    } else {
                        tokens.ringBrush
                    },
                    startAngle = -90f,
                    sweepAngle = 360f * animatedFraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isComplete) tokens.success else tokens.textPrimary
            )
            Text(
                text = "$done/$total",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = tokens.textSecondary
            )
        }
    }
}

/**
 * Compact semantic badge for privacy, status, or roles.
 */
@Composable
fun SprintStatusBadge(
    label: String,
    icon: ImageVector? = null,
    tint: Color = LocalSprintTokens.current.accent,
    background: Color = LocalSprintTokens.current.accentSubtle,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        color = background,
        shape = shape,
        modifier = modifier.let {
            if (onClick != null) it.clip(shape).clickable(onClick = onClick) else it
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean overlapping avatar stack for Circles overview cards.
 */
@Composable
fun SprintAvatarStack(
    members: List<Triple<String, String, String?>>, // (name, colorHex, photoUrl)
    maxVisible: Int = 4,
    avatarSize: Dp = 30.dp,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val visible = members.take(maxVisible)
    val overflow = (members.size - maxVisible).coerceAtLeast(0)
    val step = avatarSize * 0.72f
    val totalCount = visible.size + if (overflow > 0) 1 else 0
    val stackWidth = if (totalCount <= 0) 0.dp else avatarSize + step * (totalCount - 1)

    Box(modifier = modifier.width(stackWidth).height(avatarSize)) {
        visible.forEachIndexed { idx, (name, colorHex, photoUrl) ->
            Box(
                modifier = Modifier
                    .offset(x = step * idx)
                    .size(avatarSize)
                    .clip(CircleShape)
                    .border(2.dp, tokens.surface, CircleShape)
            ) {
                AvatarBadge(
                    name = name,
                    colorHex = colorHex,
                    photoUrl = photoUrl,
                    size = avatarSize
                )
            }
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .offset(x = step * visible.size)
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(tokens.surfaceVariant)
                    .border(2.dp, tokens.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$overflow",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.textPrimary
                )
            }
        }
    }
}

/**
 * Refined Empty State block with icon badge, clear headline, description, and optional primary action.
 */
@Composable
fun SprintEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val tokens = LocalSprintTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = tokens.accentSubtle,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            SprintPrimaryButton(
                text = actionLabel,
                onClick = onAction
            )
        }
    }
}

/**
 * Subtle pulsing skeleton block for smooth loading states.
 */
@Composable
fun SprintSkeletonBlock(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp
) {
    val tokens = LocalSprintTokens.current
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(tokens.surfaceVariant.copy(alpha = alpha))
    )
}

/**
 * Compact 48dp touch target checkbox with crisp SprintCircle styling and subtle haptic feedback.
 */
@Composable
fun SprintCheckControl(
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalSprintTokens.current.accent
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "sprint_check_scale"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .scale(scale)
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (checked) {
                        Modifier.background(accentColor)
                    } else {
                        Modifier
                            .background(Color.Transparent)
                            .border(1.8.dp, tokens.textSecondary.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
