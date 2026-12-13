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
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.foundation.layout.size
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
import com.elianiva.jisholens.data.AppContainer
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
    val dictionaries by container.dictionaries.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val assistant = rememberIsLensAssistant()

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
) {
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
            ) {
                Text(label(entry))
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
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        UnitColor.entries.forEach { unit ->
            val palette = if (dark) unit.theme.night else unit.theme.paper
            val accent = palette.mint
            val checked = unit == selected
            Box(
                Modifier
                    .size(44.dp)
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
