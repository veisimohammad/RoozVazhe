package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold)
)

// Roboto Flex is a single variable-font asset. Declare it once so Compose
// does not treat the same file as four unrelated static font faces.
val RobotoFlexFontFamily = FontFamily(
    Font(R.font.roboto_flex, FontWeight.Normal)
)

/**
 * Centralized English + Expressive emphasized text styles so no UI screen ever hardcodes sp sizes.
 * Persian styles strictly enforce letterSpacing = 0.sp.
 * English styles use Roboto Flex with Material 3 default letter spacing.
 */
@Immutable
data class RoozVazheExtendedTypography(
    // Vocabulary Word (default 45/52, weight 700, English tracking)
    val vocabWordDisplay: TextStyle,
    val vocabWordCard: TextStyle,
    val vocabWordCompact: TextStyle,
    val phonetic: TextStyle,
    val exampleEn: TextStyle,
    val exampleFa: TextStyle,
    // Material 3 Expressive emphasized variants (Persian, tracking 0.sp)
    val headlineEmphasized: TextStyle,
    val titleEmphasized: TextStyle,
    val labelEmphasized: TextStyle,
    val statNumber: TextStyle
)

fun buildAppTypography(globalScale: Float): Typography {
    val s = globalScale.coerceIn(0.8f, 1.5f)
    return Typography(
        displayLarge = TextStyle(
            fontFamily = RobotoFlexFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (45f * s).sp,
            lineHeight = (52f * s).sp,
            letterSpacing = 0.sp
        ),
        displayMedium = TextStyle(
            fontFamily = RobotoFlexFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (36f * s).sp,
            lineHeight = (44f * s).sp,
            letterSpacing = 0.sp
        ),
        displaySmall = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (32f * s).sp,
            lineHeight = (40f * s).sp,
            letterSpacing = 0.sp
        ),
        headlineLarge = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (28f * s).sp,
            lineHeight = (36f * s).sp,
            letterSpacing = 0.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (24f * s).sp,
            lineHeight = (32f * s).sp,
            letterSpacing = 0.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
            letterSpacing = 0.sp
        ),
        titleLarge = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * s).sp,
            lineHeight = (26f * s).sp,
            letterSpacing = 0.sp
        ),
        titleSmall = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (15f * s).sp,
            lineHeight = (23f * s).sp,
            letterSpacing = 0.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (16f * s).sp,
            lineHeight = (26f * s).sp,
            letterSpacing = 0.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * s).sp,
            lineHeight = (24f * s).sp,
            letterSpacing = 0.sp
        ),
        bodySmall = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = 0.sp
        ),
        labelLarge = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = 0.sp
        ),
        labelMedium = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (13f * s).sp,
            lineHeight = (19f * s).sp,
            letterSpacing = 0.sp
        ),
        labelSmall = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * s).sp,
            lineHeight = (18f * s).sp,
            letterSpacing = 0.sp
        )
    )
}

fun buildExtendedTypography(
    globalScale: Float,
    vocabScale: Float,
    exampleScale: Float = 1.0f
): RoozVazheExtendedTypography {
    val g = globalScale.coerceIn(0.8f, 1.5f)
    val v = (globalScale * vocabScale).coerceIn(0.7f, 1.85f)
    val e = (globalScale * exampleScale).coerceIn(0.7f, 1.85f)
    return RoozVazheExtendedTypography(
        vocabWordDisplay = TextStyle(
            fontFamily = RobotoFlexFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (45f * v).sp,
            lineHeight = (52f * v).sp,
            letterSpacing = (-0.25).sp // Material 3 displayLarge default tracking for English only
        ),
        vocabWordCard = TextStyle(
            fontFamily = RobotoFlexFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (24f * v).sp,
            lineHeight = (30f * v).sp,
            letterSpacing = 0.sp // Material 3 headlineSmall default tracking
        ),
        vocabWordCompact = TextStyle(
            fontFamily = RobotoFlexFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (18f * v).sp,
            lineHeight = (24f * v).sp,
            letterSpacing = 0.15.sp // Material 3 titleMedium default tracking
        ),
        phonetic = TextStyle(
            fontFamily = RobotoFlexFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * v).sp,
            lineHeight = (22f * v).sp,
            letterSpacing = 0.25.sp // Material 3 bodyMedium default tracking
        ),
        exampleEn = TextStyle(
            fontFamily = RobotoFlexFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (16f * e).sp,
            lineHeight = (26f * e).sp,
            letterSpacing = 0.5.sp // Material 3 bodyLarge default tracking for English only
        ),
        exampleFa = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * e).sp,
            lineHeight = (24f * e).sp,
            letterSpacing = 0.sp // Persian strictly 0 tracking
        ),
        headlineEmphasized = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * g).sp,
            lineHeight = (36f * g).sp,
            letterSpacing = 0.sp
        ),
        titleEmphasized = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * g).sp,
            lineHeight = (28f * g).sp,
            letterSpacing = 0.sp
        ),
        labelEmphasized = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * g).sp,
            lineHeight = (20f * g).sp,
            letterSpacing = 0.sp
        ),
        statNumber = TextStyle(
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * g).sp,
            lineHeight = (34f * g).sp,
            letterSpacing = 0.sp
        )
    )
}

val LocalExtendedTypography = staticCompositionLocalOf {
    buildExtendedTypography(globalScale = 1.0f, vocabScale = 1.0f, exampleScale = 1.0f)
}
