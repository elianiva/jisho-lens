package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.elianiva.jisholens.ui.theme.headword

/** The big pill for a screen's one main action: ink, or faint when [tonal]. It gives a little when pressed. */
@Composable
fun LargeActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tonal: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val container = if (tonal) MaterialTheme.palette.faint else MaterialTheme.colorScheme.onSurface
    val content = if (tonal) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface
    Row(
        modifier
            .pressScale(source, pressed = 0.96f)
            .heightIn(min = 60.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = content)
        Text(text, style = MaterialTheme.typography.titleMediumEmphasized, color = content)
    }
}

/** Makes an Anki note. It turns into a mint In Anki with a check once it is sent. */
@Composable
fun AnkiButton(
    sentKey: Any,
    onMine: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val palette = MaterialTheme.palette
    val haptic = LocalHapticFeedback.current
    var sent by remember(sentKey) { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        if (sent) palette.mint.wash else MaterialTheme.colorScheme.onSurface,
        label = "anki-container",
    )
    val content by animateColorAsState(
        if (sent) palette.mint.strong else MaterialTheme.colorScheme.surface,
        label = "anki-content",
    )
    Box(
        modifier
            .pressScale(source)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(interactionSource = source, indication = null, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onMine()
                sent = true
            }
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                if (sent) stateDescription = "In Anki"
                role = Role.Button
                onClick { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onMine(); sent = true; true }
            }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = sent,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
            label = "anki-label",
        ) { done ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
                Text(
                    text = if (done) "In Anki" else "Add to Anki",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = content,
                )
            }
        }
    }
}

/** A round quiet button: a tap does one thing, and a long press can do a second. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoftCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = MaterialTheme.palette.faint,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .pressScale(source, pressed = 0.9f)
            .size(48.dp)
            .clip(CircleShape)
            .background(container)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick?.let { long ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        long()
                    }
                },
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides tint,
            content = content,
        )
    }
}

/** A round-ended text button. The ink one is the main action; the faint one is the rest. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ink: Boolean = false,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val container = if (ink) MaterialTheme.colorScheme.onSurface else MaterialTheme.palette.faint
    val content = if (ink) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
    Row(
        modifier
            .pressScale(source)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(container)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clickable(interactionSource = source, indication = null, role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides content,
                content = icon,
            )
        }
        Text(text, style = MaterialTheme.typography.labelLargeEmphasized, color = content)
    }
}

/** A Japanese word on a small white pill that gives when pressed, for recent words. */
@Composable
fun WordPill(word: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Text(
        text = word,
        modifier = modifier
            .pressScale(source)
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 50)
            .clickable(interactionSource = source, indication = null, onClickLabel = "Look up $word", onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        style = MaterialTheme.typography.titleMediumEmphasized.headword,
    )
}
