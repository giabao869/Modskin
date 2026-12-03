package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalProModColors = staticCompositionLocalOf { DarkProModColors }

object ProModTheme {
    val colors: ProModColors
        @Composable
        @ReadOnlyComposable
        get() = LocalProModColors.current
}

private val ProModDarkColorScheme = darkColorScheme(
    primary = DarkProModColors.accentFill,
    onPrimary = DarkProModColors.onAccent,
    primaryContainer = CardHeroIndigo,
    onPrimaryContainer = DarkProModColors.textPrimary,
    secondary = AuroraPurple,
    onSecondary = DarkProModColors.textPrimary,
    secondaryContainer = DarkProModColors.surfaceElevated,
    onSecondaryContainer = DarkProModColors.textPrimary,
    tertiary = DarkProModColors.success,
    onTertiary = DarkProModColors.onAccent,
    background = DarkProModColors.canvasMid,
    onBackground = DarkProModColors.textPrimary,
    surface = DarkProModColors.surfaceCard,
    onSurface = DarkProModColors.textPrimary,
    surfaceVariant = DarkProModColors.surfaceElevated,
    onSurfaceVariant = DarkProModColors.textSecondary,
    outline = DarkProModColors.surfaceBorder,
    error = DarkProModColors.error,
    onError = DarkProModColors.onAccent
)

private val ProModLightColorScheme = lightColorScheme(
    primary = LightProModColors.accentText,
    onPrimary = Color.White,
    primaryContainer = LightProModColors.accentFill,
    onPrimaryContainer = LightProModColors.onAccent,
    secondary = ColorTokens.LightSecondary,
    onSecondary = LightProModColors.textPrimary,
    secondaryContainer = LightProModColors.surfaceElevated,
    onSecondaryContainer = LightProModColors.textPrimary,
    tertiary = LightProModColors.success,
    onTertiary = Color.White,
    background = LightProModColors.canvasMid,
    onBackground = LightProModColors.textPrimary,
    surface = LightProModColors.surfaceCard,
    onSurface = LightProModColors.textPrimary,
    surfaceVariant = LightProModColors.surfaceElevated,
    onSurfaceVariant = LightProModColors.textSecondary,
    outline = LightProModColors.surfaceBorder,
    error = LightProModColors.error,
    onError = Color.White
)

private object ColorTokens {
    val LightSecondary = Color(0xFFE3E8F6)
}

private val ProModShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
private fun animatedThemeColor(target: Color, key: String): Color {
    val state by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = key
    )
    return state
}

@Composable
fun ProModSkinTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val target = if (darkTheme) DarkProModColors else LightProModColors
    val colors = ProModColors(
        isDark = darkTheme,
        canvasStart = animatedThemeColor(target.canvasStart, "canvasStart"),
        canvasMid = animatedThemeColor(target.canvasMid, "canvasMid"),
        canvasEnd = animatedThemeColor(target.canvasEnd, "canvasEnd"),
        surfaceCard = animatedThemeColor(target.surfaceCard, "surfaceCard"),
        surfaceElevated = animatedThemeColor(target.surfaceElevated, "surfaceElevated"),
        surfaceBorder = animatedThemeColor(target.surfaceBorder, "surfaceBorder"),
        navPillBackground = animatedThemeColor(target.navPillBackground, "navPillBg"),
        navPillBorder = animatedThemeColor(target.navPillBorder, "navPillBorder"),
        accentFill = animatedThemeColor(target.accentFill, "accentFill"),
        accentText = animatedThemeColor(target.accentText, "accentText"),
        onAccent = animatedThemeColor(target.onAccent, "onAccent"),
        bloomCore = animatedThemeColor(target.bloomCore, "bloomCore"),
        bloomGlow = animatedThemeColor(target.bloomGlow, "bloomGlow"),
        textPrimary = animatedThemeColor(target.textPrimary, "textPrimary"),
        textSecondary = animatedThemeColor(target.textSecondary, "textSecondary"),
        textMuted = animatedThemeColor(target.textMuted, "textMuted"),
        success = animatedThemeColor(target.success, "success"),
        error = animatedThemeColor(target.error, "error"),
        cardGradientBottom = animatedThemeColor(target.cardGradientBottom, "cardGradientBottom")
    )
    val colorScheme = if (darkTheme) ProModDarkColorScheme else ProModLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalProModColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ProModTypography,
            shapes = ProModShapes,
            content = content
        )
    }
}
