package com.elianiva.jisholens.ui.theme

import androidx.compose.ui.graphics.Color
import com.elianiva.jisholens.data.UnitColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** Every unit keeps labels at Lc 60 or more, and its ink at Lc 75 on what running text sits on. */
class UnitContrastTest {
    /**
     * The APCA lightness contrast (Lc) of [text] on [ground], from APCA-W3 0.1.9. Unlike the WCAG
     * ratio it follows how the eye sees text, so it tells light text on a color from dark text on it.
     */
    private fun contrast(text: Color, ground: Color): Float {
        fun y(c: Color): Float {
            val y = 0.2126729f * c.red.pow(2.4f) + 0.7151522f * c.green.pow(2.4f) + 0.0721750f * c.blue.pow(2.4f)
            return if (y < 0.022f) y + (0.022f - y).pow(1.414f) else y
        }
        val t = y(text)
        val g = y(ground)
        val lc = if (g > t) (g.pow(0.56f) - t.pow(0.57f)) * 1.14f else (t.pow(0.62f) - g.pow(0.65f)) * 1.14f
        return if (lc < 0.1f) 0f else (lc - 0.027f) * 100
    }

    @Test
    fun `contrast matches the APCA reference values`() {
        val gray = Color(0xFF888888)
        assertEquals(63.06f, contrast(gray, Color.White), 0.05f)
        assertEquals(68.54f, contrast(Color.White, gray), 0.05f)
    }

    @Test
    fun `text in every unit is readable`() {
        val failures = mutableListOf<String>()
        for (unit in UnitColor.entries) {
            val theme = unit.theme
            val schemes = listOf(
                Triple("light", theme.light, theme.paper),
                Triple("dark", theme.dark, theme.night),
                Triple("scan light", theme.scanLight, theme.scanPaper),
                Triple("scan dark", theme.scanDark, theme.scanNight),
            )
            for ((name, scheme, palette) in schemes) {
                val grounds = mapOf(
                    "paper" to scheme.surface,
                    "card" to scheme.surfaceContainerLow,
                    "dialog" to scheme.surfaceContainerHigh,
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
                    put("ink on the field", scheme.onSurface to palette.field)
                    put("names on the navigation bar", palette.onNav to palette.nav)
                    val candies = mapOf("lemon" to palette.lemon, "soda" to palette.soda, "melon" to palette.melon)
                    for ((candy, color) in candies) put("ink on $candy", palette.onCandy to color)
                    put("labels on rose", palette.onRose to palette.rose)
                    put("ink on the recall card", scheme.onSurface to palette.berry.wash)
                    for ((hue, colors) in hues) {
                        put("$hue on its wash", colors.strong to colors.wash)
                        put("$hue on paper", colors.strong to scheme.surface)
                        put("$hue on card", colors.strong to scheme.surfaceContainerLow)
                    }
                }
                for ((pair, colors) in pairs) {
                    val lc = contrast(colors.first, colors.second)
                    val least = if (pair.startsWith("ink on") && pair != "ink on the field") 75f else 60f
                    if (lc < least) failures += "$unit $name: $pair is Lc %.1f".format(lc)
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
