package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val NexoraDarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = Color.White,
    primaryContainer = NeonPurpleContainer,
    onPrimaryContainer = NeonPurpleLight,
    secondary = CyberBlue,
    onSecondary = Color(0xFF001F28),
    secondaryContainer = CyberBlueContainer,
    onSecondaryContainer = CyberBlueLight,
    tertiary = ElectricCobalt,
    onTertiary = Color.White,
    tertiaryContainer = ElectricCobaltContainer,
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = NexoraObsidian,
    onBackground = DarkTextPrimary,
    surface = NexoraDeepSpace,
    onSurface = DarkTextPrimary,
    surfaceVariant = NexoraGlassSurface,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLow = NexoraDeepSpace,
    surfaceContainer = NexoraGlassSurface,
    surfaceContainerHigh = NexoraSurfaceHigh,
    outline = NexoraBorderDark,
    error = NexoraError,
    onError = Color.White
)

private val NexoraLightColorScheme = lightColorScheme(
    primary = NeonPurpleDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = CyberBlueDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF2563EB),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDBEAFE),
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = LightMistBackground,
    onBackground = LightTextPrimary,
    surface = LightCardSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLow = LightMistBackground,
    surfaceContainer = LightCardSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = LightBorder,
    error = Color(0xFFDC2626),
    onError = Color.White
)

val NexoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexoraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NexoraDarkColorScheme else NexoraLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexoraTypography,
        shapes = NexoraShapes,
        content = content
    )
}
