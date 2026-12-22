package com.elianiva.jisholens.lens

import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One run of Japanese text, with the box of every character when the source knows it.
 *
 * A run is one visual row, or several rows when the text wraps from one into the next,
 * so a word or sentence cut by the wrap reads as one. [rows] holds each visual row with
 * the index of its first character; [rect] covers them all.
 *
 * [characters] is either empty or exactly [text].length long. A non-empty list is what
 * makes a tap land on the character under the finger; the fallback maps the tap across
 * the whole line.
 */
data class LensLine(
    val text: String,
    val rect: Rect,
    val characters: List<Rect> = emptyList(),
    val rows: List<LensRow> = listOf(LensRow(0, rect)),
) {
    /** True for a column of vertical text, read top to bottom. */
    val vertical: Boolean get() = rows.first().rect.let { it.height() > it.width() * 3 / 2 && text.length > 1 }

    /** The text of [row]. */
    fun rowText(row: Int): String = text.substring(rows[row].start, rows.getOrNull(row + 1)?.start ?: text.length)
}

/** One visual row of a [LensLine], starting at character [start]. */
data class LensRow(val start: Int, val rect: Rect)

/** True when [other] is this same line of text, allowing a few pixels of drift between reads. */
internal fun LensLine.sameAs(other: LensLine): Boolean =
    text == other.text &&
        abs(rect.centerX() - other.rect.centerX()) <= 8 &&
        abs(rect.centerY() - other.rect.centerY()) <= 8

/** The line with the row nearest ([x], [y]): the one under the finger, or the closest within one row height. */
internal fun lensLineAt(lines: List<LensLine>, x: Float, y: Float): Int {
    var nearest = -1
    var best = Float.MAX_VALUE
    lines.forEachIndexed { index, line ->
        for (row in line.rows) {
            val r = row.rect
            // Distance across the row counts first, so a tap between two close rows goes to
            // the nearer one even when OCR boxes overlap, and a tap just above or below a
            // row, or beside a column, still finds it.
            val across = if (line.vertical) abs(r.exactCenterX() - x) else abs(r.exactCenterY() - y)
            val along = if (line.vertical) outside(y, r.top, r.bottom) else outside(x, r.left, r.right)
            val reach = max(if (line.vertical) r.width().toFloat() else r.height().toFloat(), 24f)
            if (across <= reach && along <= reach && across + along < best) {
                best = across + along
                nearest = index
            }
        }
    }
    return nearest
}

private fun outside(value: Float, from: Int, to: Int): Float = when {
    value < from -> from - value
    value > to -> value - to
    else -> 0f
}

/**
 * The character of this line under [x]. When the source gave character boxes, the box
 * under the finger wins; otherwise the position is proportional across the line.
 */
internal fun LensLine.characterAt(x: Float, y: Float): Int {
    if (text.isEmpty()) return 0
    if (characters.size == text.length) {
        val inside = characters.indexOfFirst { x >= it.left && x <= it.right && y >= it.top && y <= it.bottom }
        if (inside >= 0) return inside
        // The nearest row first, then the nearest character along it.
        val row = rows.indices.minBy { index ->
            val r = rows[index].rect
            if (vertical) abs(r.exactCenterX() - x) else abs(r.exactCenterY() - y)
        }
        val from = rows[row].start
        val to = rows.getOrNull(row + 1)?.start ?: text.length
        return (from until to).minBy { index ->
            if (vertical) abs(characters[index].exactCenterY() - y) else abs(characters[index].exactCenterX() - x)
        }
    }
    if (rect.width() <= 0) return 0
    val ratio = ((x - rect.left) / rect.width()).coerceIn(0f, 0.999f)
    return (ratio * text.length).toInt().coerceIn(0, text.lastIndex)
}

/** The nearest non-space character, so a tap in the gap between words still finds one. */
internal fun LensLine.nearestWordOffset(offset: Int): Int {
    if (text.isEmpty() || !text[offset].isWhitespace()) return offset
    for (distance in 1..text.length) {
        val left = offset - distance
        if (left >= 0 && !text[left].isWhitespace()) return left
        val right = offset + distance
        if (right < text.length && !text[right].isWhitespace()) return right
    }
    return offset
}

/**
 * The box around the characters [start] until [end], for the selected word. A word
 * that wraps is boxed on the row where it starts.
 */
internal fun LensLine.wordRect(start: Int, end: Int): Rect {
    val from = start.coerceIn(0, text.length)
    var to = end.coerceIn(from, text.length)
    if (from == to) return rect
    val row = rows.indexOfLast { it.start <= from }
    rows.getOrNull(row + 1)?.let { next -> to = min(to, next.start) }
    if (characters.size == text.length) {
        val selected = characters.subList(from, to)
        return Rect(
            selected.minOf { it.left },
            selected.minOf { it.top },
            selected.maxOf { it.right },
            selected.maxOf { it.bottom },
        )
    }
    if (text.isEmpty() || rect.width() <= 0) return rect
    val left = rect.left + (rect.width() * from / text.length.toFloat()).roundToInt()
    val right = rect.left + (rect.width() * to / text.length.toFloat()).roundToInt()
    return Rect(left, rect.top, max(left + 1, right), rect.bottom)
}

/** The sentence around [start] until [end], for the card and for speech. */
internal fun LensLine.sentenceAround(start: Int, end: Int): String {
    if (text.isEmpty()) return text
    val from = start.coerceIn(0, text.length)
    val to = end.coerceIn(from, text.length)
    var head = from
    while (head > 0 && text[head - 1] !in SENTENCE_ENDS) head--
    var tail = to
    while (tail < text.length && text[tail - 1] !in SENTENCE_ENDS) tail++
    // A closing quote or bracket belongs to the sentence it ends.
    while (tail < text.length && text[tail] in CLOSERS) tail++
    return text.substring(head, tail).trim()
}

private const val SENTENCE_ENDS = "。！？!?"
private const val CLOSERS = "」』）)】"

/**
 * Joins rows that wrap into one another into one [LensLine] each.
 *
 * OCR returns one line per visual row (or per column of vertical text), and sometimes
 * splits a row in two. So a sentence that wraps, and any word cut by the wrap, would
 * split. First, pieces of one row are put back together. Then a row continues into the
 * next when they have the same text size and follow one another closely, the next one
 * starts near the same edge, and the first reaches at least as far as the second, as a
 * wrapped row does. Furigana between the rows is smaller, so it is skipped, not joined.
 */
internal fun mergeWrappedLines(lines: List<LensLine>): List<LensLine> {
    val pieces = joinRowPieces(lines.filterNot { line -> lines.any { line.isFuriganaOf(it) } })
    if (pieces.size < 2) return pieces
    val consumed = BooleanArray(pieces.size)
    val merged = ArrayList<LensLine>(pieces.size)
    val order = pieces.indices.sortedWith(compareBy(readingOrder) { pieces[it] })
    // Every candidate is tested against every chain step, so measure each piece once.
    val sizes = pieces.map { TextSize(it.advance(), it.thickness()) }
    val vertical = BooleanArray(pieces.size) { pieces[it].vertical }
    for (first in order) {
        if (consumed[first]) continue
        consumed[first] = true
        var current = pieces[first]
        var tail = first
        while (true) {
            val currentVertical = current.vertical
            var next = -1
            var nextGap = Float.MAX_VALUE
            for (candidate in order) {
                if (consumed[candidate] || vertical[candidate] != currentVertical) continue
                if (!wraps(pieces[tail], sizes[tail], vertical[tail], pieces[candidate], sizes[candidate])) continue
                val gap = gap(pieces[tail].rect, pieces[candidate].rect, currentVertical)
                if (gap < nextGap) {
                    next = candidate
                    nextGap = gap
                }
            }
            if (next < 0) break
            consumed[next] = true
            current = current.join(pieces[next], newRow = true)
            tail = next
        }
        merged.add(current)
    }
    return merged.sortedWith(readingOrder)
}

/**
 * True when this row is furigana over [base]: kana at most about half its size, set
 * tight above it, or to its right in vertical text, within its span. The lens draws its
 * own readings, and a finger aimed at the word should not land on its reading.
 */
private fun LensLine.isFuriganaOf(base: LensLine): Boolean {
    if (this === base || text.isEmpty() || text.any { it.code !in 0x3041..0x30FF }) return false
    val a = rect
    val b = base.rect
    return if (base.vertical) {
        a.width() * 1.6f <= b.width() &&
            a.left - b.right in (-a.width() / 2)..(b.width() / 2) &&
            a.top >= b.top - b.width() && a.bottom <= b.bottom + b.width()
    } else {
        a.height() * 1.6f <= b.height() &&
            b.top - a.bottom in (-a.height() / 2)..(b.height() / 2) &&
            a.left >= b.left - b.height() && a.right <= b.right + b.height()
    }
}

/** Puts back together the pieces of one row that OCR returned as two lines. */
private fun joinRowPieces(lines: List<LensLine>): List<LensLine> {
    val pieces = lines.sortedWith(readingOrder).toMutableList()
    var index = 0
    while (index < pieces.size) {
        val piece = pieces[index]
        val next = pieces.indices.firstOrNull { it != index && continuesRow(piece, pieces[it]) }
        if (next == null) {
            index++
            continue
        }
        pieces[index] = piece.join(pieces[next], newRow = false)
        pieces.removeAt(next)
        if (next < index) index--
    }
    return pieces
}

/** True when [next] is the rest of [piece]'s row: in line with it and just after it. */
private fun continuesRow(piece: LensLine, next: LensLine): Boolean {
    if (piece.vertical != next.vertical) return false
    // Pieces of one row are as thick as each other; their advance is too short to measure.
    val size = (if (piece.vertical) piece.rect.width() else piece.rect.height()).toFloat()
    val nextSize = (if (piece.vertical) next.rect.width() else next.rect.height()).toFloat()
    if (size <= 0f || abs(size - nextSize) > max(size, nextSize) * 0.2f) return false
    val a = piece.rect
    val b = next.rect
    return if (piece.vertical) {
        val overlap = min(a.right, b.right) - max(a.left, b.left)
        overlap >= min(a.width(), b.width()) * 0.6f && b.top - a.bottom in (-size * 0.2f).toInt()..(size * 0.8f).toInt()
    } else {
        val overlap = min(a.bottom, b.bottom) - max(a.top, b.top)
        overlap >= min(a.height(), b.height()) * 0.6f && b.left - a.right in (-size * 0.2f).toInt()..(size * 0.8f).toInt()
    }
}

/** True when [next] reads as the row that [row] wraps into. [measured] and [nextMeasured] are their text sizes. */
private fun wraps(row: LensLine, measured: TextSize, vertical: Boolean, next: LensLine, nextMeasured: TextSize): Boolean {
    if (!sameSize(row, measured, next, nextMeasured)) return false
    val size = measured.value
    val a = row.rect
    val b = next.rect
    val gap = gap(a, b, vertical)
    if (gap < -size * 0.3f || gap > size * 1.2f) return false
    // The next row starts at the same edge, give or take an indent, a hanging bracket,
    // or a dash at the start of the row before it.
    return if (vertical) {
        b.top - a.top in (-size * 3f).toInt()..(size * 1.2f).toInt() && a.bottom >= b.bottom - size * 0.6f
    } else {
        b.left - a.left in (-size * 3f).toInt()..(size * 1.2f).toInt() && a.right >= b.right - size * 0.6f
    }
}

/** The size of a row's text: its [advance], or how thick the row is when it has none. */
private class TextSize(val advance: Float?, val thickness: Float) {
    val value: Float get() = advance ?: thickness
}

private fun LensLine.thickness(): Float = (if (vertical) rect.width() else rect.height()).toFloat()

/**
 * The median advance from one full-width character to the next. OCR gives
 * every character of a line the same height, and a glyph's ink width varies, but
 * full-width text advances by one font size per character. A row
 * of one character has no advance.
 */
private fun LensLine.advance(): Float? {
    if (characters.size != text.length) return null
    val advances = (1 until text.length)
        .filter { fullWidth(text[it - 1]) && fullWidth(text[it]) }
        .map { (if (vertical) characters[it].top - characters[it - 1].top else characters[it].left - characters[it - 1].left).toFloat() }
        .filter { it > 0f }
        .sorted()
    return advances.getOrNull(advances.size / 2)
}

/** A full-width letter. Punctuation is left out: its ink sits off its advance. */
private fun fullWidth(char: Char): Boolean = char.code > 0x2FFF && char !in "、。，．・「」『』（）【】！？ー〜…"

/** True when the two sizes are the same text size. A row of a few characters measures loosely. */
private fun sameSize(a: LensLine, one: TextSize, b: LensLine, two: TextSize): Boolean {
    // OCR boxes are taller than the text in them, so a box only compares with another box.
    val advances = one.advance != null && two.advance != null
    val first = if (advances) one.value else one.thickness
    val second = if (advances) two.value else two.thickness
    if (first <= 0f || second <= 0f) return false
    val tolerance = if (min(a.text.length, b.text.length) <= 3) 0.3f else 0.12f
    return abs(first - second) <= max(first, second) * tolerance
}

/** The space between [row] and the row after it: down for rows, left for columns. */
private fun gap(row: Rect, next: Rect, vertical: Boolean): Float =
    if (vertical) (row.left - next.right).toFloat() else (next.top - row.bottom).toFloat()

private fun LensLine.join(next: LensLine, newRow: Boolean): LensLine {
    val bounds = Rect(rect).apply { union(next.rect) }
    val boxes = if (characters.size == text.length && next.characters.size == next.text.length) characters + next.characters else emptyList()
    val rows = if (newRow) {
        rows + next.rows.map { it.copy(start = it.start + text.length) }
    } else {
        // One row: the last row of this piece grows to cover the next piece.
        rows.dropLast(1) + rows.last().copy(rect = Rect(rows.last().rect).apply { union(next.rect) })
    }
    return LensLine(text = text + next.text, rect = bounds, characters = boxes, rows = rows)
}

/** Rows top to bottom, columns of vertical text right to left. */
private val readingOrder: Comparator<LensLine> =
    compareBy<LensLine> { if (it.vertical) -it.rect.right else it.rect.top }
        .thenBy { if (it.vertical) it.rect.top else it.rect.left }
