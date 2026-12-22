package com.elianiva.jisholens.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordMemory
import com.elianiva.jisholens.ui.components.NewWordRow
import com.elianiva.jisholens.domain.lookupsPerDay
import com.elianiva.jisholens.domain.recallQueue
import com.elianiva.jisholens.domain.recurringWords
import com.elianiva.jisholens.lens.openAssistantSettings
import com.elianiva.jisholens.lens.rememberIsLensAssistant
import com.elianiva.jisholens.ui.components.InfoPill
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.LogoMark
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.RecallCard
import com.elianiva.jisholens.ui.components.SectionHeader
import com.elianiva.jisholens.ui.components.TapStamps
import com.elianiva.jisholens.ui.components.UnitBackdrop
import com.elianiva.jisholens.ui.components.WordPill
import com.elianiva.jisholens.ui.components.WordRow
import com.elianiva.jisholens.ui.components.jellyIn
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.components.rememberTilt
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.palette
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ScanHomeScreen(
    container: AppContainer,
    onScan: (String) -> Unit,
    onOpenDictionaries: () -> Unit,
    onOpenWord: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dictionaries = container.dictionaries.collectAsStateWithLifecycle().value.orEmpty()
    val hasDictionary = dictionaries.any { it.enabled }
    var cameraPath by remember { mutableStateOf<String?>(null) }
    val assistant = rememberIsLensAssistant()
    val known by container.settings.knownWords.collectAsStateWithLifecycle(initialValue = emptySet())
    val common by container.commonWords.collectAsStateWithLifecycle()
    val words by container.history.words.collectAsStateWithLifecycle(initialValue = emptyList())

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val path = cameraPath
        if (saved && path != null) onScan(path)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { copyToCache(context, uri) }
                onScan(path)
            }
        }
    }

    ScanHomeContent(
        hasDictionary = hasDictionary,
        onOpenDictionaries = onOpenDictionaries,
        onCamera = {
            val file = File(context.cacheDir, "scans/scan-${System.currentTimeMillis()}.jpg")
            file.parentFile?.mkdirs()
            cameraPath = file.absolutePath
            camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", file))
        },
        onGallery = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        assistant = assistant,
        onSetAssistant = { context.openAssistantSettings() },
        known = known,
        words = words,
        onRecall = { word, remembered -> container.scope.launch { container.history.recall(word, remembered) } },
        onOpenWord = onOpenWord,
        common = common,
        onKnown = { word -> container.scope.launch { container.settings.setKnown(word, true) } },
    )
}

/**
 * The home screen: a bento of tiles. The ways to read something lead. A word to recall, the
 * counts, and the words that keep coming up follow, so what was looked up comes back.
 */
@Composable
fun ScanHomeContent(
    hasDictionary: Boolean,
    onOpenDictionaries: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    modifier: Modifier = Modifier,
    assistant: Boolean = false,
    onSetAssistant: () -> Unit = {},
    known: Set<String> = emptySet(),
    words: List<WordMemory> = emptyList(),
    onRecall: (WordMemory, remembered: Boolean) -> Unit = { _, _ -> },
    onOpenWord: (String) -> Unit = {},
    common: List<Entry> = emptyList(),
    onKnown: (String) -> Unit = {},
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val palette = MaterialTheme.palette
    // now changes on every recomposition, but what the screen shows only changes with the day.
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val week = remember(words, date, zone) { lookupsPerDay(words, now, zone) }
    val queue = remember(words, known, date, zone) { recallQueue(words, known, now, zone) }
    // The word being asked for would show its own answer in the list under it.
    val recurring = remember(words, known, queue) { recurringWords(words - queue.toSet(), known, limit = 4) }
    val recent = remember(words) { words.map { it.expression }.distinct().take(12) }
    val tilt = rememberTilt()
    val scroll = rememberScrollState()
    TapStamps(modifier.fillMaxSize()) {
        UnitBackdrop(Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .statusBarsPadding()
                .padding(start = Space.screen, end = Space.screen, top = Space.xxxl, bottom = Space.xxxl),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                LogoMark(Modifier.size(40.dp))
                Text("Jisho Lens", style = MaterialTheme.typography.headlineMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold))
            }
            if (!hasDictionary) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.lg))
                        .background(palette.sun.wash)
                        .padding(Space.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Mascot(MascotMood.Sleepy)
                    Text("No dictionary yet", Modifier.weight(1f), style = MaterialTheme.typography.titleSmallEmphasized)
                    PillButton("Set up", onClick = onOpenDictionaries, ink = true)
                }
            } else {
                // The assistant is the second step, so it waits until a dictionary is in.
                Tile(
                    index = 0,
                    hue = palette.feature,
                    onClick = if (assistant) null else onSetAssistant,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
                    padding = Space.card,
                    decoration = {
                        Mascot(
                            mood = if (assistant) MascotMood.Happy else MascotMood.Idle,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 2.dp, y = 18.dp)
                                .graphicsLayer {
                                    translationX = -tilt.value.x * 5.dp.toPx()
                                    translationY = -tilt.value.y * 3.dp.toPx()
                                }
                                .size(70.dp, 57.dp),
                        )
                    },
                ) {
                    // The pill's wash matches the tile, so only its inset shows: pull it out by that
                    // inset so the icon starts on the title's keyline.
                    InfoPill("Screen lens", Modifier.offset(x = -Space.sm), icon = Icons.Rounded.CenterFocusWeak, hue = palette.feature)
                    Text(
                        text = if (assistant) "Ready" else "Set up",
                        // Clear of the cat in the corner.
                        modifier = Modifier.padding(top = Space.md, end = 72.dp),
                        style = MaterialTheme.typography.headlineMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.cardGap)) {
                ActionTile(1, "Camera", Icons.Rounded.CameraAlt, if (hasDictionary) onCamera else onOpenDictionaries, Modifier.weight(1f))
                ActionTile(2, "Gallery", Icons.Rounded.PhotoLibrary, if (hasDictionary) onGallery else onOpenDictionaries, Modifier.weight(1f))
            }
            RecallCard(queue, onAnswer = onRecall, onOpenWord = onOpenWord)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.cardGap)) {
                Tile(index = 3, hue = palette.lime, modifier = Modifier.weight(1f).fillMaxHeight()) {
                    RollingNumber(known.size)
                    Text("Known", style = MaterialTheme.typography.titleSmallEmphasized, color = palette.lime.strong)
                }
                Tile(
                    index = 4,
                    hue = palette.sun,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    decoration = { WeekBars(week, date, Modifier.align(Alignment.BottomEnd)) },
                ) {
                    RollingNumber(week.last())
                    Text("Today", style = MaterialTheme.typography.titleSmallEmphasized, color = palette.sun.strong)
                }
            }
            if (recurring.isNotEmpty()) {
                SectionHeader("Keeps coming up", Modifier.padding(top = Space.md))
                recurring.forEach { word ->
                    key(word.key) {
                        WordRow(word.expression, word.reading, word.gloss, onClick = { onOpenWord(word.expression) }) {
                            Text(
                                text = "×${word.times.size}",
                                modifier = Modifier.padding(horizontal = Space.sm).semantics { contentDescription = "Looked up ${word.times.size} times" },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = palette.berry.strong,
                            )
                        }
                    }
                }
            }
            // Until words come up twice, common ones fill their place.
            if (recurring.isEmpty() && common.isNotEmpty()) {
                SectionHeader("Common words", Modifier.padding(top = Space.md))
                common.take(5).forEach { entry ->
                    key(entry.expression) { NewWordRow(entry, onOpen = onOpenWord, onKnown = onKnown) }
                }
            }
            if (recent.isNotEmpty()) {
                SectionHeader("Recent", Modifier.padding(top = Space.md))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    recent.forEachIndexed { index, word ->
                        WordPill(word, onClick = { onOpenWord(word) }, Modifier.jellyIn(word, appear = true, delayMillis = 260 + index * 45))
                    }
                }
            }
        }
        // Keeps the clock readable once cards scroll under it.
        val paper = MaterialTheme.colorScheme.surface
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .drawBehind { drawRect(paper, alpha = (scroll.value / 24.dp.toPx()).coerceAtMost(0.92f)) },
        )
    }
}

/**
 * A bento tile. Tiles drop into place one after another when the screen opens, like
 * stickers pressed onto the page: each falls a little large and askew, then settles flat.
 */
@Composable
private fun Tile(
    index: Int,
    hue: Hue?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    // Tighter than a card by default, so the big numbers fit a half-width tile.
    padding: Dp = Space.lg,
    decoration: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalDecorativeMotion.current
    val enter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(50L * index)
        enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 280f))
    }
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(Radius.lg)
    Box(
        modifier
            .graphicsLayer {
                val rest = 1f - enter.value
                alpha = (enter.value * 1.6f).coerceIn(0f, 1f)
                translationY = rest * 28.dp.toPx()
                scaleX = 1f + rest * 0.08f
                scaleY = 1f + rest * 0.08f
                rotationZ = rest * if (index % 2 == 0) -4f else 4f
            }
            .then(if (onClick != null) Modifier.pressScale(source, pressed = 0.97f) else Modifier)
            .then(
                if (hue == null) {
                    Modifier.sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(Radius.lg))
                } else {
                    Modifier.clip(shape).background(hue.wash)
                },
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(padding),
    ) {
        Column(content = content)
        decoration?.invoke(this)
    }
}

/** A white tile with an icon and a label: the camera and the gallery. */
@Composable
private fun ActionTile(index: Int, label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Tile(index = index, hue = null, onClick = onClick, modifier = modifier) {
        Row(
            Modifier.heightIn(min = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Icon(icon, null, Modifier.size(Sizes.iconLg))
            Text(label, style = MaterialTheme.typography.titleSmallEmphasized)
        }
    }
}

/**
 * A big number on slot-machine reels. Each digit spins up from zero when the screen opens,
 * the ones place longest, and lands with a small overshoot. A later change rolls forward
 * from the old number.
 */
@Composable
private fun RollingNumber(value: Int, modifier: Modifier = Modifier) {
    val motion = LocalDecorativeMotion.current
    val style = MaterialTheme.typography.displayMediumEmphasized.copy(
        fontWeight = FontWeight.ExtraBold,
        fontFeatureSettings = "tnum",
    )
    val text = "%,d".format(value)
    val digits = text.count { it.isDigit() }
    Row(modifier.shrinkToWidth().clearAndSetSemantics { contentDescription = value.toString() }) {
        var place = digits
        text.forEach { char ->
            if (char.isDigit()) {
                place--
                key(place) { Reel(char - '0', place, motion, style) }
            } else {
                Text(char.toString(), style = style)
            }
        }
    }
}

/** Draws the content smaller when it is wider than its place, on the same baseline and height. */
private fun Modifier.shrinkToWidth(): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val scale = if (constraints.hasBoundedWidth) minOf(1f, constraints.maxWidth / content.width.coerceAtLeast(1).toFloat()) else 1f
    layout((content.width * scale).toInt(), content.height) {
        content.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0.8f)
        }
    }
}

/** One digit's reel. [place] is 0 for the ones, 1 for the tens, and so on. */
@Composable
private fun Reel(digit: Int, place: Int, motion: Boolean, style: androidx.compose.ui.text.TextStyle) {
    // The reel position counts whole turns, so 23.0 shows 3 after two full spins.
    val reel = remember { Animatable(if (motion) 0f else digit.toFloat()) }
    LaunchedEffect(digit) {
        val current = reel.value
        var target = kotlin.math.floor(current / 10f) * 10f + digit
        if (target < current) target += 10f
        // On the first spin the lower places go round more, so the number lands left to right.
        if (current == 0f) target += 10f * (2 - place).coerceAtLeast(0)
        reel.animateTo(
            target,
            tween(760 + 140 * (2 - place).coerceAtLeast(0), easing = CubicBezierEasing(0.3f, 1.35f, 0.6f, 1f)),
        )
    }
    var height by remember { mutableStateOf(0) }
    Box(
        Modifier
            .clipToBounds()
            .onSizeChanged { height = it.height },
    ) {
        // The zero sets the width and the height of the window.
        Text("0", style = style, color = Color.Transparent)
        // The digits change only once per number passed; the slide between them is read while drawing.
        val shown by remember { derivedStateOf { ((kotlin.math.floor(reel.value).toInt() % 10) + 10) % 10 } }
        Text(
            text = shown.toString(),
            style = style,
            modifier = Modifier.graphicsLayer { translationY = -(reel.value - kotlin.math.floor(reel.value)) * height },
        )
        Text(
            text = ((shown + 1) % 10).toString(),
            style = style,
            modifier = Modifier.graphicsLayer { translationY = (1f - (reel.value - kotlin.math.floor(reel.value))) * height },
        )
    }
}

/**
 * One bar per day for the last week, today's on the right in full ink. A bar's height is the
 * day's lookups against the busiest day, and a day without any keeps a stub, so the week
 * reads as seven days.
 */
@Composable
private fun WeekBars(counts: List<Int>, today: LocalDate, modifier: Modifier = Modifier) {
    val hue = MaterialTheme.palette.sun.strong
    val motion = LocalDecorativeMotion.current
    val rise = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(700, delayMillis = 200, easing = FastOutSlowInEasing)) }
    val summary = counts.mapIndexed { index, count ->
        val day = today.minusDays((counts.lastIndex - index).toLong()).dayOfWeek
        "${day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $count"
    }.joinToString(", ")
    Canvas(modifier.size(64.dp, 44.dp).semantics { contentDescription = "Lookups: $summary" }) {
        val bar = 6.dp.toPx()
        val step = (size.width - bar) / (counts.size - 1)
        val most = counts.max().coerceAtLeast(1)
        counts.forEachIndexed { index, count ->
            val height = bar + (size.height - bar) * count / most * rise.value
            drawRoundRect(
                color = hue,
                topLeft = Offset(step * index, size.height - height),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2),
                alpha = if (index == counts.lastIndex) 1f else 0.4f,
            )
        }
    }
}

private fun copyToCache(context: Context, uri: Uri): String {
    val file = File(context.cacheDir, "scans/scan-${System.currentTimeMillis()}.jpg")
    file.parentFile?.mkdirs()
    val input = context.contentResolver.openInputStream(uri)
        ?: error("The selected image could not be read")
    input.use { source ->
        file.outputStream().use { sink -> source.copyTo(sink) }
    }
    return file.absolutePath
}
