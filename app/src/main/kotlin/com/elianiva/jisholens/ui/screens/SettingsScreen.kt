package com.elianiva.jisholens.ui.screens

import com.elianiva.jisholens.ui.theme.Space
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.BuildConfig
import com.elianiva.jisholens.data.AnkiAccess
import com.elianiva.jisholens.data.AnkiDeck
import com.elianiva.jisholens.data.AnkiDroid
import com.elianiva.jisholens.data.AppContainer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import com.elianiva.jisholens.lens.openAssistantSettings
import com.elianiva.jisholens.lens.rememberIsLensAssistant
import com.elianiva.jisholens.data.AppTheme
import com.elianiva.jisholens.data.Settings
import com.elianiva.jisholens.data.TextDetection
import com.elianiva.jisholens.data.UnitColor
import com.elianiva.jisholens.ui.theme.theme
import com.elianiva.jisholens.ui.theme.LocalUnitColor
import com.elianiva.jisholens.ui.theme.LocalJishoPalette
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.ui.semantics.contentDescription
import com.elianiva.jisholens.ui.components.SectionLabel
import com.elianiva.jisholens.ui.components.accentSwitchColors
import com.elianiva.jisholens.ui.components.accentToggleColors
import com.elianiva.jisholens.ui.components.SegmentedList
import com.elianiva.jisholens.ui.components.roundRowShapes
import com.elianiva.jisholens.ui.components.segmentedItemColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenDictionaries: () -> Unit,
) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val dictionaries = container.dictionaries.collectAsStateWithLifecycle().value.orEmpty()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val assistant = rememberIsLensAssistant()

    var decks by remember { mutableStateOf<List<AnkiDeck>?>(null) }
    var access by remember { mutableStateOf(container.anki.access()) }
    LaunchedEffect(access) {
        if (access == AnkiAccess.Granted) decks = runCatching { container.anki.decks() }.getOrNull()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        access = container.anki.access()
        if (!granted) {
            android.widget.Toast.makeText(context, "AnkiDroid access is off in the app's permissions", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun open(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            android.widget.Toast.makeText(context, "No app can open this link", android.widget.Toast.LENGTH_SHORT).show()
        } catch (_: ActivityNotFoundException) {
            android.widget.Toast.makeText(context, "No app can open this link", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    SettingsContent(
        settings = settings,
        dictionarySummary = when {
            dictionaries.isEmpty() -> "None imported"
            dictionaries.none { it.enabled } -> "${dictionaries.size} imported, none on"
            else -> "${dictionaries.count { it.enabled }} of ${dictionaries.size} on"
        },
        versionName = BuildConfig.VERSION_NAME,
        dynamicColorAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        onTheme = { theme -> scope.launch { container.settings.setTheme(theme) } },
        onDynamicColor = { scope.launch { container.settings.setDynamicColor(it) } },
        onUnitColor = { scope.launch { container.settings.setUnitColor(it) } },
        onFullText = { scope.launch { container.settings.setFullTextSearch(it) } },
        onTextDetection = { scope.launch { container.settings.setTextDetection(it) } },
        onOpenDictionaries = onOpenDictionaries,
        onOpenLink = ::open,
        assistant = assistant,
        onOpenAssistant = { context.openAssistantSettings() },
        anki = access,
        decks = decks,
        onAllowAnki = { permission.launch(AnkiDroid.PERMISSION) },
        onClearHistory = { container.scope.launch { container.history.clear() } },
        onDeck = { id -> scope.launch { container.settings.setAnkiDeck(id) } },
    )
}

@Composable
fun SettingsContent(
    settings: Settings,
    dictionarySummary: String,
    versionName: String,
    dynamicColorAvailable: Boolean,
    onTheme: (AppTheme) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onFullText: (Boolean) -> Unit,
    onOpenDictionaries: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    assistant: Boolean = false,
    onOpenAssistant: () -> Unit = {},
    onTextDetection: (TextDetection) -> Unit = {},
    onUnitColor: (UnitColor) -> Unit = {},
    anki: AnkiAccess = AnkiAccess.NotInstalled,
    decks: List<AnkiDeck>? = null,
    onAllowAnki: () -> Unit = {},
    onDeck: (Long?) -> Unit = {},
    onClearHistory: () -> Unit = {},
) {
    var clearing by remember { mutableStateOf(false) }
    if (clearing) {
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text("Clear lookup history?", style = MaterialTheme.typography.titleLargeEmphasized) },
            text = { Text("This removes looked-up words, their sentences, and recall progress. Known words, notes, and Anki cards stay.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        clearing = false
                    },
                ) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { clearing = false }) { Text("Cancel") } },
        )
    }

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Settings") },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
        ) {
            SectionLabel("Dictionaries")
            SegmentedList {
                SegmentedListItem(
                    onClick = onOpenDictionaries,
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.AutoMirrored.Rounded.LibraryBooks, MaterialTheme.palette.sky) },
                    supportingContent = { Text(dictionarySummary) },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    content = { Text("Manage dictionaries") },
                )
            }

            SectionLabel("Appearance")
            SegmentedList {
                SegmentedListItem(
                    onClick = {},
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.Palette, MaterialTheme.palette.berry) },
                    supportingContent = { Choices(AppTheme.entries, settings.theme, AppTheme::label, onTheme) },
                    content = { Text("Theme") },
                )
                SegmentedListItem(
                    onClick = {},
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.MusicNote, MaterialTheme.palette.mint) },
                    supportingContent = { UnitSwatches(settings.unitColor, onUnitColor) },
                    content = { Text(settings.unitColor.label) },
                )
                if (dynamicColorAvailable) {
                    SegmentedListItem(
                        onClick = { onDynamicColor(!settings.dynamicColor) },
                        shapes = roundRowShapes(),
                        colors = segmentedItemColors(),
                        contentPadding = rowPadding,
                        leadingContent = { RowIcon(Icons.Rounded.Wallpaper, MaterialTheme.palette.lilac) },
                        trailingContent = { Switch(checked = settings.dynamicColor, onCheckedChange = null, colors = accentSwitchColors()) },
                        content = { Text("Wallpaper colors") },
                    )
                }
            }

            SectionLabel("Search")
            SegmentedList {
                SegmentedListItem(
                    onClick = { onFullText(!settings.fullTextSearch) },
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.AutoMirrored.Rounded.ManageSearch, MaterialTheme.palette.sun) },
                    trailingContent = { Switch(checked = settings.fullTextSearch, onCheckedChange = null, colors = accentSwitchColors()) },
                    content = { Text("Search inside definitions") },
                )
                SegmentedListItem(
                    onClick = { clearing = true },
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.DeleteSweep, MaterialTheme.palette.berry) },
                    content = { Text("Clear lookup history") },
                )
            }

            SectionLabel("Scanning")
            SegmentedList {
                SegmentedListItem(
                    onClick = {},
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.Speed, MaterialTheme.palette.mint) },
                    supportingContent = { Choices(TextDetection.entries, settings.textDetection, TextDetection::label, onTextDetection) },
                    content = { Text("Text detection") },
                )
            }

            SectionLabel("Screen lens")
            SegmentedList {
                SegmentedListItem(
                    onClick = onOpenAssistant,
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.CenterFocusStrong, MaterialTheme.palette.mint) },
                    supportingContent = { Text(if (assistant) "Jisho Lens" else "Another app") },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    content = { Text("Digital assistant") },
                )
            }

            if (anki != AnkiAccess.NotInstalled) {
                SectionLabel("Anki")
                SegmentedList { DeckRow(anki, decks, settings.ankiDeck, onAllowAnki, onDeck) }
            }

            SectionLabel("About")
            SegmentedList {
                SegmentedListItem(
                    onClick = { onOpenLink("https://github.com/elianiva/jisho-lens") },
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.Code) },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    content = { Text("Jisho Lens $versionName") },
                )
                SegmentedListItem(
                    onClick = { onOpenLink("https://github.com/elianiva/jisho-lens/issues") },
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.BugReport) },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    content = { Text("Report an issue") },
                )
                SegmentedListItem(
                    onClick = { onOpenLink("https://github.com/elianiva/jisho-lens/blob/master/THIRD_PARTY_NOTICES.md") },
                    shapes = roundRowShapes(),
                    colors = segmentedItemColors(),
                    contentPadding = rowPadding,
                    leadingContent = { RowIcon(Icons.Rounded.Description) },
                    supportingContent = { Text("Jitendex and JMdict are CC BY-SA 4.0") },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    content = { Text("Licenses and attribution") },
                )
            }
            Spacer(Modifier.height(Space.xxxl))
        }
    }
}

/** Rows have a card's padding on every side, like every other card. */
private val rowPadding = PaddingValues(Space.card)

/** The deck new cards go to. Without access yet, a tap asks for it. */
@Composable
private fun DeckRow(
    anki: AnkiAccess,
    decks: List<AnkiDeck>?,
    selected: Long?,
    onAllow: () -> Unit,
    onDeck: (Long?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val allowed = anki == AnkiAccess.Granted
    // The app's own deck is a choice before it exists: the first card makes it.
    val choices: List<Pair<Long?, String>> = decks.orEmpty().map { it.id to it.name }.let { list ->
        if (list.any { it.second == AnkiDroid.NAME }) list else listOf(null to AnkiDroid.NAME) + list
    }
    val current = choices.firstOrNull { selected != null && it.first == selected } ?: choices.first { it.second == AnkiDroid.NAME }
    SegmentedListItem(
        onClick = { if (allowed) open = true else onAllow() },
        shapes = roundRowShapes(),
        colors = segmentedItemColors(),
        contentPadding = rowPadding,
        leadingContent = { RowIcon(Icons.Rounded.Style, MaterialTheme.palette.sky) },
        supportingContent = if (allowed) ({ Text(current.second, maxLines = 1, overflow = TextOverflow.Ellipsis) }) else null,
        trailingContent = {
            Icon(if (allowed) Icons.Rounded.UnfoldMore else Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                choices.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(choice.second) },
                        trailingIcon = if (choice == current) ({ Icon(Icons.Rounded.Check, contentDescription = "Selected") }) else null,
                        onClick = {
                            onDeck(choice.first)
                            open = false
                        },
                    )
                }
            }
        },
        content = { Text(if (allowed) "Deck" else "Allow AnkiDroid access") },
    )
}

/** A connected row of buttons, one per choice, with [selected] checked. */
@Composable
private fun <T> Choices(entries: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        entries.forEachIndexed { index, entry ->
            FilledTonalToggleButton(
                checked = selected == entry,
                onCheckedChange = { onSelect(entry) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                colors = accentToggleColors(),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = Space.sm),
            ) {
                Text(label(entry), maxLines = 1)
            }
        }
    }
}

/** One badge per unit: its cat in costume on the unit's wash, ringed in its accent when [selected]. */
@Composable
private fun UnitSwatches(selected: UnitColor, onSelect: (UnitColor) -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Row(
        Modifier.fillMaxWidth().padding(top = Space.sm).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        UnitColor.entries.forEach { unit ->
            val palette = if (dark) unit.theme.night else unit.theme.paper
            val accent = palette.mint
            val checked = unit == selected
            Box(
                Modifier
                    // Six fit a 360 dp phone a little smaller.
                    .weight(1f, fill = false)
                    .widthIn(max = 44.dp)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(accent.wash)
                    .border(if (checked) 3.dp else 1.dp, if (checked) accent.strong else accent.strong.copy(alpha = 0.25f), CircleShape)
                    .selectable(selected = checked, role = Role.RadioButton, onClick = { onSelect(unit) })
                    .semantics { contentDescription = unit.label },
                contentAlignment = Alignment.BottomCenter,
            ) {
                CompositionLocalProvider(LocalUnitColor provides unit, LocalJishoPalette provides palette) {
                    Mascot(
                        if (checked) MascotMood.Happy else MascotMood.Idle,
                        Modifier.padding(bottom = 2.dp).size(30.dp, 25.dp),
                        pettable = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowIcon(icon: ImageVector, hue: Hue? = null) {
    val fill = hue?.wash ?: MaterialTheme.palette.faint
    val ink = hue?.strong ?: MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.size(44.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
    }
}
