package com.elianiva.jisholens.lens

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** A grey picture, one float per pixel. */
internal class Gray(val width: Int, val height: Int) {
    val pixels = FloatArray(width * height)
}

/**
 * Follows a flat page from frame to frame. Text recognition takes many frames, so its boxes
 * belong to a frame that is long gone; this says where they are now.
 *
 * It follows about a hundred corners with pyramidal Lucas-Kanade optical flow, and fits one
 * [Homography] to where they went since each anchor. Fitting to the anchor instead of adding up
 * the steps keeps the boxes from drifting while the same corners stay in view.
 *
 * Call it from one thread at a time.
 */
internal class PlaneTracker(private val width: Int, private val height: Int) {
    /** A frame to measure from. [view] maps it to the newest frame, and is null for good once the page is lost. */
    inner class Anchor internal constructor() {
        internal val fromX = x.copyOf()
        internal val fromY = y.copyOf()
        internal val has = alive.copyOf()
        var view: Homography? = Homography.Identity
            internal set
    }

    private val x = FloatArray(POINTS)
    private val y = FloatArray(POINTS)
    private val alive = BooleanArray(POINTS)
    private var last = Pyramid()
    private var next = Pyramid()
    private var started = false
    private val anchors = ArrayList<Anchor>(2)

    /** The usual step of the last frame, where the next search starts. */
    private var stepX = 0f
    private var stepY = 0f

    /** How far the picture moved in the last frame, in pixels, or null when it could not be followed. */
    var motion: Float? = null
        private set

    /** Makes the newest frame an anchor. */
    fun anchor(): Anchor {
        refill()
        return Anchor().also { anchors += it }
    }

    /** Follows only the anchors in [kept] from now on. */
    fun keep(kept: Collection<Anchor>) {
        anchors.retainAll(kept.toSet())
    }

    fun track(frame: Gray) {
        require(frame.width == width && frame.height == height) { "the frame changed its size" }
        next.fill(frame)
        if (started) follow() else started = true
        last = next.also { next = last }
        if (alive.count { it } < REFILL_BELOW) refill()
    }

    private fun follow() {
        val at = FloatArray(2)
        val stepsX = ArrayList<Float>(POINTS)
        val stepsY = ArrayList<Float>(POINTS)
        for (i in 0 until POINTS) {
            if (!alive[i]) continue
            val oldX = x[i]
            val oldY = y[i]
            at[0] = oldX + stepX
            at[1] = oldY + stepY
            alive[i] = flow(last, next, oldX, oldY, at)
            if (!alive[i]) continue
            val newX = at[0]
            val newY = at[1]
            // A good match leads back to where it came from.
            at[0] = oldX
            at[1] = oldY
            alive[i] = flow(next, last, newX, newY, at) && abs(at[0] - oldX) < 1f && abs(at[1] - oldY) < 1f
            if (!alive[i]) continue
            x[i] = newX
            y[i] = newY
            stepsX += newX - oldX
            stepsY += newY - oldY
        }
        if (stepsX.size < FEWEST) {
            motion = null
            stepX = 0f
            stepY = 0f
        } else {
            stepsX.sort()
            stepsY.sort()
            stepX = stepsX[stepsX.size / 2]
            stepY = stepsY[stepsY.size / 2]
            motion = sqrt(stepX * stepX + stepY * stepY)
        }
        for (anchor in anchors) if (anchor.view != null) anchor.view = fit(anchor)
    }

    /** Where [anchor] is now, from the points it shares with the newest frame. Drops the points that went elsewhere. */
    private fun fit(anchor: Anchor): Homography? {
        val slots = (0 until POINTS).filter { alive[it] && anchor.has[it] }
        if (slots.size < FEWEST) return null
        val fromX = FloatArray(slots.size)
        val fromY = FloatArray(slots.size)
        val toX = FloatArray(slots.size)
        val toY = FloatArray(slots.size)
        fun fit(chosen: List<Int>): Homography? {
            chosen.forEachIndexed { at, slot ->
                fromX[at] = anchor.fromX[slot]
                fromY[at] = anchor.fromY[slot]
                toX[at] = x[slot]
                toY[at] = y[slot]
            }
            return Homography.fit(fromX, fromY, toX, toY, chosen.size)
        }
        fun near(map: Homography, reach: Float) = slots.filter { slot ->
            val at = map.map(anchor.fromX[slot], anchor.fromY[slot])
            abs(at.x - x[slot]) < reach && abs(at.y - y[slot]) < reach
        }
        // Where the page was a frame ago, moved by the usual step, already explains most points.
        // When it does not, because something moved in front of the page, try random pairs.
        val guess = Homography.scaled(1.0, stepX.toDouble(), stepY.toDouble()) * anchor.view!!
        var inliers = near(guess, LOOSE)
        if (inliers.size < slots.size * 0.7f) {
            val random = Random(slots.size)
            repeat(TRIES) {
                val pair = listOf(slots.random(random), slots.random(random))
                val found = fit(pair)?.let { near(it, LOOSE) } ?: return@repeat
                if (found.size > inliers.size) inliers = found
            }
        }
        var map: Homography? = null
        repeat(2) {
            if (inliers.size < max(FEWEST, slots.size / 3)) return null
            map = fit(inliers) ?: return null
            inliers = near(map!!, TIGHT)
        }
        if (inliers.size < FEWEST || !plausible(map!!)) return null
        val kept = inliers.toHashSet()
        for (slot in slots) if (slot !in kept) alive[slot] = false
        return map
    }

    /** False for a map that folds the page over, or that shrinks or grows it beyond reading. */
    private fun plausible(map: Homography): Boolean {
        val w = width.toFloat()
        val h = height.toFloat()
        val ahead = listOf(0f to 0f, w to 0f, 0f to h, w to h).all { (px, py) -> map[6] * px + map[7] * py + map[8] > 0.2 * map[8] }
        return ahead && map.scaleAt(w / 2, h / 2) in 0.25f..4f
    }

    /** Puts new points on the best corners of the parts of the frame that have none. */
    private fun refill() {
        val columns = width / CELL
        val rows = height / CELL
        val taken = BooleanArray(columns * rows)
        for (i in 0 until POINTS) {
            if (alive[i]) taken[min((y[i] / CELL).toInt(), rows - 1) * columns + min((x[i] / CELL).toInt(), columns - 1)] = true
        }
        val picture = last.levels[0]
        val found = ArrayList<Triple<Float, Int, Int>>()
        for (cell in taken.indices) {
            if (taken[cell]) continue
            var best = CORNER
            var bestX = -1
            var bestY = -1
            for (py in range(cell / columns, height)) for (px in range(cell % columns, width)) {
                val score = corner(picture, px, py)
                if (score > best) {
                    best = score
                    bestX = px
                    bestY = py
                }
            }
            if (bestX >= 0) found += Triple(best, bestX, bestY)
        }
        found.sortByDescending { it.first }
        val inverses = anchors.map { anchor -> anchor.view?.inverse() }
        var slot = 0
        for ((_, px, py) in found) {
            while (slot < POINTS && alive[slot]) slot++
            if (slot == POINTS) break
            alive[slot] = true
            x[slot] = px.toFloat()
            y[slot] = py.toFloat()
            // An older anchor never saw this point, but the page says where it would have been.
            anchors.forEachIndexed { index, anchor ->
                val from = inverses[index]?.map(x[slot], y[slot])
                anchor.has[slot] = from != null
                if (from != null) {
                    anchor.fromX[slot] = from.x
                    anchor.fromY[slot] = from.y
                }
            }
        }
    }

    private fun range(cell: Int, size: Int) = max(cell * CELL, EDGE)..min(cell * CELL + CELL - 1, size - 1 - EDGE) step 3

    /** The smaller eigenvalue of the gradients around ([px], [py]): high on a corner, low on an edge or a plain area. */
    private fun corner(picture: Gray, px: Int, py: Int): Float {
        val p = picture.pixels
        val w = picture.width
        var xx = 0f
        var yy = 0f
        var xy = 0f
        for (v in py - 2..py + 2) {
            var at = v * w + px - 2
            repeat(5) {
                val gx = (p[at + 1] - p[at - 1]) / 2
                val gy = (p[at + w] - p[at - w]) / 2
                xx += gx * gx
                yy += gy * gy
                xy += gx * gy
                at++
            }
        }
        val half = (xx - yy) / 2
        return ((xx + yy) / 2 - sqrt(half * half + xy * xy)) / 25
    }

    /** The patch and one pixel around it, for its slopes. */
    private val wide = FloatArray((SIDE + 2) * (SIDE + 2))
    private val patch = FloatArray(SIDE * SIDE)
    private val seen = FloatArray(SIDE * SIDE)
    private val slopeX = FloatArray(SIDE * SIDE)
    private val slopeY = FloatArray(SIDE * SIDE)

    /**
     * Finds the patch around ([fromX], [fromY]) of [from] in [to], starting at [at], which gets the
     * answer. Works from the smallest picture down, so a long step looks short at first.
     */
    private fun flow(from: Pyramid, to: Pyramid, fromX: Float, fromY: Float, at: FloatArray): Boolean {
        for (level in LEVELS - 1 downTo 0) {
            val shrink = (1 shl level).toFloat()
            // A pixel of a smaller picture covers several, and its center is theirs.
            val shift = (shrink - 1) / 2
            val a = from.levels[level]
            val b = to.levels[level]
            val cx = (fromX - shift) / shrink
            val cy = (fromY - shift) / shrink
            if (outside(a, cx, cy)) {
                if (level == 0) return false
                continue
            }
            var xx = 0f
            var yy = 0f
            var xy = 0f
            var mean = 0f
            sample(a, cx - REACH - 1, cy - REACH - 1, SIDE + 2, wide)
            for (v in 0 until SIDE) for (u in 0 until SIDE) {
                val i = v * SIDE + u
                val at = (v + 1) * (SIDE + 2) + u + 1
                patch[i] = wide[at]
                val gx = (wide[at + 1] - wide[at - 1]) / 2
                val gy = (wide[at + SIDE + 2] - wide[at - SIDE - 2]) / 2
                slopeX[i] = gx
                slopeY[i] = gy
                xx += gx * gx
                yy += gy * gy
                xy += gx * gy
                mean += patch[i]
            }
            mean /= patch.size
            val determinant = xx * yy - xy * xy
            if (determinant < 1f) {
                if (level == 0) return false
                continue
            }
            var tx = (at[0] - shift) / shrink
            var ty = (at[1] - shift) / shrink
            var error = 0f
            for (turn in 0 until TURNS) {
                if (outside(b, tx, ty)) {
                    if (level == 0) return false
                    break
                }
                sample(b, tx - REACH, ty - REACH, SIDE, seen)
                var other = 0f
                for (value in seen) other += value
                // Without the means, a change of exposure does not look like motion.
                other = other / patch.size - mean
                var ex = 0f
                var ey = 0f
                error = 0f
                for (i in seen.indices) {
                    val off = patch[i] + other - seen[i]
                    ex += off * slopeX[i]
                    ey += off * slopeY[i]
                    error += abs(off)
                }
                val dx = (yy * ex - xy * ey) / determinant
                val dy = (xx * ey - xy * ex) / determinant
                tx += dx
                ty += dy
                if (dx * dx + dy * dy < 4e-4f) break
            }
            if (level == 0 && error / patch.size > 24f) return false
            at[0] = tx * shrink + shift
            at[1] = ty * shrink + shift
        }
        return !outside(to.levels[0], at[0], at[1])
    }

    private fun outside(picture: Gray, px: Float, py: Float) =
        !(px >= REACH + 1 && py >= REACH + 1 && px < picture.width - REACH - 2 && py < picture.height - REACH - 2)

    /** Fills [into] with [side] by [side] pixels of [picture] from ([left], [top]) on, which can lie between pixels. */
    private fun sample(picture: Gray, left: Float, top: Float, side: Int, into: FloatArray) {
        val ix = left.toInt()
        val iy = top.toInt()
        val fx = left - ix
        val fy = top - iy
        val p = picture.pixels
        val w = picture.width
        var i = 0
        for (v in 0 until side) {
            var at = (iy + v) * w + ix
            repeat(side) {
                val above = p[at] + (p[at + 1] - p[at]) * fx
                val below = p[at + w] + (p[at + w + 1] - p[at + w]) * fx
                into[i++] = above + (below - above) * fy
                at++
            }
        }
    }

    /** The frame, then the same at half the size, and again. */
    private inner class Pyramid {
        val levels = List(LEVELS) { Gray(width shr it, height shr it) }

        fun fill(frame: Gray) {
            frame.pixels.copyInto(levels[0].pixels)
            for (level in 1 until LEVELS) {
                val from = levels[level - 1]
                val to = levels[level]
                for (v in 0 until to.height) for (u in 0 until to.width) {
                    val at = v * 2 * from.width + u * 2
                    val p = from.pixels
                    to.pixels[v * to.width + u] = (p[at] + p[at + 1] + p[at + from.width] + p[at + from.width + 1]) / 4
                }
            }
        }
    }

    private companion object {
        const val POINTS = 100
        const val REFILL_BELOW = 60

        /** The fewest points that say where the page is. */
        const val FEWEST = 8
        const val LEVELS = 3
        const val REACH = 4
        const val SIDE = 2 * REACH + 1
        const val TURNS = 8
        const val TRIES = 40

        /** One point at most in each square of this many pixels, so they spread over the page. */
        const val CELL = 20
        const val EDGE = REACH + 3

        /** The weakest corner worth following. */
        const val CORNER = 12f

        /** How many pixels off its place a point can be, before and after the first fit. */
        const val LOOSE = 3f
        const val TIGHT = 1.5f
    }
}
