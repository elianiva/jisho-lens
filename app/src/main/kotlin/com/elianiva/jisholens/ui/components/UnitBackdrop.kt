package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import com.elianiva.jisholens.ui.theme.LocalUnitColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * The unit's motif, on the home screen's field behind the cat: guitar strings for Leo/need,
 * stage lights for MORE MORE JUMP!, street halftone for Vivid BAD SQUAD, circus bunting for
 * Wonderlands×Showtime, and a night sky for 25-ji. It is one color, the sheet's. Virtual
 * Singer keeps its field plain.
 */
@Composable
fun UnitBackdrop(modifier: Modifier = Modifier) {
    val unit = LocalUnitColor.current
    val mark = MaterialTheme.colorScheme.surface
    Canvas(modifier.clipToBounds()) {
        when (unit) {
            UnitColor.VIRTUAL_SINGER -> Unit
            UnitColor.LEO_NEED -> strings(mark)
            UnitColor.MORE_MORE_JUMP -> stage(mark)
            UnitColor.VIVID_BAD_SQUAD -> street(mark)
            UnitColor.WONDERLANDS_SHOWTIME -> circus(mark)
            UnitColor.NIGHTCORD -> nightSky(mark)
        }
    }
}

/** One dp, in pixels. */
private val DrawScope.u: Float get() = density

private fun DrawScope.strings(mark: Color) {
    // Six strings fanning out from beyond the top right, the way a neck leaves the frame.
    val from = Offset(size.width * 1.15f, -40 * u)
    for (i in 0 until 6) {
        val to = Offset(-20 * u, (40 + i * 26) * u + i * i * 4 * u)
        drawLine(mark.copy(alpha = 0.1f + i * 0.025f), from, to, (0.8f + i * 0.35f) * u)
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
        drawPath(pick, mark.copy(alpha = 0.1f))
        drawPath(pick, mark.copy(alpha = 0.28f), style = Stroke(2 * u))
    }
}

private fun DrawScope.stage(mark: Color) {
    // Three spotlights from the rig above the screen.
    for (i in 0 until 3) {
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
        drawPath(beam, Brush.verticalGradient(listOf(mark.copy(alpha = 0.2f), mark.copy(alpha = 0f)), 0f, floor))
    }
    val random = Random(7)
    repeat(14) {
        val at = Offset(size.width * random.nextFloat(), 16 * u + random.nextFloat() * 260 * u)
        sparkle(at, (4 + random.nextFloat() * 7) * u, mark.copy(alpha = 0.55f))
    }
}

/** A four-pointed idol sparkle at [at]. */
internal fun DrawScope.sparkle(at: Offset, r: Float, color: Color) {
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

private fun DrawScope.street(mark: Color) {
    // Halftone: dots that shrink away from the top right corner.
    val corner = Offset(size.width, 0f)
    val step = 13 * u
    val reach = 260 * u
    var y = step / 2
    while (y < reach) {
        var x = size.width - step / 2 + if ((y / step).toInt() % 2 == 0) 0f else -step / 2
        while (x > size.width - reach) {
            val fall = 1f - hypot(x - corner.x, y - corner.y) / reach
            if (fall > 0f) drawCircle(mark.copy(alpha = 0.3f), radius = step * 0.46f * fall, center = Offset(x, y))
            x -= step
        }
        y += step * 0.87f
    }
    // Spray paint drips from the top edge.
    val random = Random(11)
    val color = mark.copy(alpha = 0.2f)
    repeat(5) { i ->
        val x = size.width * (0.06f + i * 0.13f + random.nextFloat() * 0.05f)
        val length = (30 + random.nextFloat() * 70) * u
        drawLine(color, Offset(x, 0f), Offset(x, length), 5 * u, StrokeCap.Round)
        drawCircle(color, 4.5f * u, Offset(x, length + 2 * u))
    }
    drawRect(Brush.verticalGradient(listOf(mark.copy(alpha = 0.16f), Color.Transparent), 0f, 18 * u), size = Size(size.width, 18 * u))
}

private fun DrawScope.circus(mark: Color) {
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
        drawPath(line, mark.copy(alpha = 0.3f), style = Stroke(1.5f * u))
        for (k in 0 until count) {
            val a = along((k + 0.15f) / count)
            val b = along((k + 0.75f) / count)
            val mid = Offset((a.x + b.x) / 2, (a.y + b.y) / 2 + 24 * u)
            val flag = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(mid.x, mid.y); close() }
            drawPath(flag, mark.copy(alpha = 0.3f))
        }
    }
    val random = Random(5)
    repeat(22) {
        val at = Offset(size.width * random.nextFloat(), 110 * u + random.nextFloat() * 200 * u)
        rotate(random.nextFloat() * 180f, at) {
            drawRect(mark.copy(alpha = 0.4f), at, Size(7 * u, 3.5f * u))
        }
    }
}

private fun DrawScope.nightSky(mark: Color) {
    drawRect(Brush.verticalGradient(listOf(mark.copy(alpha = 0.14f), Color.Transparent), 0f, 320 * u), size = Size(size.width, 320 * u))
    val random = Random(25)
    repeat(40) {
        val at = Offset(size.width * random.nextFloat(), random.nextFloat() * 300 * u)
        val r = (0.8f + random.nextFloat() * 1.6f) * u
        drawCircle(mark.copy(alpha = 0.25f + random.nextFloat() * 0.35f), r, at)
    }
    repeat(3) { sparkle(Offset(size.width * random.nextFloat(), 20 * u + random.nextFloat() * 240 * u), 6 * u, mark.copy(alpha = 0.45f)) }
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
    drawPath(crescent, mark.copy(alpha = 0.32f))
}
