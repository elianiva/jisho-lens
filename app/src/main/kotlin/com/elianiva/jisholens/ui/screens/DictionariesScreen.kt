package com.elianiva.jisholens.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.data.DictionaryCatalog
import com.elianiva.jisholens.data.DictionaryKind
import com.elianiva.jisholens.data.DictionarySource
import com.elianiva.jisholens.data.ImportState
import com.elianiva.jisholens.dictionary.DictionaryRecord
import com.elianiva.jisholens.ui.components.CandySwitch
import com.elianiva.jisholens.ui.components.DictionarySourceList
import com.elianiva.jisholens.ui.components.EmptyState
import com.elianiva.jisholens.ui.components.ImportProgressCard
import com.elianiva.jisholens.ui.components.InfoPill
import com.elianiva.jisholens.ui.components.LargeActionButton
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.PageHeader
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.formatBytes
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.components.rememberDictionaryDownloader
import com.elianiva.jisholens.ui.components.rememberDictionaryImporter
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.palette
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

@Composable
fun DictionariesScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val dictionaries = container.dictionaries.collectAsStateWithLifecycle().value.orEmpty()
    val importState by container.importController.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<DictionaryRecord?>(null) }
    val context = LocalContext.current
    val importDictionary = rememberDictionaryImporter()
    val downloadDictionary = rememberDictionaryDownloader()

    LaunchedEffect(Unit) { container.refreshDictionaries() }
    LaunchedEffect(importState) {
        when (val state = importState) {
            is ImportState.Done -> {
                container.refreshDictionaries()
                container.settings.setOnboardingComplete(true)
                snackbar.showSnackbar(
                    if (state.count > 1) {
                        "Imported ${state.count} dictionaries"
                    } else {
                        "Imported ${state.summary.title}"
                    },
                )
            }
            is ImportState.Failed -> snackbar.showSnackbar(state.message)
            ImportState.Cancelled -> snackbar.showSnackbar("Import cancelled")
            else -> Unit
        }
    }

    DictionariesContent(
        dictionaries = dictionaries,
        importState = importState,
        // Read when the list changes, not on every import progress update.
        storedBytes = remember(dictionaries) { container.fileSize() },
        snackbar = snackbar,
        onBack = onBack,
        onImport = importDictionary,
        onDownloadSource = downloadDictionary,
        onOpenSource = { source ->
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.pageUrl)))
        },
        onCancelImport = container.importController::requestCancel,
        onEnabled = { dictionary, enabled ->
            scope.launch {
                container.repository.setEnabled(dictionary.id, enabled)
                container.refreshDictionaries()
            }
        },
        onMove = { dictionary, delta ->
            scope.launch {
                container.repository.move(dictionary.id, delta)
                container.refreshDictionaries()
            }
        },
        onReindex = { dictionary ->
            scope.launch {
                snackbar.showSnackbar("Rebuilding the search index for ${dictionary.title}…")
                val count = runCatching { container.repository.reindex(dictionary.id) }.getOrNull()
                snackbar.showSnackbar(if (count != null) "Search index rebuilt: $count entries" else "Rebuild failed")
            }
        },
        onDelete = { pendingDelete = it },
    )

    pendingDelete?.let { dictionary ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove ${dictionary.title}?") },
            text = { Text("This deletes the imported dictionary and reclaims its storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            container.repository.delete(dictionary.id)
                            container.refreshDictionaries()
                            pendingDelete = null
                        }
                    },
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

/** Dictionaries and the import in flight. The add button is the main action, so it floats. */
@Composable
fun DictionariesContent(
    dictionaries: List<DictionaryRecord>,
    importState: ImportState,
    storedBytes: Long,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onDownloadSource: (List<DictionarySource>) -> Unit,
    onOpenSource: (DictionarySource) -> Unit,
    onCancelImport: () -> Unit,
    onEnabled: (DictionaryRecord, Boolean) -> Unit,
    onMove: (DictionaryRecord, Int) -> Unit,
    onDelete: (DictionaryRecord) -> Unit,
    onReindex: (DictionaryRecord) -> Unit = {},
) {
    var addMenu by remember { mutableStateOf(false) }
    var catalogue by remember { mutableStateOf(false) }
    val importing = importState is ImportState.Copying ||
        importState is ImportState.Downloading ||
        importState is ImportState.Importing
    val showCatalogue = (dictionaries.isEmpty() || catalogue) && !importing
    Scaffold(
        topBar = { PageHeader("Dictionaries", onBack) },
        floatingActionButton = {
            if (dictionaries.isNotEmpty() && !importing) {
                Box {
                    PillButton(
                        text = "Import dictionary",
                        onClick = { addMenu = true },
                        modifier = Modifier.heightIn(min = Sizes.circleButton),
                        main = true,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(Sizes.icon)) },
                    )
                    DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Browse catalogue") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.LibraryBooks, contentDescription = null)
                            },
                            onClick = {
                                addMenu = false
                                catalogue = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("From a .zip file") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                addMenu = false
                                onImport()
                            },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            if (importState !is ImportState.Idle) {
                item(key = "import") {
                    ImportProgressCard(
                        state = importState,
                        onCancel = onCancelImport,
                        modifier = Modifier.padding(bottom = Space.lg),
                    )
                }
            }
            if (dictionaries.isEmpty()) {
                if (!importing) {
                    item(key = "empty") {
                        EmptyState(
                            mood = MascotMood.Sleepy,
                            title = "No dictionaries yet",
                            modifier = Modifier.fillMaxWidth().padding(top = Space.xxl),
                            action = { LargeActionButton("Import dictionary", Icons.Rounded.Add, onClick = onImport) },
                        )
                    }
                    item(key = "sources") {
                        DictionarySourceList(
                            onDownload = onDownloadSource,
                            onOpenPage = onOpenSource,
                            modifier = Modifier.padding(top = Space.lg),
                        )
                    }
                }
            } else {
                if (showCatalogue) {
                    item(key = "catalogue") {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Dictionary catalogue",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                )
                                TextButton(onClick = { catalogue = false }) { Text("Hide") }
                            }
                            DictionarySourceList(
                                onDownload = onDownloadSource,
                                onOpenPage = onOpenSource,
                                modifier = Modifier.padding(bottom = Space.lg),
                                enabled = !importing,
                            )
                        }
                    }
                }
                item(key = "stored") {
                    Row(
                        modifier = Modifier.padding(start = Space.sm, bottom = Space.md),
                        horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        InfoPill(
                            if (dictionaries.size == 1) "1 dictionary" else "${dictionaries.size} dictionaries",
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            hue = MaterialTheme.palette.sky,
                        )
                        InfoPill(formatBytes(storedBytes), icon = Icons.Rounded.SdStorage)
                    }
                }
                itemsIndexed(dictionaries, key = { _, it -> it.id }) { index, dictionary ->
                    DictionaryRow(
                        index = index,
                        count = dictionaries.size,
                        dictionary = dictionary,
                        onEnabled = { onEnabled(dictionary, it) },
                        onMove = { onMove(dictionary, it) },
                        onDelete = { onDelete(dictionary) },
                        onReindex = { onReindex(dictionary) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DictionaryRow(
    index: Int,
    count: Int,
    dictionary: DictionaryRecord,
    onEnabled: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onReindex: () -> Unit,
) {
    val palette = MaterialTheme.palette
    val source = remember { MutableInteractionSource() }
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(Radius.lg))
            .toggleable(value = dictionary.enabled, interactionSource = source, indication = null, role = Role.Switch, onValueChange = onEnabled)
            .padding(start = Space.lg, top = Space.lg, end = Space.xs, bottom = Space.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val on = dictionary.enabled
        Text(
            text = "${index + 1}",
            modifier = Modifier.size(40.dp).clip(CircleShape).background(if (on) palette.lemon else palette.faint).wrapContentSize(),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = if (on) palette.onCandy else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f).padding(horizontal = Space.md)) {
            Text(dictionary.title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                dictionary.summaryLine(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
            )
        }
        CandySwitch(on, Modifier.pressScale(source, pressed = 0.9f))
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More for ${dictionary.title}")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Move up") },
                    enabled = index > 0,
                    leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
                    onClick = { menu = false; onMove(-1) },
                )
                DropdownMenuItem(
                    text = { Text("Move down") },
                    enabled = index < count - 1,
                    leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                    onClick = { menu = false; onMove(1) },
                )
                DropdownMenuItem(
                    text = { Text("Rebuild search index") },
                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                    onClick = { menu = false; onReindex() },
                )
                DropdownMenuItem(
                    text = { Text("Remove") },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

/**
 * The revision, then what the dictionary contributes. The unit of the count names its kind,
 * so both lines fit beside the switch on a 360 dp phone.
 */
private fun DictionaryRecord.summaryLine(): String {
    val kind = DictionaryCatalog.kindOf(this)
    val count = when (kind) {
        DictionaryKind.KANJI -> listOfNotNull(counts.positive("kanji")?.let { "%,d kanji".format(it) })
        DictionaryKind.FREQUENCY -> listOfNotNull(
            (counts.positive("termMeta") ?: counts.positive("kanjiMeta"))?.let { "%,d frequencies".format(it) },
        )
        DictionaryKind.PITCH -> listOfNotNull(counts.positive("termMeta")?.let { "%,d pitches".format(it) })
        else -> listOfNotNull(
            counts.positive("terms")?.let { "%,d terms".format(it) },
            counts.positive("kanji")?.let { "%,d kanji".format(it) },
        )
    }
    return listOfNotNull(revisionLabel(revision), count.joinToString(" · ").ifEmpty { kind?.label }).joinToString("\n")
}

/**
 * Publishers stamp revisions as `2026-10-01`, `2026.10.29`, `26-11-01`, or `20260705.01`.
 * A revision that reads as a date shows as `2026-10-01` (or `2026-06` without a day); any
 * other revision shows as written.
 */
private fun revisionLabel(revision: String): String {
    val text = revision.trim()
    if (text.isEmpty()) return "unknown revision"
    fun year(value: String) = if (value.length == 2) 2000 + value.toInt() else value.toInt()
    val day = Regex("""(\d{4}|\d{2})[-./]?(\d{2})[-./]?(\d{2})(?:\.\d+)?""").matchEntire(text)
    if (day != null) {
        val (y, m, d) = day.destructured
        runCatching { LocalDate.of(year(y), m.toInt(), d.toInt()) }.getOrNull()?.let { return it.toString() }
    }
    val month = Regex("""(\d{4})[-./](\d{2})""").matchEntire(text)
    if (month != null) {
        val (y, m) = month.destructured
        runCatching { YearMonth.of(y.toInt(), m.toInt()) }.getOrNull()?.let { return it.toString() }
    }
    return text
}

private fun Map<String, Int>.positive(key: String): Int? = this[key]?.takeIf { it > 0 }
