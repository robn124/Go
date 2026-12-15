package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val DarkColorScheme = darkColorScheme(
    primary = LuminousAmber,
    onPrimary = Color(0xFF241400),
    primaryContainer = DarkAmberContainer,
    onPrimaryContainer = DarkAmberOnContainer,
    secondary = TerracottaSoft,
    onSecondary = Color(0xFF3E1603),
    secondaryContainer = DarkStudioSurfaceAlt,
    onSecondaryContainer = DarkCreamInk,
    background = DarkStudioBg,
    onBackground = DarkCreamInk,
    surface = DarkStudioSurface,
    onSurface = DarkCreamInk,
    surfaceVariant = DarkStudioSurfaceAlt,
    onSurfaceVariant = DarkTaupeInk,
    outline = DarkStudioOutline,
    outlineVariant = DarkStudioOutline,
    error = DarkError,
    errorContainer = DarkErrorBg,
    onErrorContainer = DarkError,
)

private val LightColorScheme = lightColorScheme(
    primary = DeepAmber,
    onPrimary = Color.White,
    primaryContainer = HoneyGlow,
    onPrimaryContainer = HoneyDark,
    secondary = WarmTerracotta,
    onSecondary = Color.White,
    secondaryContainer = SandTint,
    onSecondaryContainer = EspressoInk,
    background = WarmCream,
    onBackground = EspressoInk,
    surface = PaperWhite,
    onSurface = EspressoInk,
    surfaceVariant = SandTint,
    onSurfaceVariant = WarmTaupe,
    outline = SandOutline,
    outlineVariant = SandCard,
    error = StudioError,
    errorContainer = StudioErrorBg,
    onErrorContainer = StudioError,
)

@Composable
fun SawtTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SawtTypography,
            content = content,
        )
    }
}
