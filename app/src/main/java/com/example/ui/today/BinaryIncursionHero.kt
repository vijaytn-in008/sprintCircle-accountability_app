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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/**
 * High-fidelity AGSL smooth-minimum metaball shader with:
 * - True organic liquid-glass neck between Current & Future Identity
 * - Swirling plasma vortex filaments inside the Future Identity sphere
 * - Translucent smoky glass depth inside the Current Identity sphere
 * - Crisp Fresnel rim-light + specular reflection arc
 */
private const val METABALL_AGSL = """
uniform float2 uResolution;
uniform float2 uLeft;
uniform float2 uRight;
uniform float uRadiusL;
uniform float uRadiusR;
uniform float uTime;
uniform float uBridgeBoost;
uniform float uProgress;
layout(color) uniform half4 uAccent;
layout(color) uniform half4 uGlow;

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i + float2(0.0, 0.0)), hash(i + float2(1.0, 0.0)), u.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.05 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float dL = length(fragCoord - uLeft) - uRadiusL;
    float dR = length(fragCoord - uRight) - uRadiusR;
    float smoothK = mix(uRadiusR * 0.62, uRadiusR * 0.92, uProgress) + uBridgeBoost * 8.0;
    float d = smin(dL, dR, smoothK);

    // Coordinate blend from left (0 = Current dark glass) to right (1 = Future plasma)
    float span = max(length(uRight - uLeft), 1.0);
    float tRaw = dot(fragCoord - uLeft, normalize(uRight - uLeft)) / span;
    float t = smoothstep(-0.18, 1.12, tRaw);

    // Outer ambient bloom
    float bloom = exp(-max(d, 0.0) * 0.032) * (0.28 + uBridgeBoost * 0.14) * mix(0.28, 1.0, t);

    // Inside the fused metaball body
    float inside = smoothstep(2.0, -1.5, d);

    // Fresnel rim lighting
    float rim = smoothstep(3.5, 0.0, abs(d)) * 0.92;
    float innerRim = smoothstep(14.0, 0.5, -d) * 0.45 * inside;

    // Swirling plasma vortex inside Future sphere + flowing through the neck
    float2 relR = (fragCoord - uRight) / max(uRadiusR, 1.0);
    float angR = atan(relR.y, relR.x);
    float rDistR = length(relR);
    float swirl = fbm(float2(relR.x * 2.6 + cos(angR * 2.0 + uTime * 0.8 + rDistR * 3.0) * 0.7,
                             relR.y * 2.6 + sin(angR * 2.0 - uTime * 0.7 + rDistR * 3.0) * 0.7));
    float filaments = smoothstep(0.32, 0.82, swirl);

    // Delicate smoky swirl inside Current glass sphere
    float2 relL = (fragCoord - uLeft) / max(uRadiusL, 1.0);
    float smoke = fbm(relL * 2.2 + float2(uTime * 0.18, -uTime * 0.12));
    float smokeWisps = smoothstep(0.45, 0.86, smoke) * 0.36;

    // Specular glass highlight on upper-left of each sphere
    float specL = smoothstep(0.55, 0.05, length(relL - float2(-0.32, -0.38))) * 0.55;
    float specR = smoothstep(0.50, 0.04, length(relR - float2(-0.28, -0.38))) * 0.72;
    float coreR = smoothstep(0.75, 0.0, rDistR) * 0.85;

    // Color synthesis
    half3 glassDark = half3(0.11, 0.10, 0.14) + half3(smokeWisps) * half3(0.85, 0.86, 0.92);
    half3 plasma = mix(uAccent.rgb * 0.65, uGlow.rgb, half(filaments))
                 + half3(1.0) * half(coreR * 0.55 + filaments * 0.25);

    // Flowing bright neck highlight
    float neckMask = smoothstep(0.55, 0.0, abs(tRaw - 0.5)) * inside;
    half3 body = mix(glassDark, plasma, half(t));
    body += mix(half3(0.85), uGlow.rgb, half(0.6)) * half(neckMask * (0.28 + uBridgeBoost * 0.28));
    body += half3(1.0) * half(specL * (1.0 - t) + specR * t);

    // Final rim + bloom
    half3 rimCol = mix(half3(0.86, 0.86, 0.92), uGlow.rgb + half3(0.25), half(t));
    half3 col = body * half(inside) + rimCol * half(rim * 0.85 + innerRim * 0.45) + uAccent.rgb * half(bloom);
    float alpha = clamp(inside * mix(0.84, 0.98, t) + rim * 0.85 + bloom, 0.0, 1.0);
    return half4(col * alpha, alpha);
}
"""

/**
 * Procedural Binary World Incursion hero with 5 tappable meteor-style shooting stars.
 * Uses an AGSL RuntimeShader on Android 13+ (API 33+) and a rich radial-gradient Canvas
 * fallback on older versions.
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

    var rawDrag by remember { mutableStateOf(Offset.Zero) }
    var triggeredDragHaptic by remember { mutableStateOf(false) }
    val dragOffset by animateOffsetAsState(
        targetValue = rawDrag,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.65f),
        label = "hero_drag"
    )

    var rippleEpoch by remember { mutableLongStateOf(0L) }
    val infinite = rememberInfiniteTransition(label = "hero_idle")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val plasmaTime by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 25.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "plasma_time"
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

    var meteorCenters by remember { mutableStateOf<Map<HeroMetric, Offset>>(emptyMap()) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(370.dp)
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
                    if (hit != null && hypot(tap.x - hit.value.x, tap.y - hit.value.y) <= 62f) {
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
                    colors = listOf(accent.copy(alpha = 0.24f + bridgeBoost * 0.14f), Color.Transparent),
                    center = Offset(cx + minDim * 0.08f, cy - minDim * 0.06f),
                    radius = minDim * 0.72f
                ),
                center = Offset(cx + minDim * 0.08f, cy - minDim * 0.06f),
                radius = minDim * 0.72f
            )

            // Elliptical tilted orbit
            val rx = size.width * 0.42f
            val ry = size.height * 0.29f
            val tiltDeg = -28f
            val tiltRad = tiltDeg * (PI / 180.0)

            rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
                drawOval(
                    color = accent.copy(alpha = 0.24f),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Binary World Incursion spheres
            val breathScale = 1f + (breath - 0.5f) * 0.035f
            val separation = (minDim * 0.22f) * (1f - animatedProgress * 0.85f)
            val leftCenter = Offset(
                x = cx - separation * 0.86f - dragOffset.x * 0.35f,
                y = cy + separation * 0.66f - dragOffset.y * 0.35f
            )
            val rightCenter = Offset(
                x = cx + separation * 0.86f + dragOffset.x * 0.45f,
                y = cy - separation * 0.66f + dragOffset.y * 0.45f
            )
            val rLeft = minDim * (0.148f + animatedProgress * 0.022f) * breathScale
            val rRight = minDim * (0.162f + animatedProgress * 0.026f) * breathScale

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
                agslShader.setFloatUniform("uResolution", size.width, size.height)
                agslShader.setFloatUniform("uLeft", leftCenter.x, leftCenter.y)
                agslShader.setFloatUniform("uRight", rightCenter.x, rightCenter.y)
                agslShader.setFloatUniform("uRadiusL", rLeft)
                agslShader.setFloatUniform("uRadiusR", rRight)
                agslShader.setFloatUniform("uTime", plasmaTime)
                agslShader.setFloatUniform("uBridgeBoost", bridgeBoost)
                agslShader.setFloatUniform("uProgress", animatedProgress)
                agslShader.setColorUniform("uAccent", android.graphics.Color.argb(255, (accent.red * 255).toInt(), (accent.green * 255).toInt(), (accent.blue * 255).toInt()))
                agslShader.setColorUniform("uGlow", android.graphics.Color.argb(255, (glow.red * 255).toInt(), (glow.green * 255).toInt(), (glow.blue * 255).toInt()))
                drawRect(brush = ShaderBrush(agslShader))
            } else {
                drawLiquidBridgeFallback(leftCenter, rightCenter, rLeft, rRight, accent, glow, textPrimary, bgPrimary, animatedProgress, bridgeBoost)
            }

            // "Current Identity" & "Future Identity" labels matching reference layout
            drawSmallCaption(
                textMeasurer = textMeasurer,
                text = "Current\nIdentity",
                topLeft = Offset(
                    (leftCenter.x - rLeft - 62.dp.toPx()).coerceAtLeast(8.dp.toPx()),
                    leftCenter.y + 4.dp.toPx()
                ),
                color = textPrimary.copy(alpha = 0.72f)
            )
            drawSmallCaption(
                textMeasurer = textMeasurer,
                text = "Future\nIdentity",
                topLeft = Offset(
                    (rightCenter.x + rRight + 10.dp.toPx()).coerceAtMost(size.width - 58.dp.toPx()),
                    rightCenter.y - 12.dp.toPx()
                ),
                color = textPrimary.copy(alpha = 0.85f)
            )

            // 5 curved realistic meteor-style shooting stars
            val baseAngles = listOf(
                HeroMetric.STREAK to -142.0,
                HeroMetric.PROGRESS to -58.0,
                HeroMetric.FOCUS to 12.0,
                HeroMetric.HABITS to 108.0,
                HeroMetric.CIRCLES to 168.0
            )
            val updatedCenters = mutableMapOf<HeroMetric, Offset>()

            baseAngles.forEach { (metric, baseDeg) ->
                val angleDeg = baseDeg + orbitDrift * 0.06
                val rad = angleDeg * (PI / 180.0)
                val head = ellipsePoint(cx, cy, rx, ry, tiltRad, rad)
                updatedCenters[metric] = head
                val isSelected = metric == selectedMetric

                // Smooth curved segmented meteor tail following the ellipse
                val segments = 14
                for (s in 0 until segments) {
                    val f0 = s / segments.toFloat()
                    val f1 = (s + 1) / segments.toFloat()
                    val p0 = ellipsePoint(cx, cy, rx, ry, tiltRad, (angleDeg - f0 * 22.0) * (PI / 180.0))
                    val p1 = ellipsePoint(cx, cy, rx, ry, tiltRad, (angleDeg - f1 * 22.0) * (PI / 180.0))
                    val alpha = (1f - f0) * (1f - f0) * if (isSelected) 0.96f else 0.72f
                    val width = ((1f - f0) * if (isSelected) 4.2f else 2.8f).dp.toPx()
                    val segCol = if (s < 3) Color.White else glow
                    drawLine(
                        color = segCol.copy(alpha = alpha),
                        start = p0,
                        end = p1,
                        strokeWidth = width,
                        cap = StrokeCap.Round
                    )
                }

                // Soft glowing coma around meteor head
                val comaR = if (isSelected) 22.dp.toPx() else 12.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isSelected) 0.95f else 0.75f),
                            accent.copy(alpha = if (isSelected) 0.65f else 0.35f),
                            Color.Transparent
                        ),
                        center = head,
                        radius = comaR
                    ),
                    center = head,
                    radius = comaR
                )
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 4.8.dp.toPx() else 3.2.dp.toPx(),
                    center = head
                )

                // Concentric ripple pulse on tap/active selection
                if (isSelected) {
                    val ringR = if (rippleProgress > 0f && rippleProgress < 1f) {
                        (10f + rippleProgress * 32f).dp.toPx()
                    } else 16.dp.toPx()
                    drawCircle(
                        color = glow.copy(alpha = if (rippleProgress > 0f) (1f - rippleProgress) * 0.85f else 0.35f),
                        radius = ringR,
                        center = head,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }

                // 1dp hairline leader line + crisp label
                val pushRight = head.x >= cx
                val pushDown = head.y >= cy
                val labelAnchor = Offset(
                    x = (head.x + if (pushRight) 18.dp.toPx() else -18.dp.toPx()).coerceIn(10.dp.toPx(), size.width - 10.dp.toPx()),
                    y = (head.y + if (pushDown) 22.dp.toPx() else -22.dp.toPx()).coerceIn(14.dp.toPx(), size.height - 20.dp.toPx())
                )
                drawLine(
                    color = textPrimary.copy(alpha = if (isSelected) 0.65f else 0.30f),
                    start = head,
                    end = labelAnchor,
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(color = textPrimary.copy(alpha = 0.55f), radius = 1.8.dp.toPx(), center = labelAnchor)
                drawMetricLabel(
                    textMeasurer = textMeasurer,
                    label = metrics.labelFor(metric),
                    anchor = labelAnchor,
                    alignRight = !pushRight,
                    color = if (isSelected) textPrimary else textPrimary.copy(alpha = 0.78f),
                    isSelected = isSelected
                )
            }
            meteorCenters = updatedCenters
        }
    }
}

private fun ellipsePoint(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    tiltRad: Double,
    angleRad: Double
): Offset {
    val ex = rx * cos(angleRad).toFloat()
    val ey = ry * sin(angleRad).toFloat()
    return Offset(
        cx + ex * cos(tiltRad).toFloat() - ey * sin(tiltRad).toFloat(),
        cy + ex * sin(tiltRad).toFloat() + ey * cos(tiltRad).toFloat()
    )
}

private fun DrawScope.drawLiquidBridgeFallback(
    left: Offset,
    right: Offset,
    rLeft: Float,
    rRight: Float,
    accent: Color,
    glow: Color,
    textPrimary: Color,
    bgPrimary: Color,
    progress: Float,
    bridgeBoost: Float
) {
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(accent.copy(alpha = 0.45f), glow.copy(alpha = 0.85f), accent.copy(alpha = 0.65f)),
            start = left,
            end = right
        ),
        start = left,
        end = right,
        strokeWidth = (rLeft * 0.65f) + (rRight * 0.55f * progress) + (bridgeBoost * 10.dp.toPx()),
        cap = StrokeCap.Round
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(textPrimary.copy(alpha = 0.25f), bgPrimary.copy(alpha = 0.90f), accent.copy(alpha = 0.22f)),
            center = Offset(left.x - rLeft * 0.3f, left.y - rLeft * 0.3f),
            radius = rLeft * 1.4f
        ),
        center = left,
        radius = rLeft
    )
    drawCircle(color = textPrimary.copy(alpha = 0.55f), center = left, radius = rLeft, style = Stroke(width = 1.25.dp.toPx()))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.95f), glow, accent, accent.copy(alpha = 0.5f)),
            center = Offset(right.x - rRight * 0.28f, right.y - rRight * 0.28f),
            radius = rRight * 1.3f
        ),
        center = right,
        radius = rRight
    )
    drawCircle(color = Color.White.copy(alpha = 0.6f), center = right, radius = rRight, style = Stroke(width = 1.2.dp.toPx()))
}

private fun DrawScope.drawSmallCaption(
    textMeasurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    color: Color
) {
    val measured = textMeasurer.measure(
        text = text,
        style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = color, lineHeight = 13.sp)
    )
    drawText(textLayoutResult = measured, topLeft = topLeft)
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
    val rawX = if (alignRight) anchor.x - measured.size.width - 5.dp.toPx() else anchor.x + 5.dp.toPx()
    val x = rawX.coerceIn(4.dp.toPx(), (size.width - measured.size.width - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
    val y = (anchor.y - measured.size.height / 2f).coerceIn(2.dp.toPx(), (size.height - measured.size.height - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
    drawText(textLayoutResult = measured, topLeft = Offset(x, y))
}
