package com.elianiva.jisholens.ui.screens

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordMemory
import com.elianiva.jisholens.domain.lookupsPerDay
import com.elianiva.jisholens.domain.recallQueue
import com.elianiva.jisholens.domain.recurringWords
import com.elianiva.jisholens.lens.rememberIsLensAssistant
import com.elianiva.jisholens.ui.components.CandyGlyph
import com.elianiva.jisholens.ui.components.CandyIcon
import com.elianiva.jisholens.ui.components.FieldHeader
import com.elianiva.jisholens.ui.components.LocalBarInset
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.NewWordRow
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.RecallCard
import com.elianiva.jisholens.ui.components.RisingCat
import com.elianiva.jisholens.ui.components.SectionHeader
import com.elianiva.jisholens.ui.components.StatusField
import com.elianiva.jisholens.ui.components.TapStamps
import com.elianiva.jisholens.ui.components.UnitBackdrop
import com.elianiva.jisholens.ui.components.WordPill
import com.elianiva.jisholens.ui.components.WordRow
import com.elianiva.jisholens.ui.components.jellyIn
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.components.rememberTilt
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ScanHomeScreen(
    container: AppContainer,
    onScan: (String) -> Unit,
    onOpenDictionaries: () -> Unit,
    onSetUpLens: () -> Unit,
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
                val path = try {
                    withContext(Dispatchers.IO) { copyToCache(context, uri) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // A cloud photo fails this way while the phone is offline.
                    Toast.makeText(context, "Can't open this photo", Toast.LENGTH_SHORT).show()
                    return@launch
                }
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
        onSetUpLens = onSetUpLens,
        known = known,
        words = words,
        onRecall = { word, remembered -> container.scope.launch { container.history.recall(word, remembered) } },
        onOpenWord = onOpenWord,
        common = common,
        onKnown = { word -> container.scope.launch { container.settings.setKnown(word, true) } },
    )
}

/**
 * The home screen: the cat rises out of the sheet, and the ways to read something lead under
 * it. A word to recall, the counts, and the words that keep coming up follow, so what was
 * looked up comes back.
 */
@Composable
fun ScanHomeContent(
    hasDictionary: Boolean,
    onOpenDictionaries: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    modifier: Modifier = Modifier,
    assistant: Boolean = false,
    onSetUpLens: () -> Unit = {},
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
    TapStamps(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            FieldHeader {
                UnitBackdrop(Modifier.matchParentSize())
                Spacer(Modifier.statusBarsPadding().height(218.dp))
                RisingCat(
                    width = 236.dp,
                    mood = when {
                        !hasDictionary -> MascotMood.Sleepy
                        !assistant -> MascotMood.Oops
                        queue.isEmpty() && known.isNotEmpty() -> MascotMood.Happy
                        else -> MascotMood.Idle
                    },
                    modifier = Modifier.graphicsLayer { translationX = -tilt.value.x * 5.dp.toPx() },
                )
            }
            Column(
                // The lip of the sheet above is part of the first gap.
                Modifier
                    .offset(y = Space.lg - Radius.xl)
                    .padding(start = Space.screen, end = Space.screen, bottom = Space.lg + LocalBarInset.current),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                // The assistant is the second step, so it waits until a dictionary is in.
                if (hasDictionary && !assistant) {
                    LensOffTile(onTry = onSetUpLens)
                } else {
                    LensTile(
                        label = if (hasDictionary) "Screen lens" else null,
                        state = if (hasDictionary) "Ready" else "No dictionary yet",
                        onClick = if (hasDictionary) null else onOpenDictionaries,
                        glyph = if (hasDictionary) CandyGlyph.Lookup else CandyGlyph.Read,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    ActionTile(1, "Camera", CandyGlyph.Camera, if (hasDictionary) onCamera else onOpenDictionaries, Modifier.weight(1f))
                    ActionTile(2, "Gallery", CandyGlyph.Gallery, if (hasDictionary) onGallery else onOpenDictionaries, Modifier.weight(1f))
                }
                RecallCard(queue, onAnswer = onRecall, onOpenWord = onOpenWord)
                Row(Modifier.padding(top = Space.sm).height(212.dp), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    CandyJar(known.size, Modifier.weight(1f).fillMaxHeight())
                    Tile(index = 4, color = palette.sun.wash, modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Column(Modifier.fillMaxSize().padding(horizontal = Space.lg)) {
                            RollingNumber(week.last())
                            Text("Today", style = MaterialTheme.typography.titleSmallEmphasized)
                            WeekBars(week, date, Modifier.weight(1f).fillMaxWidth().padding(top = Space.lg, bottom = Space.sm))
                        }
                    }
                }
                if (recurring.isNotEmpty()) {
                    SectionHeader("Keeps coming up", Modifier.padding(start = Space.sm, top = Space.lg))
                    recurring.forEach { word ->
                        key(word.key) {
                            WordRow(word.expression, word.reading, word.gloss, onClick = { onOpenWord(word.expression) }) {
                                Text(
                                    text = "×${word.times.size}",
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(palette.berry.wash)
                                        .padding(horizontal = Space.md, vertical = Space.xs)
                                        .semantics { contentDescription = "Looked up ${word.times.size} times" },
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                )
                            }
                        }
                    }
                }
                // Until words come up twice, common ones fill their place.
                if (recurring.isEmpty() && common.isNotEmpty()) {
                    SectionHeader("Common words", Modifier.padding(start = Space.sm, top = Space.lg))
                    common.take(5).forEach { entry ->
                        key(entry.expression) { NewWordRow(entry, onOpen = onOpenWord, onKnown = onKnown) }
                    }
                }
                if (recent.isNotEmpty()) {
                    SectionHeader("Recent", Modifier.padding(start = Space.sm, top = Space.lg))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        recent.forEachIndexed { index, word ->
                            WordPill(word, onClick = { onOpenWord(word) }, Modifier.jellyIn(word, appear = true, delayMillis = 260 + index * 45))
                        }
                    }
                }
            }
        }
        StatusField()
    }
}

/**
 * A tile. Tiles drop into place one after another when the screen opens, like stickers pressed
 * onto the page: each falls a little large and askew, then settles flat.
 */
@Composable
private fun Tile(
    index: Int,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val motion = LocalDecorativeMotion.current
    val enter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(50L * index)
        enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 280f))
    }
    val source = remember { MutableInteractionSource() }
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
            .clip(RoundedCornerShape(Radius.lg))
            .background(color)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = Space.lg),
    ) { content() }
}

/** Takes the place of [LensTile] while another app is the assistant, with a sentence to try the lens on. */
@Composable
private fun LensOffTile(onTry: () -> Unit) {
    Tile(index = 0, color = MaterialTheme.palette.berry.wash, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Text(
                "The lens is off",
                Modifier.padding(horizontal = Space.sm),
                style = MaterialTheme.typography.headlineMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold),
            )
            Text(
                "友達とラーメンを食べた。",
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = Space.lg, vertical = Space.md),
                style = MaterialTheme.typography.titleMediumEmphasized.headword,
            )
            PillButton("Try it", onClick = onTry, modifier = Modifier.fillMaxWidth(), main = true)
        }
    }
}

/** The lemon tile that leads the page: that a dictionary is missing, or that the lens is ready. Its badge rocks now and then. */
@Composable
private fun LensTile(label: String?, state: String, onClick: (() -> Unit)?, glyph: CandyGlyph) {
    val palette = MaterialTheme.palette
    val rock = if (LocalDecorativeMotion.current) {
        rememberInfiniteTransition(label = "lens").animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                keyframes {
                    durationMillis = 5000
                    0f at 3800
                    10f at 4100
                    -8f at 4400
                    4f at 4700
                },
            ),
            label = "lens-rock",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    Tile(index = 0, color = palette.lemon, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalContentColor provides palette.onCandy) {
            Row(
                Modifier.heightIn(min = 68.dp).padding(start = Space.xxl, end = Space.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Column(Modifier.weight(1f)) {
                    if (label != null) Text(label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        state,
                        style = if (label != null) {
                            MaterialTheme.typography.headlineMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold)
                        } else {
                            MaterialTheme.typography.titleLargeEmphasized
                        },
                    )
                }
                Box(
                    Modifier.size(60.dp).graphicsLayer { rotationZ = rock.value }.clip(CircleShape).background(palette.rose),
                    contentAlignment = Alignment.Center,
                ) { CandyIcon(glyph, size = 30.dp, tint = palette.onRose) }
            }
        }
    }
}

/** A tile with an icon and a label: the camera and the gallery. */
@Composable
private fun ActionTile(index: Int, label: String, glyph: CandyGlyph, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Tile(index = index, color = MaterialTheme.colorScheme.surfaceContainerLow, onClick = onClick, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md, Alignment.CenterHorizontally),
        ) {
            CandyIcon(glyph)
            Text(label, style = MaterialTheme.typography.titleSmallEmphasized)
        }
    }
}

/**
 * The known words as a jar of candies, one candy a word until the jar is full. The candies pour
 * in when the screen opens, a word that becomes known drops one more, and a tap shakes the jar.
 */
@Composable
private fun CandyJar(known: Int, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    val candies = listOf(palette.pink, palette.lemon, palette.soda, palette.melon)
    val motion = LocalDecorativeMotion.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pour = remember { Animatable(if (motion) 0f else 1f) }
    val drop = remember { Animatable(1f) }
    val shake = remember { Animatable(0f) }
    val before = remember { intArrayOf(known) }
    LaunchedEffect(Unit) { pour.animateTo(1f, tween(1300, delayMillis = 250, easing = LinearEasing)) }
    LaunchedEffect(known) {
        val more = known > before[0]
        before[0] = known
        if (!more || !motion) return@LaunchedEffect
        launch {
            drop.snapTo(0f)
            drop.animateTo(1f, tween(750, easing = LinearEasing))
        }
        delay(410)
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        shake.snapTo(1f)
        shake.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 300f))
    }
    val source = remember { MutableInteractionSource() }
    Column(
        modifier
            .clickable(interactionSource = source, indication = null, enabled = motion, onClickLabel = "Shake the jar") {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                scope.launch {
                    shake.snapTo(1f)
                    shake.animateTo(0f, spring(dampingRatio = 0.2f, stiffness = 340f))
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The cap, which lifts while the candies jump.
        Box(
            Modifier
                .graphicsLayer {
                    translationY = -5.dp.toPx() * shake.value.coerceAtLeast(0f)
                    rotationZ = -3f * shake.value
                }
                .fillMaxWidth(0.7f)
                .height(20.dp)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = Space.xs, bottomEnd = Space.xs))
                .background(palette.pink),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(Radius.xl))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .drawBehind {
                    val r = 12.5.dp.toPx()
                    val step = 26.dp.toPx()
                    val row = 22.5.dp.toPx()
                    val wide = (size.width / step).toInt().coerceAtLeast(2)
                    // Rows of [wide] and one less take turns, each row in the gaps of the one below.
                    val room = JAR_ROWS / 2 * (2 * wide - 1)
                    val shown = minOf(known, room)
                    var level = 0
                    var place = 0
                    for (index in 0 until shown) {
                        val across = if (level % 2 == 0) wide - 1 else wide
                        val x = size.width / 2 + (place - (across - 1) / 2f) * step
                        val y = size.height - r - 3.dp.toPx() - level * row
                        val poured = ((pour.value * (shown + 14) - index) / 14f).coerceIn(0f, 1f)
                        val t = if (index == shown - 1) minOf(poured, drop.value) else poured
                        val jump = 7.dp.toPx() * kotlin.math.abs(shake.value) * (0.4f + 0.6f * ((index * 7) % 5) / 4f)
                        if (t > 0f) drawCircle(candies[CANDY_MIX[index % CANDY_MIX.length] - '0'], r, Offset(x, y - size.height * fall(t) - jump))
                        if (++place == across) {
                            place = 0
                            level++
                        }
                    }
                }
                .padding(horizontal = Space.lg, vertical = Space.md),
        ) {
            Column {
                RollingNumber(known)
                Text("Known", style = MaterialTheme.typography.titleSmallEmphasized)
            }
        }
    }
}

/** How high above its rest a falling candy is, from 1 to 0 over [t]: it falls, bounces once, and lands. */
private fun fall(t: Float): Float = when {
    t < 0.55f -> 1f - (t / 0.55f) * (t / 0.55f)
    t < 0.9f -> ((t - 0.55f) / 0.35f).let { 0.24f * it * (1f - it) }
    else -> 0f
}

private const val JAR_ROWS = 4

/** The order of the candies in the jar, mixed so that no two neighbours match often. */
private const val CANDY_MIX = "0123103021320012310213"

/**
 * A big number on slot-machine reels. Each digit spins up from zero when the screen opens,
 * the ones place longest, and lands with a small overshoot. A later change rolls forward
 * from the old number.
 */
@Composable
private fun RollingNumber(value: Int, modifier: Modifier = Modifier) {
    val motion = LocalDecorativeMotion.current
    val style = MaterialTheme.typography.displaySmallEmphasized.copy(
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
 * One bar per day for the last week, today's on the right in pink. A bar's height is the
 * day's lookups against the busiest day, and a day without any keeps a stub, so the week
 * reads as seven days.
 */
@Composable
private fun WeekBars(counts: List<Int>, today: LocalDate, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    val motion = LocalDecorativeMotion.current
    val rise = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(700, delayMillis = 200, easing = FastOutSlowInEasing)) }
    val summary = counts.mapIndexed { index, count ->
        val day = today.minusDays((counts.lastIndex - index).toLong()).dayOfWeek
        "${day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $count"
    }.joinToString(", ")
    Canvas(modifier.semantics { contentDescription = "Lookups: $summary" }) {
        val bar = 12.dp.toPx()
        val step = (size.width - bar) / (counts.size - 1)
        val most = counts.max().coerceAtLeast(1)
        counts.forEachIndexed { index, count ->
            val height = bar + (size.height - bar) * count / most * rise.value
            drawRoundRect(
                color = if (index == counts.lastIndex) palette.pink else palette.lemon,
                topLeft = Offset(step * index, size.height - height),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2),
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
