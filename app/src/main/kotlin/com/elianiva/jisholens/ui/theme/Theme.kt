package com.elianiva.jisholens.ui.theme

import android.graphics.Typeface
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.elianiva.jisholens.data.Settings as AppSettings
import com.elianiva.jisholens.data.UnitColor
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion

/**
 * The day and night themes in the colors of [unitColor], with spring motion and the Allo
 * type scale. Wallpaper colors replace the scheme and the field when the reader turns them on,
 * on Android 12 and later; the candies and the job hues in [JishoPalette] stay the same either
 * way, so their meaning does not change.
 * [headwordTypeface] is the downloaded headword face, read through [headword].
 */
@Composable
fun JishoLensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    unitColor: UnitColor = UnitColor.VIRTUAL_SINGER,
    headwordTypeface: Typeface? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // A wallpaper scheme reads about 60 system colors and is a new object each time, which
    // would invalidate every reader of the theme, so it is built once per setting.
    val unit = unitColor.theme
    val wallpaper = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = remember(context, darkTheme, wallpaper, unit) {
        when {
            // Checked again here, because lint cannot see it through the variable.
            wallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            darkTheme -> unit.dark
            else -> unit.light
        }
    }
    val palette = remember(colors, darkTheme, wallpaper, unit) {
        val base = if (darkTheme) unit.night else unit.paper
        // A third of the way from the sheet to the accent is as deep as a unit's field, and keeps the ink readable.
        val field = lerp(colors.surface, colors.primary, 0.35f)
        // The bar takes the wallpaper's second accent, as deep as the field.
        val nav = lerp(colors.surface, colors.tertiary, 0.35f)
        if (wallpaper) base.copy(field = field, nav = nav, onNav = colors.onSurface, faint = colors.surfaceContainerHighest) else base
    }
    // Looping decoration stops when the system animator scale is off.
    val motion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val headwordFamily = remember(headwordTypeface) { headwordTypeface?.let { FontFamily(it) } }
    CompositionLocalProvider(
        LocalJishoPalette provides palette,
        LocalDecorativeMotion provides motion,
        LocalHeadwordFamily provides headwordFamily,
        LocalUnitColor provides unitColor,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.expressive(),
            shapes = AppShapes,
            typography = AppTypography,
            content = content,
        )
    }
}

/** The theme that [settings] ask for. */
@Composable
fun JishoLensTheme(settings: AppSettings, headwordTypeface: Typeface?, content: @Composable () -> Unit) {
    JishoLensTheme(
        darkTheme = settings.theme.isDark(isSystemInDarkTheme()),
        dynamicColor = settings.dynamicColor,
        unitColor = settings.unitColor,
        headwordTypeface = headwordTypeface,
        content = content,
    )
}

/** White cards, gray at night, for the lens and the photo scan. Wallpaper colors stay as they are. */
@Composable
fun ScanColors(content: @Composable () -> Unit) {
    val unit = LocalUnitColor.current.theme
    val current = MaterialTheme.colorScheme
    val (colors, palette) = when {
        current === unit.light -> unit.scanLight to unit.scanPaper
        current === unit.dark -> unit.scanDark to unit.scanNight
        else -> current to MaterialTheme.palette
    }
    CompositionLocalProvider(LocalJishoPalette provides palette) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}

/** The candies, the field, and the job hues of the current theme. */
@Suppress("UnusedReceiverParameter")
val MaterialTheme.palette: JishoPalette
    @Composable @ReadOnlyComposable get() = LocalJishoPalette.current

/** The unit the reader picked, for drawings that dress up for it, such as the cat's costume. */
val LocalUnitColor = staticCompositionLocalOf { UnitColor.VIRTUAL_SINGER }

val UnitColor.theme: UnitTheme
    get() = when (this) {
        UnitColor.VIRTUAL_SINGER -> VirtualSingerTheme
        UnitColor.LEO_NEED -> LeoNeedTheme
        UnitColor.MORE_MORE_JUMP -> MoreMoreJumpTheme
        UnitColor.VIVID_BAD_SQUAD -> VividBadSquadTheme
        UnitColor.WONDERLANDS_SHOWTIME -> WonderlandsShowtimeTheme
        UnitColor.NIGHTCORD -> NightcordTheme
    }
