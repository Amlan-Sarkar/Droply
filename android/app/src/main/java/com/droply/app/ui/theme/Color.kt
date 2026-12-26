package com.droply.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class DroplyPalette(
    val bgDark: Color,
    val surfaceDark: Color,
    val surfaceCard: Color,
    val surfaceInput: Color,
    val borderSubtle: Color,
    val borderMedium: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentContainer: Color,
    val accentLight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val statusSuccess: Color = Color(0xFF10B981),
    val statusSuccessContainer: Color = Color(0xFF0D281E),
    val statusWarning: Color = Color(0xFFF59E0B),
    val statusWarningContainer: Color = Color(0xFF2D2012),
    val statusError: Color = Color(0xFFEF4444),
    val statusErrorContainer: Color = Color(0xFF2D1214)
)

val MidnightPalette = DroplyPalette(
    bgDark = Color(0xFF0A0D14),
    surfaceDark = Color(0xFF121622),
    surfaceCard = Color(0xFF181D2D),
    surfaceInput = Color(0xFF0D111A),
    borderSubtle = Color(0xFF262D40),
    borderMedium = Color(0xFF343D56),
    accentPrimary = Color(0xFF6366F1),
    accentSecondary = Color(0xFFA855F7),
    accentContainer = Color(0xFF1E2242),
    accentLight = Color(0xFFA5B4FC),
    textPrimary = Color(0xFFF4F4F5),
    textSecondary = Color(0xFFA1A1AA),
    textTertiary = Color(0xFF71717A)
)

val OledPalette = DroplyPalette(
    bgDark = Color(0xFF000000),
    surfaceDark = Color(0xFF090B10),
    surfaceCard = Color(0xFF11141E),
    surfaceInput = Color(0xFF05070B),
    borderSubtle = Color(0xFF1F2433),
    borderMedium = Color(0xFF2C3347),
    accentPrimary = Color(0xFF6366F1),
    accentSecondary = Color(0xFF818CF8),
    accentContainer = Color(0xFF171A33),
    accentLight = Color(0xFFA5B4FC),
    textPrimary = Color(0xFFFAFAFA),
    textSecondary = Color(0xFFA1A1AA),
    textTertiary = Color(0xFF71717A)
)

val CyberpunkPalette = DroplyPalette(
    bgDark = Color(0xFF060A12),
    surfaceDark = Color(0xFF0D1320),
    surfaceCard = Color(0xFF131B2E),
    surfaceInput = Color(0xFF080D17),
    borderSubtle = Color(0xFF1B2B44),
    borderMedium = Color(0xFF273D5E),
    accentPrimary = Color(0xFF06B6D4),
    accentSecondary = Color(0xFFEC4899),
    accentContainer = Color(0xFF0E2C3B),
    accentLight = Color(0xFF67E8F9),
    textPrimary = Color(0xFFF0F9FF),
    textSecondary = Color(0xFF94A3B8),
    textTertiary = Color(0xFF64748B)
)
