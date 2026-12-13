package com.elianiva.jisholens.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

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
    /** The unit's image color, behind the logo. */
    val logo: Color = MikuTeal,
    /** The home screen's first card, the screen lens: sky, or the unit's own color. */
    val feature: Hue = sky,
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
private val InkMuted = Color(0xFF6A6274)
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

/*
 * Unit colors. A unit's image color becomes the accent, in the mint slot, and every neutral
 * takes its hue: the paper, the cards, the containers, the hairlines, and the ink. The job hue closest to the unit color would read as the accent, so it takes
 * Miku teal instead: each unit has its own Miku. Each other job hue takes the image color of
 * the member nearest it, within 50 degrees of OKLCH hue, so a job keeps its family of color;
 * a job no member is near keeps its default. The tones come from those colors in OKLCH, and
 * pass the same 4.5:1 rule as the six hues, on the unit's paper and on night cards.
 */

/** The accent roles of one unit in one theme. */
private class UnitTones(
    val accent: Hue,
    val onAccent: Color,
    val onAccentContainer: Color,
)

/** An sRGB color from OKLCH lightness, chroma, and hue in degrees, with chroma lowered until it fits. */
internal fun oklch(lightness: Float, chroma: Float, hue: Float): Color {
    fun encode(x: Float) = if (x <= 0.0031308f) 12.92f * x else 1.055f * x.pow(1 / 2.4f) - 0.055f
    var c = chroma
    while (true) {
        val a = c * cos(hue * PI.toFloat() / 180)
        val b = c * sin(hue * PI.toFloat() / 180)
        val l = (lightness + 0.3963377774f * a + 0.2158037573f * b).pow(3)
        val m = (lightness - 0.1055613458f * a - 0.0638541728f * b).pow(3)
        val s = (lightness - 0.0894841775f * a - 1.2914855480f * b).pow(3)
        val rgb = floatArrayOf(
            4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s,
            -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s,
            -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s,
        )
        if (c < 0.001f || rgb.all { it in -0.0001f..1.0001f }) {
            return Color(encode(rgb[0].coerceIn(0f, 1f)), encode(rgb[1].coerceIn(0f, 1f)), encode(rgb[2].coerceIn(0f, 1f)))
        }
        c -= 0.002f
    }
}

/** The home screen's first card in the unit's [hue], a step deeper than the paper so it stands off it. */
private fun feature(hue: Float, dark: Boolean) =
    if (dark) Hue(oklch(0.84f, 0.13f, hue), oklch(0.33f, 0.08f, hue)) else Hue(oklch(0.44f, 0.16f, hue), oklch(0.895f, 0.07f, hue))

/** The faint fill of a unit's paper or night, in its [hue]. */
private fun faint(hue: Float, dark: Boolean) = if (dark) oklch(0.28f, 0.05f, hue) else oklch(0.915f, 0.036f, hue)

/**
 * One unit's scheme: the accent roles from [tones], the secondary and tertiary roles from the
 * palette's sky and lilac, and every neutral in the unit's [hue]. [light] also gives the fixed
 * roles, which Material keeps the same in both themes.
 */
private fun ColorScheme.withUnit(
    hue: Float,
    dark: Boolean,
    palette: JishoPalette,
    tones: UnitTones,
    light: UnitTones,
    fixedDim: Color,
    onFixed: Color,
    inversePrimary: Color,
): ColorScheme {
    // Cards are a clear pastel of the unit, lighter than the paper by day and above it at night.
    val paper = if (dark) oklch(0.165f, 0.035f, hue) else oklch(0.955f, 0.03f, hue)
    val ink = if (dark) oklch(0.95f, 0.015f, hue) else oklch(0.27f, 0.05f, hue)
    val card = if (dark) oklch(0.235f, 0.05f, hue) else oklch(0.985f, 0.022f, hue)
    val tone = { l: Float, c: Float -> oklch(l, c, hue) }
    return copy(
        primary = tones.accent.strong,
        onPrimary = tones.onAccent,
        primaryContainer = tones.accent.wash,
        onPrimaryContainer = tones.onAccentContainer,
        inversePrimary = inversePrimary,
        primaryFixed = light.accent.wash,
        primaryFixedDim = fixedDim,
        onPrimaryFixed = onFixed,
        onPrimaryFixedVariant = light.onAccentContainer,
        secondary = palette.sky.strong,
        onSecondary = if (dark) paper else Color.White,
        secondaryContainer = palette.sky.wash,
        onSecondaryContainer = ink,
        tertiary = palette.lilac.strong,
        onTertiary = if (dark) paper else Color.White,
        tertiaryContainer = palette.lilac.wash,
        onTertiaryContainer = ink,
        background = paper,
        onBackground = ink,
        surface = paper,
        onSurface = ink,
        surfaceVariant = faint(hue, dark),
        onSurfaceVariant = if (dark) tone(0.75f, 0.035f) else tone(0.47f, 0.05f),
        inverseSurface = ink,
        inverseOnSurface = if (dark) tone(0.27f, 0.05f) else tone(0.96f, 0.012f),
        outline = if (dark) tone(0.47f, 0.04f) else tone(0.72f, 0.035f),
        outlineVariant = faint(hue, dark),
        scrim = tone(0.12f, 0.03f),
        surfaceBright = if (dark) tone(0.29f, 0.055f) else card,
        surfaceDim = if (dark) paper else tone(0.89f, 0.035f),
        surfaceContainerLowest = if (dark) tone(0.14f, 0.03f) else card,
        surfaceContainerLow = card,
        surfaceContainer = if (dark) tone(0.2f, 0.042f) else tone(0.94f, 0.032f),
        surfaceContainerHigh = if (dark) tone(0.265f, 0.052f) else tone(0.92f, 0.036f),
        surfaceContainerHighest = if (dark) tone(0.29f, 0.055f) else tone(0.905f, 0.038f),
    )
}

/** One unit's palettes and color schemes, for paper and for night. */
@Immutable
class UnitTheme(val paper: JishoPalette, val night: JishoPalette, val light: ColorScheme, val dark: ColorScheme)

private fun unitTheme(
    image: Color,
    hue: Float,
    paper: JishoPalette,
    night: JishoPalette,
    light: UnitTones,
    dark: UnitTones,
    fixedDim: Color,
    onFixed: Color,
): UnitTheme = UnitTheme(
    paper = paper.copy(mint = light.accent, faint = faint(hue, dark = false), logo = image, feature = feature(hue, dark = false)),
    night = night.copy(mint = dark.accent, faint = faint(hue, dark = true), logo = image, feature = feature(hue, dark = true)),
    light = LightColors.withUnit(hue, false, paper, light, light, fixedDim, onFixed, inversePrimary = dark.accent.strong),
    dark = DarkColors.withUnit(hue, true, night, dark, light, fixedDim, onFixed, inversePrimary = light.accent.strong),
)

/** Virtual Singer: Miku teal, the default. */
val VirtualSingerTheme = UnitTheme(PaperPalette, NightPalette, LightColors, DarkColors)

/** Leo/need #4455DD: Shiho as lime, Saki as sun, Honami as berry, and Miku teal as sky. */
val LeoNeedTheme = unitTheme(
    image = Color(0xFF4455DD),
    hue = 271.7f,
    paper = PaperPalette.copy(
        sky = PaperPalette.mint,
        lime = Hue(Color(0xFF5E7102), Color(0xFFE7F4C7)),
        sun = Hue(Color(0xFF7B6805), Color(0xFFF8EDC0)),
        berry = Hue(Color(0xFFBD383E), Color(0xFFFEE7E5)),
    ),
    night = NightPalette.copy(
        sky = NightPalette.mint,
        lime = Hue(Color(0xFFB1CC53), Color(0xFF313A13)),
        sun = Hue(Color(0xFFDABC33), Color(0xFF3F350A)),
        berry = Hue(Color(0xFFFFA09C), Color(0xFF502827)),
    ),
    light = UnitTones(Hue(Color(0xFF4A5DD9), Color(0xFFE6ECFF)), Color.White, Color(0xFF2B3771)),
    dark = UnitTones(Hue(Color(0xFFA7BAFF), Color(0xFF2A3354)), Color(0xFF161E43), Color(0xFFDBE4FF)),
    fixedDim = Color(0xFFC9D6FF),
    onFixed = Color(0xFF19224D),
)

/** MORE MORE JUMP! #88DD44: Haruka as sky, Minori as sun, Airi as berry, and Miku teal as lime. */
val MoreMoreJumpTheme = unitTheme(
    image = Color(0xFF88DD44),
    hue = 134.1f,
    paper = PaperPalette.copy(
        lime = PaperPalette.mint,
        sky = Hue(Color(0xFF3D6D9A), Color(0xFFE0EFFE)),
        sun = Hue(Color(0xFF8B5F40), Color(0xFFFFE8D9)),
        berry = Hue(Color(0xFF9C5171), Color(0xFFFEE5EE)),
    ),
    night = NightPalette.copy(
        lime = NightPalette.mint,
        sky = Hue(Color(0xFF90C3F6), Color(0xFF1B3753)),
        sun = Hue(Color(0xFFE4B291), Color(0xFF4D2C14)),
        berry = Hue(Color(0xFFF5A0C2), Color(0xFF4D2837)),
    ),
    light = UnitTones(Hue(Color(0xFF407800), Color(0xFFDDF6CE)), Color.White, Color(0xFF254804)),
    dark = UnitTones(Hue(Color(0xFF94D36B), Color(0xFF283C1B)), Color(0xFF122801), Color(0xFFD7EDCB)),
    fixedDim = Color(0xFFC2E4AE),
    onFixed = Color(0xFF152E00),
)

/** Vivid BAD SQUAD #EE1166: Toya as sky, Akito as sun, and Miku teal as berry. */
val VividBadSquadTheme = unitTheme(
    image = Color(0xFFEE1166),
    hue = 8.6f,
    paper = PaperPalette.copy(
        berry = PaperPalette.mint,
        sky = Hue(Color(0xFF036AC5), Color(0xFFE1EEFE)),
        sun = Hue(Color(0xFFAF4B02), Color(0xFFFFE7DC)),
    ),
    night = NightPalette.copy(
        berry = NightPalette.mint,
        sky = Hue(Color(0xFF8FC2FE), Color(0xFF1E3753)),
        sun = Hue(Color(0xFFFEA478), Color(0xFF4E2B19)),
    ),
    light = UnitTones(Hue(Color(0xFFC42A59), Color(0xFFFFE6E9)), Color.White, Color(0xFF662132)),
    dark = UnitTones(Hue(Color(0xFFFF9DAE), Color(0xFF4F272F)), Color(0xFF3C101B), Color(0xFFFFDADF)),
    fixedDim = Color(0xFFFEC7CF),
    onFixed = Color(0xFF45111E),
)

/** Wonderlands×Showtime #FF9900: Nene as lime, Emu as berry, Rui as lilac, and Miku teal as sun. */
val WonderlandsShowtimeTheme = unitTheme(
    image = Color(0xFFFF9900),
    hue = 64.6f,
    paper = PaperPalette.copy(
        sun = PaperPalette.mint,
        lime = Hue(Color(0xFF047B51), Color(0xFFCBFAE0)),
        berry = Hue(Color(0xFFBA2F81), Color(0xFFFFE5F0)),
        lilac = Hue(Color(0xFF8552B3), Color(0xFFF2E8FE)),
    ),
    night = NightPalette.copy(
        sun = NightPalette.mint,
        lime = Hue(Color(0xFF4FDB9D), Color(0xFF133F2B)),
        berry = Hue(Color(0xFFFF97CC), Color(0xFF4C283A)),
        lilac = Hue(Color(0xFFD2A8FF), Color(0xFF3D2D4E)),
    ),
    light = UnitTones(Hue(Color(0xFF985901), Color(0xFFFFE8D4)), Color.White, Color(0xFF593301)),
    dark = UnitTones(Hue(Color(0xFFFFA84A), Color(0xFF4A2E10)), Color(0xFF341B00), Color(0xFFFDDEC3)),
    fixedDim = Color(0xFFFDCDA0),
    onFixed = Color(0xFF3A1F01),
)

/** 25-ji, Nightcord de. #884499: Mafuyu as sky, Ena as sun, Kanade as berry, and Miku teal as lilac. */
val NightcordTheme = unitTheme(
    image = Color(0xFF884499),
    hue = 319.3f,
    paper = PaperPalette.copy(
        lilac = PaperPalette.mint,
        sky = Hue(Color(0xFF6463A4), Color(0xFFEAEBFE)),
        sun = Hue(Color(0xFF826444), Color(0xFFFFE9D3)),
        berry = Hue(Color(0xFFA04E70), Color(0xFFFFE5ED)),
    ),
    night = NightPalette.copy(
        lilac = NightPalette.mint,
        sky = Hue(Color(0xFFB5B6FD), Color(0xFF313153)),
        sun = Hue(Color(0xFFD9B794), Color(0xFF4A2F0F)),
        berry = Hue(Color(0xFFF99EC1), Color(0xFF4D2837)),
    ),
    light = UnitTones(Hue(Color(0xFF914CA2), Color(0xFFF9E5FE)), Color.White, Color(0xFF53295E)),
    dark = UnitTones(Hue(Color(0xFFE69EF9), Color(0xFF432B49)), Color(0xFF301536), Color(0xFFF4DBFA)),
    fixedDim = Color(0xFFEFC7F9),
    onFixed = Color(0xFF37173F),
)
