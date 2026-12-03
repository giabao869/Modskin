package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Shared dark/brand accent tokens
val NightCanvas = Color(0xFF101015)
val NightCanvasDeep = Color(0xFF0A0A0E)
val AuroraPurple = Color(0xFF2B1C3E)
val SurfaceElevated = Color(0xFF1A1B23)
val SurfaceCard = Color(0xFF1E1F28)
val SurfaceBorder = Color(0xFF2D2E3A)

val NavPillBackground = Color(0xFF1C1D24)
val NavPillBorder = Color(0xFF2B2C36)
val LimeVolt = Color(0xFFD9FA4D)
val OnLimeVolt = Color(0xFF121316)

val TextPrimary = Color(0xFFF6F7FB)
val TextSecondary = Color(0xFFB3B6C4)
val TextMuted = Color(0xFF7D8090)

val CircleActionBg = Color(0xFFF5F6FA)
val CircleActionIcon = Color(0xFF15161C)

// Category card saturated dark surfaces
val CardHeroIndigo = Color(0xFF25263B)
val CardHeroIndigoAccent = Color(0xFF333552)
val CardSafeGreen = Color(0xFF132D21)
val CardPackBrown = Color(0xFF392515)
val CardCreativePlum = Color(0xFF361727)
val CardMapCobalt = Color(0xFF152440)
val CardHdOlive = Color(0xFF2F3816)
val CardMixBronze = Color(0xFF362912)

val GoogleBlue = Color(0xFF4285F4)
val FacebookBlue = Color(0xFF1877F2)
val SuccessMint = Color(0xFF4ADE80)
val ErrorCoral = Color(0xFFFF6B6B)

@Immutable
data class ProModColors(
    val isDark: Boolean,
    val canvasStart: Color,
    val canvasMid: Color,
    val canvasEnd: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val surfaceBorder: Color,
    val navPillBackground: Color,
    val navPillBorder: Color,
    val accentFill: Color,
    val accentText: Color,
    val onAccent: Color,
    val bloomCore: Color,
    val bloomGlow: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val error: Color,
    val cardGradientBottom: Color
)

val DarkProModColors = ProModColors(
    isDark = true,
    canvasStart = Color(0xFF2B1C3E),
    canvasMid = Color(0xFF101015),
    canvasEnd = Color(0xFF0A0A0E),
    surfaceCard = Color(0xFF191A22),
    surfaceElevated = Color(0xFF22232E),
    surfaceBorder = Color(0xFF2F3140),
    navPillBackground = Color(0xFF171820),
    navPillBorder = Color(0xFF2B2D39),
    accentFill = Color(0xFFD9FA4D),
    accentText = Color(0xFFD9FA4D),
    onAccent = Color(0xFF121316),
    bloomCore = Color(0xFFD9FA4D),
    bloomGlow = Color(0xFFA3F738),
    textPrimary = Color(0xFFF6F7FB),
    textSecondary = Color(0xFFB3B6C4),
    textMuted = Color(0xFF7D8090),
    success = Color(0xFF4ADE80),
    error = Color(0xFFFF6B6B),
    cardGradientBottom = Color(0xFF14151C)
)

val LightProModColors = ProModColors(
    isDark = false,
    canvasStart = Color(0xFFE7ECFA),
    canvasMid = Color(0xFFF4F6FB),
    canvasEnd = Color(0xFFECEFF6),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1F4FA),
    surfaceBorder = Color(0xFFD8DFEE),
    navPillBackground = Color(0xFFFFFFFF),
    navPillBorder = Color(0xFFD7DEEE),
    accentFill = Color(0xFFC8F135),
    accentText = Color(0xFF487300),
    onAccent = Color(0xFF111408),
    bloomCore = Color(0xFF72B800),
    bloomGlow = Color(0xFFB5EC3B),
    textPrimary = Color(0xFF12141C),
    textSecondary = Color(0xFF4E5569),
    textMuted = Color(0xFF7A8299),
    success = Color(0xFF16A34A),
    error = Color(0xFFDC2626),
    cardGradientBottom = Color(0xFFFFFFFF)
)
