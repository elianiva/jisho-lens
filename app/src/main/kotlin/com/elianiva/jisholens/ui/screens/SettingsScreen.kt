package com.elianiva.jisholens.ui.screens

import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.BuildConfig
import com.elianiva.jisholens.data.AnkiAccess
import com.elianiva.jisholens.data.AnkiDeck
import com.elianiva.jisholens.data.AnkiDroid
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.data.AppTheme
import com.elianiva.jisholens.data.Settings
import com.elianiva.jisholens.data.TextDetection
import com.elianiva.jisholens.data.UnitColor
import com.elianiva.jisholens.lens.openAssistantSettings
import com.elianiva.jisholens.lens.rememberIsLensAssistant
import com.elianiva.jisholens.ui.components.Choices
import com.elianiva.jisholens.ui.components.FieldHeader
import com.elianiva.jisholens.ui.components.GroupRow
import com.elianiva.jisholens.ui.components.LocalBarInset
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.RisingCat
import com.elianiva.jisholens.ui.components.RowGroup
import com.elianiva.jisholens.ui.components.StatusField
import com.elianiva.jisholens.ui.components.SwitchRow
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.theme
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

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            FieldHeader {
                Text(
                    "Settings",
                    Modifier.statusBarsPadding().padding(start = Space.xxl, top = 76.dp, bottom = Radius.xl + Space.xxl),
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                )
                RisingCat(128.dp, MascotMood.Idle, Modifier.padding(end = Space.huge), Alignment.BottomEnd)
            }
            Column(
                Modifier.offset(y = Space.lg - Radius.xl).padding(start = Space.screen, end = Space.screen, bottom = LocalBarInset.current),
                verticalArrangement = Arrangement.spacedBy(Space.lg),
            ) {
                RowGroup {
                    Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        // Wallpaper colors replace the unit's, so no swatch is selected while they are on.
                        ColorSwatches(settings.unitColor.takeUnless { dynamicColorAvailable && settings.dynamicColor }, onUnitColor)
                        Choices(AppTheme.entries, settings.theme, AppTheme::label, onTheme)
                    }
                    if (dynamicColorAvailable) SwitchRow("Wallpaper colors", settings.dynamicColor, onDynamicColor)
                }
                RowGroup {
                    GroupRow("Dictionaries", value = dictionarySummary, onClick = onOpenDictionaries) { More() }
                    SwitchRow("Search inside definitions", settings.fullTextSearch, onFullText)
                    if (anki != AnkiAccess.NotInstalled) DeckRow(anki, decks, settings.ankiDeck, onAllowAnki, onDeck)
                    GroupRow("Clear lookup history", onClick = { clearing = true })
                }
                RowGroup {
                    GroupRow("Digital assistant", value = if (assistant) "Jisho Lens" else "Another app", onClick = onOpenAssistant) { Leaves() }
                    GroupRow("Text detection") {
                        Choices(TextDetection.entries, settings.textDetection, TextDetection::label, onTextDetection, Modifier.width(168.dp))
                    }
                }
                RowGroup {
                    GroupRow("Jisho Lens $versionName", onClick = { onOpenLink("https://github.com/elianiva/jisho-lens") }) { Leaves() }
                    GroupRow("Report an issue", onClick = { onOpenLink("https://github.com/elianiva/jisho-lens/issues") }) { Leaves() }
                    GroupRow(
                        "Licenses and attribution",
                        onClick = { onOpenLink("https://github.com/elianiva/jisho-lens/blob/master/THIRD_PARTY_NOTICES.md") },
                    ) { Leaves() }
                }
                // Jitendex and JMdict ask for their licence to be named.
                Text(
                    "Jitendex and JMdict are CC BY-SA 4.0",
                    Modifier.padding(start = Space.sm),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        StatusField()
    }
}

/** The end of a row that opens another screen of the app. */
@Composable
private fun More() = Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)

/** The end of a row that leaves the app. */
@Composable
private fun Leaves() = Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(Sizes.icon))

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
    GroupRow(
        if (allowed) "Anki deck" else "Allow AnkiDroid access",
        value = if (allowed) current.second else null,
        onClick = { if (allowed) open = true else onAllow() },
    ) {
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
    }
}

/** The app's colors to pick from, as plain candies. The [selected] one pricks up its ears and gets a tick. */
@Composable
private fun ColorSwatches(selected: UnitColor?, onSelect: (UnitColor) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        UnitColor.entries.forEach { unit ->
            // The bright field by night too, as with the other candies.
            val color = unit.theme.paper.field
            val ink = unit.theme.paper.onCandy
            val checked = unit == selected
            val on by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "swatch")
            val source = remember { MutableInteractionSource() }
            Canvas(
                Modifier
                    .weight(1f)
                    .height(56.dp)
                    .pressScale(source, pressed = 0.9f)
                    .selectable(selected = checked, interactionSource = source, indication = null, role = Role.RadioButton, onClick = { onSelect(unit) })
                    .semantics { contentDescription = unit.label },
            ) {
                val r = 18.dp.toPx() * (1f + 0.15f * on)
                // Lower while the ears are up, so the whole head stays centred.
                translate(size.width / 2, size.height / 2 + 4.dp.toPx() * on) {
                    drawCircle(color, r, Offset.Zero)
                    // The ears grow out of the head, and hide inside it when down.
                    val e = r * (0.6f + 0.4f * on)
                    for (side in listOf(-1f, 1f)) {
                        val ear = Path().apply {
                            moveTo(side * 0.76f * e, -0.45f * e)
                            lineTo(side * 0.68f * e, -1.16f * e)
                            lineTo(side * 0.22f * e, -0.84f * e)
                            close()
                        }
                        drawPath(ear, color)
                        drawPath(ear, color, style = Stroke(4.dp.toPx(), join = StrokeJoin.Round))
                    }
                    scale(on.coerceAtLeast(0f), pivot = Offset.Zero) {
                        val tick = Path().apply {
                            moveTo(-6.dp.toPx(), 0f)
                            lineTo(-2.dp.toPx(), 4.dp.toPx())
                            lineTo(6.dp.toPx(), -4.dp.toPx())
                        }
                        drawPath(tick, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}
