package com.elianiva.jisholens.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.palette

/** The four tab icons. */
enum class TabGlyph { Lookup, Scan, Read, Settings }

/**
 * A tab icon in the mascot's hand: ink lines, a card fill, and blush. Each one hides a cat:
 * the magnifier's glass is a face with ears, the camera has ears, a cat peeks over the book,
 * and the gear has a face. The selected one fills with [selectedFill] and smiles.
 */
@Composable
fun TabIcon(
    glyph: TabGlyph,
    selected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    selectedFill: Color = MaterialTheme.palette.mint.wash,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val blush = MaterialTheme.palette.berry.strong.copy(alpha = 0.4f)
    val fill by animateColorAsState(
        if (selected) selectedFill else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "tab-icon-fill",
    )
    Canvas(modifier.size(size)) {
        val glyphs = Glyphs(this, size.toPx() / 28f, ink, fill, blush, selected)
        // Each drawing fills its box differently: the gear's teeth reach the corners and the
        // magnifier leaves them empty. These scales give all four the same optical size.
        val optical = when (glyph) {
            TabGlyph.Lookup -> 1f
            TabGlyph.Scan -> 0.96f
            TabGlyph.Read -> 0.94f
            TabGlyph.Settings -> 0.9f
        }
        scale(optical) {
            when (glyph) {
                TabGlyph.Lookup -> glyphs.lookup()
                TabGlyph.Scan -> glyphs.scan()
                TabGlyph.Read -> glyphs.read()
                TabGlyph.Settings -> glyphs.settings()
            }
        }
    }
}

/** Draws on a 28 by 28 grid, scaled by [unit]. */
private class Glyphs(
    val scope: DrawScope,
    val unit: Float,
    val ink: Color,
    val fill: Color,
    val blush: Color,
    val happy: Boolean,
) {
    val line = Stroke(width = 1.9f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun p(x: Float, y: Float) = Offset(x * unit, y * unit)

    fun path(block: Path.() -> Unit) = Path().apply(block)

    fun Path.move(x: Float, y: Float) = moveTo(x * unit, y * unit)
    fun Path.line(x: Float, y: Float) = lineTo(x * unit, y * unit)
    fun Path.quad(cx: Float, cy: Float, x: Float, y: Float) = quadraticTo(cx * unit, cy * unit, x * unit, y * unit)
    fun Path.cubic(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float) =
        cubicTo(ax * unit, ay * unit, bx * unit, by * unit, x * unit, y * unit)

    fun shape(path: Path) = with(scope) {
        drawPath(path, fill)
        drawPath(path, ink, style = line)
    }

    /** Two eyes, cheeks, and a small mouth, centered on [cx] with the eyes at [eyeY]. */
    fun face(cx: Float, eyeY: Float, gap: Float = 2.6f, cheeks: Boolean = true, mouth: Boolean = true) = with(scope) {
        val thin = Stroke(width = 1.5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (x in listOf(cx - gap, cx + gap)) {
            if (happy) {
                drawPath(path { move(x - 1.2f, eyeY + 0.5f); quad(x, eyeY - 1.3f, x + 1.2f, eyeY + 0.5f) }, ink, style = thin)
            } else {
                drawCircle(ink, radius = 0.95f * unit, center = p(x, eyeY))
            }
        }
        if (cheeks) {
            for (x in listOf(cx - gap - 1.9f, cx + gap + 1.9f)) {
                drawOval(blush, topLeft = p(x - 1.2f, eyeY + 1.3f), size = Size(2.4f * unit, 1.3f * unit))
            }
        }
        if (mouth) {
            drawPath(path { move(cx - 0.9f, eyeY + 1.9f); quad(cx, eyeY + 2.8f, cx + 0.9f, eyeY + 1.9f) }, ink, style = thin)
        }
    }

    /** A magnifier: the glass is a cat's head with ears, and the handle trails down right. */
    fun lookup() = with(scope) {
        drawLine(ink, p(17.4f, 17.4f), p(24.2f, 24.2f), 3.6f * unit, StrokeCap.Round)
        shape(
            path {
                move(5.6f, 7.6f)
                line(5.4f, 2.9f)
                line(9.4f, 4.6f)
                quad(12f, 3.6f, 14.6f, 4.6f)
                line(18.6f, 2.9f)
                line(18.4f, 7.6f)
                cubic(21.6f, 12f, 20f, 20f, 12f, 20.2f)
                cubic(4f, 20f, 2.4f, 12f, 5.6f, 7.6f)
                close()
            },
        )
        face(12f, 11.8f)
    }

    /** A camera with cat ears, a big lens, and a glint. */
    fun scan() = with(scope) {
        shape(path { move(5.6f, 10f); line(7.6f, 4.4f); line(11.4f, 9f) })
        shape(path { move(16.6f, 9f); line(20.4f, 4.4f); line(22.4f, 10f) })
        val body = path {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 2.6f * unit, top = 8.6f * unit, right = 25.4f * unit, bottom = 23.6f * unit,
                    cornerRadius = CornerRadius(5f * unit),
                ),
            )
        }
        shape(body)
        val lens = path { addOval(androidx.compose.ui.geometry.Rect(p(9.2f, 10.8f), p(18.8f, 20.4f))) }
        drawPath(lens, ink.copy(alpha = 0.08f))
        drawPath(lens, ink, style = line)
        drawCircle(ink, radius = 1.1f * unit, center = p(12.4f, 13.9f))
        for (x in listOf(5.6f, 22.4f)) {
            drawOval(blush, topLeft = p(x - 1.3f, 17.4f), size = Size(2.6f * unit, 1.4f * unit))
        }
        drawCircle(ink, radius = 0.95f * unit, center = p(21.6f, 12f))
    }

    /** A cat peeks over an open book and rests its paws on the pages. */
    fun read() = with(scope) {
        shape(
            path {
                move(8.4f, 13f)
                line(8.6f, 1.8f)
                line(12.1f, 4.2f)
                quad(14f, 3.6f, 15.9f, 4.2f)
                line(19.4f, 1.8f)
                line(19.6f, 13f)
                close()
            },
        )
        face(14f, 7.6f, gap = 2.3f, cheeks = false, mouth = false)
        shape(
            path {
                move(14f, 13.8f)
                cubic(10.6f, 11.6f, 6.6f, 11.4f, 2.8f, 12.8f)
                line(2.8f, 24f)
                cubic(6.6f, 22.6f, 10.6f, 22.8f, 14f, 25f)
                cubic(17.4f, 22.8f, 21.4f, 22.6f, 25.2f, 24f)
                line(25.2f, 12.8f)
                cubic(21.4f, 11.4f, 17.4f, 11.6f, 14f, 13.8f)
                close()
            },
        )
        drawLine(ink, p(14f, 14f), p(14f, 24.6f), line.width, StrokeCap.Round)
        for (x in listOf(10.6f, 17.4f)) {
            shape(path { addOval(androidx.compose.ui.geometry.Rect(p(x - 1.9f, 11.2f), p(x + 1.9f, 14.6f))) })
        }
        for (x in listOf(7.2f, 20.8f)) {
            drawOval(blush, topLeft = p(x - 1.4f, 18f), size = Size(2.8f * unit, 1.5f * unit))
        }
    }

    /** A soft gear with a face. */
    fun settings() = with(scope) {
        val center = p(14f, 14f)
        repeat(6) { index ->
            rotate(index * 60f + 30f, pivot = center) {
                val tooth = path {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = 11.4f * unit, top = 1.8f * unit, right = 16.6f * unit, bottom = 9f * unit,
                            cornerRadius = CornerRadius(1.8f * unit),
                        ),
                    )
                }
                drawPath(tooth, fill)
                drawPath(tooth, ink, style = line)
            }
        }
        val body = path { addOval(androidx.compose.ui.geometry.Rect(p(4.6f, 4.6f), p(23.4f, 23.4f))) }
        drawPath(body, fill)
        drawPath(body, ink, style = line)
        face(14f, 13.4f)
    }
}
