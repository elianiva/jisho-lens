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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.elianiva.jisholens.data.UnitColor
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion

/**
 * The paper and night themes in the colors of [unitColor], with spring motion and the Allo
 * type scale. Wallpaper colors replace the scheme when the reader turns them on, on Android 12
 * and later; the job hues in [JishoPalette] stay the same either way, so their meaning does
 * not change.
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
    val colors = remember(context, darkTheme, dynamicColor, unit) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            darkTheme -> unit.dark
            else -> unit.light
        }
    }
    // Looping decoration stops when the system animator scale is off.
    val motion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val headwordFamily = remember(headwordTypeface) { headwordTypeface?.let { FontFamily(it) } }
    CompositionLocalProvider(
        LocalJishoPalette provides if (darkTheme) unit.night else unit.paper,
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

/** The job hues of the current theme. */
@Suppress("UnusedReceiverParameter")
val MaterialTheme.palette: JishoPalette
    @Composable @ReadOnlyComposable get() = LocalJishoPalette.current

/** The unit the reader picked, for drawings that dress up for it, such as the cat's costume. */
val LocalUnitColor = staticCompositionLocalOf { UnitColor.VIRTUAL_SINGER }

/** The colors of this unit. */
val UnitColor.theme: UnitTheme
    get() = when (this) {
        UnitColor.VIRTUAL_SINGER -> VirtualSingerTheme
        UnitColor.LEO_NEED -> LeoNeedTheme
        UnitColor.MORE_MORE_JUMP -> MoreMoreJumpTheme
        UnitColor.VIVID_BAD_SQUAD -> VividBadSquadTheme
        UnitColor.WONDERLANDS_SHOWTIME -> WonderlandsShowtimeTheme
        UnitColor.NIGHTCORD -> NightcordTheme
    }
