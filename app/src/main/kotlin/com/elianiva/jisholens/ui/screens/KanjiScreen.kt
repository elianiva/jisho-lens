package com.elianiva.jisholens.ui.screens

import com.elianiva.jisholens.ui.components.TwoFifthsDown
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.Radius
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.elianiva.jisholens.ui.components.DictionaryTag
import com.elianiva.jisholens.ui.components.SectionHeader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import com.elianiva.jisholens.ui.components.InfoPill
import com.elianiva.jisholens.ui.components.LargeActionButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.elianiva.jisholens.ui.components.PawLoader
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.dictionary.Glossary
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.KanjiDetail
import com.elianiva.jisholens.domain.KanjiStats
import com.elianiva.jisholens.ui.components.CompactEntryCard
import com.elianiva.jisholens.ui.components.EmptyState
import com.elianiva.jisholens.ui.components.EntryActions
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.NoteEditorDialog
import com.elianiva.jisholens.ui.components.TagChip
import com.elianiva.jisholens.ui.components.rememberTextSpeaker
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette

@Composable
fun KanjiScreen(
    container: AppContainer,
    character: String,
    onBack: () -> Unit,
    onOpenWord: (String) -> Unit,
    onOpenKanji: ((Char) -> Unit)? = null,
    onOpenDictionaries: (() -> Unit)? = null,
) {
    val viewModel: KanjiViewModel = viewModel(
        key = character,
        factory = viewModelFactory {
            initializer {
                KanjiViewModel(container.repository, container.notes, character)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notes by viewModel.savedNotes.collectAsStateWithLifecycle()
    val speaker = rememberTextSpeaker()
    KanjiContent(
        state = state,
        onBack = onBack,
        onOpenWord = onOpenWord,
        onOpenKanji = onOpenKanji,
        notes = notes,
        onSaveNote = viewModel::saveNote,
        onSpeak = speaker?.let { voice -> { word: String -> voice.speak(word) } },
        onOpenDictionaries = onOpenDictionaries,
    )
}

@Composable
fun KanjiContent(
    state: KanjiUiState,
    onBack: () -> Unit,
    onOpenWord: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenKanji: ((Char) -> Unit)? = null,
    notes: Map<String, String> = emptyMap(),
    onSaveNote: ((String, String) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
    onOpenDictionaries: (() -> Unit)? = null,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scroll,
                title = { Text("Kanji") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        val detail = state.detail
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                PawLoader()
            }
            detail == null -> TwoFifthsDown(Modifier.padding(padding)) {
                EmptyState(
                    mood = MascotMood.Oops,
                    title = "No kanji entry",
                    body = state.error ?: "Import KANJIDIC in Dictionaries to see readings, meanings, and statistics.",
                    action = onOpenDictionaries?.let { open ->
                        { LargeActionButton("Open Dictionaries", Icons.AutoMirrored.Rounded.LibraryBooks, onClick = open) }
                    },
                )
            }
            else -> KanjiBody(
                detail = detail,
                words = state.words,
                onOpenWord = onOpenWord,
                onOpenKanji = onOpenKanji,
                notes = notes,
                onSaveNote = onSaveNote,
                onSpeak = onSpeak,
                contentPadding = padding,
            )
        }
    }
}

@Composable
private fun KanjiBody(
    detail: KanjiDetail,
    words: List<Entry>,
    onOpenWord: (String) -> Unit,
    onOpenKanji: ((Char) -> Unit)?,
    notes: Map<String, String>,
    onSaveNote: ((String, String) -> Unit)?,
    onSpeak: ((String) -> Unit)?,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = Space.sm, bottom = Space.xxxl),
        verticalArrangement = Arrangement.spacedBy(Space.cardGap),
    ) {
        item { KanjiHero(detail) }
        if (detail.onyomi.isNotEmpty() || detail.kunyomi.isNotEmpty()) {
            item { ReadingsCard(detail) }
        }
        item { MeaningCard(detail) }
        if (!detail.stats.isEmpty) {
            item { StatTiles(detail.stats) }
        }
        if (words.isNotEmpty()) {
            item {
                SectionHeader("Words with ${detail.character}", Modifier.padding(top = Space.lg), count = words.size)
            }
            items(words, key = { "${it.termId}:${it.dictionaryId}" }) { entry ->
                var editingNote by remember(entry.expression) { mutableStateOf(false) }
                val note = notes[entry.expression].orEmpty()
                CompactEntryCard(
                    entry = entry,
                    onExpand = { onOpenWord(entry.expression) },
                    onKanji = onOpenKanji,
                    note = note,
                    onEditNote = if (onSaveNote != null) ({ editingNote = true }) else null,
                    expandDescription = "Look up ${entry.expression}",
                    actions = {
                        EntryActions(
                            entry = entry,
                            note = note,
                            onEditNote = if (onSaveNote != null) ({ editingNote = true }) else null,
                            onSpeak = onSpeak?.let { speak -> { speak(entry.expression) } },
                        )
                    },
                )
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
        }
    }
}

/** The character large on a white card, in the headword face, with its source as a mono line. */
@Composable
private fun KanjiHero(detail: KanjiDetail) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(top = Space.xxxl, bottom = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = detail.character,
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 120.sp, lineHeight = 132.sp).headword,
        )
        if (detail.dictionaryTitle.isNotBlank()) {
            DictionaryTag(detail.dictionaryTitle, Modifier.padding(top = Space.sm))
        }
    }
}

@Composable
private fun ReadingsCard(detail: KanjiDetail) {
    Card {
        if (detail.onyomi.isNotEmpty()) ReadingRow("音", "On readings", MaterialTheme.palette.sky, detail.onyomi)
        if (detail.kunyomi.isNotEmpty()) ReadingRow("訓", "Kun readings", MaterialTheme.palette.berry, detail.kunyomi)
    }
}

@Composable
private fun ReadingRow(mark: String, description: String, hue: Hue, readings: List<String>) {
    // The badge is 32 dp and a chip 28, so the chips start 2 dp lower and their first row
    // shares the badge's centre line, even when the readings wrap.
    Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.Top) {
        // 音 and 訓 are what a dictionary prints beside on and kun readings.
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(Radius.sm))
                .background(hue.wash)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Text(mark, style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale), color = hue.strong)
        }
        FlowRow(
            modifier = Modifier.padding(top = Space.xxs),
            horizontalArrangement = Arrangement.spacedBy(Space.chipGap),
            verticalArrangement = Arrangement.spacedBy(Space.chipGap),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            readings.forEach { reading -> InfoPill(reading) }
        }
    }
}

@Composable
private fun MeaningCard(detail: KanjiDetail) {
    // Label, value, and tags are one block, so they sit a chip gap apart.
    Card(spacing = Space.sm) {
        Text("Meaning", style = MaterialTheme.typography.titleMediumEmphasized)
        Text(
            text = Glossary.text(detail.meanings),
            style = MaterialTheme.typography.titleMedium.copy(localeList = JapaneseLocale),
        )
        if (detail.tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                detail.tags.forEach { tag -> TagChip(tag = tag, onClick = {}) }
            }
        }
    }
}

/** A white card with the flat, round look of every other card. */
@Composable
private fun Card(spacing: Dp = Space.md, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(Space.card),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/**
 * The numbers as small bento tiles, at most three to a row, spread evenly over the rows so no
 * row is left with an empty slot. Tiles in a row share its width and its height. JLPT keeps
 * its lime, as on every screen.
 */
@Composable
private fun StatTiles(stats: KanjiStats) {
    val palette = MaterialTheme.palette
    val tiles = buildList {
        stats.jlpt?.let { add(Triple("JLPT level", "$it", palette.lime)) }
        stats.grade?.let { add(Triple("Grade", "$it", null)) }
        stats.strokes?.let { add(Triple("Strokes", "$it", null)) }
        stats.frequency?.let { add(Triple("Frequency", "#$it", null)) }
        stats.radical?.let { add(Triple("Radical", it, null)) }
    }
    if (tiles.isEmpty()) return
    val rows = (tiles.size + 2) / 3
    val perRow = (tiles.size + rows - 1) / rows
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        tiles.chunked(perRow).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                row.forEach { (label, value, hue) -> StatTile(label, value, hue, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, hue: Hue?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .then(
                if (hue == null) {
                    Modifier.sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(Radius.lg))
                } else {
                    Modifier.clip(RoundedCornerShape(Radius.lg)).background(hue.wash)
                },
            )
            .padding(horizontal = Space.lg, vertical = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(label, style = MaterialTheme.typography.labelLargeEmphasized, color = hue?.strong ?: MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                fontWeight = FontWeight.ExtraBold,
                localeList = JapaneseLocale,
            ),
            maxLines = 1,
        )
    }
}
