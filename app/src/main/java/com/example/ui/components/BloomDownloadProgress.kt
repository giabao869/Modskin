package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DownloadState
import com.example.ui.theme.ProModTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BloomDownloadProgressCard(
    downloadState: DownloadState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val targetFraction = when (downloadState) {
        is DownloadState.Resolving -> 0.04f
        is DownloadState.Downloading -> {
            if (downloadState.progressPercent >= 0) {
                (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
            } else {
                0.35f
            }
        }
        is DownloadState.Completed -> 1f
        else -> 0f
    }
    val targetPercent = when (downloadState) {
        is DownloadState.Resolving -> 0
        is DownloadState.Downloading -> downloadState.progressPercent.coerceIn(0, 100)
        is DownloadState.Completed -> 100
        else -> 0
    }

    val smoothFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "bloom_fraction"
    )
    val smoothPercent by animateIntAsState(
        targetValue = targetPercent,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "bloom_percent"
    )

    val infinite = rememberInfiniteTransition(label = "bloom_infinite")
    val pulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bloom_pulse"
    )
    val shimmerSweep by infinite.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bloom_shimmer"
    )
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bloom_orbit_angle"
    )

    val isIndeterminate = downloadState is DownloadState.Resolving ||
        (downloadState is DownloadState.Downloading && downloadState.progressPercent < 0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceElevated)
            .shimmerBorder(
                colors = listOf(
                    colors.surfaceBorder,
                    colors.bloomCore.copy(alpha = 0.75f * pulse),
                    colors.bloomGlow.copy(alpha = 0.85f),
                    colors.surfaceBorder
                ),
                strokeWidth = 1.2.dp,
                cornerRadius = 22.dp,
                durationMillis = 2200
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Circular 0-100% Bloom Ring with counter-rotating orbital dashed halo
            Box(
                modifier = Modifier.size(88.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerOrbitRadius = (size.minDimension / 2f) - 3.dp.toPx()
                    val radius = (size.minDimension / 2f) - 11.dp.toPx()
                    val strokePx = 7.dp.toPx()

                    // Soft radial bloom halo behind ring
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.bloomGlow.copy(alpha = 0.28f * pulse),
                                colors.bloomCore.copy(alpha = 0.12f * pulse),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.65f
                        ),
                        center = center,
                        radius = size.minDimension * 0.65f
                    )

                    // Outer dashed orbital arc rotating counter-clockwise
                    drawArc(
                        color = colors.bloomGlow.copy(alpha = 0.42f * pulse),
                        startAngle = -orbitAngle,
                        sweepAngle = 260f,
                        useCenter = false,
                        topLeft = Offset(center.x - outerOrbitRadius, center.y - outerOrbitRadius),
                        size = Size(outerOrbitRadius * 2f, outerOrbitRadius * 2f),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )
                    )

                    // Track circle
                    drawCircle(
                        color = colors.surfaceBorder.copy(alpha = 0.65f),
                        radius = radius,
                        style = Stroke(width = strokePx)
                    )

                    val startAngle = -90f
                    val sweep = if (isIndeterminate) {
                        110f
                    } else {
                        (360f * smoothFraction).coerceIn(2f, 360f)
                    }
                    val activeStart = if (isIndeterminate) {
                        startAngle + orbitAngle
                    } else {
                        startAngle
                    }

                    // Outer bloom blur stroke
                    drawArc(
                        color = colors.bloomGlow.copy(alpha = 0.40f * pulse),
                        startAngle = activeStart,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = strokePx + 6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Main gradient arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                colors.bloomCore,
                                colors.bloomGlow,
                                colors.accentFill,
                                colors.bloomCore
                            ),
                            center = center
                        ),
                        startAngle = activeStart,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Leading bloom orb on tip + trailing sparkle particle
                    val tipDeg = (activeStart + sweep) * (PI / 180.0)
                    val tip = Offset(
                        x = center.x + (cos(tipDeg) * radius).toFloat(),
                        y = center.y + (sin(tipDeg) * radius).toFloat()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.95f),
                                colors.bloomGlow.copy(alpha = 0.78f),
                                Color.Transparent
                            ),
                            center = tip,
                            radius = 13.dp.toPx() * pulse
                        ),
                        center = tip,
                        radius = 13.dp.toPx() * pulse
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.4.dp.toPx(),
                        center = tip
                    )

                    val orbitSparkDeg = (orbitAngle * 1.4f) * (PI / 180.0)
                    val orbitSpark = Offset(
                        x = center.x + (cos(orbitSparkDeg) * outerOrbitRadius).toFloat(),
                        y = center.y + (sin(orbitSparkDeg) * outerOrbitRadius).toFloat()
                    )
                    drawCircle(
                        color = colors.bloomGlow.copy(alpha = 0.85f),
                        radius = 2.2.dp.toPx(),
                        center = orbitSpark
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isIndeterminate) "..." else "$smoothPercent%",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.accentText,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PulsingStatusBeacon(
                        color = colors.bloomCore,
                        active = true,
                        size = 7.dp
                    )
                    Text(
                        text = when (downloadState) {
                            is DownloadState.Resolving -> "Đang lấy link trực tiếp..."
                            is DownloadState.Downloading -> "Đang tải chạy ngầm"
                            is DownloadState.Completed -> "Hoàn tất 100%"
                            else -> "Sẵn sàng"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentText,
                        fontWeight = FontWeight.Bold
                    )
                }

                val fileLabel = when (downloadState) {
                    is DownloadState.Resolving -> downloadState.fileName
                    is DownloadState.Downloading -> downloadState.fileName
                    is DownloadState.Completed -> downloadState.fileName
                    else -> ""
                }
                if (fileLabel.isNotBlank()) {
                    Text(
                        text = fileLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (downloadState is DownloadState.Downloading) {
                    val dl = formatTransferBytes(downloadState.downloadedBytes)
                    val total = if (downloadState.totalBytes > 0L) {
                        formatTransferBytes(downloadState.totalBytes)
                    } else {
                        "..."
                    }
                    val speedText = if (downloadState.speedBytesPerSec > 0L) {
                        " • ${formatTransferBytes(downloadState.speedBytesPerSec)}/s"
                    } else {
                        ""
                    }
                    Text(
                        text = "$dl / $total$speedText",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                } else {
                    Text(
                        text = "Bạn có thể thoát sheet hoặc chuyển tab khác, app vẫn tải ngầm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        // Linear Bloom Progress Bar with specular shine sweep
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
        ) {
            val barH = 8.dp.toPx()
            val yTop = (size.height - barH) / 2f
            val corner = CornerRadius(barH / 2f, barH / 2f)

            drawRoundRect(
                color = colors.surfaceBorder,
                topLeft = Offset(0f, yTop),
                size = Size(size.width, barH),
                cornerRadius = corner
            )

            val fillWidth = if (isIndeterminate) {
                (size.width * 0.36f)
            } else {
                (size.width * smoothFraction).coerceIn(barH, size.width)
            }
            val startX = if (isIndeterminate) {
                ((shimmerSweep.coerceIn(0f, 1f)) * (size.width - fillWidth)).coerceAtLeast(0f)
            } else {
                0f
            }

            // Bloom aura beneath filled bar
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        colors.bloomCore.copy(alpha = 0.28f * pulse),
                        colors.bloomGlow.copy(alpha = 0.50f * pulse)
                    ),
                    startX = startX,
                    endX = startX + fillWidth
                ),
                topLeft = Offset(startX, yTop - 3.5.dp.toPx()),
                size = Size(fillWidth, barH + 7.dp.toPx()),
                cornerRadius = CornerRadius(barH, barH)
            )

            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(colors.bloomCore, colors.bloomGlow, colors.accentFill),
                    startX = startX,
                    endX = startX + fillWidth
                ),
                topLeft = Offset(startX, yTop),
                size = Size(fillWidth, barH),
                cornerRadius = corner
            )

            // Specular highlight sweeping across filled bar
            if (fillWidth > 24.dp.toPx()) {
                val shineW = (fillWidth * 0.35f).coerceAtMost(72.dp.toPx())
                val shineX = startX + ((shimmerSweep.coerceIn(0f, 1f)) * (fillWidth - shineW)).coerceAtLeast(0f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        startX = shineX,
                        endX = shineX + shineW
                    ),
                    topLeft = Offset(shineX, yTop),
                    size = Size(shineW, barH),
                    cornerRadius = corner
                )
            }

            val tipOffset = Offset((startX + fillWidth).coerceIn(0f, size.width), size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        colors.bloomGlow.copy(alpha = 0.7f),
                        Color.Transparent
                    ),
                    center = tipOffset,
                    radius = 11.dp.toPx() * pulse
                ),
                center = tipOffset,
                radius = 11.dp.toPx() * pulse
            )
        }

        if (downloadState is DownloadState.Downloading || downloadState is DownloadState.Resolving) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCancel) {
                    Text(
                        text = "Hủy tải ngầm",
                        color = colors.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingBackgroundDownloadBanner(
    downloadState: DownloadState,
    onTapBanner: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val targetFraction = when (downloadState) {
        is DownloadState.Downloading -> if (downloadState.progressPercent >= 0) {
            (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
        } else {
            0.35f
        }
        is DownloadState.Resolving -> 0.08f
        else -> 0f
    }
    val smoothFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "mini_bloom_frac"
    )
    val infinite = rememberInfiniteTransition(label = "mini_bloom_inf")
    val pulse by infinite.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mini_bloom_pulse"
    )

    val fileName = when (downloadState) {
        is DownloadState.Downloading -> downloadState.fileName
        is DownloadState.Resolving -> downloadState.fileName
        else -> ""
    }
    val pct = when (downloadState) {
        is DownloadState.Downloading -> if (downloadState.progressPercent >= 0) {
            "${downloadState.progressPercent}%"
        } else {
            "..."
        }
        else -> "..."
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceCard.copy(alpha = 0.96f))
            .shimmerBorder(
                colors = listOf(
                    colors.surfaceBorder,
                    colors.bloomCore.copy(alpha = 0.8f),
                    colors.surfaceBorder
                ),
                strokeWidth = 1.2.dp,
                cornerRadius = 20.dp,
                durationMillis = 2000
            )
            .bouncyClickable(pressedScale = 0.98f, onClick = onTapBanner)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(38.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = (size.minDimension / 2f) - 4.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.bloomGlow.copy(alpha = 0.30f * pulse), Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.62f
                    )
                )
                drawCircle(
                    color = colors.surfaceBorder,
                    radius = radius,
                    style = Stroke(width = 3.5.dp.toPx())
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(colors.bloomCore, colors.bloomGlow, colors.bloomCore),
                        center = center
                    ),
                    startAngle = -90f,
                    sweepAngle = (360f * smoothFraction).coerceIn(8f, 360f),
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = pct,
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentText,
                fontWeight = FontWeight.Bold
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Đang tải ngầm: ${fileName.ifBlank { "tệp mod" }}",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (downloadState is DownloadState.Downloading) {
                val speed = if (downloadState.speedBytesPerSec > 0L) {
                    " • ${formatTransferBytes(downloadState.speedBytesPerSec)}/s"
                } else {
                    ""
                }
                Text(
                    text = "${formatTransferBytes(downloadState.downloadedBytes)}$speed",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            } else {
                Text(
                    text = "Đang lấy liên kết...",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Hủy tải",
                tint = colors.error,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

fun formatTransferBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

@Composable
fun BloomInstallingCard(
    targetTitle: String,
    executionBadge: String,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val infinite = rememberInfiniteTransition(label = "bloom_install_inf")
    val pulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bloom_install_pulse"
    )
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bloom_install_sweep"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceCard)
            .shimmerBorder(
                colors = listOf(
                    colors.surfaceBorder,
                    colors.bloomCore,
                    colors.bloomGlow,
                    colors.surfaceBorder
                ),
                strokeWidth = 1.5.dp,
                cornerRadius = 22.dp,
                durationMillis = 1900
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(50.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = (size.minDimension / 2f) - 5.dp.toPx()
                    val innerRadius = radius - 6.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.bloomGlow.copy(alpha = 0.34f * pulse), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.68f
                        )
                    )
                    drawCircle(
                        color = colors.surfaceBorder,
                        radius = radius,
                        style = Stroke(width = 4.dp.toPx())
                    )
                    drawArc(
                        color = colors.bloomCore,
                        startAngle = -90f + sweep * 360f,
                        sweepAngle = 125f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Inner counter-rotating arc
                    drawArc(
                        color = colors.bloomGlow.copy(alpha = 0.78f),
                        startAngle = 90f - sweep * 360f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                        size = Size(innerRadius * 2f, innerRadius * 2f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PulsingStatusBeacon(
                        color = colors.bloomCore,
                        active = true,
                        size = 7.dp
                    )
                    Text(
                        text = "Đang tự động cài vào Liên Quân ($executionBadge)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentText,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = targetTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val barH = 6.dp.toPx()
            val yTop = (size.height - barH) / 2f
            drawRoundRect(
                color = colors.surfaceBorder,
                topLeft = Offset(0f, yTop),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )
            val segW = size.width * 0.42f
            val startX = (sweep * (size.width - segW)).coerceAtLeast(0f)
            // Bloom shadow under sliding beam
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, colors.bloomGlow.copy(alpha = 0.5f * pulse), Color.Transparent),
                    startX = startX,
                    endX = startX + segW
                ),
                topLeft = Offset(startX, yTop - 2.dp.toPx()),
                size = Size(segW, barH + 4.dp.toPx()),
                cornerRadius = CornerRadius(barH, barH)
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(colors.bloomCore, colors.bloomGlow, colors.accentFill),
                    startX = startX,
                    endX = startX + segW
                ),
                topLeft = Offset(startX, yTop),
                size = Size(segW, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )
        }
    }
}

@Composable
fun InlineDownloadErrorCard(
    error: DownloadState.Error,
    onRetryDirect: () -> Unit,
    onOpenWebVerify: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.error.copy(alpha = 0.12f))
            .border(1.dp, colors.error.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (error.needsBrowserVerification) {
                    "MediaFire cần xác minh nhanh"
                } else {
                    "Tải xuống chưa hoàn tất"
                },
                style = MaterialTheme.typography.labelLarge,
                color = colors.error,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = error.message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onRetryDirect,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(42.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentFill,
                    contentColor = colors.onAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Thử tải lại", fontWeight = FontWeight.Bold)
            }
            if (onOpenWebVerify != null) {
                OutlinedButton(
                    onClick = onOpenWebVerify,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(42.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = colors.accentText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (error.needsBrowserVerification) "Xác minh Web" else "WebView",
                        color = colors.accentText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
