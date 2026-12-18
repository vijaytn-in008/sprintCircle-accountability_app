package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.SprintPink

/**
 * Compatibility wrappers delegating directly to the unified SprintDesignSystem so every
 * screen across SprintCircle automatically shares the crisp plum-dark / warm-light aesthetic.
 */
@Composable
fun LiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) = SprintCanvas(modifier = modifier, withSubtleGlow = true, content = content)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    strong: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = SprintSurface(
    modifier = modifier,
    cornerRadius = cornerRadius,
    elevated = true,
    contentPadding = contentPadding,
    onClick = onClick,
    content = content
)

@Composable
fun GradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false
) = SprintPrimaryButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = icon,
    enabled = enabled,
    loading = loading
)

@Composable
fun LiquidProgressRing(
    done: Int,
    total: Int,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    strokeWidth: Dp = 10.dp
) = SprintProgressRing(
    done = done,
    total = total,
    modifier = modifier,
    size = size,
    strokeWidth = strokeWidth
)

@Composable
fun BouncyCheckCircle(
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String
) = SprintCheckControl(
    checked = checked,
    enabled = enabled,
    onToggle = onToggle,
    contentDescription = contentDescription,
    modifier = modifier
)

/**
 * Crisp circular avatar showing Google photo or colored initial badge.
 */
@Composable
fun AvatarBadge(
    name: String,
    colorHex: String,
    photoUrl: String? = null,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val bgColor = parseHexColor(colorHex)
    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "$name avatar",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

fun parseHexColor(hex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(SprintPink)
}

/**
 * Subtle, restrained offline indicator banner.
 */
@Composable
fun OfflineBanner(isOffline: Boolean, modifier: Modifier = Modifier) {
    val tokens = LocalSprintTokens.current
    AnimatedVisibility(
        visible = isOffline,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = tokens.warningSubtle,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = "Offline mode",
                    tint = tokens.warning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Offline — showing cached data. Changes sync automatically.",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textPrimary
                )
            }
        }
    }
}
