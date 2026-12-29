package com.elianiva.jisholens.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.elianiva.jisholens.core.Box
import com.elianiva.jisholens.core.Line
import com.elianiva.jisholens.core.Reader
import com.elianiva.jisholens.domain.isJapanese
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

data class TextLineBox(
    val text: String,
    val rect: Rect,
    val elements: List<Rect>,
)

/** The line boxes of a page whose text is still being read. */
class OcrBoxes internal constructor(val rects: List<Rect>, private val page: Reader.Page) {
    /** How far the text leans, in radians clockwise. */
    val tilt: Float get() = page.tilt

    /** Reads the line at [index] of [rects] next. */
    fun prioritize(index: Int) = page.prioritize(index)

    /** Reads only the lines at [indices] of [rects], in that order. Call it before the first line comes in. */
    fun select(indices: List<Int>) = page.select(indices)
}

/**
 * PP-OCRv5 mobile text recognition, on a bitmap so box coordinates line up. The models
 * ship in the APK's assets and load once, on first use.
 */
class OcrEngine(private val context: Context, private val settings: SettingsRepository) {
    private val lock = Mutex()
    private var engine: Reader? = null
    private var pixelCache: ByteBuffer? = null

    /** Reads every Japanese line of [bitmap], in reading order. */
    suspend fun recognize(bitmap: Bitmap): List<TextLineBox> {
        val lines = ArrayList<Pair<Int, TextLineBox>>()
        read(bitmap, onBoxes = {}) { index, line -> if (line != null) synchronized(lines) { lines += index to line } }
        return lines.sortedBy { it.first }.map { it.second }
    }

    /**
     * Finds the lines of [bitmap] and hands their boxes to [onBoxes] at once, then reads them,
     * several at a time, and hands each to [onLine] by its index in the boxes, with null for a
     * line that holds no Japanese. [onLine] runs on the reading threads. Without [detection],
     * the reader's own setting decides how finely to look for lines.
     */
    suspend fun read(bitmap: Bitmap, detection: TextDetection? = null, onBoxes: (OcrBoxes) -> Unit, onLine: (Int, TextLineBox?) -> Unit) {
        val scale = (detection ?: settings.settings.first().textDetection).scale
        withContext(Dispatchers.Default) {
            lock.withLock {
                val ocr = engine ?: load().also { engine = it }
                val job = coroutineContext.job
                val page = ocr.detect(pixels(bitmap), bitmap.width, bitmap.height, scale)
                onBoxes(OcrBoxes(page.boxes.map { it.toRect() }, page))
                // The page stops handing out lines once the reader goes away, and the
                // lines already being read finish before the next page can start.
                page.recognize { index, line ->
                    if (!job.isActive) page.cancel()
                    onLine(index, line?.takeIf { it.text.codePoints().anyMatch(::isJapanese) }?.toTextLineBox())
                }
                coroutineContext.ensureActive()
            }
        }
    }

    /** The page as RGBA bytes. The lens reads the same screen size each time, so one buffer serves every read. */
    private fun pixels(bitmap: Bitmap): ByteBuffer {
        // Hardware bitmaps keep their pixels on the GPU, and only ARGB_8888 copies out as RGBA.
        val readable = if (bitmap.config != Bitmap.Config.ARGB_8888) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        val size = readable.width * readable.height * 4
        val buffer = pixelCache?.takeIf { it.capacity() == size } ?: ByteBuffer.allocateDirect(size).also { pixelCache = it }
        buffer.clear()
        readable.copyPixelsToBuffer(buffer)
        buffer.rewind()
        if (readable !== bitmap) readable.recycle()
        return buffer
    }

    /** Loads the models with a blank image, so the first real page does not pay for it. */
    suspend fun warmUp() {
        val blank = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        runCatching { recognize(blank) }
        blank.recycle()
    }

    private fun load(): Reader {
        val assets = context.assets
        fun bytes(name: String) = assets.open("ocr/$name").use { it.readBytes() }
        val threads = Runtime.getRuntime().availableProcessors().coerceAtMost(4)
        return Reader("libonnxruntime.so", bytes("det.onnx"), bytes("rec.onnx"), bytes("line.onnx"), bytes("dict.txt"), threads)
    }

    private fun Line.toTextLineBox() = TextLineBox(text, box.toRect(), characters.map { it.toRect() })

    private fun Box.toRect() = Rect(left, top, right, bottom)
}
