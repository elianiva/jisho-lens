package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.elianiva.jisholens.data.UnitColor
import com.elianiva.jisholens.ui.theme.JishoPalette
import com.elianiva.jisholens.ui.theme.LocalUnitColor
import com.elianiva.jisholens.ui.theme.palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * The unit's motif, drawn on the paper behind the home screen: notes for Virtual Singer,
 * guitar strings for Leo/need, stage lights for MORE MORE JUMP!, street halftone for Vivid
 * BAD SQUAD, circus bunting for Wonderlands×Showtime, and a night sky for 25-ji. It is
 * faint and sits mostly in the header, so the cards above it stay easy to read.
 */
@Composable
fun UnitBackdrop(modifier: Modifier = Modifier) {
    val unit = LocalUnitColor.current
    val palette = MaterialTheme.palette
    Canvas(modifier) {
        when (unit) {
            UnitColor.VIRTUAL_SINGER -> notes(palette)
            UnitColor.LEO_NEED -> strings(palette)
            UnitColor.MORE_MORE_JUMP -> stage(palette)
            UnitColor.VIVID_BAD_SQUAD -> street(palette)
            UnitColor.WONDERLANDS_SHOWTIME -> circus(palette)
            UnitColor.NIGHTCORD -> nightSky(palette)
        }
    }
}

/** One dp, in pixels. */
private val DrawScope.u: Float get() = density

private fun DrawScope.notes(palette: JishoPalette) {
    val random = Random(39)
    val hues = listOf(palette.mint.strong, palette.sky.strong, palette.berry.strong)
    repeat(9) { i ->
        val x = size.width * (0.08f + random.nextFloat() * 0.86f)
        val y = 24 * u + random.nextFloat() * 220 * u
        rotate(-18f + random.nextFloat() * 36f, Offset(x, y)) {
            note(Offset(x, y), (10 + random.nextFloat() * 8) * u, hues[i % hues.size].copy(alpha = 0.22f), twin = i % 3 == 0)
        }
    }
}

/** A quaver, or two beamed together when [twin], with its head at [at]. */
private fun DrawScope.note(at: Offset, s: Float, color: Color, twin: Boolean) {
    val heads = if (twin) listOf(at, at + Offset(s * 1.3f, -s * 0.3f)) else listOf(at)
    heads.forEach { head ->
        rotate(-20f, head) { drawOval(color, head - Offset(s * 0.42f, s * 0.3f), Size(s * 0.84f, s * 0.6f)) }
        drawLine(color, head + Offset(s * 0.36f, 0f), head + Offset(s * 0.36f, -s * 1.7f), s * 0.14f, StrokeCap.Round)
    }
    val top = heads.first() + Offset(s * 0.36f, -s * 1.7f)
    if (twin) {
        drawLine(color, top, heads.last() + Offset(s * 0.36f, -s * 1.7f), s * 0.3f, StrokeCap.Round)
    } else {
        drawLine(color, top, top + Offset(s * 0.5f, s * 0.6f), s * 0.18f, StrokeCap.Round)
    }
}

private fun DrawScope.strings(palette: JishoPalette) {
    val accent = palette.mint.strong
    // Six strings fanning out from beyond the top right, the way a neck leaves the frame.
    val from = Offset(size.width * 1.15f, -40 * u)
    for (i in 0 until 6) {
        val to = Offset(-20 * u, (40 + i * 26) * u + i * i * 4 * u)
        drawLine(accent.copy(alpha = 0.1f + i * 0.025f), from, to, (0.8f + i * 0.35f) * u)
    }
    // A big pick hanging off the corner.
    val c = Offset(size.width - 34 * u, 62 * u)
    val pick = Path().apply {
        moveTo(c.x - 30 * u, c.y - 26 * u)
        cubicTo(c.x - 6 * u, c.y - 40 * u, c.x + 30 * u, c.y - 34 * u, c.x + 30 * u, c.y - 14 * u)
        cubicTo(c.x + 30 * u, c.y + 8 * u, c.x + 8 * u, c.y + 34 * u, c.x - 4 * u, c.y + 40 * u)
        cubicTo(c.x - 18 * u, c.y + 24 * u, c.x - 44 * u, c.y - 12 * u, c.x - 30 * u, c.y - 26 * u)
        close()
    }
    rotate(18f, c) {
        drawPath(pick, accent.copy(alpha = 0.1f))
        drawPath(pick, accent.copy(alpha = 0.28f), style = Stroke(2 * u))
    }
}

private fun DrawScope.stage(palette: JishoPalette) {
    // Three spotlights from the rig above the screen.
    val beams = listOf(palette.mint, palette.berry, palette.sky)
    beams.forEachIndexed { i, hue ->
        val origin = Offset(size.width * (0.2f + i * 0.3f), -10 * u)
        val spread = size.width * 0.22f
        val lean = (i - 1) * size.width * 0.18f
        val floor = 300 * u
        val beam = Path().apply {
            moveTo(origin.x - 6 * u, origin.y)
            lineTo(origin.x + 6 * u, origin.y)
            lineTo(origin.x + lean + spread, floor)
            lineTo(origin.x + lean - spread, floor)
            close()
        }
        drawPath(beam, Brush.verticalGradient(listOf(hue.strong.copy(alpha = 0.2f), hue.strong.copy(alpha = 0f)), 0f, floor))
    }
    val random = Random(7)
    val hues = listOf(palette.sun.strong, palette.berry.strong, palette.mint.strong, palette.sky.strong)
    repeat(14) { i ->
        val at = Offset(size.width * random.nextFloat(), 16 * u + random.nextFloat() * 260 * u)
        sparkle(at, (4 + random.nextFloat() * 7) * u, hues[i % hues.size].copy(alpha = 0.55f))
    }
}

/** A four-pointed idol sparkle at [at]. */
private fun DrawScope.sparkle(at: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y - r)
        quadraticTo(at.x, at.y, at.x + r, at.y)
        quadraticTo(at.x, at.y, at.x, at.y + r)
        quadraticTo(at.x, at.y, at.x - r, at.y)
        quadraticTo(at.x, at.y, at.x, at.y - r)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.street(palette: JishoPalette) {
    val accent = palette.mint.strong
    // Halftone: dots that shrink away from the top right corner.
    val corner = Offset(size.width, 0f)
    val step = 13 * u
    val reach = 260 * u
    var y = step / 2
    while (y < reach) {
        var x = size.width - step / 2 + if ((y / step).toInt() % 2 == 0) 0f else -step / 2
        while (x > size.width - reach) {
            val fall = 1f - hypot(x - corner.x, y - corner.y) / reach
            if (fall > 0f) drawCircle(accent.copy(alpha = 0.3f), radius = step * 0.46f * fall, center = Offset(x, y))
            x -= step
        }
        y += step * 0.87f
    }
    // Spray paint drips from the top edge.
    val random = Random(11)
    val drips = listOf(palette.sky.strong, accent, palette.sun.strong)
    repeat(5) { i ->
        val x = size.width * (0.06f + i * 0.13f + random.nextFloat() * 0.05f)
        val length = (30 + random.nextFloat() * 70) * u
        val color = drips[i % drips.size].copy(alpha = 0.2f)
        drawLine(color, Offset(x, 0f), Offset(x, length), 5 * u, StrokeCap.Round)
        drawCircle(color, 4.5f * u, Offset(x, length + 2 * u))
    }
    drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent), 0f, 18 * u), size = Size(size.width, 18 * u))
}

private fun DrawScope.circus(palette: JishoPalette) {
    val flags = listOf(palette.mint, palette.berry, palette.lime, palette.lilac, palette.sky)
    // Two strings of pennants that sag across the top.
    for (row in 0..1) {
        val y0 = (14 + row * 64) * u
        val sag = (34 - row * 10) * u
        val count = 9 - row
        fun along(t: Float) = Offset(size.width * (t * 1.1f - 0.05f), y0 + sag * 4 * t * (1 - t))
        val line = Path().apply {
            moveTo(along(0f).x, along(0f).y)
            for (k in 1..40) along(k / 40f).let { lineTo(it.x, it.y) }
        }
        drawPath(line, palette.mint.strong.copy(alpha = 0.3f), style = Stroke(1.5f * u))
        for (k in 0 until count) {
            val a = along((k + 0.15f) / count)
            val b = along((k + 0.75f) / count)
            val mid = Offset((a.x + b.x) / 2, (a.y + b.y) / 2 + 24 * u)
            val flag = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(mid.x, mid.y); close() }
            drawPath(flag, flags[(k + row * 2) % flags.size].strong.copy(alpha = 0.3f))
        }
    }
    val random = Random(5)
    repeat(22) { i ->
        val at = Offset(size.width * random.nextFloat(), 110 * u + random.nextFloat() * 200 * u)
        rotate(random.nextFloat() * 180f, at) {
            drawRect(flags[i % flags.size].strong.copy(alpha = 0.4f), at, Size(7 * u, 3.5f * u))
        }
    }
}

private fun DrawScope.nightSky(palette: JishoPalette) {
    val accent = palette.mint.strong
    drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent), 0f, 320 * u), size = Size(size.width, 320 * u))
    val random = Random(25)
    repeat(40) {
        val at = Offset(size.width * random.nextFloat(), random.nextFloat() * 300 * u)
        val r = (0.8f + random.nextFloat() * 1.6f) * u
        drawCircle(accent.copy(alpha = 0.25f + random.nextFloat() * 0.35f), r, at)
    }
    repeat(3) { sparkle(Offset(size.width * random.nextFloat(), 20 * u + random.nextFloat() * 240 * u), 6 * u, accent.copy(alpha = 0.45f)) }
    // A crescent moon: a disc with a smaller disc bitten out of it.
    val moon = Offset(size.width - 52 * u, 58 * u)
    val r = 26 * u
    val crescent = Path().apply {
        val bite = Offset(moon.x - 11 * u, moon.y - 7 * u)
        for (k in 0..48) {
            val t = PI * 2 * k / 48
            val p = Offset(moon.x + cos(t).toFloat() * r, moon.y + sin(t).toFloat() * r)
            if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
        moveTo(bite.x + r * 0.86f, bite.y)
        for (k in 48 downTo 0) {
            val t = PI * 2 * k / 48
            lineTo(bite.x + cos(t).toFloat() * r * 0.86f, bite.y + sin(t).toFloat() * r * 0.86f)
        }
        close()
    }
    drawPath(crescent, accent.copy(alpha = 0.32f))
}
