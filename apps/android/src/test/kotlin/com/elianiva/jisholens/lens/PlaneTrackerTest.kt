package com.elianiva.jisholens.lens

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class PlaneTrackerTest {
    /** A page of small dark strokes on white, about as dense as print. */
    private class Paper(seed: Int) {
        private val size = 700
        private val ink = FloatArray(size * size) { 235f }

        init {
            val random = Random(seed)
            for (row in 20 until size - 30 step 26) for (column in 20 until size - 20 step 16) {
                repeat(4) {
                    val left = column + random.nextInt(12)
                    val top = row + random.nextInt(14)
                    val across = random.nextBoolean()
                    for (v in 0 until if (across) 2 else 9) for (u in 0 until if (across) 9 else 2) {
                        ink[(top + v) * size + (left + u).coerceAtMost(size - 1)] = 40f
                    }
                }
            }
        }

        fun at(x: Float, y: Float): Float {
            if (x < 0 || y < 0 || x >= size - 1 || y >= size - 1) return 120f
            val ix = x.toInt()
            val iy = y.toInt()
            val fx = x - ix
            val fy = y - iy
            val top = ink[iy * size + ix] * (1 - fx) + ink[iy * size + ix + 1] * fx
            val bottom = ink[(iy + 1) * size + ix] * (1 - fx) + ink[(iy + 1) * size + ix + 1] * fx
            return top * (1 - fy) + bottom * fy
        }
    }

    private val width = 216
    private val height = 384

    /** What a camera sees of [paper], with [pose] taking the paper to the frame, sensor noise, and its own exposure. */
    private fun frame(paper: Paper, pose: Homography, seed: Int, exposure: Float = 1f, finger: Boolean = false) = Gray(width, height).also { gray ->
        val back = pose.inverse()
        val random = Random(seed)
        for (y in 0 until height) for (x in 0 until width) {
            val at = back.map(x.toFloat(), y.toFloat())
            val covered = finger && x > 130 && y > 200
            gray.pixels[y * width + x] = if (covered) 150f else paper.at(at.x, at.y) * exposure + random.nextFloat() * 8 - 4
        }
    }

    /** A hand that pans, turns, comes closer, and tips the phone, all at once. */
    private fun pose(t: Int): Homography {
        val tip = 0.00035 * sin(t / 17.0)
        val lean = Homography(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, tip, -tip / 2, 1.0))
        val move = Homography.turned(0.14 * sin(t / 20.0), 1 + 0.004 * t, 350.0, 350.0, 108.0 + 40 * sin(t / 9.0), 192.0 - 0.8 * t)
        return lean * move
    }

    /** The farthest that a corner of the middle of the first frame is from where the camera really sees it. */
    private fun error(view: Homography, from: Homography, to: Homography): Float {
        val truth = to * from.inverse()
        return listOf(50f to 100f, 160f to 100f, 50f to 280f, 160f to 280f).maxOf { (x, y) ->
            val off = view.map(x, y) - truth.map(x, y)
            hypot(off.x, off.y)
        }
    }

    @Test
    fun `boxes stay on the text while the hand pans, turns, zooms, and tips`() {
        val paper = Paper(1)
        val tracker = PlaneTracker(width, height)
        tracker.track(frame(paper, pose(0), 0))
        val anchor = tracker.anchor()
        var worst = 0f
        for (t in 1..60) {
            tracker.track(frame(paper, pose(t), t, exposure = 1 - 0.003f * t))
            val view = anchor.view
            assertNotNull("lost at frame $t", view)
            worst = maxOf(worst, error(view!!, pose(0), pose(t)))
        }
        assertTrue("off by $worst", worst < 1f)
    }

    @Test
    fun `a hand in front of the page does not drag the boxes along`() {
        val paper = Paper(2)
        val tracker = PlaneTracker(width, height)
        tracker.track(frame(paper, pose(0), 0))
        val anchor = tracker.anchor()
        for (t in 1..25) tracker.track(frame(paper, pose(t), t, finger = t > 5))
        assertTrue("off by ${error(anchor.view!!, pose(0), pose(25))}", error(anchor.view!!, pose(0), pose(25)) < 1.5f)
    }

    @Test
    fun `another page loses the anchor for good, and a new anchor starts over`() {
        val tracker = PlaneTracker(width, height)
        tracker.track(frame(Paper(3), pose(0), 0))
        val anchor = tracker.anchor()
        tracker.track(frame(Paper(4), pose(0), 1))
        assertNull(anchor.view)
        tracker.track(frame(Paper(3), pose(0), 2))
        assertNull(anchor.view)
        val fresh = tracker.anchor()
        tracker.track(frame(Paper(3), pose(1), 3))
        assertNotNull(fresh.view)
    }
}
