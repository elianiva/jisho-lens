package com.elianiva.jisholens.ui.screens

import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.Radius
import androidx.compose.material.icons.rounded.CenterFocusWeak
import com.elianiva.jisholens.ui.components.InfoPill
import com.elianiva.jisholens.ui.components.SectionHeader
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.elianiva.jisholens.ui.components.TapStamps
import com.elianiva.jisholens.ui.components.rememberTilt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.domain.Lookup
import com.elianiva.jisholens.domain.calendarLabel
import com.elianiva.jisholens.domain.lookupStats
import com.elianiva.jisholens.lens.openAssistantSettings
import com.elianiva.jisholens.lens.rememberIsLensAssistant
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.MonoLabel
import com.elianiva.jisholens.ui.components.MonoStyle
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.WordPill
import com.elianiva.jisholens.ui.components.jellyIn
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun ScanHomeScreen(
    container: AppContainer,
    onScan: (String) -> Unit,
    onOpenDictionaries: () -> Unit,
    onOpenWord: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dictionaries by container.dictionaries.collectAsStateWithLifecycle()
    val hasDictionary = dictionaries.any { it.enabled }
    var cameraPath by remember { mutableStateOf<String?>(null) }
    val assistant = rememberIsLensAssistant()
    val known by container.settings.knownWords.collectAsStateWithLifecycle(initialValue = emptySet())
    val lookups by container.settings.lookups.collectAsStateWithLifecycle(initialValue = emptyList())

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
        knownCount = known.size,
        lookups = lookups,
        onOpenWord = onOpenWord,
    )
}

/**
 * The home screen: a bento of tiles. The screen lens leads, the known-word and lookup
 * counts sit under it, and the camera and gallery close the grid. Recent words follow.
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
    knownCount: Int = 0,
    lookups: List<Lookup> = emptyList(),
    onOpenWord: (String) -> Unit = {},
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val palette = MaterialTheme.palette
    // now changes on every recomposition, but the stats only change with the day.
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val stats = remember(lookups, date, zone) { lookupStats(lookups, now, zone) }
    val month = calendarLabel(date).first
    val recent = remember(lookups) { lookups.map { it.expression }.distinct().take(12) }
    val tilt = rememberTilt()
    TapStamps(modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = Space.screen, end = Space.screen, top = Space.xxxl, bottom = Space.xxxl),
        verticalArrangement = Arrangement.spacedBy(Space.cardGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Text("Jisho Lens", style = MaterialTheme.typography.headlineMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold))
            Text(
                "辞書",
                style = MaterialTheme.typography.labelMediumEmphasized.copy(localeList = JapaneseLocale),
                color = palette.berry.strong,
            )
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
                hue = palette.sky,
                onClick = if (assistant) null else onSetAssistant,
                modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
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
                InfoPill("Screen lens", Modifier.offset(x = -Space.sm), icon = Icons.Rounded.CenterFocusWeak, hue = palette.sky)
                Text(
                    text = if (assistant) "Ready" else "Set as assistant",
                    modifier = Modifier.padding(top = Space.md),
                    style = MaterialTheme.typography.headlineMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold),
                )
                Text(
                    text = if (assistant) "Call the assistant over any app" else "Takes the assistant gesture",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.cardGap)) {
            Tile(
                index = 1,
                hue = palette.lime,
                modifier = Modifier.weight(1f).heightIn(min = 148.dp),
                decoration = { TinyCalendar(month, tilt, Modifier.align(Alignment.TopEnd)) },
            ) {
                RollingNumber(knownCount, Modifier.padding(top = Space.xxl))
                Text("Known", style = MaterialTheme.typography.titleSmallEmphasized, color = palette.lime.strong)
            }
            Tile(
                index = 2,
                hue = palette.sun,
                modifier = Modifier.weight(1f).heightIn(min = 148.dp),
                decoration = { DayDots(stats.activeDays, Modifier.align(Alignment.BottomEnd).padding(bottom = Space.xs)) },
            ) {
                RollingNumber(stats.today, Modifier.padding(top = Space.xxl))
                Text("Today", style = MaterialTheme.typography.titleSmallEmphasized, color = palette.sun.strong)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.cardGap)) {
            ActionTile(3, "Camera", Icons.Rounded.CameraAlt, if (hasDictionary) onCamera else onOpenDictionaries, Modifier.weight(1f))
            ActionTile(4, "Gallery", Icons.Rounded.PhotoLibrary, if (hasDictionary) onGallery else onOpenDictionaries, Modifier.weight(1f))
        }
        if (recent.isNotEmpty()) {
            SectionHeader("Recent", Modifier.padding(top = Space.md), count = lookups.size)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                recent.forEachIndexed { index, word ->
                    WordPill(word, onClick = { onOpenWord(word) }, Modifier.jellyIn(word, appear = true, delayMillis = 260 + index * 45))
                }
            }
        }
    }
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
/** A white tile with a label and an icon: the camera and the gallery. */
@Composable
private fun ActionTile(index: Int, label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Tile(
        index = index,
        hue = null,
        onClick = onClick,
        modifier = modifier.heightIn(min = 108.dp),
        decoration = { Icon(icon, null, Modifier.align(Alignment.BottomEnd).size(26.dp)) },
    ) {
        Text(label, style = MaterialTheme.typography.titleSmallEmphasized)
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
    Row(modifier.clearAndSetSemantics { contentDescription = value.toString() }) {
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
 * This month on a small holographic sticker stuck on askew. Tilting the phone slides the
 * foil's rainbow and glint across it and shifts it a little, and its bottom corner curls up.
 * Pressing it lifts it off the page and straightens it, and letting go slaps it back down.
 */
@Composable
private fun TinyCalendar(month: String, tilt: State<Offset>, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val curl = lerp(card, MaterialTheme.colorScheme.onSurface, 0.14f)
    val tile = palette.lime.wash
    var pressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val lift by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) spring(dampingRatio = 0.7f, stiffness = 700f) else spring(dampingRatio = 0.35f, stiffness = 500f),
        label = "sticker-lift",
    )
    val foil = listOf(palette.berry, palette.sun, palette.lime, palette.mint, palette.sky, palette.lilac, palette.berry).map { it.strong }
    Column(
        modifier
            .graphicsLayer {
                rotationZ = 5f * (1f - lift) + tilt.value.x * 2f
                scaleX = 1f + 0.12f * lift
                scaleY = 1f + 0.12f * lift
                translationX = tilt.value.x * 3.dp.toPx()
                translationY = tilt.value.y * 2.dp.toPx() - lift * 3.dp.toPx()
                shadowElevation = lift * 10.dp.toPx()
                shape = RoundedCornerShape(Radius.sm)
            }
            .width(42.dp)
            // A touch only, with no action, so screen readers still read it as the date.
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        tryAwaitRelease()
                        pressed = false
                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    },
                )
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val shift = (tilt.value.x + tilt.value.y) * 0.5f + 0.2f
                // The rainbow foil, laid only over the sticker's own pixels.
                drawRect(
                    brush = Brush.linearGradient(
                        foil,
                        start = Offset(size.width * (shift - 1f), 0f),
                        end = Offset(size.width * (shift + 1.2f), size.height),
                    ),
                    alpha = 0.2f,
                    blendMode = BlendMode.SrcAtop,
                )
                // A soft glint that slides with the tilt.
                val glint = size.width * (0.25f + tilt.value.x * 0.9f)
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0f)),
                        // Across the streak, so it is a thin diagonal line of light.
                        start = Offset(glint - 7.dp.toPx(), 3.dp.toPx()),
                        end = Offset(glint + 7.dp.toPx(), -3.dp.toPx()),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
                // The bottom-right corner curls up off the page.
                val fold = minOf(10.dp.toPx(), size.height * 0.45f) * (1f - lift * 0.5f)
                val corner = Path().apply {
                    moveTo(size.width - fold, size.height)
                    lineTo(size.width, size.height - fold)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(corner, tile, blendMode = BlendMode.Src)
                val flap = Path().apply {
                    moveTo(size.width - fold, size.height)
                    lineTo(size.width, size.height - fold)
                    lineTo(size.width - fold * 0.92f, size.height - fold * 0.92f)
                    close()
                }
                drawPath(flap, curl)
            }
            .sheetCard(card, shape = RoundedCornerShape(Radius.sm)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The month only: the day's number would read as a second count beside Today's.
        Text(
            text = month,
            modifier = Modifier.fillMaxWidth().background(palette.lime.strong).padding(vertical = Space.xs),
            style = MonoStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            color = card,
        )
    }
}

/** One dot per day for the last five days, filled when a word was looked up that day. */
@Composable
private fun DayDots(days: List<Boolean>, modifier: Modifier = Modifier) {
    val hue = MaterialTheme.palette.sun.strong
    Row(
        modifier.semantics { contentDescription = "${days.count { it }} of the last ${days.size} days" },
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        days.forEach { on ->
            Box(Modifier.size(7.dp).clip(CircleShape).background(hue.copy(alpha = if (on) 1f else 0.3f)))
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
