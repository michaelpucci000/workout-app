package com.workoutlog.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Blue = Color(0xFF2F6FED)
private val BlueDark = Color(0xFF6E9BF5)

private val Light = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EBFC),
    onPrimaryContainer = Color(0xFF0E2A66),
    secondary = Color(0xFF5F6368),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDEEF0),
    onSecondaryContainer = Color(0xFF202124),
    tertiary = Color(0xFFB26A00),
    tertiaryContainer = Color(0xFFFFEFD6),
    onTertiaryContainer = Color(0xFF5C3700),
    background = Color.White,
    onBackground = Color(0xFF1B1B1D),
    surface = Color.White,
    onSurface = Color(0xFF1B1B1D),
    surfaceVariant = Color(0xFFF1F2F4),
    onSurfaceVariant = Color(0xFF5F6368),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F8F9),
    surfaceContainer = Color(0xFFF1F2F4),
    surfaceContainerHigh = Color(0xFFEBECEE),
    surfaceContainerHighest = Color(0xFFE4E5E8),
    outline = Color(0xFFC4C7CC),
    outlineVariant = Color(0xFFE2E3E6),
    error = Color(0xFFC62828),
)

private val Dark = darkColorScheme(
    primary = BlueDark,
    onPrimary = Color(0xFF0B1E47),
    primaryContainer = Color(0xFF1F2F52),
    onPrimaryContainer = Color(0xFFDCE6FC),
    secondary = Color(0xFFB0B3B8),
    onSecondary = Color(0xFF1B1B1D),
    secondaryContainer = Color(0xFF2A2B2E),
    onSecondaryContainer = Color(0xFFE4E5E8),
    tertiary = Color(0xFFF2B35B),
    tertiaryContainer = Color(0xFF4A3410),
    onTertiaryContainer = Color(0xFFFFE2B8),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E6E8),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFE6E6E8),
    surfaceVariant = Color(0xFF1F2022),
    onSurfaceVariant = Color(0xFFA8ABB0),
    surfaceContainerLowest = Color(0xFF0E0E0F),
    surfaceContainerLow = Color(0xFF18191A),
    surfaceContainer = Color(0xFF1E1F21),
    surfaceContainerHigh = Color(0xFF252628),
    surfaceContainerHighest = Color(0xFF2E2F32),
    outline = Color(0xFF55585D),
    outlineVariant = Color(0xFF34363A),
    error = Color(0xFFEF6B6B),
)

@Immutable
data class ExtraColors(val doneRow: Color, val done: Color, val superset: List<Color>)

private val LightExtra = ExtraColors(
    doneRow = Color(0xFFE7F5EA), done = Color(0xFF2E7D32),
    superset = listOf(Color(0xFF7E57C2), Color(0xFF00897B), Color(0xFFD81B60), Color(0xFF6D4C41)),
)
private val DarkExtra = ExtraColors(
    doneRow = Color(0xFF1B3122), done = Color(0xFF66BB6A),
    superset = listOf(Color(0xFFB39DDB), Color(0xFF4DB6AC), Color(0xFFF06292), Color(0xFFA1887F)),
)

val LocalExtraColors = staticCompositionLocalOf { LightExtra }

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    androidx.compose.runtime.CompositionLocalProvider(LocalExtraColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            shapes = Shapes(
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(16.dp),
            ),
            content = content,
        )
    }
}
