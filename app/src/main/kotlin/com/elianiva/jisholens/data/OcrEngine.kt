package com.elianiva.jisholens.data

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.elianiva.jisholens.dictionary.FtsText
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class TextLineBox(
    val text: String,
    val rect: Rect,
    val elements: List<Rect>,
)

/** ML Kit Japanese text recognition, kept on a bitmap so box coordinates line up. */
class OcrEngine {
    private val client: TextRecognizer by lazy {
        TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    }

    suspend fun recognize(bitmap: Bitmap): List<TextLineBox> = suspendCancellableCoroutine { continuation ->
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                continuation.resume(
                    result.textBlocks
                        .flatMap { it.lines }
                        .mapNotNull { line ->
                            val box = line.boundingBox ?: return@mapNotNull null
                            if (line.text.none { FtsText.isJapanese(it.code) }) return@mapNotNull null
                            // One box per symbol, so a tap lands on the character under the
                            // finger instead of an even share of the line.
                            val symbols = line.elements.flatMap { it.symbols }
                            val boxes = symbols.mapNotNull { it.boundingBox }
                            val text = symbols.joinToString("") { it.text }
                            if (boxes.size == symbols.size && text.length == boxes.size && text.isNotBlank()) {
                                TextLineBox(text = text, rect = box, elements = boxes)
                            } else {
                                TextLineBox(
                                    text = line.text.trim(),
                                    rect = box,
                                    elements = line.elements.mapNotNull { it.boundingBox },
                                )
                            }
                        },
                )
            }
            .addOnFailureListener { continuation.resumeWithException(it) }
    }

    /** Loads the recognition model with a blank image, so the first real page does not pay for it. */
    suspend fun warmUp() {
        val blank = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        try {
            runCatching { recognize(blank) }
        } finally {
            blank.recycle()
        }
    }

    fun close() {
        client.close()
    }
}
