package com.elianiva.jisholens.ui.screens

import com.elianiva.jisholens.ui.components.TwoFifthsDown
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.components.SectionHeader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.elianiva.jisholens.data.SearchQuery
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.ui.components.EmptyState
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.NewWordRow
import com.elianiva.jisholens.ui.components.WordPill
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.ui.components.jellyIn
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.EntryCard
import com.elianiva.jisholens.ui.components.LargeActionButton
import com.elianiva.jisholens.ui.components.rememberTextSpeaker
import com.elianiva.jisholens.ui.theme.JapaneseLocale

/** What the lookup screen can do with the dictionaries it has. */
enum class DictionaryStatus { None, AllOff, Ready }

@Composable
fun SearchScreen(
    container: AppContainer,
    onOpenDictionaries: (() -> Unit)?,
    modifier: Modifier = Modifier,
    initialQuery: String? = null,
    onClose: (() -> Unit)? = null,
    onOpenKanji: ((Char) -> Unit)? = null,
) {
    val viewModel: SearchViewModel = viewModel(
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
    onOpenKanji: ((Char) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
    onSearchDefinitions: (() -> Unit)? = null,
    common: List<Entry> = emptyList(),
    onKnown: (String) -> Unit = {},
) {
    val body: @Composable (Modifier) -> Unit = { bodyModifier ->
        Column(
            if (onClose == null) bodyModifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars) else bodyModifier.fillMaxSize(),
        ) {
            SearchField(
                query = state.query,
                onQueryChange = onQueryChange,
                onSubmit = onSubmit,
                onClear = onClear,
                modifier = Modifier.padding(vertical = Space.sm),
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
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
    }

    if (onClose == null) {
        body(modifier)
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text("Look up", style = MaterialTheme.typography.titleLargeEmphasized) },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    },
                )
            },
        ) { padding ->
            body(Modifier.padding(padding))
        }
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
    // Search bar margins: the screen margin at rest, 12dp focused, so the field widens as you start typing.
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val margin by animateDpAsState(
        targetValue = if (focused) Space.md else Space.screen,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "search-margin",
    )
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().padding(horizontal = margin),
        interactionSource = interaction,
        singleLine = true,
        shape = CircleShape,
        textStyle = MaterialTheme.typography.bodyLarge.copy(localeList = JapaneseLocale),
        placeholder = { Text("Search a word, kanji or gloss", style = MaterialTheme.typography.bodyLarge) },
        // Nudged toward the text, so the icon sits 16 dp from the placeholder instead of 21.
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.offset(x = Space.xs)) },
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
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
        ),
    )
}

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
    onOpenKanji: ((Char) -> Unit)?,
    onSpeak: ((String) -> Unit)?,
    onClear: () -> Unit,
    onSearchDefinitions: (() -> Unit)?,
    common: List<Entry>,
    onKnown: (String) -> Unit,
) {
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
        state.results.isNotEmpty() -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = Space.sm, bottom = Space.xxl),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            item(key = "count") {
                SectionHeader("Results", count = state.results.size)
            }
            items(items = state.results, key = { "${it.termId}:${it.dictionaryId}" }) { entry ->
                EntryCard(
                    entry = entry,
                    modifier = Modifier.animateItem(),
                    loadMedia = loadMedia,
                    onQuery = onPickQuery,
                    onKanji = onOpenKanji,
                    note = notes[entry.expression].orEmpty(),
                    onSaveNote = onSaveNote?.let { save -> { value -> save(entry.expression, value) } },
                    onSpeak = onSpeak?.let { speak -> { speak(entry.expression) } },
                )
            }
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
        recents.isNotEmpty() || common.isNotEmpty() -> SearchStart(recents, common, onPickQuery, onClearRecents, onKnown)
        else -> TwoFifthsDown {
            EmptyState(
                mood = MascotMood.Idle,
                title = "Look up a word",
            )
        }
    }
}

/** The page before a search: what was searched lately, then common words the reader may not know yet. */
@Composable
private fun SearchStart(
    recents: List<String>,
    common: List<Entry>,
    onPickQuery: (String) -> Unit,
    onClearRecents: () -> Unit,
    onKnown: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = Space.sm, bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        if (recents.isNotEmpty()) {
            item(key = "recents") {
                Column(Modifier.padding(bottom = Space.lg)) {
                    SectionHeader("Recent") {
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
            item(key = "common") { SectionHeader("Common words", Modifier.animateItem()) }
            items(common, key = { "word:${it.expression}" }) { entry ->
                NewWordRow(entry, onOpen = onPickQuery, onKnown = onKnown, Modifier.animateItem())
            }
        }
    }
}
