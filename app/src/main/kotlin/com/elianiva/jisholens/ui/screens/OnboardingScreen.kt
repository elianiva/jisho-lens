package com.elianiva.jisholens.ui.screens

import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.components.SectionHeader
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.MonoLabel
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.data.DictionaryCatalog
import com.elianiva.jisholens.data.DictionarySource
import com.elianiva.jisholens.data.ImportState
import com.elianiva.jisholens.ui.components.DictionarySourceList
import com.elianiva.jisholens.ui.components.DictionaryStarterCard
import com.elianiva.jisholens.ui.components.ImportProgressCard
import com.elianiva.jisholens.ui.components.ShapeBadge
import com.elianiva.jisholens.ui.components.rememberDictionaryDownloader
import com.elianiva.jisholens.ui.components.rememberDictionaryImporter
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OnboardingScreen(
    container: AppContainer,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val dictionaries by container.dictionaries.collectAsStateWithLifecycle()
    val importState by container.importController.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val importFile = rememberDictionaryImporter()
    val download = rememberDictionaryDownloader()

    LaunchedEffect(dictionaries, importState) {
        // Wait until an import session settles, so a starter set does not leave the
        // screen after its first dictionary while three more are still arriving.
        val settled = importState is ImportState.Done ||
            importState is ImportState.Cancelled ||
            importState is ImportState.Idle
        if (dictionaries.isNotEmpty() && settled) {
            container.settings.setOnboardingComplete(true)
            withContext(Dispatchers.Main.immediate) { onDone() }
        }
    }

    OnboardingContent(
        importState = importState,
        onImport = importFile,
        onDownload = download,
        onOpenPage = { source -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.pageUrl))) },
        onCancelImport = container.importController::requestCancel,
        onSkip = {
            scope.launch {
                container.settings.setOnboardingComplete(true)
                withContext(Dispatchers.Main.immediate) { onDone() }
            }
        },
    )
}

/**
 * First run. A new reader needs a working set: definitions, kanji, frequency, and pitch.
 * The starter card queues all four in one tap, and the grouped catalogue below it shows
 * every entry, its licence, and whether the app may fetch it or the reader must.
 */
@Composable
fun OnboardingContent(
    onImport: () -> Unit,
    onSkip: () -> Unit,
    importState: ImportState = ImportState.Idle,
    onDownload: (List<DictionarySource>) -> Unit = {},
    onOpenPage: (DictionarySource) -> Unit = {},
    onCancelImport: () -> Unit = {},
) {
    val busy = importState is ImportState.Downloading ||
        importState is ImportState.Copying ||
        importState is ImportState.Importing
    Box(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                // The label ends on the content keyline: it fills the button's minimum width,
                // ends there, and the button shifts out by its own end inset.
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.offset(x = Space.md),
                    contentPadding = PaddingValues(horizontal = Space.md),
                ) {
                    Text(
                        "Skip",
                        modifier = Modifier.widthIn(min = ButtonDefaults.MinWidth - Space.md * 2),
                        textAlign = TextAlign.End,
                    )
                }
            }
            Column(
                modifier = Modifier.padding(bottom = Space.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(132.dp).clip(CircleShape).background(MaterialTheme.palette.sky.wash),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    // Raised so the winter scarf's tail stays inside the circle.
                    Mascot(MascotMood.Happy, Modifier.offset(y = (-2).dp).size(96.dp, 78.dp))
                }
                Text(
                    text = "辞書",
                    modifier = Modifier.padding(top = Space.lg),
                    style = MaterialTheme.typography.labelLargeEmphasized.copy(localeList = JapaneseLocale),
                    color = MaterialTheme.palette.berry.strong,
                )
                Text(
                    text = "Read Japanese\non any screen",
                    modifier = Modifier.padding(top = Space.xs),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Start with a dictionary. Everything stays on this device.",
                    modifier = Modifier.padding(top = Space.md),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (busy) {
                ImportProgressCard(
                    state = importState,
                    onCancel = onCancelImport,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                DictionaryStarterCard(onDownload = { onDownload(DictionaryCatalog.starterSet) })
                TextButton(onClick = onImport, modifier = Modifier.padding(top = Space.xs)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(Sizes.icon))
                    Spacer(Modifier.width(Space.iconGap))
                    Text("Import dictionary")
                }
            }
            // The catalogue stays under the progress card, so the screen keeps its shape while
            // the starter set arrives.
            SectionHeader("Or choose your own", Modifier.padding(top = Space.lg, bottom = Space.xs))
            DictionarySourceList(onDownload = onDownload, onOpenPage = onOpenPage, enabled = !busy)
        }
    }
}
