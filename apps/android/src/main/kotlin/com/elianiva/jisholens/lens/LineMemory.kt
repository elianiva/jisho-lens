package com.elianiva.jisholens.lens

import android.graphics.Rect
import androidx.compose.ui.unit.IntSize
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The lines that the live camera has read, carried from one page to the next.
 *
 * A line counts as settled once two reads agree on it, so a word misread in a blurred frame
 * corrects itself, and a settled line is not read again until it is much larger in view.
 * Several threads can use it.
 */
internal class LineMemory {
    /**
     * A box that was read, with a null [line] when it holds no Japanese. [size] is how thick it was
     * then, and [reads] how often it was read.
     */
    private class Row(val rect: Rect, val line: LensLine?, val size: Int, val reads: Int = 1, val agreed: Boolean = false, val missed: Boolean = false) {
        val settled get() = agreed || reads >= MOST_READS

        fun moveTo(box: Rect, missed: Boolean = false) = Row(box, line?.fitTo(box), size, reads, agreed, missed)
    }

    private var boxes = emptyList<Rect>()

    /** One row for each of [boxes], or null while it is not read. */
    private var rows = arrayOfNulls<Row>(0)

    /** Lines that the last page had and this one did not find, kept for one page in case it was a blur. */
    private var missed = emptyList<Row>()

    /** Every line read, wrapped rows joined. */
    val lines: List<LensLine> @Synchronized get() = mergeWrappedLines((rows.filterNotNull() + missed).mapNotNull { it.line })

    val settled: Boolean @Synchronized get() = rows.all { it == null || it.settled }

    val isEmpty: Boolean @Synchronized get() = rows.all { it == null } && missed.isEmpty()

    /** The lines to read on a new page, and whether any of them has no text yet. */
    class Work(val order: List<Int>, val fresh: Boolean)

    /**
     * Starts a page of [size] where the lines are in [boxes]. [move] takes the last page to this
     * one, and is null when they share no text. New lines come first, from the middle of the view out.
     */
    @Synchronized
    fun turn(boxes: List<Rect>, move: Homography?, size: IntSize): Work {
        val old = if (move == null) emptyList() else (rows.filterNotNull() + missed).map { it to move.map(it.rect) }
        val used = HashSet<Row>()
        this.boxes = boxes
        rows = Array(boxes.size) { index ->
            val box = boxes[index]
            old.filter { it.first !in used }.maxByOrNull { overlap(it.second, box) }
                ?.takeIf { overlap(it.second, box) > SAME }
                ?.let { (row, at) ->
                    used += row
                    // The detector can join two lines that it saw apart before. The old text then
                    // stays where it was until the whole line is read.
                    if (overlap(at, box) > ALIKE) row.moveTo(box) else Row(at, row.line?.fitTo(at), row.size, reads = 0)
                }
        }
        missed = old.filter { (row, at) ->
            row !in used && !row.missed && at.centerX() in 0..size.width && at.centerY() in 0..size.height && boxes.none { overlap(it, at) > 0f }
        }.map { (row, at) -> row.moveTo(at, missed = true) }

        fun fromMiddle(index: Int) = boxes[index].let { hypot(it.exactCenterX() - size.width / 2f, it.exactCenterY() - size.height / 2f) }
        val (again, fresh) = boxes.indices
            .filter { index -> rows[index].let { it == null || !it.settled || thickness(boxes[index]) > it.size * CLOSER } }
            .sortedBy(::fromMiddle)
            .partition { rows[it] != null }
        return Work(fresh + again, fresh.isNotEmpty())
    }

    /** What box [index] says. A null [line] holds no Japanese. */
    @Synchronized
    fun read(index: Int, line: LensLine?) {
        val old = rows[index]
        val size = thickness(boxes[index])
        // Coming closer starts a new count, because the letters are clearer now.
        val reads = if (old == null || size > old.size * CLOSER) 1 else old.reads + 1
        rows[index] = Row(
            rect = boxes[index],
            // A blur can hide a line that was clear before.
            line = line ?: old?.line,
            size = size,
            reads = reads,
            agreed = old != null && old.line?.text == line?.text,
        )
    }

    private fun thickness(box: Rect) = min(box.width(), box.height())

    /** The shared part of the two boxes, as a share of both together. */
    private fun overlap(a: Rect, b: Rect): Float {
        val shared = max(0, min(a.right, b.right) - max(a.left, b.left)).toFloat() * max(0, min(a.bottom, b.bottom) - max(a.top, b.top))
        return shared / (a.width().toFloat() * a.height() + b.width().toFloat() * b.height() - shared)
    }

    private companion object {
        /** How much two boxes overlap when they share a line, and when they hold the same text. */
        const val SAME = 0.4f
        const val ALIKE = 0.7f

        /** How much thicker a line has to get before it is read again. */
        const val CLOSER = 1.35f

        /** A line that never reads the same twice, such as a logo, settles after this many. */
        const val MOST_READS = 5
    }
}

/** This line stretched to [box], with its characters in the same places along it. */
private fun LensLine.fitTo(box: Rect): LensLine {
    val across = box.width().toFloat() / rect.width()
    val down = box.height().toFloat() / rect.height()
    fun fit(part: Rect) = Rect(
        box.left + ((part.left - rect.left) * across).toInt(),
        box.top + ((part.top - rect.top) * down).toInt(),
        box.left + ((part.right - rect.left) * across).toInt(),
        box.top + ((part.bottom - rect.top) * down).toInt(),
    )
    return LensLine(text, Rect(box), characters.map(::fit))
}
