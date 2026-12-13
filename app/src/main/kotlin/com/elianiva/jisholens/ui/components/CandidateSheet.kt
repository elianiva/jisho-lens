package com.elianiva.jisholens.ui.components

import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.ui.text.style.TextOverflow
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.ScanWord
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * The candidates for one tapped word and the compact entry for the chosen one.
 *
 * The lens and the reader show the same sheet, so a tap means the same thing in both places.
 * Pills above the card offer the overlapping words. The cat peeks over the card and smiles at
 * known words. Drag the card down to let it go, or up to open the full entry. A back gesture
 * slides it down the same way, and lets go of it when the gesture commits. A long press on the
 * card copies the word.
 */
@Composable
fun CandidateSheet(
    candidates: List<ScanWord>,
    selectedCandidate: Int,
    knownWords: Set<String>,
    note: String,
    onSelectCandidate: (Int) -> Unit,
    onToggleKnown: () -> Unit,
    onExpand: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onMine: (Entry) -> Unit,
    modifier: Modifier = Modifier,
    onSpeak: ((String) -> Unit)? = null,
    onSpeakSentence: (() -> Unit)? = null,
    onSaveNote: ((String, String) -> Unit)? = null,
) {
    val entry = candidates.getOrNull(selectedCandidate)?.entries?.firstOrNull() ?: return
    val known = entry.expression in knownWords
    var editingNote by remember(entry.expression) { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val drag = remember { Animatable(0f) }
    val dismissAt = with(density) { 96.dp.toPx() }
    val expandAt = with(density) { -56.dp.toPx() }

    PredictiveBackHandler { progress ->
        try {
            progress.collect { event -> drag.snapTo(dismissAt * event.progress) }
            drag.animateTo(dismissAt * 1.6f, tween(120))
            onClearSelection()
            drag.snapTo(0f)
        } catch (cancelled: CancellationException) {
            scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
            throw cancelled
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.cardGap)) {
        if (candidates.size > 1) {
            CandidatePills(
                candidates = candidates,
                selected = selectedCandidate,
                onSelect = { index ->
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelectCandidate(index)
                },
            )
        }
        Box(
            Modifier
                .graphicsLayer {
                    translationY = drag.value
                    alpha = 1f - (drag.value / (dismissAt * 2.5f)).coerceIn(0f, 0.6f)
                }
                .pointerInput(entry.expression) {
                    var crossed = false
                    detectVerticalDragGestures(
                        onDragStart = { crossed = false },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            // Upward drags resist, so the card only hints that it can grow.
                            val next = drag.value + if (drag.value + amount < 0f) amount * 0.4f else amount
                            val beyond = next > dismissAt || next < expandAt
                            if (beyond && !crossed) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            crossed = beyond
                            scope.launch { drag.snapTo(next) }
                        },
                        onDragEnd = {
                            scope.launch {
                                when {
                                    drag.value > dismissAt -> {
                                        drag.animateTo(drag.value + dismissAt, tween(140))
                                        onClearSelection()
                                        drag.snapTo(0f)
                                    }
                                    drag.value < expandAt -> {
                                        onExpand()
                                        drag.snapTo(0f)
                                    }
                                    else -> drag.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 500f))
                                }
                            }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f, spring()) } },
                    )
                }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Close the entry") { onClearSelection(); true },
                    )
                },
        ) {
            PeekingMascot(
                key = entry.expression,
                mood = if (known) MascotMood.Happy else MascotMood.Idle,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-26).dp, y = (-31).dp),
            )
            CompactEntryCard(
                entry = entry,
                onExpand = onExpand,
                note = note,
                onEditNote = if (onSaveNote != null) ({ editingNote = true }) else null,
                page = if (candidates.size > 1) selectedCandidate to candidates.size else null,
                onLongPress = { onCopy(entry.expression) },
                longPressLabel = "Copy ${entry.expression}",
                actions = {
                    if (onSpeak != null) {
                        SoftCircleButton(
                            onClick = { onSpeak(entry.expression) },
                            contentDescription = "Pronounce ${entry.expression}",
                            onLongClick = onSpeakSentence,
                            longClickLabel = if (onSpeakSentence != null) "Read the sentence aloud" else null,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(20.dp))
                        }
                    }
                    AnkiButton(
                        sentKey = entry.expression,
                        onMine = { onMine(entry) },
                        contentDescription = "Make an Anki note for ${entry.expression}",
                        modifier = Modifier.weight(1f),
                    )
                    if (onSaveNote != null) {
                        SoftCircleButton(
                            onClick = { editingNote = true },
                            contentDescription = if (note.isBlank()) {
                                "Add a note for ${entry.expression}"
                            } else {
                                "Edit the note for ${entry.expression}"
                            },
                            tint = if (note.isBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.palette.sun.strong,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, Modifier.size(19.dp))
                        }
                    }
                    KnownMark(
                        known = known,
                        onToggle = onToggleKnown,
                        contentDescription = "Known word ${entry.expression}",
                    )
                },
            )
        }
    }
    if (editingNote) {
        NoteEditorDialog(
            note = note,
            expression = entry.expression,
            onDismiss = { editingNote = false },
            onSave = { value ->
                onSaveNote?.invoke(entry.expression, value)
                editingNote = false
            },
        )
    }
}

/** The cat behind the card. It ducks and pops back up each time the word changes. */
@Composable
private fun PeekingMascot(key: Any, mood: MascotMood, modifier: Modifier = Modifier) {
    val motion = LocalDecorativeMotion.current
    val density = LocalDensity.current
    val rise = remember { Animatable(0f) }
    LaunchedEffect(key) {
        if (!motion) return@LaunchedEffect
        rise.snapTo(with(density) { 24.dp.toPx() })
        rise.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 380f))
    }
    Mascot(mood, modifier.graphicsLayer { translationY = rise.value })
}

/**
 * Words to choose between, such as the overlapping words for one tap, as one opaque capsule.
 * An ink thumb springs from the chosen word to the next, so the row reads as one choice.
 */
@Composable
fun CandidatePills(
    candidates: List<ScanWord>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    // Room for the cat, which peeks over the card under the pills.
    endPadding: androidx.compose.ui.unit.Dp = 84.dp,
) {
    // Where each word sits in the capsule, measured on layout, so the thumb can follow it.
    val bounds = remember(candidates) { mutableStateListOf<Pair<Float, Float>>().apply { repeat(candidates.size) { add(0f to 0f) } } }
    val target = bounds.getOrNull(selected) ?: (0f to 0f)
    val spring = spring<Float>(dampingRatio = 0.7f, stiffness = 600f)
    // Snaps on first layout, then springs, so the thumb does not grow in from nothing.
    val placed = target.second > 0f
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    LaunchedEffect(target, placed) {
        if (!placed) return@LaunchedEffect
        if (width.value == 0f) {
            left.snapTo(target.first)
            width.snapTo(target.second)
        } else {
            launch { left.animateTo(target.first, spring) }
            width.animateTo(target.second, spring)
        }
    }
    val thumb = MaterialTheme.colorScheme.onSurface
    val track = MaterialTheme.colorScheme.surfaceContainerLow
    val scroll = rememberScrollState()
    Box(
        modifier
            .fillMaxWidth()
            .padding(end = endPadding),
    ) {
        Row(
            Modifier
                .sheetCard(track, shape = CircleShape, lift = LocalCardLift.current)
                // Fades the end edge while more words sit past it, so a cut word reads as "scroll", not as a tight edge.
                .drawWithContent {
                    drawContent()
                    if (scroll.canScrollForward) {
                        val fade = Space.xxxl.toPx()
                        drawRect(
                            Brush.horizontalGradient(listOf(track.copy(alpha = 0f), track), startX = size.width - fade, endX = size.width),
                            topLeft = Offset(size.width - fade, 0f),
                            size = Size(fade, size.height),
                        )
                    }
                }
                // Scrolls inside the capsule, so a long row ends at the capsule's round edge, not a hard cut.
                .horizontalScroll(scroll)
                .drawBehind {
                    // The track spans the whole scrolled row, so the thumb never sits past it.
                    drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
                    if (width.value > 0f) {
                        drawRoundRect(
                            color = thumb,
                            topLeft = Offset(left.value, 0f),
                            size = Size(width.value, size.height),
                            cornerRadius = CornerRadius(size.height / 2),
                        )
                    }
                }
                .selectableGroup(),
        ) {
            candidates.forEachIndexed { index, candidate ->
                val on = index == selected
                val source = remember { MutableInteractionSource() }
                val content by animateColorAsState(
                    if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                    label = "pill-content",
                )
                Text(
                    text = candidate.surface,
                    modifier = Modifier
                        .onPlaced { bounds[index] = it.positionInParent().x to it.size.width.toFloat() }
                        .pressScale(source)
                        .clip(CircleShape)
                        .selectable(selected = on, interactionSource = source, indication = null, role = Role.Tab) { onSelect(index) }
                        .padding(horizontal = Space.lg, vertical = Space.md),
                    style = MaterialTheme.typography.titleMediumEmphasized.headword,
                    color = content,
                )
            }
        }
    }
}

/**
 * Every entry for the tapped word, with every gloss, tag, image, and link. A link, such as a
 * redirect to the main spelling, opens its word on this page; back returns to the word before.
 */
@Composable
fun ExpandedEntrySheet(
    entries: List<Entry>,
    loadMedia: suspend (Long, String) -> ByteArray?,
    lookUp: suspend (String) -> List<Entry>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onKanji: ((Char) -> Unit)? = null,
    noteFor: (Entry) -> String = { "" },
    onSaveNote: ((String, String) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
) {
    // The linked words opened from this page, newest last.
    var trail by remember(entries) { mutableStateOf(emptyList<List<Entry>>()) }
    val shown = trail.lastOrNull() ?: entries
    // The back gesture shrinks the page toward the edge it started from and rounds its
    // corners, so what is behind shows through before the page lets go.
    val back = remember { Animatable(0f) }
    var fromLeft by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val goBack = { if (trail.isEmpty()) onBack() else trail = trail.dropLast(1) }
    val onQuery: (String) -> Unit = { query ->
        scope.launch {
            val found = try {
                lookUp(query)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            if (found.isNotEmpty()) trail = trail + listOf(found)
        }
    }
    PredictiveBackHandler { progress ->
        try {
            progress.collect { event ->
                fromLeft = event.swipeEdge == BackEventCompat.EDGE_LEFT
                back.snapTo(event.progress)
            }
            goBack()
            back.snapTo(0f)
        } catch (cancelled: CancellationException) {
            scope.launch { back.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 600f)) }
            throw cancelled
        }
    }
    Surface(
        modifier.graphicsLayer {
            val amount = back.value
            scaleX = 1f - 0.1f * amount
            scaleY = 1f - 0.1f * amount
            translationX = (if (fromLeft) 1f else -1f) * 24.dp.toPx() * amount
            shape = RoundedCornerShape(48.dp * amount)
            clip = amount > 0f
        },
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                SoftCircleButton(onClick = goBack, contentDescription = "Back") {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                }
                Text(
                    text = shown.firstOrNull()?.expression.orEmpty(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLargeEmphasized.copy(localeList = JapaneseLocale),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Each sense is its own row, so a word with dozens of them opens without building them all.
            val rows = remember(shown) { shown.map { glossaryRows(it.glossary) } }
            // A new list for each word, so a linked word opens at its top.
            key(shown) {
                LazyColumn(contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = Space.xxl)) {
                    shown.forEachIndexed { index, entry ->
                        if (index > 0) item { Spacer(Modifier.height(Space.lg)) }
                        entryCardItems(
                            entry = entry,
                            rows = rows[index],
                            loadMedia = loadMedia,
                            onQuery = onQuery,
                            onKanji = onKanji,
                            note = noteFor(entry),
                            onSaveNote = onSaveNote?.let { save -> { value -> save(entry.expression, value) } },
                            onSpeak = onSpeak?.let { speak -> { speak(entry.expression) } },
                        )
                    }
                }
            }
        }
    }
}
