package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ModCategoryKey
import com.example.ui.theme.CircleActionBg
import com.example.ui.theme.CircleActionIcon
import kotlin.math.abs

@Composable
fun CircularArrowBadge(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(CircleActionBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.CallMade,
            contentDescription = null,
            tint = CircleActionIcon,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun HeroMosaicBackground(
    modifier: Modifier = Modifier,
    tileColor: Color = Color.White,
    fadeColor: Color = Color(0xFF25263B)
) {
    val infinite = rememberInfiniteTransition(label = "hero_mosaic_shimmer")
    val wave by infinite.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hero_mosaic_wave"
    )

    Canvas(modifier = modifier) {
        val tileSize = 18.dp.toPx()
        val gap = 6.dp.toPx()
        val step = tileSize + gap
        val startX = size.width * 0.42f
        val cols = ((size.width - startX) / step).toInt().coerceAtLeast(1)
        val rows = (size.height / step).toInt().coerceAtLeast(1)
        val radius = 4.dp.toPx()

        for (r in 0..rows) {
            for (c in 0..cols) {
                val x = startX + c * step
                val y = 6.dp.toPx() + r * step
                val horizontalFactor = (c.toFloat() / cols.coerceAtLeast(1)).coerceIn(0f, 1f)
                val diagPos = (horizontalFactor * 0.7f) + ((r.toFloat() / rows.coerceAtLeast(1)) * 0.3f)
                val waveBoost = (1f - (abs(diagPos - wave) / 0.28f)).coerceIn(0f, 1f)
                val alpha = 0.04f + horizontalFactor * 0.08f + waveBoost * 0.07f
                drawRoundRect(
                    color = tileColor.copy(alpha = alpha),
                    topLeft = Offset(x, y),
                    size = Size(tileSize, tileSize),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }
        }
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(fadeColor, Color.Transparent),
                startX = startX - 16.dp.toPx(),
                endX = startX + 36.dp.toPx()
            )
        )
    }
}

@Composable
fun CategoryLineArtwork(
    category: ModCategoryKey,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFFF3F4F8)
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        when (category) {
            ModCategoryKey.SKIN_CO_BAN -> drawHangerShirt(tint, stroke)
            ModCategoryKey.SKIN_AN_TOAN -> drawShieldCheck(tint, stroke)
            ModCategoryKey.GOI_SKIN -> drawGiftBox(tint, stroke)
            ModCategoryKey.SKIN_SANG_TAO -> drawPaletteBrush(tint, stroke)
            ModCategoryKey.TUY_BIEN_BAN_DO -> drawFoldedMapPin(tint, stroke)
            ModCategoryKey.SKIN_NANG_CAO -> drawDiamondSparkle(tint, stroke)
            ModCategoryKey.SKIN_THAP_CAM -> drawSwapCards(tint, stroke)
        }
    }
}

private fun DrawScope.drawSparkle(center: Offset, r: Float, color: Color, width: Float) {
    drawLine(color, Offset(center.x, center.y - r), Offset(center.x, center.y + r), strokeWidth = width, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = width, cap = StrokeCap.Round)
}

private fun DrawScope.drawHangerShirt(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    // Hanger hook
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 220f,
        useCenter = false,
        topLeft = Offset(w * 0.44f, h * 0.08f),
        size = Size(w * 0.14f, h * 0.14f),
        style = stroke
    )
    // Hanger shoulders
    val hangerPath = Path().apply {
        moveTo(w * 0.50f, h * 0.22f)
        lineTo(w * 0.18f, h * 0.40f)
        lineTo(w * 0.30f, h * 0.40f)
        moveTo(w * 0.50f, h * 0.22f)
        lineTo(w * 0.82f, h * 0.40f)
        lineTo(w * 0.70f, h * 0.40f)
    }
    drawPath(hangerPath, color, style = stroke)
    // Shirt body
    val shirtPath = Path().apply {
        moveTo(w * 0.36f, h * 0.34f)
        lineTo(w * 0.12f, h * 0.48f)
        lineTo(w * 0.22f, h * 0.62f)
        lineTo(w * 0.31f, h * 0.57f)
        lineTo(w * 0.31f, h * 0.88f)
        lineTo(w * 0.69f, h * 0.88f)
        lineTo(w * 0.69f, h * 0.57f)
        lineTo(w * 0.78f, h * 0.62f)
        lineTo(w * 0.88f, h * 0.48f)
        lineTo(w * 0.64f, h * 0.34f)
        quadraticTo(w * 0.50f, h * 0.43f, w * 0.36f, h * 0.34f)
    }
    drawPath(shirtPath, color, style = stroke)
    drawSparkle(Offset(w * 0.80f, h * 0.20f), w * 0.07f, color, 2.dp.toPx())
    drawSparkle(Offset(w * 0.90f, h * 0.31f), w * 0.05f, color, 1.8.dp.toPx())
}

private fun DrawScope.drawShieldCheck(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val shield = Path().apply {
        moveTo(w * 0.50f, h * 0.22f)
        lineTo(w * 0.80f, h * 0.32f)
        lineTo(w * 0.80f, h * 0.56f)
        cubicTo(w * 0.80f, h * 0.74f, w * 0.65f, h * 0.84f, w * 0.50f, h * 0.90f)
        cubicTo(w * 0.35f, h * 0.84f, w * 0.20f, h * 0.74f, w * 0.20f, h * 0.56f)
        lineTo(w * 0.20f, h * 0.32f)
        close()
    }
    drawPath(shield, color, style = stroke)
    val check = Path().apply {
        moveTo(w * 0.36f, h * 0.56f)
        lineTo(w * 0.46f, h * 0.66f)
        lineTo(w * 0.65f, h * 0.46f)
    }
    drawPath(check, color, style = stroke)
    // Rays above
    drawLine(color, Offset(w * 0.50f, h * 0.06f), Offset(w * 0.50f, h * 0.13f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.27f, h * 0.13f), Offset(w * 0.33f, h * 0.19f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.73f, h * 0.13f), Offset(w * 0.67f, h * 0.19f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.drawGiftBox(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    // Lid
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.14f, h * 0.34f),
        size = Size(w * 0.72f, h * 0.16f),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = stroke
    )
    // Box body
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.20f, h * 0.50f),
        size = Size(w * 0.60f, h * 0.38f),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = stroke
    )
    // Vertical ribbon
    drawLine(color, Offset(w * 0.44f, h * 0.34f), Offset(w * 0.44f, h * 0.88f), strokeWidth = stroke.width)
    drawLine(color, Offset(w * 0.56f, h * 0.34f), Offset(w * 0.56f, h * 0.88f), strokeWidth = stroke.width)
    // Bow loops
    val bow = Path().apply {
        moveTo(w * 0.50f, h * 0.34f)
        cubicTo(w * 0.34f, h * 0.18f, w * 0.22f, h * 0.28f, w * 0.38f, h * 0.34f)
        moveTo(w * 0.50f, h * 0.34f)
        cubicTo(w * 0.66f, h * 0.18f, w * 0.78f, h * 0.28f, w * 0.62f, h * 0.34f)
    }
    drawPath(bow, color, style = stroke)
    drawSparkle(Offset(w * 0.50f, h * 0.12f), w * 0.07f, color, 2.dp.toPx())
}

private fun DrawScope.drawPaletteBrush(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val palette = Path().apply {
        moveTo(w * 0.50f, h * 0.22f)
        cubicTo(w * 0.24f, h * 0.22f, w * 0.14f, h * 0.42f, w * 0.16f, h * 0.62f)
        cubicTo(w * 0.18f, h * 0.82f, w * 0.36f, h * 0.88f, w * 0.50f, h * 0.84f)
        cubicTo(w * 0.58f, h * 0.81f, w * 0.54f, h * 0.70f, w * 0.64f, h * 0.68f)
        cubicTo(w * 0.76f, h * 0.66f, w * 0.84f, h * 0.58f, w * 0.82f, h * 0.44f)
        cubicTo(w * 0.80f, h * 0.29f, w * 0.66f, h * 0.22f, w * 0.50f, h * 0.22f)
    }
    drawPath(palette, color, style = stroke)
    // Paint dots
    drawCircle(color, radius = 3.5.dp.toPx(), center = Offset(w * 0.34f, h * 0.46f), style = stroke)
    drawCircle(color, radius = 3.5.dp.toPx(), center = Offset(w * 0.48f, h * 0.37f), style = stroke)
    drawCircle(color, radius = 3.5.dp.toPx(), center = Offset(w * 0.36f, h * 0.64f), style = stroke)
    // Diagonal brush
    drawLine(color, Offset(w * 0.86f, h * 0.20f), Offset(w * 0.58f, h * 0.60f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    drawSparkle(Offset(w * 0.24f, h * 0.20f), w * 0.06f, color, 1.8.dp.toPx())
}

private fun DrawScope.drawFoldedMapPin(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val mapPath = Path().apply {
        moveTo(w * 0.12f, h * 0.38f)
        lineTo(w * 0.38f, h * 0.28f)
        lineTo(w * 0.62f, h * 0.38f)
        lineTo(w * 0.88f, h * 0.28f)
        lineTo(w * 0.88f, h * 0.78f)
        lineTo(w * 0.62f, h * 0.88f)
        lineTo(w * 0.38f, h * 0.78f)
        lineTo(w * 0.12f, h * 0.88f)
        close()
    }
    drawPath(mapPath, color, style = stroke)
    drawLine(color, Offset(w * 0.38f, h * 0.28f), Offset(w * 0.38f, h * 0.78f), strokeWidth = stroke.width)
    drawLine(color, Offset(w * 0.62f, h * 0.38f), Offset(w * 0.62f, h * 0.88f), strokeWidth = stroke.width)
    // Location pin above right
    val pinCenter = Offset(w * 0.72f, h * 0.24f)
    drawCircle(color, radius = w * 0.11f, center = pinCenter, style = stroke)
    drawCircle(color, radius = 2.5.dp.toPx(), center = pinCenter)
}

private fun DrawScope.drawDiamondSparkle(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val outer = Path().apply {
        moveTo(w * 0.28f, h * 0.24f)
        lineTo(w * 0.72f, h * 0.24f)
        lineTo(w * 0.88f, h * 0.44f)
        lineTo(w * 0.50f, h * 0.88f)
        lineTo(w * 0.12f, h * 0.44f)
        close()
    }
    drawPath(outer, color, style = stroke)
    drawLine(color, Offset(w * 0.12f, h * 0.44f), Offset(w * 0.88f, h * 0.44f), strokeWidth = stroke.width)
    drawLine(color, Offset(w * 0.28f, h * 0.24f), Offset(w * 0.38f, h * 0.44f), strokeWidth = stroke.width)
    drawLine(color, Offset(w * 0.72f, h * 0.24f), Offset(w * 0.62f, h * 0.44f), strokeWidth = stroke.width)
    drawLine(color, Offset(w * 0.38f, h * 0.44f), Offset(w * 0.50f, h * 0.88f), strokeWidth = stroke.width)
    drawLine(color, Offset(w * 0.62f, h * 0.44f), Offset(w * 0.50f, h * 0.88f), strokeWidth = stroke.width)
    drawSparkle(Offset(w * 0.22f, h * 0.18f), w * 0.06f, color, 1.8.dp.toPx())
    drawSparkle(Offset(w * 0.80f, h * 0.72f), w * 0.06f, color, 1.8.dp.toPx())
}

private fun DrawScope.drawSwapCards(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.18f, h * 0.20f),
        size = Size(w * 0.36f, h * 0.46f),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = stroke
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.48f, h * 0.24f),
        size = Size(w * 0.36f, h * 0.46f),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = stroke
    )
    // Swap curved arrows below
    val swapPath = Path().apply {
        moveTo(w * 0.22f, h * 0.80f)
        cubicTo(w * 0.40f, h * 0.82f, w * 0.58f, h * 0.66f, w * 0.78f, h * 0.74f)
        moveTo(w * 0.78f, h * 0.82f)
        cubicTo(w * 0.60f, h * 0.82f, w * 0.42f, h * 0.66f, w * 0.22f, h * 0.74f)
    }
    drawPath(swapPath, color, style = stroke)
    drawSparkle(Offset(w * 0.50f, h * 0.14f), w * 0.06f, color, 1.8.dp.toPx())
}
