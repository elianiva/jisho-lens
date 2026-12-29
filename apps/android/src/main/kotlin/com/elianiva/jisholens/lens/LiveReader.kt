package com.elianiva.jisholens.lens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import com.elianiva.jisholens.data.OcrEngine
import com.elianiva.jisholens.data.TextDetection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The part of a frame that was on screen, turned so its text is level. This is what the OCR reads. */
internal class LivePage(val image: ImageBitmap, val anchor: PlaneTracker.Anchor, val toFrame: Homography) {
    val size = IntSize(image.width, image.height)
}

/** The newest camera frame. Its picture is [width] by [height], and [image] can be wider. */
internal class LiveFrame(val image: ImageBitmap, val width: Int, val height: Int, private val places: Map<LivePage, Homography>) {
    /** Where [page] sits in this frame, or null when its text is out of view. */
    fun place(page: LivePage): Homography? = places[page]
}

/** What is read of [page] so far. [boxes] has every line found, and is empty once all of them are read. */
internal class LiveText(val page: LivePage, val lines: List<LensLine>, val boxes: List<Rect>)

/**
 * Reads the text in front of the camera without a pause.
 *
 * Recognition is too slow for every frame, so a pass reads one still frame while [PlaneTracker]
 * follows the text in all of them. Each pass carries over what [LineMemory] holds and reads only
 * the rest. When every line is settled and the view stays the same, it rests.
 */
internal class LiveReader(private val ocr: OcrEngine, private val scope: CoroutineScope) {
    private val _frame = MutableStateFlow<LiveFrame?>(null)
    val frame: StateFlow<LiveFrame?> = _frame.asStateFlow()

    private val _text = MutableStateFlow<LiveText?>(null)
    val text: StateFlow<LiveText?> = _text.asStateFlow()

    /** The size of the view that the camera fills. Text that the view cuts off is not read. */
    @Volatile
    var view = IntSize.Zero

    /** Holds the last frame while something covers the camera. */
    @Volatile
    var paused = false

    /** The page whose lines are on screen. It changes a little after [text] does. */
    @Volatile
    var shown: LivePage? = null

    private val memory = LineMemory()

    // These belong to the camera's thread.
    private val pool = ArrayList<Bitmap>()
    private var turn = 0
    private var row = ByteArray(0)

    /** The tracker and every place it knows, which the camera and a pass both use. */
    private val lock = Any()
    private var small = Gray(0, 0)
    private var tracker = PlaneTracker(0, 0)

    /** How many frame pixels one pixel of the tracker's picture covers, across and down. */
    private var step = 1

    /** The newest page that has its lines, and the one a pass is looking for lines in. */
    private var page: LivePage? = null
    private var next: LivePage? = null

    /** How far the text leans in [page], which is close to level but not quite. */
    private var rest = 0f

    /** How far the text leaned in the frame that was read last, which is mostly how the reader holds the phone. */
    private var lastLean = 0f

    /** The lean that the last pass measured when the page was not level enough to read, for the next pass to use. */
    private var measured: Float? = null

    @Volatile
    private var reading = false

    @Volatile
    private var lastPass = 0L

    /** The frame that a pass still copies its page out of. */
    @Volatile
    private var held: Bitmap? = null

    /** Takes a frame of RGBA [pixels], with [stride] bytes from one row to the next. */
    fun onFrame(pixels: ByteBuffer, width: Int, height: Int, stride: Int) {
        if (paused) return
        val bitmap = nextBitmap(stride / 4, height)
        pixels.rewind()
        bitmap.copyPixelsFromBuffer(pixels)
        synchronized(lock) {
            resize(width, height)
            shrink(pixels, stride)
            tracker.keep(listOfNotNull(shown, page, next).map { it.anchor })
            tracker.track(small)
            if (view != IntSize.Zero && !reading && due()) startPass(bitmap, width, height)
            val places = HashMap<LivePage, Homography>()
            // The page of a running pass too, because its lines can reach the screen before the next frame does.
            for (known in listOfNotNull(shown, page, next)) place(known)?.let { places[known] = it }
            _frame.value = LiveFrame(bitmap.asImageBitmap(), width, height, places)
        }
    }

    /** A bitmap that the screen no longer draws and no pass copies. */
    private fun nextBitmap(width: Int, height: Int): Bitmap {
        if (pool.isEmpty() || pool[0].width != width || pool[0].height != height) {
            pool.clear()
            repeat(BITMAPS) { pool += Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
        }
        do turn = (turn + 1) % BITMAPS while (pool[turn] === held)
        return pool[turn]
    }

    private fun resize(width: Int, height: Int) {
        val fit = max(1, (min(width, height) / TRACK_SIDE).roundToInt())
        if (small.width == width / fit && small.height == height / fit) return
        step = fit
        small = Gray(width / fit, height / fit)
        tracker = PlaneTracker(small.width, small.height)
        page = null
        next = null
    }

    /** Fills [small] from the green of each square of [step] pixels, which is close to how bright it looks. */
    private fun shrink(pixels: ByteBuffer, stride: Int) {
        if (row.size != stride) row = ByteArray(stride)
        val far = step / 2
        small.pixels.fill(0f)
        for (y in 0 until small.height) for (part in 0..1) {
            pixels.position((y * step + part * far) * stride)
            pixels.get(row, 0, min(stride, pixels.remaining()))
            var from = 1
            var to = y * small.width
            repeat(small.width) {
                small.pixels[to++] += ((row[from].toInt() and 0xFF) + (row[from + far * 4].toInt() and 0xFF)) / 4f
                from += step * 4
            }
        }
    }

    /** Whether to read this frame. A moving one is blurred, so a pass waits for the hand to slow down, but not forever. */
    private fun due(): Boolean {
        val waited = SystemClock.uptimeMillis() - lastPass
        val motion = tracker.motion
        if ((motion == null || motion > STEADY) && waited < LONGEST_WAIT) return false
        if (measured != null) return true
        val page = page ?: return waited >= EMPTY_REST
        val place = place(page) ?: return true
        return waited >= when {
            memory.isEmpty -> EMPTY_REST
            !memory.settled || moved(page, place) -> SHORT_REST
            else -> LONG_REST
        }
    }

    /** True when enough of the view is new to look for more text in it. */
    private fun moved(page: LivePage, place: Homography): Boolean {
        val x = page.size.width / 2f
        val y = page.size.height / 2f
        val off = place.map(x, y) - page.toFrame.map(x, y)
        return hypot(off.x, off.y) > page.size.width * 0.12f || place.scaleAt(x, y) !in 0.83f..1.2f
    }

    /** Where [page] is in the newest frame. The tracker counts in pixels of its own smaller picture. */
    private fun place(page: LivePage): Homography? = page.anchor.view?.let { view ->
        val grow = Homography.scaled(step.toDouble(), (step - 1) / 2.0, (step - 1) / 2.0)
        grow * view * grow.inverse() * page.toFrame
    }

    /** How far the text leans in the newest frame, from where the last page is in it. */
    private fun lean(): Float {
        val page = page ?: return lastLean
        val place = place(page) ?: return lastLean
        val x = page.size.width / 2f
        val y = page.size.height / 2f
        val along = place.map(x + 1, y) - place.map(x, y)
        return atan2(along.y, along.x) + rest
    }

    private fun startPass(frame: Bitmap, width: Int, height: Int) {
        val leveled = measured != null
        val lean = measured ?: lean()
        measured = null
        val scale = max(view.width.toFloat() / width, view.height.toFloat() / height)
        val size = IntSize(min(width, (view.width / scale).roundToInt()), min(height, (view.height / scale).roundToInt()))
        val toFrame = Homography.turned(lean.toDouble(), 1.0, size.width / 2.0, size.height / 2.0, width / 2.0, height / 2.0)
        val anchor = tracker.anchor()
        val image = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        val next = LivePage(image.asImageBitmap(), anchor, toFrame)
        this.next = next
        held = frame
        reading = true
        scope.launch(Dispatchers.Default) {
            val started = SystemClock.uptimeMillis()
            try {
                cut(frame, toFrame, image)
                held = null
                var current = false
                ocr.read(
                    image,
                    TextDetection.HALF,
                    onBoxes = { boxes ->
                        val work = synchronized(lock) {
                            val place = place(next)
                            when {
                                // The view changed while the detector ran, so these lines are gone.
                                place == null -> null
                                // Leaning lines read badly. Level the next frame and read that one.
                                !leveled && abs(boxes.tilt) > LEVEL -> null.also { measured = lean + boxes.tilt }
                                else -> {
                                    val move = page?.let(::place)?.let { place.inverse() * it }
                                    page = next
                                    rest = boxes.tilt
                                    lastLean = lean + rest
                                    memory.turn(boxes.rects, move, size)
                                }
                            }
                        }
                        boxes.select(work?.order.orEmpty())
                        current = work != null
                        if (work != null) publish(next, if (work.fresh) boxes.rects else emptyList())
                        Log.d(TAG, "live: ${boxes.rects.size} lines in ${SystemClock.uptimeMillis() - started} ms, ${work?.order?.size ?: 0} to read")
                    },
                    onLine = { index, line ->
                        memory.read(index, line?.toLensLine())
                        publish(next, _text.value?.takeIf { it.page === next }?.boxes.orEmpty())
                    },
                )
                if (current) publish(next, emptyList())
                Log.d(TAG, "live: pass took ${SystemClock.uptimeMillis() - started} ms")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // One bad frame is no reason to stop. The next pass starts over.
                Log.w(TAG, "The frame could not be read", error)
            } finally {
                held = null
                lastPass = SystemClock.uptimeMillis()
                reading = false
            }
        }
    }

    private fun publish(page: LivePage, boxes: List<Rect>) = synchronized(memory) {
        _text.value = LiveText(page, memory.lines, boxes)
    }

    /** Draws the part of [frame] that [toFrame] takes [page] to. */
    private fun cut(frame: Bitmap, toFrame: Homography, page: Bitmap) {
        val back = toFrame.inverse()
        val matrix = Matrix().apply { setValues(FloatArray(9) { back[it].toFloat() }) }
        Canvas(page).drawBitmap(frame, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private companion object {
        const val TAG = "JishoLens"

        /** The screen can still draw the last two frames while the camera fills the next one, and a pass can hold one more. */
        const val BITMAPS = 4

        /** The short side of the tracker's picture, about. */
        const val TRACK_SIDE = 216f

        /** Slower than this many tracker pixels per frame, text is sharp enough to read. */
        const val STEADY = 1.5f

        /** Up to this lean, in radians, a line still fits its upright box. */
        const val LEVEL = 0.03f

        const val LONGEST_WAIT = 700L
        const val SHORT_REST = 250L
        const val EMPTY_REST = 500L
        const val LONG_REST = 3_000L
    }
}
