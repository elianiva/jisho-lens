package com.elianiva.jisholens.lens

import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.material.icons.automirrored.rounded.Notes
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
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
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
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.SoftCircleButton
import com.elianiva.jisholens.ui.components.sheetCard
import com.elianiva.jisholens.ui.components.LocalCardLift
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.theme.palette

/** Round buttons and the meta pill. A shadow keeps them apart from a white page. */
@Composable
internal fun LensTopBar(
    state: LensUiState,
    insets: WindowInsets,
    onToggleStudy: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Whether the camera's light is on, or null without one. */
    torch: Boolean? = null,
    onToggleTorch: () -> Unit = {},
) {
    // Opaque, so the chrome and the study toggle's state read the same over any page.
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Top))
            .padding(start = Space.screen, top = Space.screen, end = Space.screen, bottom = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Box(Modifier.size(48.dp).sheetCard(card, shape = CircleShape, lift = LocalCardLift.current), contentAlignment = Alignment.Center) {
            SoftCircleButton(onClick = onClose, contentDescription = "Close the lens", container = Color.Transparent) {
                Icon(Icons.Rounded.Close, null, Modifier.size(20.dp))
            }
        }
        // Beside the light there is no room for its name on a narrow phone.
        StudyToggle(on = state.study, named = torch == null, onToggle = onToggleStudy, card = card)
        if (torch != null) TorchToggle(on = torch, onToggle = onToggleTorch, card = card)
        // The pill wraps its words and sits at the end, so a longer count keeps the same gap.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            // With no lines, the message card already says so.
            if (state.scanning || state.reading || state.lines.isNotEmpty()) MetaPill(state, card)
        }
    }
}

/**
 * What the lens sees: a pulsing dot while it reads, then the line count, or in study
 * mode how many words on the page the reader knows.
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
            .sheetCard(container, shape = CircleShape, lift = LocalCardLift.current)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = Space.lg, end = Space.lg),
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
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = palette.lime.strong)) { append(coverage.known.toString()) }
                        append(" of ${coverage.total} known")
                    },
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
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
 * 読 alone when study mode is off. On and [named], it grows into an ink pill that reads 読 Study, so the
 * state shows in its shape, its color, and its words.
 */
@Composable
private fun StudyToggle(on: Boolean, named: Boolean, onToggle: () -> Unit, card: Color) {
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (on) MaterialTheme.colorScheme.onSurface else card, label = "study-container")
    val content by animateColorAsState(if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface, label = "study-content")
    Row(
        Modifier
            .pressScale(source, pressed = 0.9f)
            .height(48.dp)
            .widthIn(min = 48.dp)
            .sheetCard(container, shape = CircleShape, lift = LocalCardLift.current)
            .toggleable(value = on, interactionSource = source, indication = null, role = Role.Switch) { onToggle() }
            .semantics { contentDescription = "Study mode, furigana and unknown words" }
            // Inside the card, so its clip never cuts the card's shadow.
            .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec())
            .padding(horizontal = if (on && named) Space.lg else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("読", style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale), color = content)
        if (on && named) Text("Study", style = MaterialTheme.typography.labelLargeEmphasized, color = content)
    }
}

/** The camera's light, in ink while it is on, as [StudyToggle] is. */
@Composable
private fun TorchToggle(on: Boolean, onToggle: () -> Unit, card: Color) {
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (on) MaterialTheme.colorScheme.onSurface else card, label = "torch-container")
    val content by animateColorAsState(if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface, label = "torch-content")
    Box(
        Modifier
            .pressScale(source, pressed = 0.9f)
            .size(48.dp)
            .sheetCard(container, shape = CircleShape, lift = LocalCardLift.current)
            .toggleable(value = on, interactionSource = source, indication = null, role = Role.Switch) { onToggle() }
            .semantics { contentDescription = "Light" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (on) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, null, Modifier.size(20.dp), tint = content)
    }
}

/** A small card with the cat for short states: reading, looking up, and the tap hint. */
@Composable
internal fun StatusPill(text: String, mood: MascotMood) {
    Row(
        modifier = Modifier
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = CircleShape, lift = LocalCardLift.current)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .height(Sizes.circleButton)
            .padding(horizontal = Space.lg),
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
    LensMessageCard(
        mood = MascotMood.Sleepy,
        title = "No entry here",
        body = if (surface.isNotBlank()) {
            {
                Text(
                    text = surface,
                    style = MaterialTheme.typography.bodyMedium.copy(localeList = JapaneseLocale),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            null
        },
    ) {
        PillButton(
            text = "Copy the line",
            onClick = { onCopy(surface) },
            icon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp)) },
        )
        PillButton("Close", onClick = onClearSelection)
    }
}

@Composable
internal fun MessageCard(
    message: LensMessage,
    onAllow: () -> Unit,
    onClose: () -> Unit,
) {
    val title: String
    val body: String?
    val mood: MascotMood
    when (message) {
        LensMessage.NoText -> {
            title = "No Japanese text here"
            body = null
            mood = MascotMood.Sleepy
        }
        LensMessage.Protected -> {
            title = "This app hides its screen"
            body = "Copy the text and look it up instead."
            mood = MascotMood.Oops
        }
        LensMessage.NoAccess -> {
            title = "Can't see the screen"
            body = "Let the assistant use screenshots."
            mood = MascotMood.Oops
        }
        LensMessage.Failed -> {
            title = "Couldn't read the page"
            body = "Close the lens and open it again."
            mood = MascotMood.Oops
        }
        LensMessage.CameraOff -> {
            title = "Can't use the camera"
            body = null
            mood = MascotMood.Oops
        }
        LensMessage.NoCamera -> {
            title = "The camera didn't start"
            body = "Close other apps that use it, then open this again."
            mood = MascotMood.Oops
        }
    }
    LensMessageCard(
        mood = mood,
        title = title,
        body = body?.let { line ->
            {
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        if (message == LensMessage.NoAccess || message == LensMessage.CameraOff) PillButton("Allow", onClick = onAllow, main = true)
        PillButton("Close", onClick = onClose)
    }
}

/**
 * Every lens card that explains something: the cat, a title with its body on the title's
 * column, and a row of actions under them.
 */
@Composable
private fun LensMessageCard(
    mood: MascotMood,
    title: String,
    body: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, lift = LocalCardLift.current)
            .padding(Space.card),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            Mascot(mood)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.stack)) {
                Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
                body?.invoke()
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.block),
            horizontalArrangement = Arrangement.spacedBy(Space.chipGap),
        ) {
            actions()
        }
    }
}
