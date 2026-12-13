package com.elianiva.jisholens.ui.screens

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.rememberLazyListState
import com.elianiva.jisholens.ui.components.TwoFifthsDown
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import com.elianiva.jisholens.ui.components.InfoPill
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import com.elianiva.jisholens.ui.components.LocalSharedEntryVisibility
import com.elianiva.jisholens.ui.components.LocalSharedEntryLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.tween
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.Icon
import com.elianiva.jisholens.ui.components.PawLoader
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.elianiva.jisholens.ui.components.MonoLabel
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.SoftCircleButton
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.data.buildAnkiNote
import com.elianiva.jisholens.data.mineToAnki
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.ScanWord
import com.elianiva.jisholens.ui.components.CandidateSheet
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.components.EmptyState
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.ExpandedEntrySheet
import com.elianiva.jisholens.ui.components.LargeActionButton
import com.elianiva.jisholens.ui.components.rememberTextSpeaker
import com.elianiva.jisholens.ui.theme.JapaneseLocale

@Composable
fun ReaderScreen(
    container: AppContainer,
    onOpenKanji: ((Char) -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModel: ReaderViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ReaderViewModel(context.applicationContext, container.repository, container.settings, container.notes)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val knownWords by viewModel.knownWords.collectAsStateWithLifecycle()
    val notes by viewModel.savedNotes.collectAsStateWithLifecycle()
    val speaker = rememberTextSpeaker()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::import)
    }

    ReaderContent(
        state = state,
        knownWords = knownWords,
        notes = notes,
        loadMedia = container.repository::media,
        lookUp = container.repository::linked,
        onOpenFile = { picker.launch(arrayOf("*/*")) },
        onTap = viewModel::tap,
        onSelectCandidate = viewModel::selectCandidate,
        onToggleKnown = viewModel::toggleKnown,
        onExpand = viewModel::expand,
        onCollapse = viewModel::collapse,
        onClearSelection = viewModel::clearSelection,
        onCopy = { word ->
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("Jisho Lens", word))
        },
        onMine = { entry ->
            runCatching { context.mineToAnki(buildAnkiNote(entry, state.line)) }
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
    knownWords: Set<String>,
    notes: Map<String, String>,
    loadMedia: suspend (Long, String) -> ByteArray?,
    lookUp: suspend (String) -> List<Entry>,
    onOpenFile: () -> Unit,
    onTap: (line: Int, offset: Int) -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onToggleKnown: () -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onMine: (Entry) -> Unit,
    modifier: Modifier = Modifier,
    onSaveNote: ((String, String) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
    onOpenKanji: ((Char) -> Unit)? = null,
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
                knownWords = knownWords,
                notes = notes,
                onOpenFile = onOpenFile,
                onTap = onTap,
                onSelectCandidate = onSelectCandidate,
                onToggleKnown = onToggleKnown,
                onExpand = onExpand,
                onClearSelection = onClearSelection,
                onCopy = onCopy,
                onMine = onMine,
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
    knownWords: Set<String>,
    notes: Map<String, String>,
    onOpenFile: () -> Unit,
    onTap: (line: Int, offset: Int) -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onToggleKnown: () -> Unit,
    onExpand: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onMine: (Entry) -> Unit,
    onSaveNote: ((String, String) -> Unit)?,
    onSpeak: ((String) -> Unit)?,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scroll,
                title = { Text("Read") },
                subtitle = state.fileName?.let { name ->
                    {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(top = Space.xs)) {
                            InfoPill(name, Modifier.weight(1f, fill = false), icon = Icons.AutoMirrored.Rounded.InsertDriveFile, hue = MaterialTheme.palette.lilac)
                            InfoPill(if (state.lines.size == 1) "1 line" else "${state.lines.size} lines", icon = Icons.AutoMirrored.Rounded.Notes)
                        }
                    }
                },
                actions = {
                    // The empty state has its own Open a file button, so the bar shows this one only beside a page.
                    if (state.lines.isNotEmpty()) {
                        SoftCircleButton(
                            onClick = onOpenFile,
                            contentDescription = "Open a text or subtitle file",
                            modifier = Modifier.padding(end = Space.md),
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(22.dp))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopStart) {
            when {
                state.loading -> PawLoader(Modifier.align(Alignment.Center))
                state.lines.isEmpty() -> TwoFifthsDown {
                    EmptyState(
                        mood = if (state.error != null) MascotMood.Oops else MascotMood.Idle,
                        title = if (state.error != null) "Can't open this file" else "Open something to read",
                        body = state.error ?: "Plain text, SubRip, and WebVTT stay on this device.",
                        action = {
                            LargeActionButton(
                                if (state.error != null) "Open another file" else "Open a file",
                                Icons.Rounded.FileOpen,
                                onClick = onOpenFile,
                            )
                        },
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
                                        knownWords = knownWords,
                                        note = state.entries.firstOrNull()?.let { entry -> notes[entry.expression] }.orEmpty(),
                                        onSelectCandidate = onSelectCandidate,
                                        onToggleKnown = onToggleKnown,
                                        onExpand = onExpand,
                                        onClearSelection = onClearSelection,
                                        onCopy = onCopy,
                                        onMine = onMine,
                                        onSpeak = onSpeak,
                                        onSpeakSentence = state.line
                                            ?.takeIf { onSpeak != null }
                                            ?.let { sentence -> { onSpeak?.invoke(sentence) } },
                                        onSaveNote = onSaveNote,
                                        modifier = Modifier.padding(top = Space.xxxl),
                                    )
                                }
                            } else {
                                Box(Modifier.fillMaxWidth().sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)) {
                                    RowNoEntry(line = state.line.orEmpty(), onClear = onClearSelection)
                                }
                            }
                        }
                    }
                }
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
    // The reader's own lilac marks the tapped word, the way the lens marks its word.
    val wash = MaterialTheme.palette.lilac.wash
    val marked = remember(text, selection, wash) {
        buildAnnotatedString {
            val range = selection?.takeIf { it.first >= 0 && it.last < text.length && !it.isEmpty() }
            if (range == null) {
                append(text)
            } else {
                append(text.substring(0, range.first))
                withStyle(SpanStyle(background = wash)) { append(text.substring(range.first, range.last + 1)) }
                append(text.substring(range.last + 1))
            }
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
            },
        style = MaterialTheme.typography.bodyLarge.copy(localeList = JapaneseLocale, fontSize = 20.sp, lineHeight = 34.sp),
        onTextLayout = { layout = it },
    )
}

@Composable
private fun RowNoEntry(line: String, onClear: () -> Unit) {
    Column(Modifier.padding(Space.card), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text("No entry for this line", style = MaterialTheme.typography.titleMediumEmphasized)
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
