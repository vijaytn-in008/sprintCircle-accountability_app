package com.example.ui.today

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class HeroMetric(val label: String) {
    STREAK("STREAK"),
    PROGRESS("PROGRESS"),
    FOCUS("FOCUS"),
    HABITS("HABITS"),
    CIRCLES("CIRCLES")
}

data class HeroMetricData(
    val streakDays: Int,
    val bestStreakDays: Int,
    val progressPercent: Int,
    val focusMinutesToday: Int,
    val habitsDone: Int,
    val habitsTotal: Int,
    val activeCirclesCount: Int
) {
    fun labelFor(metric: HeroMetric): String = when (metric) {
        HeroMetric.STREAK -> "STREAK · ${streakDays}d"
        HeroMetric.PROGRESS -> "PROGRESS · ${progressPercent}%"
        HeroMetric.FOCUS -> "FOCUS · ${focusMinutesToday}m"
        HeroMetric.HABITS -> "HABITS · $habitsDone/$habitsTotal"
        HeroMetric.CIRCLES -> "CIRCLES · $activeCirclesCount"
    }
}

private const val METABALL_AGSL = """
uniform float2 uResolution;
uniform float2 uLeft;
uniform float2 uRight;
uniform float uRadiusL;
uniform float uRadiusR;
uniform float uBridgeBoost;
layout(color) uniform half4 uAccent;
layout(color) uniform half4 uGlow;

half4 main(float2 fragCoord) {
    float d1 = length(fragCoord - uLeft);
    float d2 = length(fragCoord - uRight);
    float f = (uRadiusL * uRadiusL) / max(d1 * d1, 1.0)
            + (uRadiusR * uRadiusR) / max(d2 * d2, 1.0);
    float glow = smoothstep(0.55, 1.35 + uBridgeBoost * 0.15, f) * (0.28 + uBridgeBoost * 0.16);
    float core = smoothstep(0.95, 1.65, f) * 0.30;
    half3 col = mix(uAccent.rgb, uGlow.rgb, half(clamp((fragCoord.x - uLeft.x) / max(uRight.x - uLeft.x, 1.0), 0.0, 1.0)));
    float alpha = clamp(glow + core, 0.0, 0.65);
    return half4(col * alpha, alpha);
}
"""

/**
 * Procedural Binary World Incursion hero with 5 tappable meteor-style shooting stars.
 * Uses AGSL RuntimeShader on Android 13+ (API 33+) and a smooth radial-gradient Canvas
 * fallback on older devices.
 */
@Composable
fun BinaryIncursionHero(
    progress: Float,
    metrics: HeroMetricData,
    selectedMetric: HeroMetric,
    aiSheetOpen: Boolean = false,
    onSelectMetric: (HeroMetric) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    val clampedProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "hero_progress"
    )
    val bridgeBoost by animateFloatAsState(
        targetValue = if (aiSheetOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "hero_ai_boost"
    )

    // Subtle drag spring stretch
    var rawDrag by remember { mutableStateOf(Offset.Zero) }
    var triggeredDragHaptic by remember { mutableStateOf(false) }
    val dragOffset by animateOffsetAsState(
        targetValue = rawDrag,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.65f),
        label = "hero_drag"
    )

    // Tap ripple pulse timestamp
    var rippleEpoch by remember { mutableLongStateOf(0L) }
    val infinite = rememberInfiniteTransition(label = "hero_idle")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val orbitDrift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 60_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_drift"
    )

    val rippleProgress by animateFloatAsState(
        targetValue = if (rippleEpoch > 0L) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        finishedListener = { rippleEpoch = 0L },
        label = "meteor_ripple"
    )

    val accent = tokens.accent
    val glow = tokens.accentSecondary
    val textPrimary = tokens.textPrimary
    val bgPrimary = tokens.bgPrimary

    val agslShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(METABALL_AGSL) }.getOrNull()
        } else null
    }

    // Store meteor hit positions across frames for accurate tap targeting
    var meteorCenters by remember { mutableStateOf<Map<HeroMetric, Offset>>(emptyMap()) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { triggeredDragHaptic = false },
                    onDragEnd = { rawDrag = Offset.Zero },
                    onDragCancel = { rawDrag = Offset.Zero },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = Offset(
                            x = (rawDrag.x + dragAmount.x * 0.35f).coerceIn(-38f, 38f),
                            y = (rawDrag.y + dragAmount.y * 0.35f).coerceIn(-28f, 28f)
                        )
                        rawDrag = next
                        if (!triggeredDragHaptic && hypot(next.x, next.y) > 14f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            triggeredDragHaptic = true
                        }
                    }
                )
            }
            .pointerInput(selectedMetric) {
                detectTapGestures { tap ->
                    val hit = meteorCenters.entries.minByOrNull { (_, c) ->
                        hypot(tap.x - c.x, tap.y - c.y)
                    }
                    if (hit != null && hypot(tap.x - hit.value.x, tap.y - hit.value.y) <= 58f) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        rippleEpoch = System.currentTimeMillis()
                        onSelectMetric(hit.key)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.50f
            val minDim = minOf(size.width, size.height)

            // Ambient deep halo behind hero
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.22f + bridgeBoost * 0.14f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = minDim * 0.72f
                ),
                center = Offset(cx, cy),
                radius = minDim * 0.72f
            )

            // Elliptical tilted orbit parameters
            val rx = size.width * 0.41f
            val ry = size.height * 0.26f
            val tiltDeg = -17f
            val tiltRad = tiltDeg * (PI / 180.0)

            // 1. Thin tilted elliptical orbital track (1dp, 20% alpha)
            rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
                drawOval(
                    color = accent.copy(alpha = 0.20f),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // 2. Binary World Incursion spheres + liquid-light metaball bridge
            val breathScale = 1f + (breath - 0.5f) * 0.045f
            val separation = (minDim * 0.21f) * (1f - animatedProgress * 0.88f)
            val leftCenter = Offset(
                x = cx - separation * 0.90f - dragOffset.x * 0.35f,
                y = cy + separation * 0.58f - dragOffset.y * 0.35f
            )
            val rightCenter = Offset(
                x = cx + separation * 0.90f + dragOffset.x * 0.45f,
                y = cy - separation * 0.58f + dragOffset.y * 0.45f
            )
            val rLeft = minDim * (0.145f + animatedProgress * 0.025f) * breathScale
            val rRight = minDim * (0.160f + animatedProgress * 0.030f) * breathScale

            // Liquid-light metaball bridge (AGSL on API 33+, Canvas fallback otherwise)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
                agslShader.setFloatUniform("uResolution", size.width, size.height)
                agslShader.setFloatUniform("uLeft", leftCenter.x, leftCenter.y)
                agslShader.setFloatUniform("uRight", rightCenter.x, rightCenter.y)
                agslShader.setFloatUniform("uRadiusL", rLeft * (1.05f + animatedProgress * 0.20f))
                agslShader.setFloatUniform("uRadiusR", rRight * (1.05f + animatedProgress * 0.20f))
                agslShader.setFloatUniform("uBridgeBoost", bridgeBoost + animatedProgress * 0.5f)
                agslShader.setColorUniform("uAccent", android.graphics.Color.argb(255, (accent.red * 255).toInt(), (accent.green * 255).toInt(), (accent.blue * 255).toInt()))
                agslShader.setColorUniform("uGlow", android.graphics.Color.argb(255, (glow.red * 255).toInt(), (glow.green * 255).toInt(), (glow.blue * 255).toInt()))
                drawRect(brush = ShaderBrush(agslShader))
            } else {
                drawLiquidBridgeFallback(leftCenter, rightCenter, rLeft, rRight, accent, glow, animatedProgress, bridgeBoost)
            }

            // Current Identity sphere (lower-left dark tinted glass + pale rim)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        textPrimary.copy(alpha = 0.20f),
                        bgPrimary.copy(alpha = 0.88f),
                        accent.copy(alpha = 0.22f)
                    ),
                    center = Offset(leftCenter.x - rLeft * 0.30f, leftCenter.y - rLeft * 0.30f),
                    radius = rLeft * 1.45f
                ),
                center = leftCenter,
                radius = rLeft
            )
            drawCircle(
                color = textPrimary.copy(alpha = 0.48f),
                center = leftCenter,
                radius = rLeft,
                style = Stroke(width = 1.25.dp.toPx())
            )

            // Future Identity sphere (upper-right luminous primaryAccent with swirling inner glow)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.42f + bridgeBoost * 0.16f),
                        Color.Transparent
                    ),
                    center = rightCenter,
                    radius = rRight * 1.85f
                ),
                center = rightCenter,
                radius = rRight * 1.85f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        glow.copy(alpha = 0.95f),
                        accent,
                        accent.copy(alpha = 0.55f)
                    ),
                    center = Offset(rightCenter.x - rRight * 0.26f, rightCenter.y - rRight * 0.28f),
                    radius = rRight * 1.28f
                ),
                center = rightCenter,
                radius = rRight
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.52f),
                center = rightCenter,
                radius = rRight,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // 3. Five realistic meteor-style shooting stars along the tilted orbit
            val baseAngles = listOf(
                HeroMetric.STREAK to -142.0,
                HeroMetric.PROGRESS to -52.0,
                HeroMetric.FOCUS to 18.0,
                HeroMetric.HABITS to 108.0,
                HeroMetric.CIRCLES to 168.0
            )
            val updatedCenters = mutableMapOf<HeroMetric, Offset>()

            baseAngles.forEach { (metric, baseDeg) ->
                val angleDeg = baseDeg + orbitDrift * 0.08
                val rad = angleDeg * (PI / 180.0)
                val ex = rx * cos(rad).toFloat()
                val ey = ry * sin(rad).toFloat()
                val wx = cx + ex * cos(tiltRad).toFloat() - ey * sin(tiltRad).toFloat()
                val wy = cy + ex * sin(tiltRad).toFloat() + ey * cos(tiltRad).toFloat()
                val head = Offset(wx, wy)
                updatedCenters[metric] = head

                // Tapering meteor tail trailing backward along the ellipse
                val trailSteps = 10
                val trailPath = Path()
                val tailRad = (angleDeg - 19.0) * (PI / 180.0)
                val tex = rx * cos(tailRad).toFloat()
                val tey = ry * sin(tailRad).toFloat()
                val tailEnd = Offset(
                    cx + tex * cos(tiltRad).toFloat() - tey * sin(tiltRad).toFloat(),
                    cy + tex * sin(tiltRad).toFloat() + tey * cos(tiltRad).toFloat()
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, accent.copy(alpha = 0.45f), Color.White.copy(alpha = 0.92f)),
                        start = tailEnd,
                        end = head
                    ),
                    start = tailEnd,
                    end = head,
                    strokeWidth = if (metric == selectedMetric) 3.4.dp.toPx() else 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                trailPath.reset()
                repeat(trailSteps) { s ->
                    val frac = s / trailSteps.toFloat()
                    val a = (angleDeg - frac * 17.0) * (PI / 180.0)
                    val sx = rx * cos(a).toFloat()
                    val sy = ry * sin(a).toFloat()
                    val px = cx + sx * cos(tiltRad).toFloat() - sy * sin(tiltRad).toFloat()
                    val py = cy + sx * sin(tiltRad).toFloat() + sy * cos(tiltRad).toFloat()
                    drawCircle(
                        color = glow.copy(alpha = (1f - frac) * 0.28f),
                        radius = (1f - frac) * 3.5.dp.toPx(),
                        center = Offset(px, py)
                    )
                }

                val isSelected = metric == selectedMetric
                // Outer meteor coma glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isSelected) 0.95f else 0.72f),
                            glow.copy(alpha = if (isSelected) 0.65f else 0.35f),
                            Color.Transparent
                        ),
                        center = head,
                        radius = if (isSelected) 16.dp.toPx() else 10.dp.toPx()
                    ),
                    center = head,
                    radius = if (isSelected) 16.dp.toPx() else 10.dp.toPx()
                )
                // White-hot rounded head
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 4.4.dp.toPx() else 3.2.dp.toPx(),
                    center = head
                )

                // Concentric ripple pulse on active selection
                if (isSelected && rippleProgress > 0f && rippleProgress < 1f) {
                    drawCircle(
                        color = glow.copy(alpha = (1f - rippleProgress) * 0.8f),
                        radius = (6f + rippleProgress * 28f).dp.toPx(),
                        center = head,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }

                // 1dp hairline leader line + crisp metric label
                val pushRight = wx >= cx
                val pushDown = wy >= cy
                val labelAnchor = Offset(
                    x = (head.x + if (pushRight) 14.dp.toPx() else -14.dp.toPx()).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx()),
                    y = (head.y + if (pushDown) 16.dp.toPx() else -16.dp.toPx()).coerceIn(14.dp.toPx(), size.height - 20.dp.toPx())
                )
                drawLine(
                    color = textPrimary.copy(alpha = if (isSelected) 0.65f else 0.28f),
                    start = head,
                    end = labelAnchor,
                    strokeWidth = 1.dp.toPx()
                )
                drawMetricLabel(
                    textMeasurer = textMeasurer,
                    label = metrics.labelFor(metric),
                    anchor = labelAnchor,
                    alignRight = !pushRight,
                    color = if (isSelected) textPrimary else textPrimary.copy(alpha = 0.72f),
                    isSelected = isSelected
                )
            }
            meteorCenters = updatedCenters
        }
    }
}

private fun DrawScope.drawLiquidBridgeFallback(
    left: Offset,
    right: Offset,
    rLeft: Float,
    rRight: Float,
    accent: Color,
    glow: Color,
    progress: Float,
    bridgeBoost: Float
) {
    val mid = Offset((left.x + right.x) / 2f, (left.y + right.y) / 2f)
    val bridgeThickness = (rLeft * 0.55f) + (rRight * 0.55f * progress) + (bridgeBoost * 10.dp.toPx())
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = 0.42f + bridgeBoost * 0.2f),
                glow.copy(alpha = 0.78f + bridgeBoost * 0.16f),
                accent.copy(alpha = 0.50f + bridgeBoost * 0.2f)
            ),
            start = left,
            end = right
        ),
        start = left,
        end = right,
        strokeWidth = bridgeThickness,
        cap = StrokeCap.Round
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.36f + progress * 0.24f), Color.Transparent),
            center = mid,
            radius = maxOf(rLeft, rRight) * (1.25f + progress * 0.35f)
        ),
        center = mid,
        radius = maxOf(rLeft, rRight) * (1.25f + progress * 0.35f)
    )
}

private fun DrawScope.drawMetricLabel(
    textMeasurer: TextMeasurer,
    label: String,
    anchor: Offset,
    alignRight: Boolean,
    color: Color,
    isSelected: Boolean
) {
    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 0.6.sp,
            color = color
        )
    )
    val rawX = if (alignRight) anchor.x - measured.size.width - 4.dp.toPx() else anchor.x + 4.dp.toPx()
    val x = rawX.coerceIn(4.dp.toPx(), (size.width - measured.size.width - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
    val y = (anchor.y - measured.size.height / 2f).coerceIn(2.dp.toPx(), (size.height - measured.size.height - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
    drawText(textLayoutResult = measured, topLeft = Offset(x, y))
}
