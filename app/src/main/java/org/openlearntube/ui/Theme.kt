package org.openlearntube.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.openlearntube.R

/*
 * Design tokens from the OpenLearnTube design package (Tokens-Color, Tokens-Type, Tokens-Shape).
 * Seeds are the app's previous primary #205A53 and secondary #80551E.
 */

internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF205A53),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFE9E3),
    onPrimaryContainer = Color(0xFF06201C),
    inversePrimary = Color(0xFF8CD3C8),
    secondary = Color(0xFF80551E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFBE3C0),
    onSecondaryContainer = Color(0xFF2A1800),
    // The design does not use tertiary; mirror secondary so nothing falls back to purple.
    tertiary = Color(0xFF80551E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFBE3C0),
    onTertiaryContainer = Color(0xFF2A1800),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF8FAF9),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF8FAF9),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDDE4E1),
    onSurfaceVariant = Color(0xFF3F4946),
    surfaceTint = Color(0xFF205A53),
    inverseSurface = Color(0xFF2B3230),
    inverseOnSurface = Color(0xFFECF2EF),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBFC9C5),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF8FAF9),
    surfaceDim = Color(0xFFD7DBD9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F5F3),
    surfaceContainer = Color(0xFFEBF0EE),
    surfaceContainerHigh = Color(0xFFE4EAE7),
    surfaceContainerHighest = Color(0xFFDDE4E1),
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF8CD3C8),
    onPrimary = Color(0xFF00372F),
    primaryContainer = Color(0xFF0A4F47),
    onPrimaryContainer = Color(0xFFA8F0E4),
    inversePrimary = Color(0xFF205A53),
    secondary = Color(0xFFF2BC7A),
    onSecondary = Color(0xFF452B00),
    secondaryContainer = Color(0xFF62400A),
    onSecondaryContainer = Color(0xFFFFDDB5),
    tertiary = Color(0xFFF2BC7A),
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF62400A),
    onTertiaryContainer = Color(0xFFFFDDB5),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF0F1513),
    onBackground = Color(0xFFDEE4E1),
    surface = Color(0xFF0F1513),
    onSurface = Color(0xFFDEE4E1),
    surfaceVariant = Color(0xFF303735),
    onSurfaceVariant = Color(0xFFBFC9C5),
    surfaceTint = Color(0xFF8CD3C8),
    inverseSurface = Color(0xFFDEE4E1),
    inverseOnSurface = Color(0xFF2B3230),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF3F4946),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF353B39),
    surfaceDim = Color(0xFF0F1513),
    surfaceContainerLowest = Color(0xFF0A0F0E),
    surfaceContainerLow = Color(0xFF171D1B),
    surfaceContainer = Color(0xFF1B2120),
    surfaceContainerHigh = Color(0xFF252C2A),
    surfaceContainerHighest = Color(0xFF303735),
)

/** Interface text. Only the three weights the design uses are bundled. */
internal val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
)

/** English sentences, words and transcript lines. */
internal val Literata = FontFamily(
    Font(R.font.literata_regular, FontWeight.Normal),
    Font(R.font.literata_medium, FontWeight.Medium),
    Font(R.font.literata_semibold, FontWeight.SemiBold),
)

/**
 * Phonetic transcription. Neither bundled family covers every IPA symbol (Literata lacks ʃ),
 * so IPA uses the platform sans-serif, which is Noto Sans on Android.
 */
internal val IpaFamily: FontFamily = FontFamily.SansSerif

private fun ui(size: TextUnit, line: Float, weight: FontWeight) =
    TextStyle(fontFamily = BeVietnamPro, fontSize = size, lineHeight = line.em, fontWeight = weight)

internal val AppTypography: Typography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = BeVietnamPro),
        displayMedium = base.displayMedium.copy(fontFamily = BeVietnamPro),
        displaySmall = base.displaySmall.copy(fontFamily = BeVietnamPro),
        headlineLarge = base.headlineLarge.copy(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold),
        headlineMedium = base.headlineMedium.copy(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold),
        headlineSmall = ui(24.sp, 1.3f, FontWeight.SemiBold),
        titleLarge = ui(22.sp, 1.3f, FontWeight.SemiBold),
        titleMedium = ui(16.sp, 1.4f, FontWeight.SemiBold),
        titleSmall = ui(14.sp, 1.4f, FontWeight.SemiBold),
        bodyLarge = ui(16.sp, 1.5f, FontWeight.Normal),
        bodyMedium = ui(14.sp, 1.45f, FontWeight.Normal),
        bodySmall = ui(12.sp, 1.4f, FontWeight.Normal),
        labelLarge = ui(14.sp, 1.4f, FontWeight.SemiBold),
        labelMedium = ui(12.sp, 1.35f, FontWeight.SemiBold),
        labelSmall = ui(11.sp, 1.35f, FontWeight.SemiBold),
    )
}

/** Reading and study styles kept outside Typography, as in the design's type table. */
@Immutable internal object StudyType {
    private fun lit(size: TextUnit, line: Float, weight: FontWeight) =
        TextStyle(fontFamily = Literata, fontSize = size, lineHeight = line.em, fontWeight = weight)

    /** Sentence being studied. Tablet: [sentenceLarge]. With lookup open: [sentenceCompact]. */
    val sentence = lit(26.sp, 1.2f, FontWeight.Medium)
    val sentenceLarge = lit(34.sp, 1.2f, FontWeight.Medium)
    val sentenceCompact = lit(22.sp, 1.2f, FontWeight.Medium)
    val sentenceCompactLarge = lit(28.sp, 1.2f, FontWeight.Medium)

    /** Review front and quiz prompt with a blank. */
    val cloze = lit(26.sp, 1.5f, FontWeight.Medium)

    /** Answer word or phrase; [termCard] inside vocab cards. */
    val term = lit(30.sp, 1.2f, FontWeight.SemiBold)
    val termCard = lit(20.sp, 1.2f, FontWeight.SemiBold)

    /** Full source sentence; [sourceCard] inside vocab cards. */
    val source = lit(20.sp, 1.5f, FontWeight.Normal)
    val sourceCard = lit(16.sp, 1.5f, FontWeight.Normal)

    /** Transcript rows. The playing row uses [lyricActive]. */
    val lyric = lit(16.sp, 1.4f, FontWeight.Normal)
    val lyricActive = lit(16.sp, 1.4f, FontWeight.SemiBold)

    /** Vietnamese translation under the studied sentence. */
    val translation = ui(15.sp, 1.45f, FontWeight.Normal)
    val translationLarge = ui(18.sp, 1.45f, FontWeight.Normal)

    /** IPA line in lookup, vocab and review. */
    val ipa = TextStyle(fontFamily = IpaFamily, fontSize = 14.sp, lineHeight = 1.4.em)

    /** IPA under each word chip: 12 sp phone, 13 sp tablet, 11 sp with lookup open. */
    val ipaWord = TextStyle(fontFamily = IpaFamily, fontSize = 12.sp, lineHeight = 1.3.em)
    val ipaWordLarge = ipaWord.copy(fontSize = 13.sp)
    val ipaWordCompact = ipaWord.copy(fontSize = 11.sp)
}

internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Fixed sizes from Tokens-Shape. */
internal object Dimens {
    val touch: Dp = 48.dp
    val playButton: Dp = 56.dp
    val topBar: Dp = 64.dp
    val rail: Dp = 88.dp
    val gutter: Dp = 16.dp
    /** Secondary screens on medium and expanded widths. */
    val secondaryMax: Dp = 640.dp
    val dialogMax: Dp = 328.dp
    val reviewMax: Dp = 840.dp
    val quizMax: Dp = 720.dp
}

/** Layout bucket from the window's real width, so split screen on a tablet stays one column. */
enum class WidthClass {
    Compact, Medium, Expanded;

    companion object {
        fun of(width: Dp): WidthClass = when {
            width < 600.dp -> Compact
            width < 840.dp -> Medium
            else -> Expanded
        }
    }
}

val LocalWidthClass = staticCompositionLocalOf { WidthClass.Compact }

/** True when the current theme is dark, for the few places that pick colours by hand. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * App theme. Material 3 is the source of truth. While screens still use Material 2 components,
 * the Material 2 theme is mapped onto the same tokens so both read the same palette and font.
 */
@Composable fun OpenLearnTubeTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes) {
        androidx.compose.material.MaterialTheme(
            colors = legacyColors(colors, dark),
            typography = androidx.compose.material.Typography(defaultFontFamily = BeVietnamPro),
            shapes = androidx.compose.material.Shapes(
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(20.dp),
            ),
        ) {
            CompositionLocalProvider(
                LocalDarkTheme provides dark,
                androidx.compose.material.LocalContentColor provides colors.onSurface,
                content = content,
            )
        }
    }
}

private fun legacyColors(c: ColorScheme, dark: Boolean) = androidx.compose.material.Colors(
    primary = c.primary,
    primaryVariant = c.primaryContainer,
    secondary = c.secondary,
    secondaryVariant = c.secondaryContainer,
    background = c.background,
    surface = c.surfaceContainerHigh,
    error = c.error,
    onPrimary = c.onPrimary,
    onSecondary = c.onSecondary,
    onBackground = c.onBackground,
    onSurface = c.onSurface,
    onError = c.onError,
    isLight = !dark,
)
