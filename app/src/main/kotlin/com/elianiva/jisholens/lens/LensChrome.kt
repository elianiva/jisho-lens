package com.elianiva.jisholens.lens

import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.elianiva.jisholens.ui.components.pressScale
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
    // Opaque, so the chrome and the study toggle's state read the same over any page.
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
            .padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        GlassButton(onClick = onClose, description = "Close the lens", container = card) {
            Icon(Icons.Rounded.Close, null, Modifier.size(20.dp))
        }
        StudyToggle(on = state.study, onToggle = onToggleStudy, card = card)
        Spacer(Modifier.weight(1f))
        MetaPill(state, card)
    }
}

/**
 * What the lens sees: a pulsing dot while it reads, then the line count, or in study
 * mode the words on the page with the known ones in a lime bubble.
 */
@Composable
private fun MetaPill(state: LensUiState, container: Color) {
    val palette = MaterialTheme.palette
    // The count walks every word on the page, so it runs again only when the words change.
    val coverage = remember(state.lineWords, state.knownWords) { state.coverage }
    val reading = state.scanning || state.reading
    val study = state.study && coverage.total > 0
    Row(
        modifier = Modifier
            .height(48.dp)
            .sheetCard(container, shape = CircleShape, outline = lensOutline(), lift = LocalCardLift.current)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = Space.lg, end = if (study) Space.sm else Space.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        when {
            reading -> {
                val pulse by rememberInfiniteTransition(label = "lens-reading").animateFloat(
                    initialValue = 0.35f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
                    label = "lens-reading-dot",
                )
                Box(
                    Modifier
                        .size(8.dp)
                        .graphicsLayer { alpha = pulse; scaleX = 0.7f + 0.3f * pulse; scaleY = scaleX }
                        .clip(CircleShape)
                        .background(palette.sky.strong),
                )
                Text("Reading", style = MaterialTheme.typography.labelLargeEmphasized)
            }
            study -> {
                Icon(Icons.Rounded.Translate, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${coverage.total} words", style = MaterialTheme.typography.labelLargeEmphasized)
                Text(
                    "${coverage.known} known",
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.lime.wash)
                        .padding(horizontal = Space.md, vertical = Space.xs),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = palette.lime.strong,
                )
            }
            else -> {
                Icon(Icons.AutoMirrored.Rounded.Notes, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (state.lines.size == 1) "1 line" else "${state.lines.size} lines",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

/**
 * 読 alone when study mode is off. On, it grows into an ink pill that reads 読 Study, so the
 * state shows in its shape, its color, and its words.
 */
@Composable
private fun StudyToggle(on: Boolean, onToggle: () -> Unit, card: Color) {
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (on) MaterialTheme.colorScheme.onSurface else card, label = "study-container")
    val content by animateColorAsState(if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface, label = "study-content")
    Row(
        Modifier
            .pressScale(source, pressed = 0.9f)
            .height(48.dp)
            .widthIn(min = 48.dp)
            .sheetCard(container, shape = CircleShape, outline = lensOutline(), lift = LocalCardLift.current)
            .toggleable(value = on, interactionSource = source, indication = null, role = Role.Switch) { onToggle() }
            .semantics { contentDescription = "Study mode, furigana and unknown words" }
            // Inside the card, so its clip never cuts the card's shadow.
            .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec())
            .padding(horizontal = if (on) Space.lg else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("読", style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale), color = content)
        if (on) Text("Study", style = MaterialTheme.typography.labelLargeEmphasized, color = content)
    }
}

@Composable
private fun GlassButton(
    onClick: () -> Unit,
    description: String,
    container: Color,
    content: @Composable () -> Unit,
) {
    Box(Modifier.size(48.dp).sheetCard(container, shape = CircleShape, outline = lensOutline(), lift = LocalCardLift.current), contentAlignment = Alignment.Center) {
        SoftCircleButton(
            onClick = onClick,
            contentDescription = description,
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
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = CircleShape, outline = lensOutline(), lift = LocalCardLift.current)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = Space.lg, end = Space.xxl, top = Space.md, bottom = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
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
            .padding(start = Space.xxl, top = Space.xl, end = Space.xl, bottom = Space.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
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
            modifier = Modifier.fillMaxWidth().padding(top = Space.lg),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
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
            .padding(start = Space.xxl, top = Space.xxl, end = Space.xxl, bottom = Space.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Mascot(mood)
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f))
        }
        Text(
            text = body,
            modifier = Modifier.padding(top = Space.md),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.padding(top = Space.lg),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            if (message == LensMessage.NoAccess) PillButton("Allow", onClick = onAllowScreen, ink = true)
            PillButton("Close", onClick = onClose)
        }
    }
}
