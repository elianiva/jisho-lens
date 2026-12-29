package com.elianiva.jisholens.core

import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/** A box in page pixels. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** One line of text. [characters] has a box for each UTF-16 unit of [text]. */
class Line(val text: String, val box: Box, val characters: List<Box>, val vertical: Boolean)

/**
 * Finds and reads the text on a page. [library] names ONNX Runtime's shared library, and
 * [characters] holds one character per line.
 *
 * Lines are read on [threads] threads at once, each running the recognizer on one core, which
 * reads more lines per second than one call spread across the cores.
 *
 * Read one page at a time, and close the reader after the last.
 */
class Reader(library: String, det: ByteArray, rec: ByteArray, line: ByteArray, characters: ByteArray, private val threads: Int = 4) : AutoCloseable {
    private val handle = body(Native.readerOpen(library.encodeToByteArray(), det, rec, line, characters, threads)).decodeToString().toULong().toLong()
    private val pool = Executors.newFixedThreadPool(maxOf(1, threads - 1)) { task ->
        Thread(task, "ocr-reader").apply { isDaemon = true }
    }

    /**
     * Finds the lines of a page, whose pixels [rgba] holds in a direct buffer. The detector sees
     * the page at [scale] of its size. The page reads its lines from [rgba], so leave the buffer
     * alone until it finishes.
     */
    fun detect(rgba: ByteBuffer, width: Int, height: Int, scale: Float = 1f): Page {
        require(rgba.isDirect && rgba.capacity() == width * height * 4) { "the pixels do not fill a direct buffer" }
        val found = Json.decodeFromString<PageAnswer>(body(Native.readerDetect(handle, rgba, width, height, scale)).decodeToString())
        return Page(found.boxes.map(::box), found.tilt, rgba, width, height)
    }

    override fun close() {
        pool.shutdownNow()
        Native.readerClose(handle)
    }

    /** A page whose lines are not read yet. */
    inner class Page internal constructor(
        /** The line boxes in reading order. Callbacks name a line by its index here. */
        val boxes: List<Box>,
        /** How far the text leans, in radians clockwise. */
        val tilt: Float,
        private val rgba: ByteBuffer,
        private val width: Int,
        private val height: Int,
    ) {
        private val pending = boxes.indices.toMutableList()
        private var focus = -1

        @Volatile
        private var cancelled = false

        /** Reads line [index] next, ahead of the reading order, if it is still waiting. */
        fun prioritize(index: Int) = synchronized(pending) { focus = index }

        /** Reads only the lines [indices], in that order. Call it before [recognize]. */
        fun select(indices: List<Int>) = synchronized(pending) {
            pending.clear()
            pending += indices
        }

        /** Stops handing out lines. The lines already being read finish. */
        fun cancel() {
            cancelled = true
        }

        /**
         * Reads every selected line and blocks until all are done or the page is cancelled. [onLine] gets
         * each line as it finishes, from any of the reading threads, with null for a line that
         * holds no text.
         */
        fun recognize(onLine: (index: Int, line: Line?) -> Unit) {
            val work = {
                while (true) {
                    val index = take() ?: break
                    onLine(index, read(boxes[index]))
                }
            }
            val others = List(threads - 1) { pool.submit(work) }
            var error: Throwable? = null
            try {
                work()
            } catch (e: Throwable) {
                error = e
                cancel()
            }
            for (other in others) {
                try {
                    other.get()
                } catch (e: ExecutionException) {
                    cancel()
                    if (error == null) error = e.cause
                }
            }
            error?.let { throw it }
        }

        /** The next line to read, or null when none is left. */
        private fun take(): Int? = synchronized(pending) {
            if (cancelled || pending.isEmpty()) return null
            val wanted = focus.takeIf { it in pending }
            focus = -1
            if (wanted == null) return pending.removeAt(0)
            pending.remove(wanted)
            wanted
        }

        private fun read(box: Box): Line? {
            val answer = body(Native.readerRead(handle, rgba, width, height, box.left, box.top, box.right, box.bottom))
            return Json.decodeFromString<LineAnswer?>(answer.decodeToString())?.let { Line(it.text, box, it.characters.map(::box), it.vertical) }
        }
    }
}

private fun box(sides: List<Int>) = Box(sides[0], sides[1], sides[2], sides[3])
