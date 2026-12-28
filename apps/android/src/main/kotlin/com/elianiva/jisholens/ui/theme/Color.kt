package com.elianiva.jisholens.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** One hue per job, each with a strong tone for marks and text and a pale wash for fills. */
@Immutable
data class Hue(val strong: Color, val wash: Color)

/**
 * The app's colors beyond Material's roles. A page is a colored [field] with a pale sheet over
 * it. The main action is [rose] under white. Four paler candies fill the rest, always under
 * [onCandy] ink, by day and at night. The job hues are for small text and marks, so a color always means the same thing.
 */
@Immutable
data class JishoPalette(
    /** The color behind every sheet. */
    val field: Color,
    /** The navigation bar. */
    val nav: Color,
    /** The names and icons on [nav]. */
    val onNav: Color,
    /** The ink on [lemon], [soda], and [melon]. */
    val onCandy: Color,
    /** The unit's image color, behind the logo. */
    val logo: Color,
    /** The lens marks, and the heiban pitch pattern. */
    val sky: Hue,
    /** Links, grammar, and the odaka pattern. */
    val mint: Hue,
    /** Known words and JLPT. */
    val lime: Hue,
    /** Unknown words and the nakadaka pattern. */
    val sun: Hue,
    /** The atamadaka pattern, and the recall card. */
    val berry: Hue,
    /** Study mode and how a word was inflected. */
    val lilac: Hue,
    /** Quiet buttons and hairlines, one step off a card. */
    val faint: Color,
    /** The main action, a picked choice, and a switch that is on: deep enough for [onRose]. */
    val rose: Color = Rose,
    /** The labels and icons on [rose]. */
    val onRose: Color = Color.White,
    /** Decoration without a label, such as the inside of the cat's ears. */
    val pink: Color = oklch(0.82f, 0.11f, 0f),
    /** The word being read, high pitch, and the screen lens. */
    val lemon: Color = oklch(0.9f, 0.13f, 95f),
    /** Anki. */
    val soda: Color = Soda,
    /** Done: a word that is in Anki. */
    val melon: Color = oklch(0.91f, 0.11f, 125f),
)

private val Rose = oklch(0.69f, 0.18f, 3f)
private val Soda = oklch(0.88f, 0.07f, 188f)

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

/**
 * One unit's palettes and color schemes, for day and for night. The scan ones have white cards by
 * day and gray ones at night, where the app's are tinted with Soda. [ScanColors] puts them on.
 */
@Immutable
class UnitTheme(
    val paper: JishoPalette,
    val night: JishoPalette,
    val light: ColorScheme,
    val dark: ColorScheme,
    val scanPaper: JishoPalette,
    val scanNight: JishoPalette,
    val scanLight: ColorScheme,
    val scanDark: ColorScheme,
)

/**
 * A unit's theme. Only the field, the sheet, and the inks take the unit's [hue], in degrees of
 * OKLCH; the candies and the job hues are the same in every unit. Small labels keep
 * an APCA contrast of Lc 60 or more, and running text 75, which `UnitContrastTest` checks.
 */
private fun unitTheme(
    hue: Float,
    logo: Color,
    field: Color = oklch(0.84f, 0.1f, hue),
    nightField: Color = oklch(0.47f, 0.08f, hue),
    nav: Color? = null,
    nightNav: Color = oklch(0.36f, 0.06f, 356f),
): UnitTheme {
    val ink = oklch(0.3f, 0.055f, hue)
    val sheet = oklch(0.994f, 0.006f, 85f)
    val nightSheet = oklch(0.255f, 0.03f, hue)
    val nightInk = oklch(0.96f, 0.015f, hue)
    val paper = JishoPalette(
        field = field,
        nav = nav ?: Rose,
        onNav = if (nav == null) Color.White else ink,
        onCandy = ink,
        logo = logo,
        sky = Hue(oklch(0.53f, 0.12f, 240f), oklch(0.94f, 0.04f, 240f)),
        mint = Hue(oklch(0.53f, 0.12f, 185f), lerp(sheet, Soda, 0.55f)),
        lime = Hue(oklch(0.53f, 0.12f, 130f), oklch(0.95f, 0.07f, 123f)),
        sun = Hue(oklch(0.53f, 0.12f, 80f), oklch(0.95f, 0.07f, 95f)),
        berry = Hue(oklch(0.53f, 0.12f, 0f), oklch(0.94f, 0.04f, 0f)),
        lilac = Hue(oklch(0.53f, 0.12f, 300f), oklch(0.94f, 0.04f, 300f)),
        faint = lerp(sheet, Soda, 0.5f),
    )
    val night = JishoPalette(
        field = nightField,
        nav = nightNav,
        onNav = nightInk,
        onCandy = ink,
        logo = logo,
        sky = Hue(oklch(0.86f, 0.11f, 240f), oklch(0.36f, 0.05f, 240f)),
        mint = Hue(oklch(0.86f, 0.11f, 185f), oklch(0.36f, 0.05f, 185f)),
        lime = Hue(oklch(0.86f, 0.11f, 130f), oklch(0.36f, 0.05f, 130f)),
        sun = Hue(oklch(0.86f, 0.11f, 90f), oklch(0.36f, 0.05f, 95f)),
        berry = Hue(oklch(0.86f, 0.11f, 0f), oklch(0.36f, 0.05f, 0f)),
        lilac = Hue(oklch(0.86f, 0.11f, 300f), oklch(0.36f, 0.05f, 300f)),
        faint = lerp(nightSheet, Soda, 0.24f),
    )
    fun day(palette: JishoPalette, sheet: Color, card: Color, raised: Color) =
        lightColorScheme().candy(palette, sheet, ink, muted = oklch(0.5f, 0.05f, hue), onStrong = Color.White, card = card, raised = raised)
            .copy(error = oklch(0.53f, 0.16f, 18f), errorContainer = oklch(0.94f, 0.04f, 15f), onErrorContainer = oklch(0.4f, 0.12f, 18f))
    fun dusk(palette: JishoPalette, sheet: Color, card: Color, raised: Color) =
        darkColorScheme().candy(palette, sheet, nightInk, muted = oklch(0.85f, 0.035f, hue), onStrong = nightSheet, card = card, raised = raised)
            .copy(error = oklch(0.85f, 0.09f, 15f), errorContainer = oklch(0.36f, 0.08f, 18f), onErrorContainer = oklch(0.93f, 0.04f, 15f))
    val scanPaper = paper.copy(mint = paper.mint.copy(wash = oklch(0.95f, 0.03f, 185f)), faint = oklch(0.94f, 0.006f, 85f))
    val scanNight = night.copy(faint = oklch(0.41f, 0.015f, hue))
    return UnitTheme(
        paper = paper,
        night = night,
        light = day(paper, sheet, card = lerp(sheet, Soda, 0.28f), raised = lerp(sheet, Soda, 0.38f)),
        dark = dusk(night, nightSheet, card = lerp(nightSheet, Soda, 0.11f), raised = lerp(nightSheet, Soda, 0.17f)),
        scanPaper = scanPaper,
        scanNight = scanNight,
        scanLight = day(scanPaper, oklch(0.972f, 0.004f, 85f), card = Color.White, raised = Color.White),
        scanDark = dusk(scanNight, oklch(0.255f, 0.013f, hue), card = oklch(0.32f, 0.014f, hue), raised = oklch(0.35f, 0.014f, hue)),
    )
}

/** Material's roles from the palette: cards sit on [card], and dialogs on [raised]. */
private fun ColorScheme.candy(
    palette: JishoPalette,
    sheet: Color,
    ink: Color,
    muted: Color,
    onStrong: Color,
    card: Color,
    raised: Color,
): ColorScheme {
    return copy(
        primary = palette.mint.strong,
        onPrimary = onStrong,
        primaryContainer = palette.mint.wash,
        onPrimaryContainer = ink,
        inversePrimary = palette.soda,
        secondary = palette.sky.strong,
        onSecondary = onStrong,
        secondaryContainer = palette.sky.wash,
        onSecondaryContainer = ink,
        tertiary = palette.lilac.strong,
        onTertiary = onStrong,
        tertiaryContainer = palette.lilac.wash,
        onTertiaryContainer = ink,
        background = sheet,
        onBackground = ink,
        surface = sheet,
        onSurface = ink,
        surfaceVariant = palette.faint,
        onSurfaceVariant = muted,
        surfaceTint = Color.Transparent,
        inverseSurface = ink,
        inverseOnSurface = sheet,
        outline = lerp(sheet, muted, 0.55f),
        outlineVariant = palette.faint,
        surfaceBright = sheet,
        surfaceDim = raised,
        surfaceContainerLowest = sheet,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
    )
}

/** Virtual Singer: Soda, the default. */
val VirtualSingerTheme = unitTheme(
    hue = 215f,
    logo = oklch(0.765f, 0.125f, 183.7f),
    field = oklch(0.84f, 0.1f, 186f),
    nightField = oklch(0.47f, 0.075f, 188f),
)

/** Leo/need: blueberry. */
val LeoNeedTheme = unitTheme(hue = 271.7f, logo = oklch(0.521f, 0.206f, 271.7f))

/** MORE MORE JUMP!: melon. */
val MoreMoreJumpTheme = unitTheme(hue = 134.1f, logo = oklch(0.814f, 0.202f, 134.1f))

/** Vivid BAD SQUAD: strawberry. Its field is already pink, so the navigation bar is soda. */
val VividBadSquadTheme = unitTheme(hue = 2f, logo = oklch(0.611f, 0.239f, 8.6f), nav = Soda, nightNav = oklch(0.41f, 0.05f, 190f))

/** Wonderlands×Showtime: orange. */
val WonderlandsShowtimeTheme = unitTheme(hue = 64.6f, logo = oklch(0.772f, 0.174f, 64.6f))

/** 25-ji, Nightcord de.: grape. */
val NightcordTheme = unitTheme(hue = 319.3f, logo = oklch(0.507f, 0.147f, 319.3f))

val LocalJishoPalette = staticCompositionLocalOf { VirtualSingerTheme.paper }
