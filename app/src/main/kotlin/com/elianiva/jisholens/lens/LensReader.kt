package com.elianiva.jisholens.lens

import android.graphics.Bitmap
import android.graphics.Rect
import com.elianiva.jisholens.data.OcrBoxes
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

/** Reads the frozen page with the OCR. */
class LensPageReader(private val ocr: OcrEngine) {
    /**
     * Reads [page]. [onBoxes] gets the line boxes as soon as the detector finds them, and
     * [onLines] gets the lines read so far, wrapped rows joined, each time one more is read.
     * Both run on a background thread. Returns what the whole page held.
     */
    suspend fun read(page: Bitmap, onBoxes: (OcrBoxes) -> Unit = {}, onLines: (List<LensLine>) -> Unit = {}): LensReading {
        return try {
            // Inside the try: closing the lens recycles the page, and a recycled page throws.
            if (withContext(Dispatchers.Default) { page.isProtected() }) return LensReading.Protected
            val lock = Any()
            var read = emptyArray<LensLine?>()
            var lines = emptyList<LensLine>()
            ocr.read(page, onBoxes = { boxes -> read = arrayOfNulls(boxes.rects.size); onBoxes(boxes) }) { index, line ->
                synchronized(lock) {
                    read[index] = line?.toLensLine()
                    lines = mergeWrappedLines(read.filterNotNull())
                    onLines(lines)
                }
            }
            if (lines.isEmpty()) LensReading.NoText else LensReading.Lines(lines)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            LensReading.Failed
        }
    }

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
}
