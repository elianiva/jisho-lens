package com.elianiva.jisholens.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.data.DictionaryCatalog
import com.elianiva.jisholens.data.DictionarySource
import com.elianiva.jisholens.data.ImportState
import com.elianiva.jisholens.ui.components.BigCatHeader
import com.elianiva.jisholens.ui.components.DictionarySourceList
import com.elianiva.jisholens.ui.components.DictionaryStarterCard
import com.elianiva.jisholens.ui.components.ImportProgressCard
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.SectionHeader
import com.elianiva.jisholens.ui.components.StatusField
import com.elianiva.jisholens.ui.components.openLink
import com.elianiva.jisholens.ui.components.rememberDictionaryDownloader
import com.elianiva.jisholens.ui.components.rememberDictionaryImporter
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OnboardingScreen(
    container: AppContainer,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val dictionaries = container.dictionaries.collectAsStateWithLifecycle().value.orEmpty()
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
        onOpenPage = { source -> context.openLink(source.pageUrl) },
        onCancelImport = container.importController::requestCancel,
        onSkip = {
            scope.launch {
                container.settings.setOnboardingComplete(true)
                withContext(Dispatchers.Main.immediate) { onSkip() }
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
    val busy = importState.running
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            BigCatHeader(MascotMood.Happy, onSkip)
            Column(
                modifier = Modifier.offset(y = -Space.md).padding(horizontal = Space.screen).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Read Japanese\non any screen",
                    modifier = Modifier.padding(bottom = Space.xxl),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    textAlign = TextAlign.Center,
                )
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
        StatusField()
    }
}
