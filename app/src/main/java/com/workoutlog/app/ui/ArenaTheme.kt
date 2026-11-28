package com.workoutlog.app.ui

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.workoutlog.app.R

// "Arena": sunlit ancient Greece. Greek-lettered titles (Caesar Dressing), inscription serif for
// names and buttons (Marcellus), a sturdy humanist sans for numbers (Alegreya Sans). Sky, sand,
// terracotta and gold with fine ink outlines. Dark mode is a lamplit night temple.

val CaesarDressing = FontFamily(Font(R.font.caesar_dressing))
val MarcellusSerif = FontFamily(Font(R.font.marcellus))
val AlegreyaSans = FontFamily(
    Font(R.font.alegreya_sans_medium, FontWeight.Normal),
    Font(R.font.alegreya_sans_medium, FontWeight.Medium),
    Font(R.font.alegreya_sans_bold, FontWeight.SemiBold),
    Font(R.font.alegreya_sans_bold, FontWeight.Bold),
    Font(R.font.alegreya_sans_extrabold, FontWeight.ExtraBold),
    Font(R.font.alegreya_sans_medium_italic, FontWeight.Normal, FontStyle.Italic),
)

private val b = Typography()
private fun TextStyle.greek(size: Int) = copy(fontFamily = CaesarDressing, fontWeight = FontWeight.Normal, fontSize = size.sp, letterSpacing = (size * 0.04).sp)
private fun TextStyle.inscription(size: Int) = copy(fontFamily = MarcellusSerif, fontWeight = FontWeight.Normal, fontSize = size.sp)
private fun TextStyle.sans(size: Float? = null) = copy(fontFamily = AlegreyaSans).let { if (size != null) it.copy(fontSize = size.sp) else it }

val ArenaTypography = Typography(
    displayLarge = b.displayLarge.greek(54),
    displayMedium = b.displayMedium.greek(44),
    displaySmall = b.displaySmall.greek(36),
    headlineLarge = b.headlineLarge.greek(32),
    headlineMedium = b.headlineMedium.greek(28),
    headlineSmall = b.headlineSmall.greek(25),
    titleLarge = b.titleLarge.greek(24),
    titleMedium = b.titleMedium.inscription(19),
    titleSmall = b.titleSmall.inscription(16),
    bodyLarge = b.bodyLarge.sans(17f),
    bodyMedium = b.bodyMedium.sans(15f),
    bodySmall = b.bodySmall.sans(13f),
    labelLarge = b.labelLarge.inscription(15).copy(letterSpacing = 0.5.sp),
    labelMedium = b.labelMedium.sans(13f).copy(fontWeight = FontWeight.Bold),
    labelSmall = b.labelSmall.sans(12f).copy(fontWeight = FontWeight.Bold),
)

private val Ink = Color(0xFF2E2118)

val ArenaLight = lightColorScheme(
    primary = Color(0xFF2B4FA3),
    onPrimary = Color(0xFFFBF5E6),
    primaryContainer = Color(0xFFDCE4F5),
    onPrimaryContainer = Color(0xFF132A5E),
    secondary = Color(0xFF6B5843),
    onSecondary = Color(0xFFFBF5E6),
    secondaryContainer = Color(0xFFEFE1C0),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFC4553A),
    onTertiary = Color(0xFFFBF5E6),
    tertiaryContainer = Color(0xFFF7E3A8),
    onTertiaryContainer = Color(0xFF4A300A),
    background = Color(0xFFF1E4C6),
    onBackground = Ink,
    surface = Color(0xFFF1E4C6),
    onSurface = Ink,
    surfaceVariant = Color(0xFFF6EBD0),
    onSurfaceVariant = Color(0xFF6B5843),
    surfaceContainerLowest = Color(0xFFFFFCF4),
    surfaceContainerLow = Color(0xFFFBF5E6),
    surfaceContainer = Color(0xFFF6EBD0),
    surfaceContainerHigh = Color(0xFFF6EBD0),
    surfaceContainerHighest = Color(0xFFEAD9B4),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF5A4632),
    outlineVariant = Color(0xFFCDB98F),
    error = Color(0xFFB3261E),
)

val ArenaDark = darkColorScheme(
    primary = Color(0xFF9DB4EC),
    onPrimary = Color(0xFF14254F),
    primaryContainer = Color(0xFF243A6E),
    onPrimaryContainer = Color(0xFFE2E9FA),
    secondary = Color(0xFFC9B48E),
    onSecondary = Color(0xFF1C1712),
    secondaryContainer = Color(0xFF3A3026),
    onSecondaryContainer = Color(0xFFF1E4C6),
    tertiary = Color(0xFFE07A5F),
    onTertiary = Color(0xFF1C1712),
    tertiaryContainer = Color(0xFF5A3A12),
    onTertiaryContainer = Color(0xFFF7E3A8),
    background = Color(0xFF1C1712),
    onBackground = Color(0xFFF1E4C6),
    surface = Color(0xFF1C1712),
    onSurface = Color(0xFFF1E4C6),
    surfaceVariant = Color(0xFF2E261E),
    onSurfaceVariant = Color(0xFFC2AE8C),
    surfaceContainerLowest = Color(0xFF15110D),
    surfaceContainerLow = Color(0xFF26201A),
    surfaceContainer = Color(0xFF2E261E),
    surfaceContainerHigh = Color(0xFF2E261E),
    surfaceContainerHighest = Color(0xFF3A3026),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF8A7458),
    outlineVariant = Color(0xFF4A3D2E),
    error = Color(0xFFF08C7D),
)

val ArenaLightExtra = ExtraColors(
    doneRow = Color(0xFFE3EBCB), done = Color(0xFF6A8A35), onDone = Color(0xFFFBF5E6),
    gilt = Color(0xFFE2B53E), giltDim = Ink,
    superset = listOf(Color(0xFF2B4FA3), Color(0xFFC4553A), Color(0xFF6A8A35), Color(0xFF6B4A9A)),
    appBar = Color(0xFFA3D2E8), ink = Ink,
)

val ArenaDarkExtra = ExtraColors(
    doneRow = Color(0xFF2A3320), done = Color(0xFF8DB05A), onDone = Color(0xFF1C1712),
    gilt = Color(0xFFE2B53E), giltDim = Color(0xFF8A7458),
    superset = listOf(Color(0xFF9DB4EC), Color(0xFFE07A5F), Color(0xFF8DB05A), Color(0xFFB39DDB)),
    appBar = Color(0xFF1F3550), ink = Color(0xFF0E0B08),
)
