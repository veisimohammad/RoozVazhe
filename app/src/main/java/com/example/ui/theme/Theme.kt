package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences

object RoozDimens {
    val xs = 4.dp
    val sm = 8.dp
    val cardGap = 12.dp
    val screenMargin = 16.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val minTouch = 48.dp
}

val RoozShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RoozVazheTheme(
    preferences: UserPreferences,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val baseScheme = if (preferences.dynamicColorEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        paletteColorScheme(preferences.colorTheme, useDark)
    }

    val finalScheme = if (preferences.themeMode == ThemeMode.AMOLED) {
        baseScheme.toAmoledBlack()
    } else {
        baseScheme
    }

    val typography = buildAppTypography(preferences.globalTextScale)
    val extendedTypography = buildExtendedTypography(
        globalScale = preferences.globalTextScale,
        vocabScale = preferences.vocabTextScale,
        exampleScale = preferences.exampleTextScale
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalExtendedTypography provides extendedTypography
    ) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = typography,
            shapes = RoozShapes,
            content = content
        )
    }
}
