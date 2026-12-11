package com.elianiva.jisholens.lens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.dictionary.Furigana
import com.elianiva.jisholens.domain.hasKanji
import com.elianiva.jisholens.domain.isKnown
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.fitOrigin
import com.elianiva.jisholens.ui.components.fitScale
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import kotlin.math.roundToInt
import com.elianiva.jisholens.ui.theme.palette

/**
 * The plane over the page: a soft wash per Japanese line, a mint wash that springs to the
 * selected word, and in study mode furigana and a dotted underline under unknown words.
 */
@Composable
internal fun HighlightLayer(
    state: LensUiState,
    screenSize: IntSize,
    frozen: ImageBitmap?,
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
    val ready = canvas.width > 0 && canvas.height > 0 && screenSize.width > 0 && screenSize.height > 0
    val hairline = if (ready) border / fitScale(canvas, screenSize.width, screenSize.height) else border
    val dash = remember(hairline) { PathEffect.dashPathEffect(floatArrayOf(5f * hairline / 1.5f, 4f * hairline / 1.5f)) }
    val loupe = remember { Path() }
    // Furigana are laid out once per page and per known-word change, not on every frame
    // that a sliding finger or an animation redraws.
    val studyMarks = remember(state.study, state.lines, state.lineWords, state.knownWords, density, textMeasurer) {
        if (state.study) studyMarks(state, textMeasurer, density) else emptyList()
    }

    // Lines come in one by one while the page is read, so the gesture reads the newest
    // state instead of restarting on each one, which would drop a slide halfway.
    val current by rememberUpdatedState(state)

    // The selection springs from word to word instead of jumping.
    val target = state.wordBox?.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
    var last by remember { mutableStateOf<Rect?>(null) }
    if (target != null) last = target
    val shown = last
    val box by animateRectAsState(
        targetValue = target ?: shown ?: Rect.Zero,
        animationSpec = if (motion) spring(dampingRatio = 0.68f, stiffness = 520f) else spring(stiffness = 1e6f),
        label = "word-box",
    )
    val boxAlpha by animateFloatAsState(if (target != null) 1f else 0f, tween(160), label = "word-alpha")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!motion) return@LaunchedEffect
        pop.snapTo(0.9f)
        pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 600f))
    }

    LineSemantics(state.lines, canvas, screenSize, onTap)
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { canvas = it }
            .pointerInput(screenSize) {
                val slop = viewConfiguration.touchSlop
                fun toImage(position: Offset): Offset? {
                    val base = fitScale(canvas, screenSize.width, screenSize.height)
                    val origin = fitOrigin(canvas, screenSize.width, screenSize.height, base)
                    val x = (position.x - origin.x) / base
                    val y = (position.y - origin.y) / base
                    return if (x in 0f..screenSize.width.toFloat() && y in 0f..screenSize.height.toFloat()) Offset(x, y) else null
                }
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
                    var change = down
                    while (change.pressed) {
                        val event = awaitPointerEvent()
                        val next = event.changes.firstOrNull { it.id == down.id } ?: break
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
                    } else if (total.getDistance() <= slop) {
                        toImage(down.position)?.let { onTap(it.x, it.y) }
                    }
                }
            },
    ) {
        if (!ready) return@Canvas
        val base = fitScale(canvas, screenSize.width, screenSize.height)
        val origin = fitOrigin(canvas, screenSize.width, screenSize.height, base)
        withTransform({
            translate(origin.x, origin.y)
            scale(scaleX = base, scaleY = base, pivot = Offset.Zero)
        }) {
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
            studyMarks.forEach { mark ->
                val rect = mark.rect
                if (!mark.known) {
                    val y = rect.bottom + 3f
                    drawLine(
                        color = palette.sun.strong,
                        start = Offset(rect.left + 2f, y),
                        end = Offset(rect.right - 2f, y),
                        strokeWidth = hairline * 1.4f,
                        cap = StrokeCap.Round,
                        pathEffect = dash,
                    )
                }
                val reading = mark.reading ?: return@forEach
                drawText(
                    textLayoutResult = reading,
                    color = palette.sky.strong,
                    topLeft = Offset(
                        x = rect.left + (rect.width() - reading.size.width) / 2f,
                        y = (rect.top - reading.size.height - 1f).coerceAtLeast(0f),
                    ),
                )
            }
            if (shown != null && boxAlpha > 0f) {
                val grow = 4f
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
        if (touch != null && frozen != null) {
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
            val half = radius / (base * zoom)
            val source = Rect(
                Offset((touch.x - origin.x) / base - half, (touch.y - origin.y) / base - half),
                Size(half * 2, half * 2),
            )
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
private fun LineSemantics(lines: List<LensLine>, canvas: IntSize, screenSize: IntSize, onTap: (Float, Float) -> Unit) {
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        if (canvas.width > 0 && screenSize.width > 0 && screenSize.height > 0) {
            val base = fitScale(canvas, screenSize.width, screenSize.height)
            val origin = fitOrigin(canvas, screenSize.width, screenSize.height, base)
            lines.forEach { line ->
                line.rows.forEachIndexed { row, (_, rect) ->
                    if (rect.width() <= 0) return@forEachIndexed
                    with(density) {
                        Box(
                            Modifier
                                .offset { IntOffset((origin.x + rect.left * base).toInt(), (origin.y + rect.top * base).toInt()) }
                                .size((rect.width() * base).toDp(), (rect.height() * base).toDp())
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
}

/** One word's study marks: its box, an underline when unknown, and its furigana when it fits. */
private class StudyMark(val rect: android.graphics.Rect, val known: Boolean, val reading: TextLayoutResult?)

private fun studyMarks(state: LensUiState, textMeasurer: TextMeasurer, density: Density): List<StudyMark> = buildList {
    state.lineWords.forEach { (index, words) ->
        val line = state.lines.getOrNull(index) ?: return@forEach
        words.forEach { word ->
            val rect = line.wordRect(word.start, word.end)
            if (rect.width() <= 0) return@forEach
            val entry = word.entries.firstOrNull()
            val reading = entry?.let { Furigana.surfaceReading(word.surface, it.ruby).ifBlank { it.reading } }
                ?.takeIf { it.isNotBlank() && it != word.surface && word.surface.hasKanji() }
                ?.let { text ->
                    // Measured without a color: the draw pass sets it.
                    val style = TextStyle(
                        fontSize = with(density) { (rect.height() * 0.30f).coerceIn(10f, 44f).toSp() },
                        localeList = JapaneseLocale,
                    )
                    textMeasurer.measure(AnnotatedString(text), style = style, maxLines = 1)
                }
                ?.takeIf { it.size.width <= rect.width() + 8f }
            add(StudyMark(rect, word.isKnown(state.knownWords), reading))
        }
    }
}
