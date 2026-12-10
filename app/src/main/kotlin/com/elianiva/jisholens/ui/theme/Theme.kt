package com.elianiva.jisholens.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

/**
 * The paper and night themes, with spring motion and the Allo type scale. Wallpaper colors
 * replace the neutral roles when the reader turns them on, on Android 12 and later; the job
 * hues in [JishoPalette] stay the same either way, so their meaning does not change.
 */
@Composable
fun JishoLensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalJishoPalette provides if (darkTheme) NightPalette else PaperPalette) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.expressive(),
            shapes = Shapes(),
            typography = AppTypography,
            content = content,
        )
    }
}

/** The job hues of the current theme. */
@Suppress("UnusedReceiverParameter")
val MaterialTheme.palette: JishoPalette
    @Composable @ReadOnlyComposable get() = LocalJishoPalette.current
