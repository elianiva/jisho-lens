package com.elianiva.jisholens.lens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.components.Mascot
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.MonoStyle
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.SoftCircleButton
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.components.LocalCardLift
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.palette

/** Round buttons and the meta pill. A hairline and a shadow keep them apart from a white page. */
@Composable
internal fun LensTopBar(
    state: LensUiState,
    insets: WindowInsets,
    onToggleStudy: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MaterialTheme.palette
    val card = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassButton(onClick = onClose, description = "Close the lens", container = card) {
            Icon(Icons.Rounded.Close, null, Modifier.size(20.dp))
        }
        GlassButton(
            onClick = onToggleStudy,
            description = if (state.study) "Hide furigana and unknown words" else "Show furigana and unknown words",
            container = if (state.study) palette.lilac.wash else card,
            tint = if (state.study) palette.lilac.strong else MaterialTheme.colorScheme.onSurface,
        ) {
            Text("読", style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale))
        }
        Spacer(Modifier.weight(1f))
        MetaPill(state, card)
    }
}

/** `LENS // 3 LINES`, or in study mode `LENS // 12 WORDS · 4 KNOWN` with the count in lime. */
@Composable
private fun MetaPill(state: LensUiState, container: Color) {
    val palette = MaterialTheme.palette
    // The count walks every word on the page, so it runs again only when the words change.
    val coverage = remember(state.lineWords, state.knownWords) { state.coverage }
    val text = buildAnnotatedString {
        append("LENS // ")
        when {
            state.scanning || state.reading -> append("READING")
            state.study && coverage.total > 0 -> {
                append("${coverage.total} WORDS · ")
                withStyle(SpanStyle(color = palette.lime.strong)) { append("${coverage.known} KNOWN") }
            }
            else -> append("${state.lines.size} ${if (state.lines.size == 1) "LINE" else "LINES"}")
        }
    }
    Text(
        text = text,
        modifier = Modifier
            .sheetCard(container, radius = 50, outline = lensOutline(), lift = LocalCardLift.current)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        style = MonoStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

@Composable
private fun GlassButton(
    onClick: () -> Unit,
    description: String,
    container: Color,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    Box(Modifier.size(48.dp).sheetCard(container, radius = 50, outline = lensOutline(), lift = LocalCardLift.current), contentAlignment = Alignment.Center) {
        SoftCircleButton(
            onClick = onClick,
            contentDescription = description,
            tint = tint,
            container = Color.Transparent,
            content = content,
        )
    }
}

/** The hairline that, with the shadow, outlines chrome over another app's page. */
@Composable
private fun lensOutline(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)


/** A small card with the cat for short states: reading, looking up, and the tap hint. */
@Composable
internal fun StatusPill(text: String, mood: MascotMood) {
    Row(
        modifier = Modifier
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 50, outline = lensOutline(), lift = LocalCardLift.current)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 14.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Mascot(mood, Modifier.size(40.dp, 33.dp))
        Text(text, style = MaterialTheme.typography.titleSmallEmphasized)
    }
}

@Composable
internal fun NoEntryCard(
    surface: String,
    onCopy: (String) -> Unit,
    onClearSelection: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, lift = LocalCardLift.current)
            .padding(start = 24.dp, top = 20.dp, end = 20.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mascot(MascotMood.Sleepy)
            Column(Modifier.weight(1f)) {
                Text("No entry here", style = MaterialTheme.typography.titleMediumEmphasized)
                if (surface.isNotBlank()) {
                    Text(
                        text = surface,
                        style = MaterialTheme.typography.bodyMedium.copy(localeList = JapaneseLocale),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(
                text = "Copy the line",
                onClick = { onCopy(surface) },
                icon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp)) },
            )
            Spacer(Modifier.weight(1f))
            SoftCircleButton(onClick = onClearSelection, contentDescription = "Clear the selection") {
                Icon(Icons.Rounded.Close, null, Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun MessageCard(
    message: LensMessage,
    onAllowScreen: () -> Unit,
    onClose: () -> Unit,
) {
    val title: String
    val body: String
    val mood: MascotMood
    when (message) {
        LensMessage.NoText -> {
            title = "No Japanese text here"
            body = "Very small or stylized text can be hard to read."
            mood = MascotMood.Sleepy
        }
        LensMessage.Protected -> {
            title = "This app hides its screen"
            body = "Copy the text and look it up instead."
            mood = MascotMood.Oops
        }
        LensMessage.NoAccess -> {
            title = "Jisho Lens can't see the screen"
            body = "Let the assistant use screenshots."
            mood = MascotMood.Oops
        }
        LensMessage.Failed -> {
            title = "The page could not be read"
            body = "Close the lens and open it again."
            mood = MascotMood.Oops
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, lift = LocalCardLift.current)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 24.dp, top = 22.dp, end = 22.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mascot(mood)
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f))
        }
        Text(
            text = body,
            modifier = Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (message == LensMessage.NoAccess) PillButton("Allow", onClick = onAllowScreen, ink = true)
            PillButton("Close", onClick = onClose)
        }
    }
}
