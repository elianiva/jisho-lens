package com.elianiva.jisholens.ocr

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtLoggingLevel
import ai.onnxruntime.OrtSession
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A box in page pixels. */
data class OcrBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** One line of text, with one box per UTF-16 unit of [text]. */
data class OcrLine(val text: String, val box: OcrBox, val characters: List<OcrBox>, val vertical: Boolean)

/**
 * A page as RGBA bytes in a direct buffer, the layout `Bitmap.copyPixelsToBuffer` writes for
 * ARGB_8888. The models read it in place, so it must not change while a page is read.
 */
class OcrImage(val width: Int, val height: Int, val rgba: ByteBuffer) {
    init {
        require(rgba.isDirect && rgba.position() == 0 && rgba.limit() == width * height * 4)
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

/** Where one line sits in the recognizer's input: [drawn] columns of it, padded to [width]. */
internal class LinePlan(val box: OcrBox, val vertical: Boolean, val along: Int, val drawn: Int, val width: Int)

/**
 * A detected page whose lines are not read yet. [recognize] reads them on several threads,
 * in reading order unless [prioritize] puts a line first.
 */
class OcrPage internal constructor(
    private val ocr: PaddleOcr,
    internal val tensor: OnnxTensor,
    private val plans: List<LinePlan>,
) : AutoCloseable {
    /** The line boxes in reading order. Callbacks name a line by its index here. */
    val boxes: List<OcrBox> = plans.map { it.box }

    private val pending = plans.indices.toMutableList()
    private var focus = -1

    @Volatile
    private var cancelled = false

    /** Reads line [index] next, ahead of the reading order, if it is still waiting. */
    fun prioritize(index: Int) = synchronized(pending) { focus = index }

    /** Stops handing out lines; the lines already being read finish. */
    fun cancel() {
        cancelled = true
    }

    /**
     * Reads every line and blocks until all are done or the page is cancelled. [onLine]
     * gets each line as it finishes, from any of the reading threads, with null for a line
     * that holds no text.
     */
    fun recognize(onLine: (index: Int, line: OcrLine?) -> Unit) = ocr.recognize(this, onLine)

    internal fun plan(index: Int) = plans[index]

    /** The next line to read, or null when none is left. */
    internal fun take(): Int? = synchronized(pending) {
        if (cancelled || pending.isEmpty()) return null
        val wanted = focus.takeIf { it in pending }
        focus = -1
        if (wanted == null) return pending.removeAt(0)
        pending.remove(wanted)
        wanted
    }

    override fun close() = tensor.close()
}

/**
 * PP-OCRv5 mobile: a DBNet detector finds the lines, and an SVTR recognizer reads each line
 * with CTC. The steps follow PaddleOCR's own pipeline, with one simplification: lines are
 * upright boxes instead of rotated quadrilaterals, since text on a screen is not tilted.
 *
 * The models come from `ocr/scripts/rec_argmax.py` and `ocr/scripts/pack_models.py`. The
 * detector and the line model take the page as bytes and do their own resizing and
 * normalizing, so no pixel loop runs on the JVM. The recognizer ends in ArgMax, so it returns
 * the best class per step and not thousands of probabilities.
 *
 * Lines are read on [threads] threads at once, each running the recognizer on one core, which
 * reads more lines per second than one call spread across the cores. Each line goes through
 * the recognizer on its own: a batch of lines took longer than the same lines one by one.
 *
 * Not thread-safe: call [detect] and [read] from one thread at a time, and close or finish a
 * page before the next [detect].
 */
class PaddleOcr(
    detector: ByteArray,
    recognizer: ByteArray,
    line: ByteArray,
    private val dictionary: List<String>,
    private val threads: Int = 4,
) : AutoCloseable {
    // Errors only: the models make it warn about dozens of unused constants on every start.
    private val env = OrtEnvironment.getEnvironment(OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR).apply { setTelemetry(false) }
    private val detOptions = OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(threads)
        setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        setSessionLogLevel(OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR)
    }

    // One session serves every reading thread: ONNX Runtime allows concurrent runs, and each
    // run stays on the thread that calls it.
    private val lineOptions = OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(1)
        setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        setSessionLogLevel(OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR)
    }
    private val det = env.createSession(detector, detOptions)
    private val rec = env.createSession(recognizer, lineOptions)
    private val crop = env.createSession(line, lineOptions)
    private val pool = Executors.newFixedThreadPool(max(1, threads - 1)) { task ->
        Thread(task, "ocr-reader").apply { isDaemon = true }
    }
    private val readers = ConcurrentLinkedQueue<Reader>()

    // Reused across pages, since a screen is the same size every time.
    private val detMap = FloatScratch()
    private var seen = BooleanArray(0)
    private var stack = IntArray(0)

    /** Detects and reads every line of [image] at [scale] of its size, in reading order. */
    fun read(image: OcrImage, scale: Float = 1f): List<OcrLine> = detect(image, scale).use { page ->
        val lines = arrayOfNulls<OcrLine>(page.boxes.size)
        page.recognize { index, line -> lines[index] = line }
        lines.filterNotNull()
    }

    override fun close() {
        pool.shutdownNow()
        det.close()
        rec.close()
        crop.close()
        detOptions.close()
        lineOptions.close()
    }

    // Detection ---------------------------------------------------------------------------

    /**
     * Finds the lines of [image]. The detector sees the page at [scale] of its size, rounded
     * to a multiple of 32 and at most [MAX_SIDE] long, as PaddleOCR does. Screen text is sharp,
     * so half scale still finds it and takes about a third of the time.
     */
    fun detect(image: OcrImage, scale: Float = 1f): OcrPage {
        val ratio = min(scale, MAX_SIDE.toFloat() / max(image.width, image.height))
        val w = max(32, (image.width * ratio / 32f).roundToInt() * 32)
        val h = max(32, (image.height * ratio / 32f).roundToInt() * 32)
        val shape = longArrayOf(1, image.height.toLong(), image.width.toLong(), 4)
        val tensor = OnnxTensor.createTensor(env, image.rgba, shape, OnnxJavaType.UINT8)
        try {
            // The map lands straight in detMap: a pinned output skips ORT's two copies of it.
            val map = detMap.take(w * h)
            OnnxTensor.createTensor(env, longArrayOf(h.toLong(), w.toLong())).use { size ->
                OnnxTensor.createTensor(env, map, longArrayOf(1, 1, h.toLong(), w.toLong())).use { output ->
                    det.run(mapOf("image" to tensor, "size" to size), mapOf(det.outputNames.first() to output)).close()
                }
            }
            val plans = boxesFrom(map, w, h, image.width, image.height).mapNotNull(::plan)
            return OcrPage(this, tensor, plans)
        } catch (e: Throwable) {
            tensor.close()
            throw e
        }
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

    /**
     * A tall box is a vertical line. PaddleOCR turns it a quarter turn counterclockwise, so its
     * first character comes to the left and the line reads left to right. A line is drawn
     * [REC_H] high at its own aspect ratio, and a short one is padded to [REC_MIN_W].
     */
    private fun plan(box: OcrBox): LinePlan? {
        val cw = box.right - box.left
        val ch = box.bottom - box.top
        if (cw < 1 || ch < 1) return null
        val vertical = ch.toFloat() / cw >= 1.5f
        val along = if (vertical) ch else cw
        val ratio = along.toFloat() / (if (vertical) cw else ch)
        var width = (REC_H * max(REC_MIN_W.toFloat() / REC_H, ratio)).toInt()
        val drawn: Int
        if (width > REC_MAX_W) {
            width = REC_MAX_W
            drawn = REC_MAX_W
        } else {
            drawn = min(width, ceil(REC_H * ratio).toInt())
        }
        return LinePlan(box, vertical, along, drawn, width)
    }

    internal fun recognize(page: OcrPage, onLine: (Int, OcrLine?) -> Unit) {
        val work = {
            val reader = readers.poll() ?: Reader()
            try {
                while (true) {
                    val index = page.take() ?: break
                    onLine(index, reader.read(page, index))
                }
            } finally {
                readers.offer(reader)
            }
        }
        val others = List(threads - 1) { pool.submit(work) }
        var error: Throwable? = null
        try {
            work()
        } catch (e: Throwable) {
            error = e
            page.cancel()
        }
        for (other in others) {
            try {
                other.get()
            } catch (e: ExecutionException) {
                page.cancel()
                if (error == null) error = e.cause
            }
        }
        error?.let { throw it }
    }

    /** One reading thread's buffer. */
    private inner class Reader {
        private val input = FloatScratch()

        fun read(page: OcrPage, index: Int): OcrLine? {
            val plan = page.plan(index)
            val box = plan.box
            val shape = longArrayOf(1, 3, REC_H.toLong(), plan.width.toLong())
            val input = input.take(3 * REC_H * plan.width)
            val size = if (plan.vertical) longArrayOf(plan.drawn.toLong(), REC_H.toLong()) else longArrayOf(REC_H.toLong(), plan.drawn.toLong())
            val crops = mapOf(
                "starts" to OnnxTensor.createTensor(env, longArrayOf(box.top.toLong(), box.left.toLong())),
                "ends" to OnnxTensor.createTensor(env, longArrayOf(box.bottom.toLong(), box.right.toLong())),
                "size" to OnnxTensor.createTensor(env, size),
                "vertical" to OnnxTensor.createTensor(env, plan.vertical),
                "pads" to OnnxTensor.createTensor(env, longArrayOf(0, 0, 0, 0, 0, 0, 0, (plan.width - plan.drawn).toLong())),
            )
            val best = try {
                OnnxTensor.createTensor(env, input, shape).use { tensor ->
                    // The line model writes the line straight into the recognizer's input.
                    crop.run(crops + ("image" to page.tensor), mapOf("line" to tensor)).close()
                    rec.run(mapOf(rec.inputNames.first() to tensor)).use { out ->
                        val labels = (out[0] as OnnxTensor).longBuffer
                        IntArray(labels.remaining()) { labels.get(it).toInt() }
                    }
                }
            } finally {
                crops.values.forEach { it.close() }
            }
            return decode(plan, best)
        }
    }

    /** CTC over the best class at each step: repeats collapse and blanks (class 0) drop. */
    private fun decode(plan: LinePlan, best: IntArray): OcrLine? {
        val steps = best.size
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
            val label = best[t]
            if (label != previous) {
                close(t)
                previous = label
                runStart = t
            }
        }
        close(steps)

        // Each character spans from halfway to its neighbour on one side to halfway on the other,
        // in input columns, then back along the line on the page.
        val box = plan.box
        val drawn = plan.drawn
        val step = plan.width.toFloat() / steps
        val scale = plan.along.toFloat() / drawn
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
            val charBox = if (plan.vertical) {
                OcrBox(box.left, box.top + floor(start).toInt(), box.right, box.top + ceil(end).toInt())
            } else {
                OcrBox(box.left + floor(start).toInt(), box.top, box.left + ceil(end).toInt(), box.bottom)
            }
            text.append(labels[i])
            repeat(labels[i].length) { characters += charBox }
        }
        if (text.isEmpty()) return null
        return OcrLine(text.toString(), box, characters, plan.vertical)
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
