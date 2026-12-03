package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AuroraPurple
import com.example.ui.theme.ProModColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * Dynamic ambient aurora & soft particle canvas backdrop tuned for both Đen (Dark) and Sáng (Light) themes.
 */
@Composable
fun AmbientAuroraBackground(
    colors: ProModColors,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "ambient_aurora")
    val phaseA by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase_a"
    )
    val phaseB by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 19000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase_b"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_breath"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Base canvas gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.canvasStart, colors.canvasMid, colors.canvasEnd)
            )
        )

        // Primary Aurora Orb (top-left to top-right drift)
        val orb1Center = Offset(
            x = w * (0.24f + 0.14f * cos(phaseA)),
            y = h * (0.14f + 0.06f * sin(phaseA))
        )
        val orb1Radius = w * 0.72f * breath
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (colors.isDark) {
                    listOf(
                        AuroraPurple.copy(alpha = 0.62f),
                        colors.canvasStart.copy(alpha = 0.25f),
                        Color.Transparent
                    )
                } else {
                    listOf(
                        colors.bloomGlow.copy(alpha = 0.22f),
                        colors.canvasStart.copy(alpha = 0.45f),
                        Color.Transparent
                    )
                },
                center = orb1Center,
                radius = orb1Radius
            ),
            center = orb1Center,
            radius = orb1Radius
        )

        // Accent Bloom Orb (right mid drift)
        val orb2Center = Offset(
            x = w * (0.82f + 0.10f * sin(phaseB)),
            y = h * (0.38f + 0.09f * cos(phaseB))
        )
        val orb2Radius = w * 0.54f * breath
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.bloomCore.copy(alpha = if (colors.isDark) 0.11f else 0.14f),
                    colors.bloomGlow.copy(alpha = if (colors.isDark) 0.05f else 0.06f),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = orb2Radius
            ),
            center = orb2Center,
            radius = orb2Radius
        )

        // Deep lower counter-orb
        val orb3Center = Offset(
            x = w * (0.18f + 0.12f * sin(phaseA * 0.8f)),
            y = h * (0.86f + 0.05f * cos(phaseB * 0.7f))
        )
        val orb3Radius = w * 0.58f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (colors.isDark) Color(0xFF1A2844) else Color(0xFFD5E4FF)).copy(alpha = 0.40f),
                    Color.Transparent
                ),
                center = orb3Center,
                radius = orb3Radius
            ),
            center = orb3Center,
            radius = orb3Radius
        )

        // Subtle drifting micro-stars
        val starColor = if (colors.isDark) Color.White else colors.accentText
        for (i in 0 until 10) {
            val angle = phaseA + i * 0.628f
            val sx = w * ((0.12f + (i * 0.083f)) % 0.92f) + 8.dp.toPx() * cos(angle)
            val sy = h * ((0.08f + (i * 0.091f)) % 0.85f) + 6.dp.toPx() * sin(angle * 0.7f)
            val twinkle = 0.35f + 0.65f * ((sin(phaseB + i * 1.1f) + 1f) * 0.5f)
            drawCircle(
                color = starColor.copy(alpha = (if (colors.isDark) 0.16f else 0.10f) * twinkle),
                radius = (1.3f + (i % 2) * 0.7f).dp.toPx(),
                center = Offset(sx, sy)
            )
        }
    }
}

/**
 * Sonar-style pulsing status beacon for active connections (Shizuku, ADB WiFi, Groq 120B).
 */
@Composable
fun PulsingStatusBeacon(
    color: Color,
    active: Boolean = true,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "status_beacon")
    val ringProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_ring"
    )

    Box(
        modifier = modifier.size(size * 2.1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val coreRadius = (size.toPx() / 2f) * 0.76f
            if (active) {
                val maxHaloRadius = (this.size.minDimension / 2f)
                val currentHalo = coreRadius + (maxHaloRadius - coreRadius) * ringProgress
                val haloAlpha = (1f - ringProgress) * 0.55f
                drawCircle(
                    color = color.copy(alpha = haloAlpha),
                    radius = currentHalo,
                    center = center
                )
            }
            drawCircle(
                color = color,
                radius = coreRadius,
                center = center
            )
        }
    }
}

/**
 * Press-bounce modifier that scales down softly on touch with Material ripple preserved.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.968f,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncy_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

/**
 * Sweeping luminous gradient border for featured cards (FIX AUTO PRO, Spotlight, Update 0.zip).
 */
fun Modifier.shimmerBorder(
    colors: List<Color>,
    strokeWidth: Dp = 1.5.dp,
    cornerRadius: Dp = 24.dp,
    durationMillis: Int = 2800
): Modifier = composed {
    val infinite = rememberInfiniteTransition(label = "shimmer_border")
    val progress by infinite.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_border_progress"
    )
    this.drawWithContent {
        drawContent()
        val strokePx = strokeWidth.toPx()
        val cornerPx = cornerRadius.toPx()
        val span = size.width * 0.85f
        val startX = (size.width + span) * progress - span
        val brush = Brush.linearGradient(
            colors = colors,
            start = Offset(startX, 0f),
            end = Offset(startX + span, size.height)
        )
        drawRoundRect(
            brush = brush,
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = strokePx)
        )
    }
}

/**
 * Smooth one-shot staggered entrance for list cards and hero headers.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val initialOffsetPx = with(density) { 18.dp.toPx() }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        val delayMs = (index.coerceIn(0, 7) * 42L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            val v = progress.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * initialOffsetPx
            val s = 0.97f + 0.03f * v
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}

/**
 * Breathing accent badge (e.g. "NEW", "v1.5.0") with subtle scale pulse.
 */
@Composable
fun AnimatedPulseBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "pulse_badge")
    val scale by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_badge_scale"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

/**
 * Three-dot wave indicator for Groq 120B AI thinking state.
 */
@Composable
fun AnimatedThreeDotsWave(
    color: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "three_dots_wave")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0..2) {
            val offsetY by infinite.animateFloat(
                initialValue = 0f,
                targetValue = -4f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 480, delayMillis = idx * 120, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_wave_$idx"
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .offset(y = offsetY.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
