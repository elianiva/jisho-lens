package com.elianiva.jisholens.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.ui.components.CandidateSheet
import com.elianiva.jisholens.ui.components.ExpandedEntrySheet
import com.elianiva.jisholens.ui.components.FieldHeader
import com.elianiva.jisholens.ui.components.LargeActionButton
import com.elianiva.jisholens.ui.components.LocalBarInset
import com.elianiva.jisholens.ui.components.LocalSharedEntryLayout
import com.elianiva.jisholens.ui.components.LocalSharedEntryVisibility
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.PawLoader
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.RisingCat
import com.elianiva.jisholens.ui.components.SoftCircleButton
import com.elianiva.jisholens.ui.components.highlight
import com.elianiva.jisholens.ui.components.rememberTextSpeaker
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette

@Composable
fun ReaderScreen(
    container: AppContainer,
    onOpenKanji: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModel: ReaderViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ReaderViewModel(context.applicationContext, container.repository, container.notes, container.history)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notes by viewModel.savedNotes.collectAsStateWithLifecycle()
    val speaker = rememberTextSpeaker()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::import)
    }

    ReaderContent(
        state = state,
        notes = notes,
        loadMedia = container.repository::media,
        lookUp = container.repository::linked,
        onOpenFile = { picker.launch(arrayOf("*/*")) },
        onTap = viewModel::tap,
        onSelectCandidate = viewModel::selectCandidate,
        onExpand = viewModel::expand,
        onCollapse = viewModel::collapse,
        onClearSelection = viewModel::clearSelection,
        onCopy = { word ->
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("Jisho Lens", word))
        },
        onSaveNote = viewModel::saveNote,
        onSpeak = speaker?.let { voice -> { word: String -> voice.speak(word) } },
        onOpenKanji = onOpenKanji,
    )
}

/** The imported file as tappable lines, with the selected word's sheet beneath them. */
@Composable
fun ReaderContent(
    state: ReaderUiState,
    notes: Map<String, String>,
    loadMedia: suspend (Long, String) -> ByteArray?,
    lookUp: suspend (String) -> List<Entry>,
    onOpenFile: () -> Unit,
    onTap: (line: Int, offset: Int) -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSaveNote: ((String, String) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
    onOpenKanji: ((String) -> Unit)? = null,
) {
    // Back clears a selection. The entry sheet and the full entry register their own
    // predictive handlers on top of this one while they show.
    BackHandler(enabled = state.selectedLine >= 0 && !state.expanded, onBack = onClearSelection)

    // The page stays composed under the full entry, so the entry card grows into it and the
    // full entry shrinks back into the card, as in the lens.
    SharedTransitionLayout(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedEntryLayout provides this) {
            ReaderPage(
                state = state,
                notes = notes,
                onOpenFile = onOpenFile,
                onTap = onTap,
                onSelectCandidate = onSelectCandidate,
                onExpand = onExpand,
                onClearSelection = onClearSelection,
                onCopy = onCopy,
                onSaveNote = onSaveNote,
                onSpeak = onSpeak,
            )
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
                        onKanji = onOpenKanji,
                        noteFor = { entry -> notes[entry.expression].orEmpty() },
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

@Composable
private fun ReaderPage(
    state: ReaderUiState,
    notes: Map<String, String>,
    onOpenFile: () -> Unit,
    onTap: (line: Int, offset: Int) -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onExpand: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onSaveNote: ((String, String) -> Unit)?,
    onSpeak: ((String) -> Unit)?,
) {
    Column(Modifier.fillMaxSize()) {
        if (state.lines.isEmpty()) {
            FieldHeader {
                Spacer(Modifier.statusBarsPadding().height(218.dp))
                RisingCat(236.dp, if (state.error != null) MascotMood.Oops else if (state.loading) MascotMood.Looking else MascotMood.Idle)
            }
        } else {
            ReaderHeader(state, onOpenFile)
        }
        Box(Modifier.fillMaxSize().padding(bottom = LocalBarInset.current), contentAlignment = Alignment.TopStart) {
            when {
                state.loading -> PawLoader(Modifier.align(Alignment.Center))
                state.lines.isEmpty() -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Text(
                        if (state.error != null) "Can't open this file" else "Open something to read",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        textAlign = TextAlign.Center,
                    )
                    if (state.error != null) {
                        Text(
                            state.error,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    LargeActionButton(
                        if (state.error != null) "Open another file" else "Open a file",
                        Icons.Rounded.FileOpen,
                        onClick = onOpenFile,
                        modifier = Modifier.padding(top = Space.sm),
                    )
                }
                // Lines stop at about 600 dp, a comfortable measure, and start on the title's keyline.
                else -> Column(Modifier.fillMaxHeight().widthIn(max = 600.dp).fillMaxWidth()) {
                    val list = rememberLazyListState()
                    LazyColumn(
                        state = list,
                        modifier = Modifier
                            .weight(1f)
                            // Fades the bottom edge while more lines sit below it, so a cut line reads as "scroll".
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                if (list.canScrollForward) {
                                    val fade = Space.xxxl.toPx()
                                    drawRect(
                                        Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height),
                                        topLeft = Offset(0f, size.height - fade),
                                        size = Size(size.width, fade),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                            },
                        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = Space.sm, bottom = Space.lg),
                        verticalArrangement = Arrangement.spacedBy(Space.xxs),
                    ) {
                        itemsIndexed(state.lines) { index, line ->
                            val word = state.word?.takeIf { index == state.selectedLine }
                            ReaderLine(
                                text = line,
                                selection = word?.let { it.start until it.end },
                                onTap = { offset -> onTap(index, offset) },
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = state.selectedLine >= 0,
                        enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
                    ) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.md)) {
                            if (state.candidates.isNotEmpty()) androidx.compose.animation.AnimatedVisibility(
                                visible = !state.expanded,
                                enter = fadeIn(tween(220)),
                                exit = fadeOut(tween(180)),
                            ) {
                                CompositionLocalProvider(LocalSharedEntryVisibility provides this) {
                                    CandidateSheet(
                                        candidates = state.candidates,
                                        selectedCandidate = state.selectedCandidate,
                                        note = state.entries.firstOrNull()?.let { entry -> notes[entry.expression] }.orEmpty(),
                                        onSelectCandidate = onSelectCandidate,
                                                                onExpand = onExpand,
                                        onClearSelection = onClearSelection,
                                        onCopy = onCopy,
                                                                onSpeak = onSpeak,
                                        onSpeakSentence = state.context
                                            ?.takeIf { onSpeak != null }
                                            ?.let { sentence -> { onSpeak?.invoke(sentence.text) } },
                                        onSaveNote = onSaveNote,
                                        modifier = Modifier.padding(top = Space.xxxl),
                                        context = state.context,
                                    )
                                }
                            } else {
                                Box(Modifier.fillMaxWidth().sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)) {
                                    RowNoEntry(
                                        title = if (state.lookupFailed) "Can't read the dictionary" else "No entry for this line",
                                        line = state.line.orEmpty(),
                                        onClear = onClearSelection,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What is open: the file's name and length, and the way to another file. */
@Composable
private fun ReaderHeader(state: ReaderUiState, onOpenFile: () -> Unit) {
    FieldHeader {
        Row(
            Modifier.statusBarsPadding().padding(start = Space.xxl, top = Space.md, end = Space.screen, bottom = Radius.xl + Space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Text(
                state.fileName ?: "Read",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(if (state.lines.size == 1) "1 line" else "%,d lines".format(state.lines.size), style = MaterialTheme.typography.titleSmall)
            SoftCircleButton(
                onClick = onOpenFile,
                contentDescription = "Open a text or subtitle file",
                container = MaterialTheme.colorScheme.surface,
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun ReaderLine(
    text: String,
    selection: IntRange?,
    onTap: (Int) -> Unit,
) {
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    // The tapped word is marked like a word to recall.
    val range = selection?.takeIf { it.first >= 0 && it.last < text.length && !it.isEmpty() }
    val ink = MaterialTheme.palette.onCandy
    val marked = remember(text, range, ink) {
        buildAnnotatedString {
            append(text)
            if (range != null) addStyle(SpanStyle(color = ink), range.first, range.last + 1)
        }
    }
    Text(
        text = marked,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.lg, vertical = Space.md)
            .pointerInput(text) {
                detectTapGestures { position ->
                    layout?.let { onTap(it.getOffsetForPosition(position)) }
                }
            }
            .then(if (range != null) Modifier.highlight(layout, range.first, range.last + 1, MaterialTheme.palette.lemon) else Modifier),
        style = MaterialTheme.typography.bodyLarge.headword.copy(fontSize = 21.sp, lineHeight = 38.sp, fontWeight = FontWeight.Medium),
        onTextLayout = { layout = it },
    )
}

@Composable
private fun RowNoEntry(title: String, line: String, onClear: () -> Unit) {
    Column(Modifier.padding(Space.card), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
        Text(
            text = line,
            style = MaterialTheme.typography.bodyMedium.copy(localeList = JapaneseLocale),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        PillButton("Clear", onClick = onClear, modifier = Modifier.padding(top = Space.sm))
    }
}
