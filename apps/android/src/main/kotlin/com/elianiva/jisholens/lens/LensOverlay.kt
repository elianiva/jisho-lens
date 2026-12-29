package com.elianiva.jisholens.lens

import kotlin.math.ceil
import androidx.compose.ui.unit.IntOffset
import com.elianiva.jisholens.ui.theme.ScanColors
import com.elianiva.jisholens.ui.theme.oklch
import com.elianiva.jisholens.ui.theme.Space
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.ui.components.CandidateSheet
import com.elianiva.jisholens.ui.components.ExpandedEntrySheet
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.LocalCardLift
import com.elianiva.jisholens.ui.components.LocalSharedEntryLayout
import com.elianiva.jisholens.ui.components.LocalSharedEntryVisibility
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.fitOrigin
import com.elianiva.jisholens.ui.components.fitScale
import com.elianiva.jisholens.ui.theme.palette
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

/**
 * The lens over a frozen copy of the page.
 *
 * The page flashes once as it freezes, a beam sweeps it, and its line boxes show as soon as
 * they are found. A tapped word gets a mint wash that springs from word to word, and its
 * entry slides up from the bottom with the cat peeking over it.
 *
 * [screenSize] is the size of the frame the line boxes are in. It normally equals the
 * window, and the fit transform only matters in previews and on a mismatched surface.
 */
@Composable
fun LensOverlayContent(
    state: LensUiState,
    screenSize: IntSize,
    // The screen as it was when the lens opened.
    frozen: ImageBitmap,
    loadMedia: suspend (Long, String) -> ByteArray?,
    lookUp: suspend (String) -> List<Entry>,
    onTap: (imageX: Float, imageY: Float) -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
    onSaveNote: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    onSpeak: ((String) -> Unit)? = null,
    onToggleStudy: () -> Unit = {},
    onAllowScreen: () -> Unit = {},
    onScrub: (imageX: Float, imageY: Float) -> Unit = { _, _ -> },
    onScrubEnd: () -> Unit = {},
) = ScanColors {
    val insets = WindowInsets.systemBars
    val edges = remember { LensEdges() }
    var stage by remember { mutableStateOf(IntSize.Zero) }
    var scrubbing by remember { mutableStateOf(false) }
    // A light dim while a card is open keeps the card and its actions apart from the page
    // without hiding the word it explains.
    // The dim, the flash, and the two edges below are read only while drawing or handling a
    // touch, so their animation and every resize of the card do not recompose the lens.
    val dim = animateFloatAsState(if (state.sheetKind == SheetKind.Hint) 0f else 0.14f, label = "lens-dim")
    val motion = LocalDecorativeMotion.current
    // The page flashes once as it freezes, like a shutter.
    val flash = remember(frozen) { Animatable(if (motion) 0.32f else 0f) }
    LaunchedEffect(frozen) { flash.animateTo(0f, tween(360, easing = FastOutSlowInEasing)) }
    // The page darkens as it is read, most at the top and bottom where the chrome sits and
    // least in the middle where the text is, then eases off a little once the lines are in.
    // It keeps the white cards apart from a white page.
    val veil = remember { Animatable(0f) }
    LaunchedEffect(state.scanning) {
        val target = if (state.scanning) 1f else 0.8f
        if (motion) veil.animateTo(target, tween(if (state.scanning) 1200 else 500, easing = FastOutSlowInEasing)) else veil.snapTo(target)
    }
    // A tapped word low on the page would sit under its card, so the frozen page and its
    // highlights slide up until the word's box clears the card by a block's space.
    val pageShift = remember { Animatable(0f) }
    val shiftSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val gap = with(LocalDensity.current) { Space.block.toPx() }
    val current by rememberUpdatedState(state)
    LaunchedEffect(frozen, screenSize, motion, gap) {
        snapshotFlow {
            val word = current.wordBox
            when {
                word == null || stage.height == 0 -> 0f
                // Held while a finger slides, so the page does not move under it, and while
                // the full entry covers it, so it is where it was on the way back.
                scrubbing || current.expanded -> null
                else -> {
                    val base = fitScale(stage, screenSize.width, screenSize.height)
                    val origin = fitOrigin(stage, screenSize.width, screenSize.height, base)
                    // The highlight reaches a few page pixels past the word.
                    val bottom = origin.y + (word.bottom + 4f) * base
                    val top = origin.y + (word.top - 4f) * base
                    val clear = (edges.cardTop - gap - bottom).coerceAtMost(0f)
                    // Never so far that the word slides under the top controls.
                    val floor = (edges.topBarBottom + gap - top).coerceAtMost(0f)
                    maxOf(clear, floor)
                }
            }
        }.filterNotNull().collectLatest { target ->
            if (motion) pageShift.animateTo(target, shiftSpec) else pageShift.snapTo(target)
        }
    }

    LensFrame(
        state = state,
        edges = edges,
        hint = if (state.lines.isEmpty() && !state.reading) "Nothing to read" else "Tap or slide over a word",
        loadMedia = loadMedia,
        lookUp = lookUp,
        onSelectCandidate = onSelectCandidate,
        onExpand = onExpand,
        onCollapse = onCollapse,
        onClearSelection = onClearSelection,
        onCopy = onCopy,
        onClose = onClose,
        onSaveNote = onSaveNote,
        modifier = modifier.onSizeChanged { stage = it },
        onSpeak = onSpeak,
        onToggleStudy = onToggleStudy,
        onAllow = onAllowScreen,
    ) {
        Image(
            bitmap = frozen,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = pageShift.value },
            contentScale = ContentScale.FillBounds,
        )
        // A raised page leaves a strip at the bottom. The last row above the page's
        // navigation bar fills it and covers that bar, so it reads as more page.
        Box(
            Modifier.fillMaxSize().drawBehind {
                val shift = pageShift.value
                if (shift >= 0f) return@drawBehind
                val end = size.height - insets.getBottom(this)
                val row = (end * frozen.height / size.height).toInt() - 1
                drawImage(
                    frozen,
                    srcOffset = IntOffset(0, row.coerceIn(0, frozen.height - 1)),
                    srcSize = IntSize(frozen.width, 1),
                    dstOffset = IntOffset(0, (end + shift).toInt() - 1),
                    dstSize = IntSize(size.width.toInt(), ceil(size.height - end - shift).toInt() + 1),
                )
            },
        )
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(VeilBrush, alpha = veil.value)
                drawRect(Shade.copy(alpha = dim.value))
            },
        )
        if (state.scanning) ScanBeam()
        // Moves with the page. Touches land in the moved layer, so the edges it reads
        // are moved the other way.
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = pageShift.value }) {
            HighlightLayer(
                state = state,
                place = { canvas ->
                    val base = fitScale(canvas, screenSize.width, screenSize.height)
                    val origin = fitOrigin(canvas, screenSize.width, screenSize.height, base)
                    Homography.scaled(base.toDouble(), origin.x.toDouble(), origin.y.toDouble())
                },
                frozen = frozen,
                onTap = onTap,
                onScrub = { x, y ->
                    scrubbing = true
                    onScrub(x, y)
                },
                onScrubEnd = {
                    scrubbing = false
                    onScrubEnd()
                },
                sheetTop = { edges.cardTop - pageShift.value },
                topBarBottom = { edges.topBarBottom - pageShift.value },
            )
        }
        Box(
            Modifier.fillMaxSize().drawBehind {
                val alpha = flash.value
                if (alpha > 0f) drawRect(Color.White.copy(alpha = alpha))
            },
        )
    }
}

/** Where the free part of the lens starts and ends, measured on layout. */
internal class LensEdges {
    var topBarBottom by mutableFloatStateOf(0f)

    /** The top of the card, with the capsule over it. */
    var cardTop by mutableFloatStateOf(Float.POSITIVE_INFINITY)
}

/**
 * What the frozen lens and the live camera share: the controls over the [page], the card of the
 * selected word under it, and the full entry that the card grows into.
 */
@Composable
internal fun LensFrame(
    state: LensUiState,
    edges: LensEdges,
    hint: String,
    loadMedia: suspend (Long, String) -> ByteArray?,
    lookUp: suspend (String) -> List<Entry>,
    onSelectCandidate: (Int) -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
    onSaveNote: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    onSpeak: ((String) -> Unit)? = null,
    onToggleStudy: () -> Unit = {},
    onAllow: () -> Unit = {},
    torch: Boolean? = null,
    onToggleTorch: () -> Unit = {},
    page: @Composable BoxScope.() -> Unit,
) {
    val insets = WindowInsets.systemBars
    val kind = state.sheetKind

    // Back clears a selection before it closes the lens. The entry sheet and the full entry
    // register their own predictive handlers on top of this one while they show.
    BackHandler(enabled = (state.selectedLine >= 0 || state.candidates.isNotEmpty()) && !state.expanded, onBack = onClearSelection)

    // The page stays composed under the full entry, so coming back does not replay its
    // entrance, and the entry card grows into the full entry and shrinks back into it.
    SharedTransitionLayout(modifier.fillMaxSize()) {
        // Cards float a little over the page.
        CompositionLocalProvider(
            LocalSharedEntryLayout provides this,
            LocalCardLift provides 10.dp,
            // No Surface sits under the lens to set it, and the default is pure black.
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            Box(Modifier.fillMaxSize()) {
                page()
                LensTopBar(
                    state = state,
                    insets = insets,
                    onToggleStudy = onToggleStudy,
                    onClose = onClose,
                    torch = torch,
                    onToggleTorch = onToggleTorch,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .onGloballyPositioned { edges.topBarBottom = it.positionInWindow().y + it.size.height },
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom))
                        .padding(start = Space.lg, end = Space.lg, bottom = Space.lg, top = Space.sm)
                        .onPlaced { edges.cardTop = it.positionInParent().y },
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
                                        // Unclipped, so the card's shadow is not cut off while it resizes.
                                        .using(SizeTransform(clip = false))
                                },
                                contentAlignment = Alignment.BottomCenter,
                                label = "lens-sheet",
                            ) { target ->
                                when (target) {
                                    SheetKind.Message -> MessageCard(
                                        message = state.message ?: LensMessage.NoText,
                                        onAllow = onAllow,
                                        onClose = onClose,
                                    )
                                    SheetKind.Loading -> StatusPill("Reading the page", MascotMood.Looking)
                                    SheetKind.Lookup -> StatusPill("Looking up", MascotMood.Looking)
                                    SheetKind.Word -> CandidateSheet(
                                        candidates = state.candidates,
                                        selectedCandidate = state.selectedCandidate,
                                        note = state.entries.firstOrNull()?.let { entry -> state.notes[entry.expression] }.orEmpty(),
                                        onSelectCandidate = onSelectCandidate,
                                        onExpand = onExpand,
                                        onClearSelection = onClearSelection,
                                        onCopy = onCopy,
                                        context = state.context,
                                        onSpeak = onSpeak,
                                        onSaveNote = onSaveNote,
                                    )
                                    SheetKind.NoEntry -> NoEntryCard(
                                        surface = state.line?.text.orEmpty(),
                                        onCopy = onCopy,
                                        onClearSelection = onClearSelection,
                                    )
                                    SheetKind.Hint -> StatusPill(hint, MascotMood.Idle)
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
                        lookUp = lookUp,
                        onBack = onCollapse,
                        noteFor = { entry -> state.notes[entry.expression].orEmpty() },
                        onSaveNote = onSaveNote,
                        onSpeak = onSpeak,
                        context = state.context,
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

private val Shade = oklch(0.179f, 0.0294f, 303.3f)

/** Translucent plum-black, heaviest at the top and bottom edges and lightest over the middle. */
internal val VeilBrush = Brush.verticalGradient(
    0f to Shade.copy(alpha = 0.55f),
    0.3f to Shade.copy(alpha = 0.14f),
    0.6f to Shade.copy(alpha = 0.14f),
    1f to Shade.copy(alpha = 0.62f),
)

private enum class SheetKind { Loading, Lookup, Message, Word, NoEntry, Hint }

private val LensUiState.sheetKind: SheetKind
    get() = when {
        message != null -> SheetKind.Message
        scanning -> SheetKind.Loading
        // The last word stays up while the next one loads, so sliding over a line does not flash.
        candidates.isNotEmpty() -> SheetKind.Word
        lookingUp -> SheetKind.Lookup
        selectedLine >= 0 -> SheetKind.NoEntry
        else -> SheetKind.Hint
    }
