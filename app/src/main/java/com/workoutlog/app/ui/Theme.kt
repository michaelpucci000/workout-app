package com.workoutlog.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workoutlog.app.R

// "Gilded Gymnasium": 1920s Art Deco. Engraved small caps for titles, a geometric sans for
// everything else, brass-gold linework. Dark is emerald-black; light is parchment and ink.

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun josefin(weight: Int, italic: Boolean = false) = Font(
    if (italic) R.font.josefin_sans_italic else R.font.josefin_sans,
    weight = FontWeight(weight),
    style = if (italic) FontStyle.Italic else FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Josefin = FontFamily(
    josefin(400), josefin(600), josefin(700),
    josefin(400, italic = true), josefin(600, italic = true),
)
val Marcellus = FontFamily(Font(R.font.marcellus_sc, FontWeight.Normal))

private val base = Typography()
private fun TextStyle.josefin() = copy(fontFamily = Josefin)
private fun TextStyle.engraved(size: Int, spacing: Double = 0.04) =
    copy(fontFamily = Marcellus, fontWeight = FontWeight.Normal, fontSize = size.sp, letterSpacing = (size * spacing).sp)

val DecoTypography = Typography(
    displayLarge = base.displayLarge.engraved(52),
    displayMedium = base.displayMedium.engraved(42),
    displaySmall = base.displaySmall.engraved(34),
    headlineLarge = base.headlineLarge.engraved(30),
    headlineMedium = base.headlineMedium.engraved(26),
    headlineSmall = base.headlineSmall.engraved(24),
    titleLarge = base.titleLarge.engraved(22),
    titleMedium = base.titleMedium.engraved(18, 0.02),
    titleSmall = base.titleSmall.josefin().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
    bodyLarge = base.bodyLarge.josefin(),
    bodyMedium = base.bodyMedium.josefin(),
    bodySmall = base.bodySmall.josefin(),
    labelLarge = base.labelLarge.josefin().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp),
    labelMedium = base.labelMedium.josefin().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp),
    labelSmall = base.labelSmall.josefin().copy(letterSpacing = 1.2.sp),
)

private val GildedDark = darkColorScheme(
    primary = Color(0xFFC9A24A),
    onPrimary = Color(0xFF1A140A),
    primaryContainer = Color(0xFF2A2616),
    onPrimaryContainer = Color(0xFFEFE6D2),
    secondary = Color(0xFFB8A574),
    onSecondary = Color(0xFF1A140A),
    secondaryContainer = Color(0xFF22332E),
    onSecondaryContainer = Color(0xFFEFE6D2),
    tertiary = Color(0xFFE2C27A),
    onTertiary = Color(0xFF1A140A),
    tertiaryContainer = Color(0xFF3A2F12),
    onTertiaryContainer = Color(0xFFF3E2B5),
    background = Color(0xFF0D1513),
    onBackground = Color(0xFFEFE6D2),
    surface = Color(0xFF0D1513),
    onSurface = Color(0xFFEFE6D2),
    surfaceVariant = Color(0xFF1B2A26),
    onSurfaceVariant = Color(0xFFA39C8A),
    surfaceContainerLowest = Color(0xFF0A100F),
    surfaceContainerLow = Color(0xFF14201D),
    surfaceContainer = Color(0xFF172420),
    surfaceContainerHigh = Color(0xFF1B2A26),
    surfaceContainerHighest = Color(0xFF22332E),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF6E5D33),
    outlineVariant = Color(0xFF2F3A2F),
    error = Color(0xFFE88A7D),
    onError = Color(0xFF1A140A),
)

private val GildedLight = lightColorScheme(
    primary = Color(0xFF8A6A1E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBDDB5),
    onPrimaryContainer = Color(0xFF3A2C08),
    secondary = Color(0xFF6B5B33),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6DCC2),
    onSecondaryContainer = Color(0xFF2A2412),
    tertiary = Color(0xFF8A5A12),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF1DDB0),
    onTertiaryContainer = Color(0xFF3E2A05),
    background = Color(0xFFF5EFE1),
    onBackground = Color(0xFF1F2A26),
    surface = Color(0xFFF5EFE1),
    onSurface = Color(0xFF1F2A26),
    surfaceVariant = Color(0xFFEAE1CC),
    onSurfaceVariant = Color(0xFF5E5848),
    surfaceContainerLowest = Color(0xFFFFFCF5),
    surfaceContainerLow = Color(0xFFFBF7EC),
    surfaceContainer = Color(0xFFF0E8D6),
    surfaceContainerHigh = Color(0xFFEAE1CC),
    surfaceContainerHighest = Color(0xFFE2D7BE),
    surfaceTint = Color.Transparent,
    outline = Color(0xFFB49A5A),
    outlineVariant = Color(0xFFDCCFAF),
    error = Color(0xFFB3261E),
)

@Immutable
data class ExtraColors(
    val doneRow: Color,
    val done: Color,
    val onDone: Color,
    /** Fine ornamental lines: frames, rules, diamonds. */
    val gilt: Color,
    val giltDim: Color,
    val superset: List<Color>,
    /** Arena only: the sky-blue app bar and the ink used for outlines. */
    val appBar: Color = Color.Unspecified,
    val ink: Color = Color.Unspecified,
)

private val GildedDarkExtra = ExtraColors(
    doneRow = Color(0xFF17302A), done = Color(0xFF6FBF8E), onDone = Color(0xFF0D1513),
    gilt = Color(0xFFC9A24A), giltDim = Color(0xFF6E5D33),
    superset = listOf(Color(0xFF8FB3A0), Color(0xFFC98A6B), Color(0xFFA99BD1), Color(0xFFD4B26A)),
)
private val GildedLightExtra = ExtraColors(
    doneRow = Color(0xFFDDEBDF), done = Color(0xFF2E7D4F), onDone = Color(0xFFFFFFFF),
    gilt = Color(0xFF8A6A1E), giltDim = Color(0xFFC9B27A),
    superset = listOf(Color(0xFF2F6B55), Color(0xFF9A4A2A), Color(0xFF5B4A9A), Color(0xFF7A5A10)),
)

val LocalExtraColors = staticCompositionLocalOf { GildedDarkExtra }

// ---- Classic: the original plain look ----

private val ClassicLight = lightColorScheme(
    primary = Color(0xFF2F6FED),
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

private val ClassicDark = darkColorScheme(
    primary = Color(0xFF6E9BF5),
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

private val ClassicLightExtra = ExtraColors(
    doneRow = Color(0xFFE7F5EA), done = Color(0xFF2E7D32), onDone = Color.White,
    gilt = Color(0xFF2F6FED), giltDim = Color(0xFFC4C7CC),
    superset = listOf(Color(0xFF7E57C2), Color(0xFF00897B), Color(0xFFD81B60), Color(0xFF6D4C41)),
)
private val ClassicDarkExtra = ExtraColors(
    doneRow = Color(0xFF1B3122), done = Color(0xFF66BB6A), onDone = Color(0xFF121212),
    gilt = Color(0xFF6E9BF5), giltDim = Color(0xFF55585D),
    superset = listOf(Color(0xFFB39DDB), Color(0xFF4DB6AC), Color(0xFFF06292), Color(0xFFA1887F)),
)

enum class AppStyle(val label: String) {
    GILDED("Gilded (Art Deco)"),
    ARENA("Arena (ancient Greek)"),
    CLASSIC("Classic (plain)");

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: GILDED
    }
}

val LocalAppStyle = staticCompositionLocalOf { AppStyle.GILDED }

/** True when the Art Deco style is on; its ornaments draw nothing in other styles. */
val gilded: Boolean
    @Composable @ReadOnlyComposable get() = LocalAppStyle.current == AppStyle.GILDED

/** True when the ancient Greek style is on. */
val arena: Boolean
    @Composable @ReadOnlyComposable get() = LocalAppStyle.current == AppStyle.ARENA

/** Button and chip shape for the current style. */
val DecoShape: Shape
    @Composable @ReadOnlyComposable get() = when (LocalAppStyle.current) {
        AppStyle.GILDED -> CutCornerShape(8.dp)
        AppStyle.ARENA -> RoundedCornerShape(8.dp)
        AppStyle.CLASSIC -> RoundedCornerShape(50)
    }

@Composable
fun AppTheme(style: AppStyle = AppStyle.GILDED, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val extra = when (style) {
        AppStyle.GILDED -> if (dark) GildedDarkExtra else GildedLightExtra
        AppStyle.ARENA -> if (dark) ArenaDarkExtra else ArenaLightExtra
        AppStyle.CLASSIC -> if (dark) ClassicDarkExtra else ClassicLightExtra
    }
    CompositionLocalProvider(LocalExtraColors provides extra, LocalAppStyle provides style) {
        MaterialTheme(
            colorScheme = when (style) {
                AppStyle.GILDED -> if (dark) GildedDark else GildedLight
                AppStyle.ARENA -> if (dark) ArenaDark else ArenaLight
                AppStyle.CLASSIC -> if (dark) ClassicDark else ClassicLight
            },
            typography = when (style) {
                AppStyle.GILDED -> DecoTypography
                AppStyle.ARENA -> ArenaTypography
                AppStyle.CLASSIC -> Typography()
            },
            shapes = when (style) {
                AppStyle.GILDED -> Shapes(
                    extraSmall = CutCornerShape(3.dp),
                    small = CutCornerShape(4.dp),
                    medium = CutCornerShape(0.dp),
                    large = CutCornerShape(6.dp),
                    extraLarge = CutCornerShape(10.dp),
                )
                AppStyle.ARENA -> Shapes(
                    extraSmall = RoundedCornerShape(4.dp),
                    small = RoundedCornerShape(6.dp),
                    medium = RoundedCornerShape(10.dp),
                    large = RoundedCornerShape(12.dp),
                    extraLarge = RoundedCornerShape(16.dp),
                )
                AppStyle.CLASSIC -> Shapes(
                    small = RoundedCornerShape(8.dp),
                    medium = RoundedCornerShape(12.dp),
                    large = RoundedCornerShape(16.dp),
                )
            },
            content = content,
        )
    }
}
