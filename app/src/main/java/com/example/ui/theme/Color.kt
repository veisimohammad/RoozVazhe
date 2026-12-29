package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.data.model.AppColorTheme

/**
 * Learna-inspired palette for RoozVazhe.
 * The palette borrows the reference app's vivid blue, airy blue surfaces,
 * cyan and green learning accents while retaining an original Material 3 system.
 */

private val LearnaLight = lightColorScheme(
    primary = Color(0xFF3478E8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E9FF),
    onPrimaryContainer = Color(0xFF082D63),
    secondary = Color(0xFF168EAE),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC9F0FA),
    onSecondaryContainer = Color(0xFF003544),
    tertiary = Color(0xFF20A94F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBDF3C9),
    onTertiaryContainer = Color(0xFF073B19),
    background = Color(0xFFF7FAFF),
    onBackground = Color(0xFF101B2D),
    surface = Color(0xFFF7FAFF),
    onSurface = Color(0xFF101B2D),
    surfaceVariant = Color(0xFFE5F0FB),
    onSurfaceVariant = Color(0xFF3D526B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F6FF),
    surfaceContainer = Color(0xFFEAF2FC),
    surfaceContainerHigh = Color(0xFFE2EDFA),
    surfaceContainerHighest = Color(0xFFD9E7F7),
    outline = Color(0xFF71849C),
    outlineVariant = Color(0xFFC5D5E8),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val LearnaDark = darkColorScheme(
    primary = Color(0xFF9CC4FF),
    onPrimary = Color(0xFF073477),
    primaryContainer = Color(0xFF174B9A),
    onPrimaryContainer = Color(0xFFD8E9FF),
    secondary = Color(0xFF75D6EE),
    onSecondary = Color(0xFF003544),
    secondaryContainer = Color(0xFF07566C),
    onSecondaryContainer = Color(0xFFC9F0FA),
    tertiary = Color(0xFF83E69B),
    onTertiary = Color(0xFF003916),
    tertiaryContainer = Color(0xFF075226),
    onTertiaryContainer = Color(0xFFBDF3C9),
    background = Color(0xFF0B1424),
    onBackground = Color(0xFFE5EEFC),
    surface = Color(0xFF0B1424),
    onSurface = Color(0xFFE5EEFC),
    surfaceVariant = Color(0xFF293B53),
    onSurfaceVariant = Color(0xFFC0D0E5),
    surfaceContainerLowest = Color(0xFF070E1A),
    surfaceContainerLow = Color(0xFF111D30),
    surfaceContainer = Color(0xFF17243A),
    surfaceContainerHigh = Color(0xFF202F47),
    surfaceContainerHighest = Color(0xFF2A3A54),
    outline = Color(0xFF8A9DB7),
    outlineVariant = Color(0xFF3D506A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

/**
 * The legacy theme parameter is retained so existing stored preferences and
 * call sites remain backward compatible. All legacy selections now resolve
 * to the single Learna-inspired brand palette.
 */
fun paletteColorScheme(
    @Suppress("UNUSED_PARAMETER") theme: AppColorTheme,
    dark: Boolean
): ColorScheme = if (dark) LearnaDark else LearnaLight

fun swatchColor(@Suppress("UNUSED_PARAMETER") theme: AppColorTheme): Color =
    Color(0xFF3478E8)

fun ColorScheme.toAmoledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080D16),
    surfaceContainer = Color(0xFF101827),
    surfaceContainerHigh = Color(0xFF192438),
    surfaceContainerHighest = Color(0xFF23314A),
    outlineVariant = Color(0xFF34445D)
)

object CefrColors {
    val a1 = Color(0xFF3478E8)
    val a2 = Color(0xFF168EAE)
    val b1 = Color(0xFF20A94F)
    val b2 = Color(0xFF174B9A)
    val streak = Color(0xFFE69A2D)
    val success = Color(0xFF20A94F)
    val error = Color(0xFFDC4545)
}
