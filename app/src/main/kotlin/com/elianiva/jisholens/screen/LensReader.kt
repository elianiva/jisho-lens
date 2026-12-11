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

/** Reads the frozen page with the OCR. */
class LensPageReader(private val ocr: OcrEngine) {
    suspend fun read(page: Bitmap): LensReading {
        if (withContext(Dispatchers.Default) { page.isProtected() }) return LensReading.Protected
        return try {
            val lines = mergeWrappedLines(ocr.recognize(page).mapNotNull { it.toLensLine() })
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
