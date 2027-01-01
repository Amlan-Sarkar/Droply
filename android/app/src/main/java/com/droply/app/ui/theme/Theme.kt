package com.droply.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.droply.app.data.DroplyThemeMode

private val LocalDroplyPalette = staticCompositionLocalOf { MidnightPalette }

object DroplyTheme {
    val colors: DroplyPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalDroplyPalette.current
}

fun paletteForTheme(themeMode: DroplyThemeMode): DroplyPalette = when (themeMode) {
    DroplyThemeMode.MIDNIGHT -> MidnightPalette
    DroplyThemeMode.OLED -> OledPalette
    DroplyThemeMode.CYBERPUNK -> CyberpunkPalette
}

@Composable
fun DroplyAppTheme(
    themeMode: DroplyThemeMode = DroplyThemeMode.MIDNIGHT,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(themeMode)

    val colorScheme = darkColorScheme(
        primary = palette.accentPrimary,
        onPrimary = Color.White,
        primaryContainer = palette.accentContainer,
        onPrimaryContainer = palette.accentLight,
        secondary = palette.accentSecondary,
        onSecondary = Color.White,
        secondaryContainer = palette.accentSecondaryContainer,
        onSecondaryContainer = palette.accentSecondaryLight,
        tertiary = palette.accentLight,
        onTertiary = palette.bgDark,
        background = palette.bgDark,
        onBackground = palette.textPrimary,
        surface = palette.surfaceDark,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceCard,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.borderSubtle,
        outlineVariant = palette.borderMedium,
        error = palette.statusError,
        onError = Color.White
    )

    CompositionLocalProvider(LocalDroplyPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
