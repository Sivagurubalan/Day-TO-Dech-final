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

private val DechDarkColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = DechDarkCanvas,
    primaryContainer = DechDarkSurfaceRaised,
    onPrimaryContainer = Color.White,
    secondary = DechDarkTextSecondary,
    onSecondary = DechDarkCanvas,
    secondaryContainer = Color(0xFF1F1F26),
    onSecondaryContainer = DechDarkTextPrimary,
    tertiary = DechSuccessBright,
    onTertiary = DechDarkCanvas,
    background = DechDarkCanvas,
    onBackground = DechDarkTextPrimary,
    surface = DechDarkSurface,
    onSurface = DechDarkTextPrimary,
    surfaceVariant = DechDarkSurfaceRaised,
    onSurfaceVariant = DechDarkTextSecondary,
    outline = DechDarkBorder,
    outlineVariant = Color(0xFF1A1A21),
    error = DechCriticalBright,
    onError = Color.White,
    errorContainer = Color(0xFF3A1214),
    onErrorContainer = Color(0xFFFCA5A5),
)

private val DechLightColorScheme = lightColorScheme(
    primary = DechLightTextPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAEAEF),
    onPrimaryContainer = DechLightTextPrimary,
    secondary = DechLightTextSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDEDF0),
    onSecondaryContainer = DechLightTextPrimary,
    tertiary = DechSuccess,
    onTertiary = Color.White,
    background = DechLightCanvas,
    onBackground = DechLightTextPrimary,
    surface = DechLightSurface,
    onSurface = DechLightTextPrimary,
    surfaceVariant = DechLightSurfaceRaised,
    onSurfaceVariant = DechLightTextSecondary,
    outline = DechLightBorder,
    outlineVariant = Color(0xFFECECEF),
    error = DechCritical,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
)

val DechShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DayToDechTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val colors = if (useDark) DechDarkColorScheme else DechLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDark
                isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        shapes = DechShapes,
        content = content,
    )
}
