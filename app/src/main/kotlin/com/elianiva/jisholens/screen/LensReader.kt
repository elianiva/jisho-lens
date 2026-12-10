package com.elianiva.jisholens.screen

import android.graphics.Bitmap
import android.graphics.Rect
import com.elianiva.jisholens.data.OcrEngine
import com.elianiva.jisholens.data.TextLineBox
import com.elianiva.jisholens.dictionary.FtsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** What one look at the page produced. */
sealed interface LensReading {
    data class Lines(val lines: List<LensLine>) : LensReading
    data object NoText : LensReading
    data object Protected : LensReading
    data object Failed : LensReading
}

/**
 * Reads the frozen page with ML Kit.
 *
 * App text is small next to a photo of a book: status lines, captions, and buttons are
 * often 24 to 30 pixels tall, where ML Kit drops or misreads characters. When the first
 * pass finds mostly small lines, the page is read again at twice the size and the
 * boxes are scaled back, which recovers most of them.
 */
class LensPageReader(private val ocr: OcrEngine) {
    suspend fun read(page: Bitmap): LensReading {
        if (withContext(Dispatchers.Default) { page.isProtected() }) return LensReading.Protected
        return try {
            var boxes = ocr.recognize(page)
            if (needsUpscale(boxes, page)) {
                val bigger = withContext(Dispatchers.Default) {
                    Bitmap.createScaledBitmap(page, page.width * UPSCALE, page.height * UPSCALE, true)
                }
                try {
                    val sharper = ocr.recognize(bigger).map { it.scaled(1f / UPSCALE) }
                    if (sharper.sumOf { it.text.length } >= boxes.sumOf { it.text.length }) boxes = sharper
                } finally {
                    bigger.recycle()
                }
            }
            val lines = boxes.mapNotNull { it.toLensLine() }.sortedWith(compareBy({ it.rect.top }, { it.rect.left }))
            if (lines.isEmpty()) LensReading.NoText else LensReading.Lines(lines)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            LensReading.Failed
        }
    }

    private fun needsUpscale(boxes: List<TextLineBox>, page: Bitmap): Boolean {
        if (page.width * UPSCALE > MAX_SIDE || page.height * UPSCALE > MAX_SIDE) return false
        if (boxes.isEmpty()) return true
        val heights = boxes.map { minOf(it.rect.height(), it.rect.width()) }.sorted()
        return heights[heights.size / 2] < SMALL_LINE_PX
    }

    private fun TextLineBox.scaled(factor: Float): TextLineBox = copy(
        rect = rect.scaled(factor),
        elements = elements.map { it.scaled(factor) },
    )

    private fun Rect.scaled(factor: Float) = Rect(
        (left * factor).roundToInt(),
        (top * factor).roundToInt(),
        (right * factor).roundToInt(),
        (bottom * factor).roundToInt(),
    )

    private fun TextLineBox.toLensLine(): LensLine? {
        if (text.isBlank() || text.none { FtsText.isJapanese(it.code) }) return null
        val characters = if (elements.size == text.length) elements.map(::Rect) else evenCharacters(text, rect)
        return LensLine(text = text, rect = Rect(rect), characters = characters)
    }

    private fun evenCharacters(text: String, rect: Rect): List<Rect> {
        if (text.isEmpty() || rect.width() <= 0) return emptyList()
        val width = rect.width().toFloat() / text.length
        return text.indices.map { index ->
            val left = rect.left + (width * index).roundToInt()
            Rect(left, rect.top, max(left + 1, rect.left + (width * (index + 1)).roundToInt()), rect.bottom)
        }
    }

    private companion object {
        const val UPSCALE = 2
        const val SMALL_LINE_PX = 36
        const val MAX_SIDE = 4_800
    }
}
