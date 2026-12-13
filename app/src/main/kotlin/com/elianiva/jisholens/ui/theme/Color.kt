package com.elianiva.jisholens.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * One hue per job, each with a strong tone for marks and text and a pale wash for fills.
 * The rest of the app stays neutral, so a color always means the same thing.
 */
@Immutable
data class Hue(val strong: Color, val wash: Color)

@Immutable
data class JishoPalette(
    /** The lens marks, and the heiban pitch pattern. */
    val sky: Hue,
    /** The app accent, the selected word, and Anki. */
    val mint: Hue,
    /** Known words and JLPT. */
    val lime: Hue,
    /** Unknown words and the nakadaka pattern. */
    val sun: Hue,
    /** The atamadaka pattern and the mascot's blush. */
    val berry: Hue,
    /** Study mode and the reader. */
    val lilac: Hue,
    /** Hairlines and quiet fills, one step off the paper. */
    val faint: Color,
    /** The color behind the logo. */
    val logo: Color = MikuTeal,
)

/** Miku's image color, behind the logo and the launcher icon. */
private val MikuTeal = Color(0xFF33CCBB)

/*
 * The hues are Project Sekai image colors made pastel: each wash is the color lifted toward
 * paper, and each strong is darkened until small text in it passes 4.5:1 on its wash and on paper.
 *
 * sky: Ichika's sky blue #33AAEE and Haruka's strict blue #99CDFF.
 * mint: Miku's blue green #33CCBB and Shizuku's opal green #9AEEDE.
 * lime: MORE MORE JUMP! #88DD44 and Shiho's yellow green #BBDD22.
 * sun: Saki's passion yellow #FFDD44 and Tsukasa's sunflower #FFBB00.
 * berry: Emu's warm pink #FF66BB and Airi's lovely pink #FFA9CC.
 * lilac: Rui's bellflower purple #BB88EE and Mafuyu's wisteria #8888CC.
 */
val PaperPalette = JishoPalette(
    sky = Hue(Color(0xFF196EA8), Color(0xFFD7EEFD)),
    mint = Hue(Color(0xFF0B796E), Color(0xFFCDF5EE)),
    lime = Hue(Color(0xFF457A0E), Color(0xFFE5F7C9)),
    sun = Hue(Color(0xFF946400), Color(0xFFFFF1BC)),
    berry = Hue(Color(0xFFC31F6B), Color(0xFFFFDDEE)),
    lilac = Hue(Color(0xFF8048D1), Color(0xFFEFE2FF)),
    faint = Color(0xFFF0E9E0),
)

/** Night keeps the same hues brighter, on a deep 25-ji plum. */
val NightPalette = JishoPalette(
    sky = Hue(Color(0xFF7CC4FF), Color(0xFF1E3550)),
    mint = Hue(Color(0xFF5FE0CE), Color(0xFF143F3A)),
    lime = Hue(Color(0xFFB3E36A), Color(0xFF2A3D17)),
    sun = Hue(Color(0xFFFFD45C), Color(0xFF443714)),
    berry = Hue(Color(0xFFFF8CC6), Color(0xFF4A1E37)),
    lilac = Hue(Color(0xFFC9A3FF), Color(0xFF35265A)),
    faint = Color(0xFF2E2737),
)

val LocalJishoPalette = staticCompositionLocalOf { PaperPalette }

private val Ink = Color(0xFF2A2233)
private val InkMuted = Color(0xFF6F6779)
private val Paper = Color(0xFFFBF6EE)

/** Butter-cream paper, white cards, and plum-navy ink. Miku teal is the one accent. */
val LightColors = lightColorScheme(
    primary = PaperPalette.mint.strong,
    onPrimary = Color.White,
    primaryContainer = PaperPalette.mint.wash,
    onPrimaryContainer = Color(0xFF064A43),
    inversePrimary = NightPalette.mint.strong,
    secondary = PaperPalette.sky.strong,
    onSecondary = Color.White,
    secondaryContainer = PaperPalette.sky.wash,
    onSecondaryContainer = Color(0xFF0E3F63),
    tertiary = PaperPalette.lilac.strong,
    onTertiary = Color.White,
    tertiaryContainer = PaperPalette.lilac.wash,
    onTertiaryContainer = Color(0xFF3F2491),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF0E9E0),
    onSurfaceVariant = InkMuted,
    surfaceTint = Color.Transparent,
    inverseSurface = Ink,
    inverseOnSurface = Color(0xFFF2EDF7),
    error = Color(0xFFC2364B),
    onError = Color.White,
    errorContainer = Color(0xFFFBE3E6),
    onErrorContainer = Color(0xFF7A1424),
    outline = Color(0xFFB9B2AA),
    outlineVariant = PaperPalette.faint,
    scrim = Color(0xFF140E1C),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE6E2DB),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF2EFEA),
    surfaceContainerHigh = Color(0xFFEDE9E3),
    surfaceContainerHighest = Color(0xFFE7E2DB),
    primaryFixed = PaperPalette.mint.wash,
    primaryFixedDim = Color(0xFFB2EADF),
    onPrimaryFixed = Color(0xFF043530),
    onPrimaryFixedVariant = Color(0xFF064A43),
    secondaryFixed = PaperPalette.sky.wash,
    secondaryFixedDim = Color(0xFFBFE0F8),
    onSecondaryFixed = Color(0xFF082C47),
    onSecondaryFixedVariant = Color(0xFF0E3F63),
    tertiaryFixed = PaperPalette.lilac.wash,
    tertiaryFixedDim = Color(0xFFDDD2F8),
    onTertiaryFixed = Color(0xFF2A136F),
    onTertiaryFixedVariant = Color(0xFF3F2491),
)

private val NightInk = Color(0xFFF2EDF7)
private val NightPaper = Color(0xFF15121A)

/** The same jobs at night: deep plum paper, lifted cards, and brighter hues. */
val DarkColors = darkColorScheme(
    primary = NightPalette.mint.strong,
    onPrimary = Color(0xFF00332D),
    primaryContainer = NightPalette.mint.wash,
    onPrimaryContainer = Color(0xFFBDEEE6),
    inversePrimary = PaperPalette.mint.strong,
    secondary = NightPalette.sky.strong,
    onSecondary = Color(0xFF0B2741),
    secondaryContainer = NightPalette.sky.wash,
    onSecondaryContainer = Color(0xFFD3EAFF),
    tertiary = NightPalette.lilac.strong,
    onTertiary = Color(0xFF261063),
    tertiaryContainer = NightPalette.lilac.wash,
    onTertiaryContainer = Color(0xFFE3D9FF),
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF2A2431),
    onSurfaceVariant = Color(0xFFA79EB1),
    surfaceTint = Color.Transparent,
    inverseSurface = NightInk,
    inverseOnSurface = Ink,
    error = Color(0xFFFF8A9A),
    onError = Color(0xFF4F0716),
    errorContainer = Color(0xFF5A1A25),
    onErrorContainer = Color(0xFFFFD9DE),
    outline = Color(0xFF5E5568),
    outlineVariant = NightPalette.faint,
    scrim = Color.Black,
    surfaceBright = Color(0xFF2E2836),
    surfaceDim = NightPaper,
    surfaceContainerLowest = Color(0xFF100D14),
    surfaceContainerLow = Color(0xFF211C28),
    surfaceContainer = Color(0xFF1C1823),
    surfaceContainerHigh = Color(0xFF26212E),
    surfaceContainerHighest = Color(0xFF2E2836),
    primaryFixed = Color(0xFFBDEEE6),
    primaryFixedDim = NightPalette.mint.strong,
    onPrimaryFixed = Color(0xFF00332D),
    onPrimaryFixedVariant = Color(0xFF064A43),
    secondaryFixed = Color(0xFFD3EAFF),
    secondaryFixedDim = NightPalette.sky.strong,
    onSecondaryFixed = Color(0xFF0B2741),
    onSecondaryFixedVariant = Color(0xFF0E3F63),
    tertiaryFixed = Color(0xFFE3D9FF),
    tertiaryFixedDim = NightPalette.lilac.strong,
    onTertiaryFixed = Color(0xFF261063),
    onTertiaryFixedVariant = Color(0xFF3F2491),
)
