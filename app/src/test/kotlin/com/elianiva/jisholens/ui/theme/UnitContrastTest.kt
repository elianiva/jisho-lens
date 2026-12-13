package com.elianiva.jisholens.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.elianiva.jisholens.data.UnitColor
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every unit keeps small text at 4.5:1 or more, on paper, on cards, and on its own wash. */
class UnitContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun `text in every unit passes 4_5 to 1`() {
        val failures = mutableListOf<String>()
        for (unit in UnitColor.entries) {
            val theme = unit.theme
            for ((name, scheme, palette) in listOf(Triple("light", theme.light, theme.paper), Triple("dark", theme.dark, theme.night))) {
                val grounds = mapOf(
                    "paper" to scheme.surface,
                    "card" to scheme.surfaceContainerLow,
                    "field" to scheme.surfaceContainerHigh,
                    "faint" to palette.faint,
                )
                val pairs = buildMap {
                    for ((ground, color) in grounds) {
                        put("ink on $ground", scheme.onSurface to color)
                        put("muted ink on $ground", scheme.onSurfaceVariant to color)
                    }
                    put("accent on paper", scheme.primary to scheme.surface)
                    put("accent on card", scheme.primary to scheme.surfaceContainerLow)
                    put("on accent", scheme.onPrimary to scheme.primary)
                    put("on accent container", scheme.onPrimaryContainer to scheme.primaryContainer)
                    put("on secondary container", scheme.onSecondaryContainer to scheme.secondaryContainer)
                    put("on tertiary container", scheme.onTertiaryContainer to scheme.tertiaryContainer)
                    val hues = mapOf(
                        "sky" to palette.sky, "mint" to palette.mint, "lime" to palette.lime,
                        "sun" to palette.sun, "berry" to palette.berry, "lilac" to palette.lilac,
                    )
                    put("ink on feature", scheme.onSurface to palette.feature.wash)
                    put("muted ink on feature", scheme.onSurfaceVariant to palette.feature.wash)
                    put("feature on its wash", palette.feature.strong to palette.feature.wash)
                    for ((hue, colors) in hues) {
                        put("$hue on its wash", colors.strong to colors.wash)
                        put("$hue on paper", colors.strong to scheme.surface)
                        put("$hue on card", colors.strong to scheme.surfaceContainerLow)
                    }
                }
                for ((pair, colors) in pairs) {
                    val ratio = contrast(colors.first, colors.second)
                    if (ratio < 4.5f) failures += "$unit $name: $pair is %.2f".format(ratio)
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
