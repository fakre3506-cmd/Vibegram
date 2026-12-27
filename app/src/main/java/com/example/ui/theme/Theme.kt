package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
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

private val VeloDarkColorScheme = darkColorScheme(
    primary = VeloCoralLight,
    onPrimary = Color(0xFF1A0705),
    primaryContainer = VeloCoralDarkContainer,
    onPrimaryContainer = Color(0xFFFFDAD4),
    secondary = VeloTealLight,
    onSecondary = Color(0xFF031F1E),
    secondaryContainer = VeloTealDarkContainer,
    onSecondaryContainer = Color(0xFFB4F7EE),
    tertiary = VeloAmberLight,
    onTertiary = Color(0xFF261800),
    tertiaryContainer = VeloAmberDarkContainer,
    onTertiaryContainer = Color(0xFFFFE4A8),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainer = DarkSurface,
    surfaceContainerLow = Color(0xFF101217),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StatusDangerDark,
    onError = Color(0xFF290000),
)

private val VeloLightColorScheme = lightColorScheme(
    primary = VeloCoral,
    onPrimary = Color.White,
    primaryContainer = VeloCoralSoft,
    onPrimaryContainer = Color(0xFF4A0D07),
    secondary = VeloTeal,
    onSecondary = Color.White,
    secondaryContainer = VeloTealSoft,
    onSecondaryContainer = Color(0xFF003737),
    tertiary = VeloAmber,
    onTertiary = Color(0xFF261800),
    tertiaryContainer = VeloAmberSoft,
    onTertiaryContainer = Color(0xFF4A2E00),
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkSecondary,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainer = Color(0xFFF6F4F0),
    surfaceContainerLow = LightSurface,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusDanger,
    onError = Color.White,
)

val VeloShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VeloTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) VeloDarkColorScheme else VeloLightColorScheme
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
        typography = VeloTypography,
        shapes = VeloShapes,
        content = content,
    )
}
