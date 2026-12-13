package com.elianiva.jisholens.ui.screens

import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Sizes
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.TouchApp
import com.elianiva.jisholens.ui.components.InfoPill
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.ui.components.CandidatePills
import com.elianiva.jisholens.ui.components.EntryCard
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.MonoLabel
import com.elianiva.jisholens.ui.components.SoftCircleButton
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.theme.palette
import com.elianiva.jisholens.ui.components.fitOrigin
import com.elianiva.jisholens.ui.components.fitScale
import com.elianiva.jisholens.ui.components.rememberTextSpeaker
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    container: AppContainer,
    imagePath: String,
    onBack: () -> Unit,
    onOpenKanji: ((Char) -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModel: ScanViewModel = viewModel(
        key = imagePath,
        factory = viewModelFactory {
            initializer {
                ScanViewModel(context.applicationContext, container.repository, container.notes, container.settings, container.ocr, imagePath)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notes by viewModel.savedNotes.collectAsStateWithLifecycle()
    val speaker = rememberTextSpeaker()
    ScanContent(
        state = state,
        loadMedia = container.repository::media,
        onTap = viewModel::onTap,
        onSelectWord = viewModel::selectWord,
        onQuery = viewModel::searchLink,
        onBack = onBack,
        notes = notes,
        onSaveNote = viewModel::saveNote,
        onOpenKanji = onOpenKanji,
        onSpeak = speaker?.let { voice -> { word: String -> voice.speak(word) } },
    )
}

/** The picture with its recognised lines, and a sheet of words and entries that rides over it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanContent(
    state: ScanUiState,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onTap: (imageX: Float, imageY: Float) -> Unit,
    onSelectWord: (Int) -> Unit,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    notes: Map<String, String> = emptyMap(),
    onSaveNote: ((String, String) -> Unit)? = null,
    onOpenKanji: ((Char) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
) {
    val scaffoldState = rememberBottomSheetScaffoldState()
    val scope = rememberCoroutineScope()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    // The page is wrapped once per scan, not on every frame of a pinch.
    val image = remember(state.bitmap) { state.bitmap?.asImageBitmap() }

    LaunchedEffect(state.bitmap) {
        zoom = 1f
        pan = Offset.Zero
    }
    LaunchedEffect(state.entries) {
        if (state.entries.isNotEmpty()) scaffoldState.bottomSheetState.expand()
    }

    BackHandler {
        if (scaffoldState.bottomSheetState.currentValue == SheetValue.Expanded) {
            scope.launch { scaffoldState.bottomSheetState.partialExpand() }
        } else {
            onBack()
        }
    }

    BottomSheetScaffold(
        modifier = modifier,
        scaffoldState = scaffoldState,
        sheetPeekHeight = 132.dp,
        containerColor = Color.Black,
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        sheetShape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
        sheetContent = {
            ScanSheet(
                state = state,
                loadMedia = loadMedia,
                onSelectWord = onSelectWord,
                onQuery = onQuery,
                notes = notes,
                onSaveNote = onSaveNote,
                onOpenKanji = onOpenKanji,
                onSpeak = onSpeak,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).background(Color.Black),
        ) {
            val sky = MaterialTheme.palette.sky.strong
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(state.bitmap) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            zoom = (zoom * zoomChange).coerceIn(1f, 5f)
                            pan += panChange
                        }
                    }
                    .pointerInput(state.bitmap, canvasSize) {
                        detectTapGestures { tap ->
                            val bitmap = state.bitmap ?: return@detectTapGestures
                            val base = fitScale(canvasSize, bitmap.width, bitmap.height)
                            val origin = fitOrigin(canvasSize, bitmap.width, bitmap.height, base)
                            val total = base * zoom
                            onTap(
                                (tap.x - origin.x - pan.x) / total,
                                (tap.y - origin.y - pan.y) / total,
                            )
                        }
                    },
            ) {
                val bitmap = state.bitmap ?: return@Canvas
                val page = image ?: return@Canvas
                val base = fitScale(canvasSize, bitmap.width, bitmap.height)
                val origin = fitOrigin(canvasSize, bitmap.width, bitmap.height, base)
                val total = base * zoom
                withTransform({
                    translate(origin.x + pan.x, origin.y + pan.y)
                    scale(scaleX = total, scaleY = total, pivot = Offset.Zero)
                }) {
                    drawImage(page, topLeft = Offset.Zero)
                    drawRect(
                        color = Color.Black.copy(alpha = 0.4f),
                        size = Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
                    )
                    state.lines.forEachIndexed { index, line ->
                        val selected = index == state.selectedLine
                        drawRoundRect(
                            color = if (selected) sky.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.22f),
                            topLeft = Offset(line.rect.left - 4f, line.rect.top - 4f),
                            size = Size(line.rect.width().toFloat() + 8f, line.rect.height().toFloat() + 8f),
                            cornerRadius = CornerRadius(8f),
                        )
                    }
                }
            }

            val status = when {
                state.loading -> MascotMood.Looking to "Reading the picture"
                state.error != null -> MascotMood.Oops to state.error
                state.lines.isEmpty() -> MascotMood.Sleepy to "No Japanese text here. Try another picture."
                else -> null
            }
            if (status != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(Space.xxl)
                        .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(Radius.md))
                        .padding(start = Space.md, end = Space.lg, top = Space.md, bottom = Space.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Mascot(status.first)
                    Text(status.second, style = MaterialTheme.typography.titleSmallEmphasized)
                }
            }

            Box(
                Modifier
                    .statusBarsPadding()
                    .padding(Space.screen)
                    .size(Sizes.touch)
                    .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f), shape = CircleShape),
            ) {
                SoftCircleButton(onClick = onBack, contentDescription = "Back", container = Color.Transparent) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                }
            }
        }
    }
}

@Composable
private fun ScanSheet(
    state: ScanUiState,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onSelectWord: (Int) -> Unit,
    onQuery: (String) -> Unit,
    notes: Map<String, String>,
    onSaveNote: ((String, String) -> Unit)?,
    onOpenKanji: ((Char) -> Unit)?,
    onSpeak: ((String) -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm)) {
        if (state.words.isEmpty()) {
            Row(
                modifier = Modifier.padding(vertical = Space.sm),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                InfoPill("Tap a line", icon = Icons.Rounded.TouchApp, hue = MaterialTheme.palette.sky)
                InfoPill(if (state.lines.size == 1) "1 line" else "${state.lines.size} lines", icon = Icons.AutoMirrored.Rounded.Notes)
            }
        } else {
            CandidatePills(
                candidates = state.words,
                selected = state.selectedWord,
                onSelect = onSelectWord,
                endPadding = 0.dp,
            )
        }

        if (state.entries.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                contentPadding = PaddingValues(vertical = Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                items(state.entries, key = { "${it.termId}:${it.dictionaryId}" }) { entry ->
                    EntryCard(
                        entry = entry,
                        loadMedia = loadMedia,
                        onQuery = onQuery,
                        onKanji = onOpenKanji,
                        note = notes[entry.expression].orEmpty(),
                        onSaveNote = onSaveNote?.let { save -> { value -> save(entry.expression, value) } },
                        onSpeak = onSpeak?.let { speak -> { speak(entry.expression) } },
                    )
                }
            }
        } else if (state.words.isNotEmpty() && state.selectedWord >= 0) {
            Row(
                modifier = Modifier.padding(top = Space.lg, bottom = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Mascot(MascotMood.Sleepy)
                Text("No entry for this word", style = MaterialTheme.typography.titleSmallEmphasized)
            }
        }
    }
}


