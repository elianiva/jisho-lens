package com.elianiva.jisholens.lens

import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Color as AndroidColor
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.oklch
import com.elianiva.jisholens.domain.isKnown
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import kotlin.math.roundToInt
import com.elianiva.jisholens.ui.theme.palette

/**
 * The plane over the page: a soft wash per Japanese line, a mint wash that springs to the
 * selected word, and in study mode furigana over the kanji and a marker under unknown words.
 */
@Composable
internal fun HighlightLayer(
    state: LensUiState,
    /** Where the page is on a canvas of this size, or null while it is out of view. */
    place: (canvas: IntSize) -> Homography?,
    frozen: ImageBitmap,
    onTap: (Float, Float) -> Unit,
    onScrub: (Float, Float) -> Unit,
    onScrubEnd: () -> Unit,
    // The card rises while a finger slides, so the gesture reads the newest edges instead of
    // restarting on them, which would drop the slide halfway.
    sheetTop: () -> Float,
    topBarBottom: () -> Float,
) {
    val palette = MaterialTheme.palette
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val motion = LocalDecorativeMotion.current
    val border = with(density) { 1.5.dp.toPx() }
    val textMeasurer = rememberTextMeasurer()
    var canvas by remember { mutableStateOf(IntSize.Zero) }
    // Where a sliding finger is, for the magnifier; null while no finger slides.
    var finger by remember { mutableStateOf<Offset?>(null) }
    val ready = canvas.width > 0 && canvas.height > 0
    val loupe = remember { Path() }
    val page = remember(frozen) { frozen.asAndroidBitmap() }
    // Furigana are laid out once per page and per known-word change, not on every frame
    // that a sliding finger or an animation redraws.
    val studyMarks = remember(state.study, state.lines, state.lineWords, state.knownWords, density, textMeasurer, page) {
        if (state.study) studyMarks(state, textMeasurer, density, page) else emptyList()
    }

    // Lines come in one by one while the page is read, so the gesture reads the newest
    // state instead of restarting on each one, which would drop a slide halfway.
    val current by rememberUpdatedState(state)
    val currentPlace by rememberUpdatedState(place)

    // The selection springs from word to word instead of jumping.
    val target = state.wordBox?.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
    var last by remember { mutableStateOf<Rect?>(null) }
    if (target != null) last = target
    val shown = last
    val wordWash = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    // The page that the wash counts in. The live camera changes its page under a selected word,
    // which then has new coordinates but has not moved on screen.
    var washPage by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(shown, frozen) {
        if (shown == null) return@LaunchedEffect
        if (!motion || washPage !== frozen) wordWash.snapTo(shown)
        washPage = frozen
        wordWash.animateTo(shown, spring(dampingRatio = 0.68f, stiffness = 520f))
    }
    val boxAlpha by animateFloatAsState(if (target != null) 1f else 0f, tween(160), label = "word-alpha")
    val pop = remember { Animatable(1f) }
    val markedPage = remember { arrayOf(frozen) }
    LaunchedEffect(target) {
        val samePage = markedPage[0] === frozen
        markedPage[0] = frozen
        if (target == null || !samePage) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!motion) return@LaunchedEffect
        pop.snapTo(0.9f)
        pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 600f))
    }

    LineSemantics(state.lines, canvas, place, onTap)
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { canvas = it }
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                fun toImage(position: Offset): Offset? =
                    currentPlace(canvas)?.inverse()?.map(position.x, position.y)
                        ?.takeIf { it.x in 0f..page.width.toFloat() && it.y in 0f..page.height.toFloat() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.position.y >= sheetTop() || down.position.y <= topBarBottom()) {
                        return@awaitEachGesture
                    }
                    // A drag that starts on text slides the selection along with the finger.
                    val onText = toImage(down.position)?.let { point ->
                        lensLineAt(current.lines, point.x, point.y) >= 0 ||
                            (current.reading && current.boxes.any { it.contains(point.x.toInt(), point.y.toInt()) })
                    } == true
                    var total = Offset.Zero
                    var scrubbing = false
                    var pinched = false
                    var change = down
                    while (change.pressed) {
                        val event = awaitPointerEvent()
                        val next = event.changes.firstOrNull { it.id == down.id } ?: break
                        // The live camera takes a pinch for its zoom.
                        if (next.isConsumed) {
                            pinched = true
                            break
                        }
                        total += next.positionChange()
                        if (total.getDistance() > slop) {
                            next.consume()
                            scrubbing = scrubbing || onText
                        }
                        if (scrubbing && next.pressed) {
                            finger = next.position
                            toImage(next.position)?.let { onScrub(it.x, it.y) }
                        }
                        change = next
                    }
                    if (scrubbing) {
                        finger = null
                        onScrubEnd()
                    } else if (!pinched && total.getDistance() <= slop) {
                        toImage(down.position)?.let { onTap(it.x, it.y) }
                    }
                }
            },
    ) {
        if (!ready) return@Canvas
        val onCanvas = place(canvas) ?: return@Canvas
        val hairline = border / onCanvas.scaleAt(page.width / 2f, page.height / 2f)
        withTransform({ transform(onCanvas.toMatrix()) }) {
            // Study mode marks words, so the lines step back to a faint wash.
            val wash = if (state.study) 0.06f else 0.12f
            fun washRect(rect: android.graphics.Rect, alpha: Float) = drawRoundRect(
                palette.sky.strong.copy(alpha = alpha),
                Offset(rect.left - 6f, rect.top - 4f),
                Size(rect.width() + 12f, rect.height() + 8f),
                CornerRadius(12f),
            )
            // Every line found shows at once, before its text is read.
            if (state.reading) {
                state.boxes.forEach { washRect(it, wash) }
            } else {
                state.lines.forEach { line -> line.rows.forEach { (_, rect) -> if (rect.width() > 0) washRect(rect, wash) } }
            }
            state.line?.let { line ->
                line.rows.forEach { (_, rect) ->
                    if (rect.width() <= 0) return@forEach
                    val topLeft = Offset(rect.left - 6f, rect.top - 4f)
                    val size = Size(rect.width() + 12f, rect.height() + 8f)
                    if (!state.study) washRect(rect, 0.05f)
                    if (state.wordBox == null) {
                        drawRoundRect(
                            color = palette.sky.strong.copy(alpha = 0.6f),
                            topLeft = topLeft,
                            size = size,
                            cornerRadius = CornerRadius(12f),
                            style = Stroke(width = hairline),
                        )
                    }
                }
            }
            // One dp in page pixels, so the marks keep their weight on any screenshot size.
            val unit = hairline / 1.5f
            // Unknown words get a bold underline in sky, the lens's highlight color, which leaves their glyphs clear.
            studyMarks.forEach { mark ->
                if (mark.known) return@forEach
                val rect = mark.rect
                drawLine(
                    color = palette.sky.strong,
                    start = Offset(rect.left.toFloat(), rect.bottom + 3 * unit),
                    end = Offset(rect.right.toFloat(), rect.bottom + 3 * unit),
                    strokeWidth = 3f * unit,
                    cap = StrokeCap.Round,
                )
            }
            // Furigana print over the kanji they read, dark on a light page and white on a dark
            // one whatever the app theme is.
            studyMarks.forEach { mark ->
                mark.ruby.forEach { ruby ->
                    val reading = ruby.reading
                    val at = Offset(
                        ruby.over.left + (ruby.over.width() - reading.size.width) / 2f,
                        (ruby.over.top - reading.size.height - 2 * unit).coerceAtLeast(0f),
                    )
                    val ink = if (ruby.lightPage) oklch(0.227f, 0.00999f, 303.7f) else Color.White
                    drawText(reading, color = ink, topLeft = at)
                }
            }
            if (shown != null && boxAlpha > 0f) {
                val grow = 4f
                val box = if (washPage === frozen) wordWash.value else shown
                val center = box.center
                val half = Size((box.width / 2 + grow) * pop.value, (box.height / 2 + grow) * pop.value)
                val topLeft = Offset(center.x - half.width, center.y - half.height)
                val size = Size(half.width * 2, half.height * 2)
                drawRoundRect(palette.mint.strong.copy(alpha = 0.16f * boxAlpha), topLeft, size, CornerRadius(10f))
                drawRoundRect(
                    color = palette.mint.strong.copy(alpha = 0.7f * boxAlpha),
                    topLeft = topLeft,
                    size = size,
                    cornerRadius = CornerRadius(10f),
                    style = Stroke(width = hairline),
                )
            }
        }
        // The magnifier: the finger covers the text it slides over, so the text under it,
        // and the selection, show enlarged above it.
        val touch = finger
        if (touch != null) {
            val radius = with(density) { 54.dp.toPx() }
            val lift = with(density) { 40.dp.toPx() }
            val zoom = 1.6f
            val above = touch.y - radius - lift
            val side = radius + lift
            val barBottom = topBarBottom()
            val center = when {
                above >= barBottom + radius -> Offset(touch.x.coerceIn(radius + 8f, size.width - radius - 8f), above)
                // Under the top bar it goes beside the finger, behind the reading direction when it
                // fits. Below the finger it would fall under the card.
                touch.x - side >= radius + 8f -> Offset(touch.x - side, touch.y.coerceAtLeast(barBottom + radius))
                else -> Offset(touch.x + side, touch.y.coerceAtLeast(barBottom + radius))
            }
            // The page region under the finger, in page pixels.
            val under = onCanvas.inverse().map(touch.x, touch.y)
            val half = radius / (onCanvas.scaleAt(under.x, under.y) * zoom)
            val source = Rect(under - Offset(half, half), Size(half * 2, half * 2))
            val lens = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
            fun toLens(rect: android.graphics.Rect) = Rect(
                lens.left + (rect.left - source.left) / source.width * lens.width,
                lens.top + (rect.top - source.top) / source.height * lens.height,
                lens.left + (rect.right - source.left) / source.width * lens.width,
                lens.top + (rect.bottom - source.top) / source.height * lens.height,
            )
            loupe.rewind()
            loupe.addOval(lens)
            drawCircle(Color.Black.copy(alpha = 0.18f), radius + 3f, center + Offset(0f, 4f))
            clipPath(loupe) {
                drawRect(Color.White, lens.topLeft, lens.size)
                drawImage(
                    image = frozen,
                    srcOffset = IntOffset(source.left.roundToInt(), source.top.roundToInt()),
                    srcSize = IntSize(source.width.roundToInt(), source.height.roundToInt()),
                    dstOffset = IntOffset(lens.left.roundToInt(), lens.top.roundToInt()),
                    dstSize = IntSize(lens.width.roundToInt(), lens.height.roundToInt()),
                )
                state.wordBox?.let { word ->
                    val box = toLens(word)
                    drawRoundRect(palette.mint.strong.copy(alpha = 0.18f), box.topLeft, box.size, CornerRadius(12f))
                    drawRoundRect(palette.mint.strong, box.topLeft, box.size, CornerRadius(12f), style = Stroke(width = border))
                }
            }
            drawCircle(palette.mint.strong, radius, center, style = Stroke(width = border * 1.5f))
        }
    }
}

/**
 * The page is one canvas, so each line also gets an invisible node that TalkBack can read
 * and activate. Activating a line looks up the word at its middle. A composable of its own,
 * so a new selection, which keeps the same [lines], skips rebuilding every node.
 */
@Composable
private fun LineSemantics(lines: List<LensLine>, canvas: IntSize, place: (IntSize) -> Homography?, onTap: (Float, Float) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        if (canvas.width > 0 && canvas.height > 0) {
            lines.forEach { line ->
                line.rows.forEachIndexed { row, (_, rect) ->
                    if (rect.width() <= 0) return@forEachIndexed
                    Box(
                        Modifier
                            // Placed on layout, so a live page moves its nodes without recomposing them.
                            .layout { measurable, _ ->
                                val at = place(canvas)?.map(rect)
                                val node = measurable.measure(Constraints.fixed(at?.width()?.coerceAtLeast(0) ?: 0, at?.height()?.coerceAtLeast(0) ?: 0))
                                layout(node.width, node.height) { if (at != null) node.place(at.left, at.top) }
                            }
                            .semantics {
                                contentDescription = line.rowText(row)
                                onClick(label = "Look up a word") {
                                    onTap(rect.exactCenterX(), rect.exactCenterY())
                                    true
                                }
                            },
                    )
                }
            }
        }
    }
}

/** One word's study marks: its box, whether it is known, and the furigana over its kanji runs. */
private class StudyMark(val rect: android.graphics.Rect, val known: Boolean, val ruby: List<Ruby>)

/** A reading over the kanji run in [over]; [lightPage] is true where the page under it is light. */
private class Ruby(val over: android.graphics.Rect, val reading: TextLayoutResult, val lightPage: Boolean)

/** Whether the page is light where a reading of this size sits over [over]. */
private fun lightAbove(page: Bitmap, over: android.graphics.Rect, height: Int): Boolean {
    var sum = 0f
    var count = 0
    for (i in 0..4) for (j in 0..2) {
        val x = (over.left + over.width() * i / 4).coerceIn(0, page.width - 1)
        val y = (over.top - height + height * j / 2).coerceIn(0, page.height - 1)
        val color = page.getPixel(x, y)
        sum += 0.2126f * AndroidColor.red(color) + 0.7152f * AndroidColor.green(color) + 0.0722f * AndroidColor.blue(color)
        count++
    }
    return sum / count > 140f
}

private fun studyMarks(state: LensUiState, textMeasurer: TextMeasurer, density: Density, page: Bitmap): List<StudyMark> = buildList {
    state.lineWords.forEach { (index, words) ->
        val line = state.lines.getOrNull(index) ?: return@forEach
        words.forEach { word ->
            val rect = line.wordRect(word.start, word.end)
            if (rect.width() <= 0) return@forEach
            val entry = word.entries.firstOrNull()
            // Measured without a color: the draw pass sets it.
            val style = TextStyle(
                fontSize = with(density) { (rect.height() * 0.32f).coerceIn(10f, 48f).toSp() },
                fontWeight = FontWeight.Bold,
                localeList = JapaneseLocale,
            )
            // Each reading goes over its own kanji run, as ruby does in print: た over 食 in 食べた.
            var offset = word.start
            val ruby = entry?.surfaceRuby.orEmpty().mapNotNull { segment ->
                val start = offset
                offset += segment.text.length
                val text = segment.reading ?: return@mapNotNull null
                val over = line.wordRect(start, offset)
                val measured = textMeasurer.measure(AnnotatedString(text), style = style, maxLines = 1)
                // A reading far wider than its kanji would cover its neighbors' readings.
                measured.takeIf { over.width() > 0 && it.size.width <= over.width() * 2.2f + 8f }
                    ?.let { Ruby(over, it, lightAbove(page, over, it.size.height)) }
            }
            add(StudyMark(rect, word.isKnown(state.knownWords), ruby))
        }
    }
}
