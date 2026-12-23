package com.silentbreath.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = TealFixedDim,
    onPrimary = SlateDark,
    primaryContainer = TealDark,
    onPrimaryContainer = TealFixed,
    secondary = AmberContainer,
    onSecondary = SlateDark,
    background = SlateDark,
    surface = Color(0xFF1E293B),
    onBackground = SurfaceWhite,
    onSurface = SurfaceWhite
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = SurfaceWhite,
    primaryContainer = TealLight,
    onPrimaryContainer = TealDark,
    secondary = AmberSecondary,
    onSecondary = SurfaceWhite,
    background = BackgroundSerene,
    surface = SurfaceWhite,
    onBackground = SlateDark,
    onSurface = SlateDark,
    surfaceVariant = SurfaceContainerLow,
    onSurfaceVariant = SlateMedium,
    outline = SlateLight,
    outlineVariant = SlateExtraLight
)

@Composable
fun SilentBreathTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
