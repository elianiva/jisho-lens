package com.elianiva.jisholens.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.dictionary.Furigana
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.hasKanji
import com.elianiva.jisholens.domain.isKnown
import com.elianiva.jisholens.screen.LensLine
import com.elianiva.jisholens.screen.LensMessage
import com.elianiva.jisholens.screen.LensUiState
import com.elianiva.jisholens.screen.lensLineAt
import com.elianiva.jisholens.screen.wordRect
import com.elianiva.jisholens.ui.components.CandidateSheet
import com.elianiva.jisholens.ui.components.ExpandedEntrySheet
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.LocalSharedEntryLayout
import com.elianiva.jisholens.ui.components.LocalSharedEntryVisibility
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.MonoStyle
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.SoftCircleButton
import com.elianiva.jisholens.ui.components.fitOrigin
import com.elianiva.jisholens.ui.components.fitScale
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import kotlin.math.roundToInt
import com.elianiva.jisholens.ui.theme.palette

/**
 * The lens over a frozen copy of the page.
 *
 * The page flashes once as it freezes, a beam sweeps it while it is read, and then its lines
 * fade in from the top. A tapped word gets a mint wash that springs from word to word, and its
 * entry slides up from the bottom with the cat peeking over it.
 *
 * [screenSize] is the size of the frame the line boxes are in. It normally equals the
 * window, and the fit transform only matters in previews and on a mismatched surface.
 */
@Composable
fun LensOverlayContent(
    state: LensUiState,
    screenSize: IntSize,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onTap: (imageX: Float, imageY: Float) -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onToggleKnown: () -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onMine: (Entry) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveNote: ((String, String) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
    onToggleStudy: () -> Unit = {},
    onAllowScreen: () -> Unit = {},
    onScrub: (imageX: Float, imageY: Float) -> Unit = { _, _ -> },
    onScrubEnd: () -> Unit = {},
    insets: WindowInsets = WindowInsets.systemBars,
    // The screen as it was when the lens opened. Without it the lens draws over the live page.
    frozen: ImageBitmap? = null,
) {
    // Back clears a selection before it closes the lens. The entry sheet and the full entry
    // register their own predictive handlers on top of this one while they show.
    BackHandler(enabled = state.selectedLine >= 0 && !state.expanded, onBack = onClearSelection)

    var sheetTop by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var topBarBottom by remember { mutableFloatStateOf(0f) }

    val kind = when {
        state.message != null -> SheetKind.Message
        state.scanning -> SheetKind.Loading
        // The last word stays up while the next one loads, so sliding over a line does not flash.
        state.candidates.isNotEmpty() -> SheetKind.Word
        state.lookingUp -> SheetKind.Lookup
        state.selectedLine >= 0 -> SheetKind.NoEntry
        else -> SheetKind.Hint
    }
    // A light dim while a card is open keeps the card and its actions apart from the page
    // without hiding the word it explains.
    // The dim, the flash, and the two edges below are read only while drawing or handling a
    // touch, so their animation and every resize of the card do not recompose the lens.
    val dim = animateFloatAsState(if (kind == SheetKind.Hint) 0f else 0.14f, label = "lens-dim")
    val motion = LocalDecorativeMotion.current
    // The page flashes once as it freezes, like a shutter.
    val flash = remember(frozen) { Animatable(if (motion && frozen != null) 0.32f else 0f) }
    LaunchedEffect(frozen) { flash.animateTo(0f, tween(360, easing = FastOutSlowInEasing)) }

    // The page stays composed under the full entry, so coming back does not replay its
    // entrance, and the entry card grows into the full entry and shrinks back into it.
    SharedTransitionLayout(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedEntryLayout provides this) {
            Box(Modifier.fillMaxSize()) {
                if (frozen != null) {
                    Image(
                        bitmap = frozen,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds,
                    )
                }
                Box(Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFF140E1C).copy(alpha = dim.value)) })
                if (state.scanning) ScanBeam()
                HighlightLayer(
                    state = state,
                    screenSize = screenSize,
                    frozen = frozen,
                    onTap = { x, y -> onTap(x, y) },
                    onScrub = onScrub,
                    onScrubEnd = onScrubEnd,
                    sheetTop = { sheetTop },
                    topBarBottom = { topBarBottom },
                )
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val alpha = flash.value
                        if (alpha > 0f) drawRect(Color.White.copy(alpha = alpha))
                    },
                )
                LensTopBar(
                    state = state,
                    insets = insets,
                    onToggleStudy = onToggleStudy,
                    onClose = onClose,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .onGloballyPositioned { topBarBottom = it.positionInWindow().y + it.size.height },
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom))
                        .padding(start = 14.dp, end = 14.dp, bottom = 18.dp, top = 8.dp)
                        .onGloballyPositioned { sheetTop = it.positionInWindow().y },
                    // Centers the short pills; full-width cards fill the row on their own.
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    AnimatedVisibility(
                        visible = !state.expanded,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(180)),
                    ) {
                        CompositionLocalProvider(LocalSharedEntryVisibility provides this) {
                            AnimatedContent(
                                targetState = kind,
                                transitionSpec = {
                                    (slideInVertically(spring(dampingRatio = 0.72f, stiffness = 420f)) { it / 3 } + fadeIn(tween(180)))
                                        .togetherWith(slideOutVertically(tween(160)) { it / 5 } + fadeOut(tween(120)))
                                },
                                contentAlignment = Alignment.BottomCenter,
                                label = "lens-sheet",
                            ) { target ->
                                when (target) {
                                    SheetKind.Message -> MessageCard(
                                        message = state.message ?: LensMessage.NoText,
                                        onAllowScreen = onAllowScreen,
                                        onClose = onClose,
                                    )
                                    SheetKind.Loading -> StatusPill("Reading the page", MascotMood.Looking)
                                    SheetKind.Lookup -> StatusPill("Looking up", MascotMood.Looking)
                                    SheetKind.Word -> CandidateSheet(
                                        candidates = state.candidates,
                                        selectedCandidate = state.selectedCandidate,
                                        knownWords = state.knownWords,
                                        note = state.entries.firstOrNull()?.let { entry -> state.notes[entry.expression] }.orEmpty(),
                                        onSelectCandidate = onSelectCandidate,
                                        onToggleKnown = onToggleKnown,
                                        onExpand = onExpand,
                                        onClearSelection = onClearSelection,
                                        onCopy = onCopy,
                                        onMine = onMine,
                                        onSpeak = onSpeak,
                                        onSpeakSentence = state.sentence
                                            ?.takeIf { onSpeak != null }
                                            ?.let { sentence -> { onSpeak?.invoke(sentence) } },
                                        onSaveNote = onSaveNote,
                                    )
                                    SheetKind.NoEntry -> NoEntryCard(
                                        surface = state.line?.text.orEmpty(),
                                        onCopy = onCopy,
                                        onClearSelection = onClearSelection,
                                    )
                                    SheetKind.Hint -> StatusPill(if (state.lines.isEmpty()) "Nothing to read" else "Tap or slide over a word", MascotMood.Idle)
                                }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = state.expanded,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(200)),
            ) {
                CompositionLocalProvider(LocalSharedEntryVisibility provides this) {
                    ExpandedEntrySheet(
                        entries = state.entries,
                        loadMedia = loadMedia,
                        onBack = onCollapse,
                        noteFor = { entry -> state.notes[entry.expression].orEmpty() },
                        onSaveNote = onSaveNote,
                        onSpeak = onSpeak,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/** A soft band of lens blue that sweeps down the page while it is read. */
@Composable
private fun ScanBeam() {
    val hue = MaterialTheme.palette.sky.strong
    val motion = LocalDecorativeMotion.current
    // Read only in the draw block, so the sweep redraws the beam without recomposing it.
    val sweep = if (motion) {
        rememberInfiniteTransition(label = "beam").animateFloat(
            initialValue = -0.15f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
            label = "beam-y",
        )
    } else {
        remember { mutableFloatStateOf(0.4f) }
    }
    Canvas(Modifier.fillMaxSize()) {
        val band = 140.dp.toPx()
        val y = size.height * sweep.value
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.85f to hue.copy(alpha = 0.16f),
                1f to hue.copy(alpha = 0.26f),
                startY = y - band,
                endY = y,
            ),
            topLeft = Offset(0f, y - band),
            size = Size(size.width, band),
        )
        drawLine(hue.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), StrokeCap.Round)
    }
}

/**
 * The plane over the page: a soft wash per Japanese line, a mint wash that springs to the
 * selected word, and in study mode furigana and a dotted underline under unknown words.
 */
@Composable
private fun HighlightLayer(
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

    // Lines fade in one after another, top to bottom.
    val reveal = remember(state.lines) { Animatable(if (motion) 0f else state.lines.size.toFloat()) }
    LaunchedEffect(state.lines) {
        reveal.animateTo(state.lines.size.toFloat(), tween(260 + 60 * state.lines.size, easing = LinearEasing))
    }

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
            .pointerInput(state.lines, screenSize) {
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
                    val onText = toImage(down.position)?.let { lensLineAt(state.lines, it.x, it.y) >= 0 } == true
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
            state.lines.forEachIndexed { index, line ->
                if (line.rect.width() <= 0) return@forEachIndexed
                val alpha = (reveal.value - index).coerceIn(0f, 1f)
                if (alpha <= 0f) return@forEachIndexed
                val selected = index == state.selectedLine
                // Study mode marks words, so the lines step back to a faint wash.
                val wash = if (state.study) 0.06f else if (selected) 0.16f else 0.12f
                line.rows.forEach { (_, rect) ->
                    val lift = (1f - alpha) * rect.height() * 0.15f
                    val topLeft = Offset(rect.left - 6f, rect.top - 4f + lift)
                    val size = Size(rect.width() + 12f, rect.height() + 8f)
                    drawRoundRect(palette.sky.strong.copy(alpha = wash * alpha), topLeft, size, CornerRadius(12f))
                    if (selected && state.wordBox == null) {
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
                val alpha = (reveal.value - mark.line).coerceIn(0f, 1f)
                val rect = mark.rect
                if (!mark.known) {
                    val y = rect.bottom + 3f
                    drawLine(
                        color = palette.sun.strong.copy(alpha = alpha),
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
                    color = palette.sky.strong.copy(alpha = alpha),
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
private class StudyMark(val line: Int, val rect: android.graphics.Rect, val known: Boolean, val reading: TextLayoutResult?)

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
                    // Measured without a color: the draw pass sets it, with the line's reveal alpha.
                    val style = TextStyle(
                        fontSize = with(density) { (rect.height() * 0.30f).coerceIn(10f, 44f).toSp() },
                        localeList = JapaneseLocale,
                    )
                    textMeasurer.measure(AnnotatedString(text), style = style, maxLines = 1)
                }
                ?.takeIf { it.size.width <= rect.width() + 8f }
            add(StudyMark(index, rect, word.isKnown(state.knownWords), reading))
        }
    }
}

/** Round buttons and the meta pill. A hairline keeps them apart from a white page. */
@Composable
private fun LensTopBar(
    state: LensUiState,
    insets: WindowInsets,
    onToggleStudy: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MaterialTheme.palette
    val card = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassButton(onClick = onClose, description = "Close the lens", container = card) {
            Icon(Icons.Rounded.Close, null, Modifier.size(20.dp))
        }
        GlassButton(
            onClick = onToggleStudy,
            description = if (state.study) "Hide furigana and unknown words" else "Show furigana and unknown words",
            container = if (state.study) palette.lilac.wash else card,
            tint = if (state.study) palette.lilac.strong else MaterialTheme.colorScheme.onSurface,
        ) {
            Text("読", style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale))
        }
        Spacer(Modifier.weight(1f))
        MetaPill(state, card)
    }
}

/** `LENS // 3 LINES`, or in study mode `LENS // 12 WORDS · 4 KNOWN` with the count in lime. */
@Composable
private fun MetaPill(state: LensUiState, container: Color) {
    val palette = MaterialTheme.palette
    // The count walks every word on the page, so it runs again only when the words change.
    val coverage = remember(state.lineWords, state.knownWords) { state.coverage }
    val text = buildAnnotatedString {
        append("LENS // ")
        when {
            state.scanning -> append("READING")
            state.study && coverage.total > 0 -> {
                append("${coverage.total} WORDS · ")
                withStyle(SpanStyle(color = palette.lime.strong)) { append("${coverage.known} KNOWN") }
            }
            else -> append("${state.lines.size} ${if (state.lines.size == 1) "LINE" else "LINES"}")
        }
    }
    Text(
        text = text,
        modifier = Modifier
            .sheetCard(container, radius = 50, outline = lensOutline())
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        style = MonoStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

@Composable
private fun GlassButton(
    onClick: () -> Unit,
    description: String,
    container: Color,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    Box(Modifier.size(48.dp).sheetCard(container, radius = 50, outline = lensOutline()), contentAlignment = Alignment.Center) {
        SoftCircleButton(
            onClick = onClick,
            contentDescription = description,
            tint = tint,
            container = Color.Transparent,
            content = content,
        )
    }
}

/** The hairline that stands in for a shadow on chrome over another app's page. */
@Composable
private fun lensOutline(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

private enum class SheetKind { Loading, Lookup, Message, Word, NoEntry, Hint }

/** A small card with the cat for short states: reading, looking up, and the tap hint. */
@Composable
private fun StatusPill(text: String, mood: MascotMood) {
    Row(
        modifier = Modifier
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 50, outline = lensOutline())
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 14.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Mascot(mood, Modifier.size(40.dp, 33.dp))
        Text(text, style = MaterialTheme.typography.titleSmallEmphasized)
    }
}

@Composable
private fun NoEntryCard(
    surface: String,
    onCopy: (String) -> Unit,
    onClearSelection: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(start = 24.dp, top = 20.dp, end = 20.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mascot(MascotMood.Sleepy)
            Column(Modifier.weight(1f)) {
                Text("No entry here", style = MaterialTheme.typography.titleMediumEmphasized)
                if (surface.isNotBlank()) {
                    Text(
                        text = surface,
                        style = MaterialTheme.typography.bodyMedium.copy(localeList = JapaneseLocale),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(
                text = "Copy the line",
                onClick = { onCopy(surface) },
                icon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp)) },
            )
            Spacer(Modifier.weight(1f))
            SoftCircleButton(onClick = onClearSelection, contentDescription = "Clear the selection") {
                Icon(Icons.Rounded.Close, null, Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun MessageCard(
    message: LensMessage,
    onAllowScreen: () -> Unit,
    onClose: () -> Unit,
) {
    val title: String
    val body: String
    val mood: MascotMood
    when (message) {
        LensMessage.NoText -> {
            title = "No Japanese text here"
            body = "Very small or stylized text can be hard to read."
            mood = MascotMood.Sleepy
        }
        LensMessage.Protected -> {
            title = "This app hides its screen"
            body = "Copy the text and look it up instead."
            mood = MascotMood.Oops
        }
        LensMessage.NoAccess -> {
            title = "Jisho Lens can't see the screen"
            body = "Let the assistant use screenshots."
            mood = MascotMood.Oops
        }
        LensMessage.Failed -> {
            title = "The page could not be read"
            body = "Close the lens and open it again."
            mood = MascotMood.Oops
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 24.dp, top = 22.dp, end = 22.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mascot(mood)
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f))
        }
        Text(
            text = body,
            modifier = Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (message == LensMessage.NoAccess) PillButton("Allow", onClick = onAllowScreen, ink = true)
            PillButton("Close", onClick = onClose)
        }
    }
}
