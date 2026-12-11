package com.elianiva.jisholens.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A box in page pixels. */
data class OcrBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** One line of text, with one box per UTF-16 unit of [text]. */
data class OcrLine(val text: String, val box: OcrBox, val characters: List<OcrBox>, val vertical: Boolean)

/** A page as ARGB pixels, the layout `Bitmap.getPixels` and `BufferedImage.getRGB` give. */
class OcrImage(val width: Int, val height: Int, val argb: IntArray) {
    init {
        require(argb.size == width * height)
    }
}

/**
 * Top to bottom, then left to right among boxes on about the same row: a box within
 * [ROW_TOLERANCE] pixels of a row's first top joins that row.
 *
 * A comparator that calls two boxes equal when their tops are close is not transitive,
 * and on a dense page TimSort throws "Comparison method violates its general contract".
 */
internal fun readingOrder(boxes: List<OcrBox>): List<OcrBox> {
    val byTop = boxes.sortedBy { it.top }
    val result = ArrayList<OcrBox>(boxes.size)
    var start = 0
    while (start < byTop.size) {
        var end = start + 1
        while (end < byTop.size && byTop[end].top - byTop[start].top < ROW_TOLERANCE) end++
        byTop.subList(start, end).sortedBy { it.left }.let(result::addAll)
        start = end
    }
    return result
}

private const val ROW_TOLERANCE = 10

/**
 * A native-order direct buffer that grows to the largest size asked for. ONNX Runtime
 * reads and writes such a buffer in place; a heap buffer costs a full copy per run.
 */
private class FloatScratch {
    private var buffer: FloatBuffer = allocate(0)

    /** The buffer with exactly [size] elements in view. Its old contents stay. */
    fun take(size: Int): FloatBuffer {
        if (buffer.capacity() < size) buffer = allocate(size)
        // Through Buffer: JDK 9+ added covariant FloatBuffer.clear() and limit(), which
        // Android before API 34 does not have.
        (buffer as Buffer).clear()
        (buffer as Buffer).limit(size)
        return buffer
    }

    private fun allocate(size: Int): FloatBuffer =
        ByteBuffer.allocateDirect(size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
}

/**
 * PP-OCRv5 mobile: a DBNet detector finds the lines, and an SVTR recognizer reads each line
 * with CTC. The steps follow PaddleOCR's own pipeline, with one simplification: lines are
 * upright boxes instead of rotated quadrilaterals, since text on a screen is not tilted.
 *
 * The recognizer model ends in ArgMax instead of Softmax (see `ocr/scripts/rec_argmax.py`),
 * so it returns the best class per step and not 18,385 probabilities.
 *
 * Not thread-safe: reads share their buffers, so call [read] from one thread at a time.
 */
class PaddleOcr(
    detector: ByteArray,
    recognizer: ByteArray,
    private val dictionary: List<String>,
    threads: Int = 4,
) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val options = OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(threads)
        setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
    }
    private val det = env.createSession(detector, options)
    private val rec = env.createSession(recognizer, options)

    // Reused across reads, since a screen is the same size every time.
    private val detInput = FloatScratch()
    private val detMap = FloatScratch()
    private val recInput = FloatScratch()
    private var seen = BooleanArray(0)
    private var stack = IntArray(0)

    fun read(image: OcrImage): List<OcrLine> = detect(image).mapNotNull { recognize(image, it) }

    override fun close() {
        det.close()
        rec.close()
        options.close()
    }

    // Detection ---------------------------------------------------------------------------

    private fun detect(image: OcrImage): List<OcrBox> {
        // PaddleOCR keeps the page at its own size, rounded to a multiple of 32. A page longer
        // than MAX_SIDE shrinks to it: a 1440 × 3200 screen then reads at about the scale of a
        // 1080p one, which keeps the detector's input near 30 MB.
        var ratio = 1f
        if (max(image.width, image.height) > MAX_SIDE) ratio = MAX_SIDE.toFloat() / max(image.width, image.height)
        val w = max(32, (image.width * ratio / 32f).roundToInt() * 32)
        val h = max(32, (image.height * ratio / 32f).roundToInt() * 32)
        val plane = w * h
        val input = detInput.take(3 * plane)
        val sx = image.width.toFloat() / w
        val sy = image.height.toFloat() / h
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                sampleBgr(image, (x + 0.5f) * sx - 0.5f, (y + 0.5f) * sy - 0.5f) { b, g, r ->
                    input.put(i, (b / 255f - 0.485f) / 0.229f)
                    input.put(plane + i, (g / 255f - 0.456f) / 0.224f)
                    input.put(2 * plane + i, (r / 255f - 0.406f) / 0.225f)
                }
            }
        }
        // The map lands straight in detMap: a pinned output skips ORT's two copies of it.
        val map = detMap.take(plane)
        OnnxTensor.createTensor(env, input, longArrayOf(1, 3, h.toLong(), w.toLong())).use { tensor ->
            OnnxTensor.createTensor(env, map, longArrayOf(1, 1, h.toLong(), w.toLong())).use { output ->
                det.run(mapOf(det.inputNames.first() to tensor), mapOf(det.outputNames.first() to output)).close()
            }
        }
        return boxesFrom(map, w, h, image.width, image.height)
    }

    /** Each connected region above [THRESH] becomes one line box, as in PaddleOCR's DBPostProcess. */
    private fun boxesFrom(map: FloatBuffer, w: Int, h: Int, pageW: Int, pageH: Int): List<OcrBox> {
        if (seen.size < w * h) {
            seen = BooleanArray(w * h)
            stack = IntArray(w * h)
        } else {
            seen.fill(false, 0, w * h)
        }
        val seen = seen
        val stack = stack
        val boxes = ArrayList<OcrBox>()
        for (start in 0 until w * h) {
            if (seen[start] || map[start] <= THRESH) continue
            var minX = w; var minY = h; var maxX = -1; var maxY = -1
            var top = 0
            stack[top++] = start
            seen[start] = true
            while (top > 0) {
                val p = stack[--top]
                val px = p % w
                val py = p / w
                if (px < minX) minX = px
                if (px > maxX) maxX = px
                if (py < minY) minY = py
                if (py > maxY) maxY = py
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = px + dx
                    val ny = py + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val n = ny * w + nx
                    if (!seen[n] && map[n] > THRESH) {
                        seen[n] = true
                        stack[top++] = n
                    }
                }
            }
            val bw = (maxX - minX).toFloat()
            val bh = (maxY - minY).toFloat()
            if (min(bw, bh) < MIN_SIZE) continue
            var sum = 0f
            for (y in minY..maxY) for (x in minX..maxX) sum += map[y * w + x]
            if (sum / ((maxX - minX + 1) * (maxY - minY + 1)) < BOX_THRESH) continue
            // The detector draws a shrunk core of each line; grow it back by the same rule.
            val grow = bw * bh * UNCLIP / (2 * (bw + bh))
            if (min(bw, bh) + 2 * grow < MIN_SIZE + 2) continue
            val fx = pageW.toFloat() / w
            val fy = pageH.toFloat() / h
            boxes += OcrBox(
                left = ((minX - grow) * fx).roundToInt().coerceIn(0, pageW),
                top = ((minY - grow) * fy).roundToInt().coerceIn(0, pageH),
                right = ((maxX + grow) * fx).roundToInt().coerceIn(0, pageW),
                bottom = ((maxY + grow) * fy).roundToInt().coerceIn(0, pageH),
            )
            if (boxes.size >= MAX_CANDIDATES) break
        }
        return readingOrder(boxes)
    }

    // Recognition -------------------------------------------------------------------------

    private fun recognize(image: OcrImage, box: OcrBox): OcrLine? {
        val cw = box.right - box.left
        val ch = box.bottom - box.top
        if (cw < 1 || ch < 1) return null
        // A tall box is a vertical line. PaddleOCR turns it a quarter turn counterclockwise,
        // so its first character comes to the left and the line reads left to right.
        val vertical = ch.toFloat() / cw >= 1.5f
        val along = if (vertical) ch else cw
        val across = if (vertical) cw else ch
        val ratio = along.toFloat() / across
        var width = (REC_H * max(REC_MIN_W.toFloat() / REC_H, ratio)).toInt()
        val drawn: Int
        if (width > REC_MAX_W) {
            width = REC_MAX_W
            drawn = REC_MAX_W
        } else {
            drawn = min(width, ceil(REC_H * ratio).toInt())
        }
        val plane = REC_H * width
        val input = recInput.take(3 * plane)
        val su = along.toFloat() / drawn
        val sv = across.toFloat() / REC_H
        for (v in 0 until REC_H) {
            for (u in 0 until drawn) {
                val a = (u + 0.5f) * su - 0.5f
                val c = (v + 0.5f) * sv - 0.5f
                val i = v * width + u
                val x = if (vertical) box.left + (cw - 1 - c) else box.left + a
                val y = if (vertical) box.top + a else box.top + c
                sampleBgr(image, x, y) { b, g, r ->
                    input.put(i, b / 127.5f - 1f)
                    input.put(plane + i, g / 127.5f - 1f)
                    input.put(2 * plane + i, r / 127.5f - 1f)
                }
            }
            // PaddleOCR pads a short line with zeros; the buffer still holds the last line.
            for (u in drawn until width) {
                val i = v * width + u
                input.put(i, 0f)
                input.put(plane + i, 0f)
                input.put(2 * plane + i, 0f)
            }
        }
        val best = OnnxTensor.createTensor(env, input, longArrayOf(1, 3, REC_H.toLong(), width.toLong())).use { tensor ->
            rec.run(mapOf(rec.inputNames.first() to tensor)).use { out ->
                val labels = (out[0] as OnnxTensor).longBuffer
                IntArray(labels.remaining()) { labels.get(it).toInt() }
            }
        }
        val steps = best.size

        // CTC: the best class at each step, repeats collapsed, blanks (class 0) dropped.
        val labels = ArrayList<String>()
        val centers = ArrayList<Float>()
        var previous = 0
        var runStart = 0
        fun close(endStep: Int) {
            if (previous == 0) return
            val label = when (previous) {
                in 1..dictionary.size -> dictionary[previous - 1]
                else -> " "
            }
            labels += label
            centers += (runStart + endStep) / 2f
        }
        for (t in 0 until steps) {
            if (best[t] != previous) {
                close(t)
                previous = best[t]
                runStart = t
            }
        }
        close(steps)

        // Each character spans from halfway to its neighbour on one side to halfway on the other,
        // in input columns, then back along the line on the page.
        val step = width.toFloat() / steps
        val scale = along.toFloat() / drawn
        val text = StringBuilder()
        val characters = ArrayList<OcrBox>()
        for (i in labels.indices) {
            if (labels[i].isBlank()) continue
            val c = centers[i] * step
            val prev = if (i > 0) centers[i - 1] * step else null
            val next = if (i < labels.lastIndex) centers[i + 1] * step else null
            // The first and last characters mirror the gap to their one neighbour.
            val from = prev?.let { (it + c) / 2 } ?: next?.let { c - (it - c) / 2 } ?: 0f
            val to = next?.let { (it + c) / 2 } ?: prev?.let { c + (c - it) / 2 } ?: drawn.toFloat()
            val start = from.coerceAtLeast(0f) * scale
            val end = to.coerceAtMost(drawn.toFloat()) * scale
            val charBox = if (vertical) {
                OcrBox(box.left, box.top + floor(start).toInt(), box.right, box.top + ceil(end).toInt())
            } else {
                OcrBox(box.left + floor(start).toInt(), box.top, box.left + ceil(end).toInt(), box.bottom)
            }
            text.append(labels[i])
            repeat(labels[i].length) { characters += charBox }
        }
        if (text.isEmpty()) return null
        return OcrLine(text.toString(), box, characters, vertical)
    }

    /** Bilinear sample at a pixel position, clamped to the page, as OpenCV's linear resize does. */
    private inline fun sampleBgr(image: OcrImage, x: Float, y: Float, write: (b: Float, g: Float, r: Float) -> Unit) {
        val cx = x.coerceIn(0f, (image.width - 1).toFloat())
        val cy = y.coerceIn(0f, (image.height - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = min(x0 + 1, image.width - 1)
        val y1 = min(y0 + 1, image.height - 1)
        val fx = cx - x0
        val fy = cy - y0
        val p00 = image.argb[y0 * image.width + x0]
        val p10 = image.argb[y0 * image.width + x1]
        val p01 = image.argb[y1 * image.width + x0]
        val p11 = image.argb[y1 * image.width + x1]
        val w00 = (1 - fx) * (1 - fy)
        val w10 = fx * (1 - fy)
        val w01 = (1 - fx) * fy
        val w11 = fx * fy
        write(
            (p00 and 0xFF) * w00 + (p10 and 0xFF) * w10 + (p01 and 0xFF) * w01 + (p11 and 0xFF) * w11,
            ((p00 shr 8) and 0xFF) * w00 + ((p10 shr 8) and 0xFF) * w10 + ((p01 shr 8) and 0xFF) * w01 + ((p11 shr 8) and 0xFF) * w11,
            ((p00 shr 16) and 0xFF) * w00 + ((p10 shr 16) and 0xFF) * w10 + ((p01 shr 16) and 0xFF) * w01 + ((p11 shr 16) and 0xFF) * w11,
        )
    }

    private companion object {
        const val MAX_SIDE = 2560
        const val THRESH = 0.3f
        const val BOX_THRESH = 0.6f
        const val UNCLIP = 1.5f
        const val MIN_SIZE = 3
        const val MAX_CANDIDATES = 1000
        const val REC_H = 48
        const val REC_MIN_W = 320
        const val REC_MAX_W = 3200
    }
}
