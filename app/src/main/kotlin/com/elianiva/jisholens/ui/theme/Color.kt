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
    /** The lens, and the heiban pitch pattern. */
    val sky: Hue,
    /** The selected word, and Anki. */
    val mint: Hue,
    /** Known words and JLPT. */
    val lime: Hue,
    /** Unknown words and the nakadaka pattern. */
    val sun: Hue,
    /** The atamadaka pattern and the logo accent. */
    val berry: Hue,
    /** Study mode and the reader. */
    val lilac: Hue,
    /** Hairlines and quiet fills, one step off the paper. */
    val faint: Color,
)

val PaperPalette = JishoPalette(
    sky = Hue(Color(0xFF4C74E8), Color(0xFFEAF0FD)),
    mint = Hue(Color(0xFF1A9E90), Color(0xFFE2F4F1)),
    lime = Hue(Color(0xFF4E8F1F), Color(0xFFEDF5E3)),
    sun = Hue(Color(0xFFD18A00), Color(0xFFFBF1DC)),
    berry = Hue(Color(0xFFD93D72), Color(0xFFFBE7EE)),
    lilac = Hue(Color(0xFF7451D8), Color(0xFFF0EBFC)),
    faint = Color(0xFFECE8E2),
)

val NightPalette = JishoPalette(
    sky = Hue(Color(0xFF8CA6FF), Color(0xFF232A45)),
    mint = Hue(Color(0xFF4DD0C0), Color(0xFF173230)),
    lime = Hue(Color(0xFF9ACF5E), Color(0xFF22301A)),
    sun = Hue(Color(0xFFF2B54A), Color(0xFF352B17)),
    berry = Hue(Color(0xFFFF7FA6), Color(0xFF3A1D29)),
    lilac = Hue(Color(0xFFB39CFF), Color(0xFF2A2342)),
    faint = Color(0xFF2B2533),
)

val LocalJishoPalette = staticCompositionLocalOf { PaperPalette }

private val Ink = Color(0xFF2A2233)
private val InkMuted = Color(0xFF6F6779)
private val Paper = Color(0xFFF7F5F1)

/** Warm off-white paper, white cards, and plum-navy ink. The lens blue is the one accent. */
val LightColors = lightColorScheme(
    primary = PaperPalette.sky.strong,
    onPrimary = Color.White,
    primaryContainer = PaperPalette.sky.wash,
    onPrimaryContainer = Color(0xFF203F96),
    inversePrimary = NightPalette.sky.strong,
    secondary = PaperPalette.mint.strong,
    onSecondary = Color.White,
    secondaryContainer = PaperPalette.mint.wash,
    onSecondaryContainer = Color(0xFF0B5A51),
    tertiary = PaperPalette.lilac.strong,
    onTertiary = Color.White,
    tertiaryContainer = PaperPalette.lilac.wash,
    onTertiaryContainer = Color(0xFF3F2491),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDE9E3),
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
    primaryFixed = PaperPalette.sky.wash,
    primaryFixedDim = Color(0xFFD3DEFB),
    onPrimaryFixed = Color(0xFF14297A),
    onPrimaryFixedVariant = Color(0xFF203F96),
    secondaryFixed = PaperPalette.mint.wash,
    secondaryFixedDim = Color(0xFFC5EAE4),
    onSecondaryFixed = Color(0xFF053F39),
    onSecondaryFixedVariant = Color(0xFF0B5A51),
    tertiaryFixed = PaperPalette.lilac.wash,
    tertiaryFixedDim = Color(0xFFDDD2F8),
    onTertiaryFixed = Color(0xFF2A136F),
    onTertiaryFixedVariant = Color(0xFF3F2491),
)

private val NightInk = Color(0xFFF2EDF7)
private val NightPaper = Color(0xFF15121A)

/** The same jobs at night: deep plum paper, lifted cards, and brighter hues. */
val DarkColors = darkColorScheme(
    primary = NightPalette.sky.strong,
    onPrimary = Color(0xFF0E1B4D),
    primaryContainer = NightPalette.sky.wash,
    onPrimaryContainer = Color(0xFFD6E0FF),
    inversePrimary = PaperPalette.sky.strong,
    secondary = NightPalette.mint.strong,
    onSecondary = Color(0xFF00332D),
    secondaryContainer = NightPalette.mint.wash,
    onSecondaryContainer = Color(0xFFBDEEE6),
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
    primaryFixed = Color(0xFFD6E0FF),
    primaryFixedDim = NightPalette.sky.strong,
    onPrimaryFixed = Color(0xFF0E1B4D),
    onPrimaryFixedVariant = Color(0xFF203F96),
    secondaryFixed = Color(0xFFBDEEE6),
    secondaryFixedDim = NightPalette.mint.strong,
    onSecondaryFixed = Color(0xFF00332D),
    onSecondaryFixedVariant = Color(0xFF0B5A51),
    tertiaryFixed = Color(0xFFE3D9FF),
    tertiaryFixedDim = NightPalette.lilac.strong,
    onTertiaryFixed = Color(0xFF261063),
    onTertiaryFixedVariant = Color(0xFF3F2491),
)
