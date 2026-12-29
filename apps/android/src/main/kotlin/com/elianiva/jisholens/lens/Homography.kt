package com.elianiva.jisholens.lens

import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How one view of a flat page maps onto another: the 3 by 3 matrix [m], row by row. It covers a
 * camera that moves, turns, zooms, or looks at the page from an angle.
 */
internal class Homography(private val m: DoubleArray) {
    operator fun get(index: Int): Double = m[index]

    fun map(x: Float, y: Float): Offset {
        val w = m[6] * x + m[7] * y + m[8]
        return Offset(((m[0] * x + m[1] * y + m[2]) / w).toFloat(), ((m[3] * x + m[4] * y + m[5]) / w).toFloat())
    }

    /** The upright box around where [rect] lands. */
    fun map(rect: Rect): Rect {
        val corners = listOf(
            map(rect.left.toFloat(), rect.top.toFloat()),
            map(rect.right.toFloat(), rect.top.toFloat()),
            map(rect.left.toFloat(), rect.bottom.toFloat()),
            map(rect.right.toFloat(), rect.bottom.toFloat()),
        )
        return Rect(
            corners.minOf { it.x }.toInt(),
            corners.minOf { it.y }.toInt(),
            corners.maxOf { it.x }.toInt(),
            corners.maxOf { it.y }.toInt(),
        )
    }

    /** This map after [first]. */
    operator fun times(first: Homography): Homography = Homography(
        DoubleArray(9) { i -> (0..2).sumOf { m[i / 3 * 3 + it] * first.m[it * 3 + i % 3] } },
    )

    fun inverse(): Homography {
        val (a, b, c) = m
        val d = m[3]
        val e = m[4]
        val f = m[5]
        val g = m[6]
        val h = m[7]
        val i = m[8]
        val adjugate = doubleArrayOf(
            e * i - f * h, c * h - b * i, b * f - c * e,
            f * g - d * i, a * i - c * g, c * d - a * f,
            d * h - e * g, b * g - a * h, a * e - b * d,
        )
        val scale = 1 / (a * adjugate[0] + b * adjugate[3] + c * adjugate[6])
        return Homography(DoubleArray(9) { adjugate[it] * scale })
    }

    /** How much longer a short stroke at ([x], [y]) gets. */
    fun scaleAt(x: Float, y: Float): Float {
        val at = map(x, y)
        val right = map(x + 1f, y) - at
        val down = map(x, y + 1f) - at
        return sqrt(abs(right.x * down.y - right.y * down.x))
    }

    fun toMatrix(): Matrix = Matrix().apply {
        values[Matrix.ScaleX] = m[0].toFloat()
        values[Matrix.SkewX] = m[1].toFloat()
        values[Matrix.TranslateX] = m[2].toFloat()
        values[Matrix.SkewY] = m[3].toFloat()
        values[Matrix.ScaleY] = m[4].toFloat()
        values[Matrix.TranslateY] = m[5].toFloat()
        values[Matrix.Perspective0] = m[6].toFloat()
        values[Matrix.Perspective1] = m[7].toFloat()
        values[Matrix.Perspective2] = m[8].toFloat()
    }

    companion object {
        val Identity = scaled(1.0, 0.0, 0.0)

        /** Scales by [scale], then moves by ([x], [y]). */
        fun scaled(scale: Double, x: Double, y: Double) = Homography(doubleArrayOf(scale, 0.0, x, 0.0, scale, y, 0.0, 0.0, 1.0))

        /** Turns by [angle] radians clockwise, scales by [scale], and takes ([fromX], [fromY]) to ([toX], [toY]). */
        fun turned(angle: Double, scale: Double, fromX: Double, fromY: Double, toX: Double, toY: Double): Homography {
            val c = cos(angle) * scale
            val s = sin(angle) * scale
            return Homography(doubleArrayOf(c, -s, toX - c * fromX + s * fromY, s, c, toY - s * fromX - c * fromY, 0.0, 0.0, 1.0))
        }

        /**
         * The map that takes the [count] points ([fromX], [fromY]) nearest to ([toX], [toY]), or
         * null when they do not fix one. Finds the best turn, scale, and move first, then bends it.
         * Directions that the points say little about, such as across a single line of text, stay
         * unbent instead of following the noise.
         */
        fun fit(fromX: FloatArray, fromY: FloatArray, toX: FloatArray, toY: FloatArray, count: Int): Homography? {
            if (count < 2) return null
            var ax = 0.0
            var ay = 0.0
            var bx = 0.0
            var by = 0.0
            for (i in 0 until count) {
                ax += fromX[i]
                ay += fromY[i]
                bx += toX[i]
                by += toY[i]
            }
            ax /= count
            ay /= count
            bx /= count
            by /= count
            var dot = 0.0
            var cross = 0.0
            var spread = 0.0
            for (i in 0 until count) {
                val x = fromX[i] - ax
                val y = fromY[i] - ay
                val u = toX[i] - bx
                val v = toY[i] - by
                dot += x * u + y * v
                cross += x * v - y * u
                spread += x * x + y * y
            }
            if (spread < 1e-6) return null
            val scale = hypot(dot, cross) / spread
            if (scale < 1e-6) return null
            // Both sides in units of the points' spread around the origin, which keeps the sums well scaled.
            val unit = 1 / sqrt(spread / count)
            val toUnit = scaled(unit, -ax * unit, -ay * unit)
            val similar = turned(kotlin.math.atan2(cross, dot), scale / unit, 0.0, 0.0, bx, by)
            val back = similar.inverse()

            // Least squares for the eight numbers that bend the unit points onto where they landed.
            val a = Array(8) { DoubleArray(9) }
            val row = DoubleArray(8)
            fun add(right: Double) {
                for (r in 0..7) {
                    for (c in 0..7) a[r][c] += row[r] * row[c]
                    a[r][8] += row[r] * right
                }
            }
            for (i in 0 until count) {
                val x = (fromX[i] - ax) * unit
                val y = (fromY[i] - ay) * unit
                val u = back[0] * toX[i] + back[1] * toY[i] + back[2]
                val v = back[3] * toX[i] + back[4] * toY[i] + back[5]
                row.fill(0.0)
                row[0] = x
                row[1] = y
                row[2] = 1.0
                row[6] = -x * u
                row[7] = -y * u
                add(u - x)
                row.fill(0.0)
                row[3] = x
                row[4] = y
                row[5] = 1.0
                row[6] = -x * v
                row[7] = -y * v
                add(v - y)
            }
            for (i in 0..7) a[i][i] += STIFFNESS * count
            val bend = solve(a) ?: return null
            return similar * Homography(doubleArrayOf(1 + bend[0], bend[1], bend[2], bend[3], 1 + bend[4], bend[5], bend[6], bend[7], 1.0)) * toUnit
        }

        /** Gaussian elimination on eight equations, each with its right side last. */
        private fun solve(a: Array<DoubleArray>): DoubleArray? {
            for (column in 0..7) {
                val pivot = (column..7).maxBy { abs(a[it][column]) }
                if (abs(a[pivot][column]) < 1e-12) return null
                a[column] = a[pivot].also { a[pivot] = a[column] }
                for (r in column + 1..7) {
                    val factor = a[r][column] / a[column][column]
                    for (c in column..8) a[r][c] -= factor * a[column][c]
                }
            }
            val x = DoubleArray(8)
            for (r in 7 downTo 0) {
                var sum = a[r][8]
                for (c in r + 1..7) sum -= a[r][c] * x[c]
                x[r] = sum / a[r][r]
            }
            return x
        }

        private const val STIFFNESS = 1e-3
    }
}
