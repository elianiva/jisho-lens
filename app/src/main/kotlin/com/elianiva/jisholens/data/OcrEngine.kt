package com.elianiva.jisholens.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.elianiva.jisholens.dictionary.FtsText
import com.elianiva.jisholens.ocr.OcrBox
import com.elianiva.jisholens.ocr.OcrImage
import com.elianiva.jisholens.ocr.PaddleOcr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class TextLineBox(
    val text: String,
    val rect: Rect,
    val elements: List<Rect>,
)

/**
 * PP-OCRv5 mobile text recognition, on a bitmap so box coordinates line up. The models
 * ship in the APK's assets and load once, on first use.
 */
class OcrEngine(private val context: Context) {
    private val lock = Mutex()
    private var engine: PaddleOcr? = null
    private var pixelCache: IntArray? = null

    suspend fun recognize(bitmap: Bitmap): List<TextLineBox> = withContext(Dispatchers.Default) {
        lock.withLock {
            val ocr = engine ?: load().also { engine = it }
            // Hardware bitmaps keep their pixels on the GPU, where getPixels cannot read them.
            val readable = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
            // The lens reads the same screen size each time, so one array serves every read.
            val pixels = pixelCache?.takeIf { it.size == readable.width * readable.height }
                ?: IntArray(readable.width * readable.height).also { pixelCache = it }
            readable.getPixels(pixels, 0, readable.width, 0, 0, readable.width, readable.height)
            if (readable !== bitmap) readable.recycle()
            ocr.read(OcrImage(bitmap.width, bitmap.height, pixels))
                .filter { line -> line.text.any { FtsText.isJapanese(it.code) } }
                .map { line -> TextLineBox(line.text, line.box.toRect(), line.characters.map { it.toRect() }) }
        }
    }

    /** Loads the models with a blank image, so the first real page does not pay for it. */
    suspend fun warmUp() {
        val blank = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        try {
            runCatching { recognize(blank) }
        } finally {
            blank.recycle()
        }
    }

    private fun load(): PaddleOcr {
        val assets = context.assets
        fun bytes(name: String) = assets.open("ocr/$name").use { it.readBytes() }
        val dictionary = assets.open("ocr/dict.txt").bufferedReader().useLines { it.toList() }
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
        return PaddleOcr(bytes("det.onnx"), bytes("rec.onnx"), dictionary, threads)
    }

    private fun OcrBox.toRect() = Rect(left, top, right, bottom)
}
