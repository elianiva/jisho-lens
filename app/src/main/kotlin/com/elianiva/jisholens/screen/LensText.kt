package com.elianiva.jisholens.screen

import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One line of Japanese text, with the box of every character when the source knows it.
 *
 * [characters] is either empty or exactly [text].length long. A non-empty list is what
 * makes a tap land on the character under the finger; the fallback maps the tap across
 * the whole line.
 */
data class LensLine(
    val text: String,
    val rect: Rect,
    val characters: List<Rect> = emptyList(),
)

/** True when [other] is this same line of text, allowing a few pixels of drift between reads. */
internal fun LensLine.sameAs(other: LensLine): Boolean =
    text == other.text &&
        abs(rect.centerX() - other.rect.centerX()) <= 8 &&
        abs(rect.centerY() - other.rect.centerY()) <= 8

/** The line under ([x], [y]), or the closest line within one line height. */
internal fun lensLineAt(lines: List<LensLine>, x: Float, y: Float): Int {
    lines.forEachIndexed { index, line ->
        if (x >= line.rect.left && x <= line.rect.right && y >= line.rect.top && y <= line.rect.bottom) {
            return index
        }
    }
    if (lines.isEmpty()) return -1
    val nearest = lines.indices.minBy { abs(lines[it].rect.centerY() - y) }
    val line = lines[nearest]
    return if (abs(line.rect.centerY() - y) <= max(line.rect.height().toFloat(), 24f)) nearest else -1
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
        return characters.indices.minBy { index ->
            abs(characters[index].centerX() - x) + abs(characters[index].centerY() - y) / 4f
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

/** The box around the characters [start] until [end], for the selected word. */
internal fun LensLine.wordRect(start: Int, end: Int): Rect {
    val from = start.coerceIn(0, text.length)
    val to = end.coerceIn(from, text.length)
    if (from == to) return rect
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
