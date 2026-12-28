package com.elianiva.jisholens.lens

import android.graphics.Bitmap
import android.graphics.Rect
import com.elianiva.jisholens.data.OcrBoxes
import com.elianiva.jisholens.data.OcrEngine
import com.elianiva.jisholens.data.TextLineBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What one look at the page produced. */
sealed interface LensReading {
    data class Lines(val lines: List<LensLine>) : LensReading
    data object NoText : LensReading
    data object Protected : LensReading
    data object Failed : LensReading
}

class LensPageReader(private val ocr: OcrEngine) {
    /**
     * Reads [page]. [onBoxes] gets the line boxes as soon as the detector finds them, and
     * [onLines] gets the lines read so far, wrapped rows joined, each time one more is read.
     * Both run on a background thread. Returns what the whole page held.
     */
    suspend fun read(page: Bitmap, onBoxes: (OcrBoxes) -> Unit, onLines: (List<LensLine>) -> Unit): LensReading {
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

    private fun TextLineBox.toLensLine() = LensLine(text = text, rect = Rect(rect), characters = elements.map(::Rect))
}
