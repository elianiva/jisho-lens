package com.elianiva.jisholens.ui.components

import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.wordKey
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Sizes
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.elianiva.jisholens.ui.theme.headword
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

/** Every button with a label: round, but not a pill. */
private val ButtonShape = RoundedCornerShape(Radius.md)

/** The big button for a screen's one main action: pink, or faint when [tonal]. It gives a little when pressed. */
@Composable
fun LargeActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tonal: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val container = if (tonal) MaterialTheme.palette.faint else MaterialTheme.palette.rose
    val content = if (tonal) MaterialTheme.colorScheme.onSurface else MaterialTheme.palette.onRose
    Row(
        modifier
            .pressScale(source, pressed = 0.96f)
            .heightIn(min = 60.dp)
            .clip(ButtonShape)
            .background(container)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.xxxl, vertical = Space.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md, Alignment.CenterHorizontally),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = content)
        Text(text, style = MaterialTheme.typography.titleMediumEmphasized, color = content)
    }
}

/**
 * Adds the word to Anki. Once AnkiDroid has saved it, the button turns from soda to melon with In Anki and
 * a check, and a small paper plane takes off from it, loops up and away, and fades. A word that
 * is there already shows In Anki from the start.
 */
@Composable
fun AnkiButton(study: WordStudy, entry: Entry, context: WordContext?, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    val haptic = LocalHapticFeedback.current
    val word = wordKey(entry.expression, entry.reading)
    val status = study.anki(entry)
    val sent = status == AnkiStatus.Added
    val source = remember { MutableInteractionSource() }
    val flight = remember(word) { Animatable(1f) }
    val plane = MaterialTheme.colorScheme.onSurface
    val motion = LocalDecorativeMotion.current
    LaunchedEffect(study, word) { study.checkAnki(entry) }
    // The plane flies for a card that was just saved, not for one that was there all along.
    var adding by remember(word) { mutableStateOf(false) }
    LaunchedEffect(word, status) {
        if (adding && sent) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            if (motion) {
                flight.snapTo(0f)
                flight.animateTo(1f, tween(900, easing = LinearEasing))
            }
        }
        adding = status == AnkiStatus.Adding
    }
    val container by animateColorAsState(
        if (sent) palette.melon else palette.soda,
        label = "anki-container",
    )
    val content = palette.onCandy
    Box(
        modifier
            .pressScale(source)
            .drawWithContent {
                drawContent()
                val t = flight.value
                if (t >= 1f) return@drawWithContent
                // A curve that leaves level and climbs past the top right corner.
                val start = Offset(size.width * 0.3f, size.height / 2f)
                val end = Offset(size.width + 26.dp.toPx(), -54.dp.toPx())
                val control = Offset(size.width * 0.85f, size.height * 0.35f)
                val u = 1f - t
                val at = start * (u * u) + control * (2 * u * t) + end * (t * t)
                val heading = (end - control) * t + (control - start) * u
                val angle = Math.toDegrees(kotlin.math.atan2(heading.y, heading.x).toDouble()).toFloat()
                val grow = if (t < 0.15f) t / 0.15f else 1f - (t - 0.15f) * 0.4f
                val alpha = if (t > 0.7f) (1f - t) / 0.3f else 1f
                translate(at.x, at.y) {
                    rotate(angle, pivot = Offset.Zero) {
                        scale(grow, grow, pivot = Offset.Zero) { drawPaperPlane(plane.copy(alpha = alpha), 7.dp.toPx()) }
                    }
                }
            }
            .heightIn(min = 48.dp)
            .clip(ButtonShape)
            .background(container)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = status == AnkiStatus.Absent,
                role = Role.Button,
            ) { study.addToAnki(entry, context) }
            .semantics {
                contentDescription = when (status) {
                    AnkiStatus.Absent -> "Add ${entry.expression} to Anki"
                    AnkiStatus.Adding -> "Adding ${entry.expression} to Anki"
                    AnkiStatus.Added -> "${entry.expression} is in Anki"
                }
            }
            // Tight sides: beside three round buttons on a small phone, the label needs the room.
            .padding(horizontal = Space.sm, vertical = Space.md),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = status,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
            label = "anki-label",
        ) { shown ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (shown == AnkiStatus.Added) Icon(Icons.Rounded.Check, contentDescription = null, tint = content, modifier = Modifier.size(Sizes.iconSm))
                Text(
                    text = when (shown) {
                        AnkiStatus.Absent -> "Add to Anki"
                        AnkiStatus.Adding -> "Adding"
                        AnkiStatus.Added -> "In Anki"
                    },
                    maxLines = 1,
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

/** A text button. The [main] one is pink; the rest are quiet, on [quiet]. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    main: Boolean = false,
    quiet: Color = MaterialTheme.palette.faint,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val container = if (main) MaterialTheme.palette.rose else quiet
    val content = if (main) MaterialTheme.palette.onRose else MaterialTheme.colorScheme.onSurface
    Row(
        modifier
            .pressScale(source)
            .heightIn(min = 52.dp)
            .clip(ButtonShape)
            .background(container)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clickable(interactionSource = source, indication = null, role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.xxl, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm, Alignment.CenterHorizontally),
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

/** A Japanese word on a small pill that gives when pressed, for recent words. */
@Composable
fun WordPill(word: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Text(
        text = word,
        modifier = modifier
            .pressScale(source)
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = CircleShape)
            .clickable(interactionSource = source, indication = null, onClickLabel = "Look up $word", onClick = onClick)
            .padding(horizontal = Space.lg, vertical = Space.md),
        style = MaterialTheme.typography.titleMediumEmphasized.headword,
    )
}

/** A paper plane pointing right, [r] long from its center to its nose. */
private fun DrawScope.drawPaperPlane(color: Color, r: Float) {
    val body = Path().apply {
        moveTo(r, 0f)
        lineTo(-r, -r * 0.8f)
        lineTo(-r * 0.45f, 0f)
        lineTo(-r, r * 0.8f)
        close()
    }
    drawPath(body, color)
    drawLine(color.copy(alpha = color.alpha * 0.4f), Offset(-r * 0.45f, 0f), Offset(r, 0f), r * 0.18f)
}
