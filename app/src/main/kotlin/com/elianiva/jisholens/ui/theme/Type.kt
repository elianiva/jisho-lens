package com.elianiva.jisholens.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import com.elianiva.jisholens.R

/**
 * Allo, subset to Latin and symbols with all three axes kept: weight, roundness, and
 * optical size. Android does not pick the optical size on its own, so each family sets
 * it for the sizes it is used at. Japanese falls through to the system CJK font.
 */
private fun allo(roundness: Float, opticalSize: Float): FontFamily = FontFamily(
    listOf(300, 400, 500, 600, 700, 800, 900).map { weight ->
        Font(
            resId = R.font.allo,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("ROND", roundness),
                FontVariation.Setting("opsz", opticalSize),
            ),
        )
    },
)

/** Display, headline, and title styles, and the big numbers: fully round, cut for large sizes. */
val BrandFamily = allo(roundness = 100f, opticalSize = 32f)

/** Body and label styles: fully round too, cut for reading at small sizes. */
val PlainFamily = allo(roundness = 100f, opticalSize = 14f)

/**
 * Pins Han unification to Japanese. Without it a phone set to another language picks that
 * language's glyph variants for the same kanji.
 */
val JapaneseLocale = LocaleList("ja")

/** Zen Maru Gothic once it has downloaded, or null while headwords use the system font. */
val LocalHeadwordFamily = staticCompositionLocalOf<FontFamily?> { null }

/** This style set in the rounded headword face, with Japanese glyph variants. */
val TextStyle.headword: TextStyle
    @Composable @ReadOnlyComposable
    get() = copy(fontFamily = LocalHeadwordFamily.current ?: fontFamily, localeList = JapaneseLocale)

/**
 * This style with its line box cut to the glyphs: no leading above the first line or below
 * the last. Big headwords use it, so the space around them is the space the layout sets, not
 * half a line of air, and a reading sits right on its kanji.
 */
val TextStyle.tight: TextStyle
    get() = copy(lineHeight = fontSize, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both))

private val Base = Typography()

/** Sizes run above the Material baseline: the app is read at arm's length, often on the go. */
private const val TITLE_SCALE = 1.12f
private const val BODY_SCALE = 1.1f

private fun TextStyle.scaled(by: Float) = copy(fontSize = fontSize * by, lineHeight = lineHeight * by)

private fun TextStyle.brand(weight: FontWeight, tracking: Float = 0f) =
    scaled(TITLE_SCALE).copy(fontFamily = BrandFamily, fontWeight = weight, letterSpacing = tracking.em)

private fun TextStyle.plain(weight: FontWeight) = scaled(BODY_SCALE).copy(fontFamily = PlainFamily, fontWeight = weight, letterSpacing = 0.em)

/**
 * Baseline styles plus the emphasized set. Emphasized styles carry heavier weight and are
 * used for headwords, numbers, selection, and actions.
 */
val AppTypography = Typography(
    displayLarge = Base.displayLarge.brand(FontWeight.SemiBold, -0.035f),
    displayMedium = Base.displayMedium.brand(FontWeight.SemiBold, -0.035f),
    displaySmall = Base.displaySmall.brand(FontWeight.SemiBold, -0.03f),
    headlineLarge = Base.headlineLarge.brand(FontWeight.SemiBold, -0.025f),
    headlineMedium = Base.headlineMedium.brand(FontWeight.SemiBold, -0.02f),
    headlineSmall = Base.headlineSmall.brand(FontWeight.SemiBold, -0.015f),
    titleLarge = Base.titleLarge.brand(FontWeight.SemiBold, -0.01f),
    titleMedium = Base.titleMedium.brand(FontWeight.SemiBold),
    titleSmall = Base.titleSmall.brand(FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.plain(FontWeight.Normal),
    bodyMedium = Base.bodyMedium.plain(FontWeight.Normal),
    bodySmall = Base.bodySmall.plain(FontWeight.Normal),
    labelLarge = Base.labelLarge.plain(FontWeight.SemiBold),
    labelMedium = Base.labelMedium.plain(FontWeight.SemiBold),
    labelSmall = Base.labelSmall.plain(FontWeight.Medium),
    displayLargeEmphasized = Base.displayLargeEmphasized.brand(FontWeight.ExtraBold, -0.04f),
    displayMediumEmphasized = Base.displayMediumEmphasized.brand(FontWeight.ExtraBold, -0.04f),
    displaySmallEmphasized = Base.displaySmallEmphasized.brand(FontWeight.ExtraBold, -0.035f),
    headlineLargeEmphasized = Base.headlineLargeEmphasized.brand(FontWeight.Bold, -0.03f),
    headlineMediumEmphasized = Base.headlineMediumEmphasized.brand(FontWeight.Bold, -0.025f),
    headlineSmallEmphasized = Base.headlineSmallEmphasized.brand(FontWeight.Bold, -0.02f),
    titleLargeEmphasized = Base.titleLargeEmphasized.brand(FontWeight.Bold, -0.015f),
    titleMediumEmphasized = Base.titleMediumEmphasized.brand(FontWeight.Bold),
    titleSmallEmphasized = Base.titleSmallEmphasized.brand(FontWeight.Bold),
    bodyLargeEmphasized = Base.bodyLargeEmphasized.plain(FontWeight.SemiBold),
    bodyMediumEmphasized = Base.bodyMediumEmphasized.plain(FontWeight.SemiBold),
    bodySmallEmphasized = Base.bodySmallEmphasized.plain(FontWeight.SemiBold),
    labelLargeEmphasized = Base.labelLargeEmphasized.plain(FontWeight.Bold),
    labelMediumEmphasized = Base.labelMediumEmphasized.plain(FontWeight.Bold),
    labelSmallEmphasized = Base.labelSmallEmphasized.plain(FontWeight.Bold),
)
