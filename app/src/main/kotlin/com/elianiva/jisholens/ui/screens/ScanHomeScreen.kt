package com.elianiva.jisholens.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.domain.Lookup
import com.elianiva.jisholens.domain.calendarLabel
import com.elianiva.jisholens.domain.lookupStats
import com.elianiva.jisholens.screen.ScreenCaptureService
import com.elianiva.jisholens.screen.addLensTile
import com.elianiva.jisholens.screen.canAddLensTile
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.MonoLabel
import com.elianiva.jisholens.ui.components.MonoStyle
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.palette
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
    val sharing by ScreenCaptureService.active.collectAsStateWithLifecycle()
    var tileAdded by remember { mutableStateOf(false) }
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
        sharing = sharing,
        tileAdded = tileAdded,
        onAddTile = if (canAddLensTile) ({ context.addLensTile { tileAdded = it } }) else null,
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
    sharing: Boolean = false,
    tileAdded: Boolean = false,
    onAddTile: (() -> Unit)? = null,
    knownCount: Int = 0,
    lookups: List<Lookup> = emptyList(),
    onOpenWord: (String) -> Unit = {},
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val palette = MaterialTheme.palette
    val stats = remember(lookups, now, zone) { lookupStats(lookups, now, zone) }
    val date = remember(now, zone) { Instant.ofEpochMilli(now).atZone(zone).toLocalDate() }
    val (month, day) = calendarLabel(date)
    val recent = remember(lookups) { lookups.map { it.expression }.distinct().take(12) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Jisho Lens", style = MaterialTheme.typography.headlineSmallEmphasized.copy(fontWeight = FontWeight.ExtraBold))
            Text(
                "辞書",
                style = MaterialTheme.typography.labelMediumEmphasized.copy(localeList = JapaneseLocale),
                color = palette.berry.strong,
            )
            Spacer(Modifier.weight(1f))
            MonoLabel("$month // $day")
        }
        if (!hasDictionary) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.sun.wash)
                    .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Mascot(MascotMood.Sleepy)
                Text("No dictionary yet", Modifier.weight(1f), style = MaterialTheme.typography.titleSmallEmphasized)
                PillButton("Set up", onClick = onOpenDictionaries, ink = true)
            }
        }
        Tile(
            index = 0,
            hue = palette.sky,
            onClick = when {
                !hasDictionary -> onOpenDictionaries
                onAddTile != null && !tileAdded -> onAddTile
                else -> null
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
            decoration = {
                Mascot(
                    mood = when {
                        !hasDictionary -> MascotMood.Sleepy
                        sharing -> MascotMood.Happy
                        else -> MascotMood.Idle
                    },
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 18.dp).size(70.dp, 57.dp),
                )
            },
        ) {
            MonoLabel("Screen lens", color = palette.sky.strong)
            Text(
                text = when {
                    sharing -> "Sharing"
                    onAddTile != null && !tileAdded -> "Add the tile"
                    else -> "Ready"
                },
                modifier = Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.headlineMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold),
            )
            Text(
                text = when {
                    sharing -> "Shared until you lock"
                    onAddTile != null && !tileAdded -> "Puts Screen lens in Quick Settings"
                    onAddTile == null -> "Quick Settings › Edit › Screen lens"
                    else -> "Tap the tile over any app"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(
                index = 1,
                hue = palette.lime,
                modifier = Modifier.weight(1f).heightIn(min = 124.dp),
                decoration = { TinyCalendar(month, day, Modifier.align(Alignment.TopEnd)) },
            ) {
                CountUp(knownCount, palette.lime, Modifier.padding(top = 26.dp))
                Text("Known", style = MaterialTheme.typography.titleSmallEmphasized, color = palette.lime.strong)
            }
            Tile(
                index = 2,
                hue = palette.sun,
                modifier = Modifier.weight(1f).heightIn(min = 124.dp),
                decoration = { DayDots(stats.activeDays, Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp)) },
            ) {
                CountUp(stats.today, palette.sun, Modifier.padding(top = 26.dp))
                Text("Today", style = MaterialTheme.typography.titleSmallEmphasized, color = palette.sun.strong)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(3, "Camera", Icons.Rounded.CameraAlt, if (hasDictionary) onCamera else onOpenDictionaries, Modifier.weight(1f))
            ActionTile(4, "Gallery", Icons.Rounded.PhotoLibrary, if (hasDictionary) onGallery else onOpenDictionaries, Modifier.weight(1f))
        }
        if (recent.isNotEmpty()) {
            MonoLabel("Recent // ${lookups.size}", Modifier.padding(start = 4.dp, top = 14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recent.forEach { word ->
                    val source = remember { MutableInteractionSource() }
                    Text(
                        text = word,
                        modifier = Modifier
                            .pressScale(source)
                            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 50)
                            .clickable(interactionSource = source, indication = null, onClickLabel = "Look up $word") { onOpenWord(word) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleSmallEmphasized.copy(localeList = JapaneseLocale),
                    )
                }
            }
        }
    }
}

/** A bento tile. Tiles rise into place one after another when the screen opens. */
@Composable
private fun Tile(
    index: Int,
    hue: Hue?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    decoration: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalDecorativeMotion.current
    val enter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(50L * index)
        enter.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 300f))
    }
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .graphicsLayer {
                alpha = enter.value.coerceIn(0f, 1f)
                translationY = (1f - enter.value) * 24.dp.toPx()
            }
            .then(if (onClick != null) Modifier.pressScale(source, pressed = 0.97f) else Modifier)
            .then(
                if (hue == null) {
                    Modifier.sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 22)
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
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
        modifier = modifier.heightIn(min = 92.dp),
        decoration = { Icon(icon, null, Modifier.align(Alignment.BottomEnd).size(26.dp)) },
    ) {
        Text(label, style = MaterialTheme.typography.titleSmallEmphasized)
    }
}

/** A big number that counts up from zero when the screen opens, with a soft offset shadow in its hue. */
@Composable
private fun CountUp(value: Int, hue: Hue, modifier: Modifier = Modifier) {
    val motion = LocalDecorativeMotion.current
    val shown = remember { Animatable(if (motion) 0f else value.toFloat()) }
    LaunchedEffect(value) { shown.animateTo(value.toFloat(), tween(700, easing = FastOutSlowInEasing)) }
    val density = LocalDensity.current
    Text(
        text = "%,d".format(shown.value.roundToInt()),
        modifier = modifier.semantics { contentDescription = value.toString() },
        style = MaterialTheme.typography.displaySmallEmphasized.copy(
            fontWeight = FontWeight.ExtraBold,
            shadow = Shadow(
                color = hue.strong.copy(alpha = 0.22f),
                offset = with(density) { Offset(2.dp.toPx(), 2.dp.toPx()) },
            ),
        ),
    )
}

/** Today's date on a small tilted card, like a desk calendar. */
@Composable
private fun TinyCalendar(month: String, day: String, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    Column(
        modifier
            .graphicsLayer { rotationZ = 5f }
            .width(42.dp)
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 9),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = month,
            modifier = Modifier.fillMaxWidth().background(palette.lime.strong).padding(vertical = 2.dp),
            style = MonoStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        )
        Text(day, style = MaterialTheme.typography.titleMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold))
    }
}

/** One dot per day for the last five days, filled when a word was looked up that day. */
@Composable
private fun DayDots(days: List<Boolean>, modifier: Modifier = Modifier) {
    val hue = MaterialTheme.palette.sun.strong
    Row(
        modifier.semantics { contentDescription = "${days.count { it }} of the last ${days.size} days" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
