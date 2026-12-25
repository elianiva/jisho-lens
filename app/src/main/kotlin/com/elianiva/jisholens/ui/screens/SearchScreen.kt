package com.elianiva.jisholens.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.data.SearchQuery
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.isKanji
import com.elianiva.jisholens.domain.morae
import com.elianiva.jisholens.ui.components.CandyGlyph
import com.elianiva.jisholens.ui.components.CandyIcon
import com.elianiva.jisholens.ui.components.EmptyState
import com.elianiva.jisholens.ui.components.EntryCard
import com.elianiva.jisholens.ui.components.FieldHeader
import com.elianiva.jisholens.ui.components.LargeActionButton
import com.elianiva.jisholens.ui.components.LocalBarInset
import com.elianiva.jisholens.ui.components.LocalWordStudy
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.NewWordRow
import com.elianiva.jisholens.ui.components.PitchBeads
import com.elianiva.jisholens.ui.components.RisingCat
import com.elianiva.jisholens.ui.components.SectionHeader
import com.elianiva.jisholens.ui.components.TwoFifthsDown
import com.elianiva.jisholens.ui.components.WordPill
import com.elianiva.jisholens.ui.components.annotatedKanji
import com.elianiva.jisholens.ui.components.jellyIn
import com.elianiva.jisholens.ui.components.rememberTextSpeaker
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the lookup screen can do with the dictionaries it has. */
enum class DictionaryStatus { None, AllOff, Ready }

@Composable
fun SearchScreen(
    container: AppContainer,
    onOpenDictionaries: (() -> Unit)?,
    modifier: Modifier = Modifier,
    initialQuery: String? = null,
    onClose: (() -> Unit)? = null,
    onOpenKanji: ((String) -> Unit)? = null,
) {
    val viewModel: SearchViewModel = viewModel(
        // A new word from another app is a new search, even in a lookup that is already open.
        key = initialQuery,
        factory = viewModelFactory {
            initializer {
                SearchViewModel(
                    repository = container.repository,
                    settings = container.settings,
                    notes = container.notes,
                    history = container.history,
                    savedStateHandle = createSavedStateHandle(),
                    initialQuery = initialQuery,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    val common by container.commonWords.collectAsStateWithLifecycle()
    val notes by viewModel.savedNotes.collectAsStateWithLifecycle()
    val dictionaries = container.dictionaries.collectAsStateWithLifecycle().value
    val speaker = rememberTextSpeaker()
    val status = when {
        // Not read yet: the search is on its way, and says so itself if it is slow.
        dictionaries == null -> DictionaryStatus.Ready
        dictionaries.isEmpty() -> DictionaryStatus.None
        dictionaries.none { it.enabled } -> DictionaryStatus.AllOff
        else -> DictionaryStatus.Ready
    }

    SearchContent(
        state = state,
        recents = recents,
        common = common,
        onKnown = { word -> scope.launch { container.settings.setKnown(word, true) } },
        status = status,
        loadMedia = container.repository::media,
        onQueryChange = viewModel::onQueryChange,
        onSubmit = viewModel::submit,
        onClear = viewModel::clear,
        onPickQuery = viewModel::searchLink,
        onClearRecents = viewModel::clearRecents,
        onOpenDictionaries = onOpenDictionaries,
        modifier = modifier,
        onClose = onClose,
        notes = notes,
        onSaveNote = viewModel::saveNote,
        onOpenKanji = onOpenKanji,
        onSpeak = speaker?.let { voice -> { word: String -> voice.speak(word) } },
        // Offered only when turning the setting on would change what this query searches.
        onSearchDefinitions = if (settings?.fullTextSearch == false && !SearchQuery.useFullText(state.query, false)) {
            {
                scope.launch {
                    container.settings.setFullTextSearch(true)
                    viewModel.submit()
                }
            }
        } else {
            null
        },
    )
}

@Composable
fun SearchContent(
    state: SearchUiState,
    recents: List<String>,
    status: DictionaryStatus,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onPickQuery: (String) -> Unit,
    onClearRecents: () -> Unit,
    onOpenDictionaries: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    notes: Map<String, String> = emptyMap(),
    onSaveNote: ((String, String) -> Unit)? = null,
    onOpenKanji: ((String) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
    onSearchDefinitions: (() -> Unit)? = null,
    common: List<Entry> = emptyList(),
    onKnown: (String) -> Unit = {},
) {
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.palette.field)
                .statusBarsPadding()
                .padding(start = if (onClose == null) Space.screen else Space.xs, top = Space.md, end = Space.screen, bottom = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onClose != null) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
            }
            SearchField(query = state.query, onQueryChange = onQueryChange, onSubmit = onSubmit, onClear = onClear, modifier = Modifier.weight(1f))
        }
        SearchBody(
            state = state,
            recents = recents,
            status = status,
            loadMedia = loadMedia,
            onPickQuery = onPickQuery,
            onClearRecents = onClearRecents,
            onOpenDictionaries = onOpenDictionaries,
            notes = notes,
            onSaveNote = onSaveNote,
            onOpenKanji = onOpenKanji,
            onSpeak = onSpeak,
            onClear = onClear,
            onSearchDefinitions = onSearchDefinitions,
            common = common,
            onKnown = onKnown,
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(Radius.lg),
        textStyle = MaterialTheme.typography.bodyLarge.copy(localeList = JapaneseLocale),
        placeholder = { Text("Search", style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = { CandyIcon(CandyGlyph.Lookup, Modifier.offset(x = Space.xs)) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.onSurface,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.onSurface,
            focusedLeadingIconColor = MaterialTheme.colorScheme.onSurface,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

/** The best match, huge on the field: the word, its pitch as beads, and the cat beside them. */
@Composable
private fun HeadwordField(entry: Entry, onKanji: ((String) -> Unit)?) {
    val density = LocalDensity.current
    val known = LocalWordStudy.current?.isKnown(entry.expression) == true
    val pitch = entry.pitch.firstOrNull()
    val low = lerp(MaterialTheme.palette.field, MaterialTheme.colorScheme.surface, 0.5f)
    FieldHeader {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(start = Space.xxl, top = Space.lg, end = Space.xxl, bottom = Radius.xl + Space.xxl)) {
            // As large as the word's length lets it be, on one line until that gets small.
            val glyph = (minOf(maxWidth, 420.dp) / entry.expression.length.coerceAtLeast(1)).coerceIn(44.dp, 92.dp)
            // The cat keeps the right end, so a long reading gets smaller beads.
            val beads = morae(entry.reading).size + 1
            val bead = ((minOf(maxWidth, 420.dp) - CAT - Space.xxl) / beads * 0.9f).coerceIn(20.dp, 36.dp)
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                var layout by remember(entry.expression) { mutableStateOf<TextLayoutResult?>(null) }
                Text(
                    text = if (onKanji != null) annotatedKanji(entry.expression, onKanji, underline = false) else AnnotatedString(entry.expression),
                    modifier = Modifier
                        .jellyIn(entry.expression)
                        // A soft bar under each kanji marks it as a link. The text's own underline is too heavy this large.
                        .drawBehind {
                            val text = layout?.takeIf { onKanji != null && it.layoutInput.text.text == entry.expression } ?: return@drawBehind
                            val bar = 5.dp.toPx()
                            entry.expression.indices.forEach { index ->
                                if (!isKanji(entry.expression.codePointAt(index))) return@forEach
                                val box = text.getBoundingBox(index)
                                drawRoundRect(low, Offset(box.left + bar, box.bottom - bar), Size(box.width - bar * 2, bar), CornerRadius(bar / 2))
                            }
                        },
                    onTextLayout = { layout = it },
                    style = MaterialTheme.typography.displayLargeEmphasized.headword.copy(
                        fontSize = with(density) { glyph.toSp() },
                        lineHeight = with(density) { (glyph * 1.08f).toSp() },
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.sp,
                    ),
                )
                // The same height with and without pitch, so the sheet does not jump between words.
                Box(Modifier.padding(end = CAT + Space.xxl).heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    if (pitch != null) {
                        PitchBeads(pitch, entry.reading, size = bead, low = low)
                    } else if (entry.reading != entry.expression) {
                        Text(entry.reading, style = MaterialTheme.typography.titleLargeEmphasized.headword)
                    }
                }
            }
        }
        RisingCat(CAT, if (known) MascotMood.Happy else MascotMood.Idle, Modifier.padding(end = Space.huge), Alignment.BottomEnd)
    }
}

/** The cat's width beside a headword. */
private val CAT = 104.dp

@Composable
private fun SearchBody(
    state: SearchUiState,
    recents: List<String>,
    status: DictionaryStatus,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onPickQuery: (String) -> Unit,
    onClearRecents: () -> Unit,
    onOpenDictionaries: (() -> Unit)?,
    notes: Map<String, String>,
    onSaveNote: ((String, String) -> Unit)?,
    onOpenKanji: ((String) -> Unit)?,
    onSpeak: ((String) -> Unit)?,
    onClear: () -> Unit,
    onSearchDefinitions: (() -> Unit)?,
    common: List<Entry>,
    onKnown: (String) -> Unit,
) {
    val end = LocalBarInset.current + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + Space.lg
    val best = state.results.firstOrNull().takeIf { status == DictionaryStatus.Ready && state.error == null }
    if (best != null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = end), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            items(items = state.results, key = { "${it.termId}:${it.dictionaryId}" }) { entry ->
                val first = entry === best
                if (first) HeadwordField(entry, onOpenKanji)
                if (entry === state.results.getOrNull(1)) {
                    SectionHeader("More", Modifier.padding(start = Space.xxl, top = Space.md, bottom = Space.xs), count = state.results.size - 1)
                }
                EntryCard(
                    entry = entry,
                    modifier = Modifier.padding(horizontal = Space.screen),
                    loadMedia = loadMedia,
                    onQuery = onPickQuery,
                    onKanji = onOpenKanji,
                    note = notes[entry.expression].orEmpty(),
                    onSaveNote = onSaveNote?.let { save -> { value -> save(entry.expression, value) } },
                    onSpeak = onSpeak?.let { speak -> { speak(entry.expression) } },
                    titled = !first,
                )
            }
        }
        return
    }
    FieldHeader(Modifier.height(Radius.xl + Space.sm)) {}
    Box(Modifier.fillMaxSize().padding(bottom = if (status == DictionaryStatus.Ready && !state.hasSearched) 0.dp else end)) {
        when {
            status == DictionaryStatus.None -> TwoFifthsDown {
                EmptyState(
                    mood = MascotMood.Sleepy,
                    title = "Add a dictionary first",
                    action = onOpenDictionaries?.let { open ->
                        { LargeActionButton("Import dictionary", Icons.Rounded.Add, onClick = open) }
                    },
                )
            }
            status == DictionaryStatus.AllOff -> TwoFifthsDown {
                EmptyState(
                    mood = MascotMood.Sleepy,
                    title = "No dictionary is on",
                    action = onOpenDictionaries?.let { open ->
                        { LargeActionButton("Manage dictionaries", Icons.Rounded.Translate, onClick = open, tonal = true) }
                    },
                )
            }
            state.error != null -> TwoFifthsDown {
                EmptyState(
                    mood = MascotMood.Oops,
                    title = "The search failed",
                    body = state.error,
                )
            }
            state.isLoading -> {
                // Under 200 ms the answer is instant, so the indicator waits before it shows.
                var visible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(200)
                    visible = true
                }
                if (visible) {
                    Box(Modifier.fillMaxSize().padding(top = 96.dp), contentAlignment = Alignment.TopCenter) {
                        Mascot(MascotMood.Looking, Modifier.padding(Space.lg).size(66.dp, 54.dp))
                    }
                }
            }
            state.hasSearched -> TwoFifthsDown {
                EmptyState(
                    mood = MascotMood.Oops,
                    title = "No matches",
                    action = {
                        if (onSearchDefinitions != null) {
                            LargeActionButton("Search inside definitions", Icons.AutoMirrored.Rounded.ManageSearch, onClick = onSearchDefinitions, tonal = true)
                        } else {
                            LargeActionButton("Clear search", Icons.Rounded.Close, onClick = onClear, tonal = true)
                        }
                    },
                )
            }
            recents.isNotEmpty() || common.isNotEmpty() -> SearchStart(recents, common, end, onPickQuery, onClearRecents, onKnown)
            else -> TwoFifthsDown {
                EmptyState(
                    mood = MascotMood.Idle,
                    title = "Look up a word",
                )
            }
        }
    }
}

/** The page before a search: what was searched lately, then common words the reader may not know yet. */
@Composable
private fun SearchStart(
    recents: List<String>,
    common: List<Entry>,
    end: Dp,
    onPickQuery: (String) -> Unit,
    onClearRecents: () -> Unit,
    onKnown: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = end),
    ) {
        if (recents.isNotEmpty()) {
            item(key = "recents") {
                Column(Modifier.padding(bottom = Space.lg)) {
                    SectionHeader("Recent", Modifier.padding(start = Space.sm)) {
                        // Shifted by the text button's own inset, so the word ends on the margin.
                        TextButton(onClick = onClearRecents, modifier = Modifier.offset(x = Space.md)) { Text("Clear") }
                    }
                    FlowRow(
                        modifier = Modifier.padding(top = Space.xs),
                        horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        recents.forEachIndexed { index, word ->
                            WordPill(word, onClick = { onPickQuery(word) }, Modifier.jellyIn(word, appear = true, delayMillis = index * 45))
                        }
                    }
                }
            }
        }
        if (common.isNotEmpty()) {
            item(key = "common") { SectionHeader("Common words", Modifier.padding(start = Space.sm).animateItem()) }
            items(common, key = { "word:${it.expression}" }) { entry ->
                NewWordRow(entry, onOpen = onPickQuery, onKnown = onKnown, Modifier.animateItem())
            }
        }
    }
}
