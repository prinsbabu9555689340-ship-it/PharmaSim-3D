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

private val LightColorScheme = lightColorScheme(
    primary = LabTealPrimary,
    onPrimary = Color.White,
    primaryContainer = LabTealContainer,
    onPrimaryContainer = LabTealOnContainer,
    secondary = LabEmerald,
    onSecondary = Color.White,
    secondaryContainer = LabEmeraldSoft,
    onSecondaryContainer = LabEmeraldDark,
    tertiary = LabAmber,
    onTertiary = Color.White,
    tertiaryContainer = LabAmberSoft,
    onTertiaryContainer = LabAmberDark,
    error = LabCrimson,
    onError = Color.White,
    errorContainer = LabCrimsonSoft,
    onErrorContainer = LabCrimsonDark,
    background = LabSlateBg,
    onBackground = LabOnSurfaceLight,
    surface = LabSurfaceLight,
    onSurface = LabOnSurfaceLight,
    surfaceVariant = LabSurfaceVariantLight,
    onSurfaceVariant = LabOnSurfaceMutedLight,
    outline = LabOutlineLight,
    outlineVariant = LabSurfaceVariantLight
)

private val DarkColorScheme = darkColorScheme(
    primary = LabTealLight,
    onPrimary = Color(0xFF00373A),
    primaryContainer = Color(0xFF0B4F55),
    onPrimaryContainer = Color(0xFFCDEFEF),
    secondary = Color(0xFF4ADEBD),
    onSecondary = Color(0xFF00382C),
    secondaryContainer = Color(0xFF0A473C),
    onSecondaryContainer = Color(0xFFB7F7E8),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF5C340A),
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF691818),
    onErrorContainer = Color(0xFFFEE2E2),
    background = LabBgDark,
    onBackground = LabOnSurfaceDark,
    surface = LabSurfaceDark,
    onSurface = LabOnSurfaceDark,
    surfaceVariant = LabSurfaceVariantDark,
    onSurfaceVariant = LabOnSurfaceMutedDark,
    outline = LabOutlineDark,
    outlineVariant = LabSurfaceVariantDark
)

val PharmaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PharmaSimTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PharmaTypography,
        shapes = PharmaShapes,
        content = content
    )
}
