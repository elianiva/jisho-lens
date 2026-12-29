package com.elianiva.jisholens.lens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.ui.components.rememberTextSpeaker
import com.elianiva.jisholens.ui.theme.ScanColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** The lens on the live camera: point it at Japanese, and tap a word. */
@Composable
fun LiveLensScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val screen = LocalView.current
    val scope = rememberCoroutineScope()
    val back by rememberUpdatedState(onBack)
    val reader = remember { LiveReader(container.ocr, scope) }
    val presenter = remember {
        LensPresenter(container.repository, container.settings, container.notes, container.history, LensPageReader(container.ocr), onDismiss = { back() })
    }
    DisposableEffect(Unit) {
        // Reading a card takes no touch, so the screen would turn off over it.
        screen.keepScreenOn = true
        onDispose {
            screen.keepScreenOn = false
            presenter.close()
        }
    }
    val state by presenter.state.collectAsStateWithLifecycle()
    val frame = reader.frame.collectAsStateWithLifecycle()
    var page by remember { mutableStateOf<LivePage?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(context.mayUseCamera()) }
    val speaker = rememberTextSpeaker()
    val activity = LocalActivity.current
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        refused = !granted
        if (!granted) presenter.unavailable(LensMessage.CameraOff)
    }

    LaunchedEffect(Unit) {
        container.warmUpLens()
        if (!allowed) ask.launch(Manifest.permission.CAMERA)
    }
    // Back from Android's settings, where the reader can have allowed it.
    LifecycleResumeEffect(Unit) {
        allowed = context.mayUseCamera()
        onPauseOrDispose {}
    }
    LaunchedEffect(allowed, owner) {
        presenter.available()
        if (!allowed) return@LaunchedEffect
        try {
            runCamera(context, owner, screen.display.rotation, reader) { camera = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("JishoLens", "The camera did not start", error)
            presenter.unavailable(LensMessage.NoCamera)
        } finally {
            camera = null
            torch = false
        }
    }
    LaunchedEffect(Unit) {
        reader.text.filterNotNull().collect { text ->
            presenter.prepareLive(text.lines)
            // A lookup names its line by position, so new lines wait for it to end.
            while (presenter.state.value.lookingUp) presenter.state.first { !it.lookingUp }
            val old = page
            val now = frame.value
            val from = old?.let { now?.place(it) }
            val to = now?.place(text.page)
            val move = if (old === text.page) Homography.Identity else if (from != null && to != null) to.inverse() * from else null
            page = text.page
            reader.shown = text.page
            presenter.showLive(text.lines, text.boxes, move)
        }
    }
    LaunchedEffect(state.expanded) { reader.paused = state.expanded }

    LiveLensContent(
        state = state,
        page = page,
        frame = frame::value,
        loadMedia = container.repository::media,
        lookUp = container.repository::linked,
        onTap = presenter::onTap,
        onScrub = presenter::onScrub,
        onScrubEnd = presenter::onScrubEnd,
        onSelectCandidate = presenter::selectCandidate,
        onExpand = presenter::expand,
        onCollapse = presenter::collapse,
        onClearSelection = presenter::clearSelection,
        onCopy = context::copyText,
        onClose = onBack,
        onSaveNote = presenter::saveNote,
        onSpeak = speaker?.let { voice -> { word: String -> voice.speak(word) } },
        onToggleStudy = presenter::toggleStudy,
        onAllow = {
            // Android stops showing its dialog after two refusals.
            val asks = activity == null || ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            if (refused && !asks) context.openAppSettings() else ask.launch(Manifest.permission.CAMERA)
        },
        torch = torch.takeIf { camera?.cameraInfo?.hasFlashUnit() == true },
        onToggleTorch = {
            torch = !torch
            camera?.cameraControl?.enableTorch(torch)
        },
        onZoom = { change ->
            camera?.let { it.cameraInfo.zoomState.value?.let { zoom ->
                it.cameraControl.setZoomRatio((zoom.zoomRatio * change).coerceIn(zoom.minZoomRatio, zoom.maxZoomRatio))
            } }
        },
        onSize = { reader.view = it },
    )
}

/** The newest camera [frame], with the marks of [page] on it wherever its text is by now. */
@Composable
internal fun LiveLensContent(
    state: LensUiState,
    page: LivePage?,
    // Read while drawing, so a new frame redraws the screen without recomposing it.
    frame: () -> LiveFrame?,
    loadMedia: suspend (Long, String) -> ByteArray?,
    lookUp: suspend (String) -> List<Entry>,
    onTap: (Float, Float) -> Unit,
    onScrub: (Float, Float) -> Unit,
    onScrubEnd: () -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClearSelection: () -> Unit,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
    onSaveNote: (String, String) -> Unit,
    onSpeak: ((String) -> Unit)?,
    onToggleStudy: () -> Unit,
    onAllow: () -> Unit,
    torch: Boolean?,
    onToggleTorch: () -> Unit,
    onZoom: (Float) -> Unit,
    onSize: (IntSize) -> Unit,
) = ScanColors {
    val edges = remember { LensEdges() }
    LensFrame(
        state = state,
        edges = edges,
        hint = if (state.lines.isEmpty() && !state.reading) "Point at Japanese text" else "Tap or slide over a word",
        loadMedia = loadMedia,
        lookUp = lookUp,
        onSelectCandidate = onSelectCandidate,
        onExpand = onExpand,
        onCollapse = onCollapse,
        onClearSelection = onClearSelection,
        onCopy = onCopy,
        onClose = onClose,
        onSaveNote = onSaveNote,
        onSpeak = onSpeak,
        onToggleStudy = onToggleStudy,
        onAllow = onAllow,
        torch = torch,
        onToggleTorch = onToggleTorch,
        modifier = Modifier.pinch(onZoom),
    ) {
        Canvas(Modifier.fillMaxSize().onSizeChanged(onSize)) {
            drawRect(Color.Black)
            val shown = frame() ?: return@Canvas
            val scale = shown.fillScale(size.width, size.height)
            val width = ceil(shown.width * scale).toInt()
            val height = ceil(shown.height * scale).toInt()
            drawImage(
                shown.image,
                srcSize = IntSize(shown.width, shown.height),
                dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
                dstSize = IntSize(width, height),
                filterQuality = FilterQuality.Low,
            )
        }
        Box(Modifier.fillMaxSize().drawBehind { drawRect(VeilBrush, alpha = 0.5f) })
        if (page != null) {
            HighlightLayer(
                state = state,
                place = { canvas ->
                    frame()?.let { shown ->
                        val scale = shown.fillScale(canvas.width.toFloat(), canvas.height.toFloat())
                        val left = (canvas.width - shown.width * scale) / 2.0
                        val top = (canvas.height - shown.height * scale) / 2.0
                        shown.place(page)?.let { Homography.scaled(scale.toDouble(), left, top) * it }
                    }
                },
                frozen = page.image,
                onTap = onTap,
                onScrub = onScrub,
                onScrubEnd = onScrubEnd,
                sheetTop = { edges.cardTop },
                topBarBottom = { edges.topBarBottom },
            )
        }
    }
}

/** The scale at which the frame covers a view of [width] by [height]. */
private fun LiveFrame.fillScale(width: Float, height: Float) = max(width / this.width, height / this.height)

/** Two fingers zoom. They are taken before the page sees them, so a pinch never selects a word. */
private fun Modifier.pinch(onZoom: (Float) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } > 1) {
                onZoom(event.calculateZoom())
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

private fun Context.mayUseCamera() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

private fun Context.copyText(text: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Jisho Lens", text))
}
